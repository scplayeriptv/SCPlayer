package com.sc.player.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class UpdateInfo(
    val versionCode: Long,
    val url: String,
    val size: Long = 0L,
    val patchUrl: String? = null,
    val patchSize: Long = 0L,
    val sha256: String? = null,
    /** نسخة المعمارية المختارة للجهاز ده: arm64-v8a / armeabi-v7a / universal. */
    val variant: String = "universal",
) {
    /** الحجم اللي هيتحمّل فعليًا. */
    val downloadSize: Long get() = if (patchUrl != null) patchSize else size
    val isDelta: Boolean get() = patchUrl != null
}

/** مرة واحدة في كل تشغيل بنفحص التحديث. */
object UpdateState {
    @Volatile
    var checked = false
}

/**
 * بيفحص آخر إصدار منشور على GitHub Releases (الـ workflow بينشره مع كل Build)،
 * وبينزّل الـ APK وبيفتح شاشة التثبيت. لازم نفس مفتاح التوقيع (app/debug.keystore).
 */
class Updater(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    fun currentVersionCode(): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return PackageInfoCompat.getLongVersionCode(info)
    }

    /** يرجّع معلومات الإصدار الأحدث لو أحدث من المثبّت، وإلا null (أو لو فشل الفحص). */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        if (com.sc.player.BuildConfig.PLAY) return@withContext null // Google Play بيحدّث التطبيق بنفسه
        try {
            val request = Request.Builder()
                .url(API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SCPlayer")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val json = JSONObject(resp.body?.string().orEmpty())
                val label = json.optString("name") + " " + json.optString("body")
                val code = Regex("""build\s*(\d+)""", RegexOption.IGNORE_CASE)
                    .find(label)?.groupValues?.get(1)?.toLongOrNull() ?: return@withContext null
                if (code <= currentVersionCode()) return@withContext null
                val assets = json.optJSONArray("assets") ?: return@withContext null
                // خريطة أصول الإصدار بالاسم
                val byName = HashMap<String, Pair<String, Long>>()
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    byName[a.optString("name")] =
                        a.getString("browser_download_url") to a.optLong("size", 0L)
                }
                // اختيار نسخة المعمارية: أول معمارية مدعومة عند الجهاز ليها APK منشور،
                // وإلا الـ universal (SCPlayer.apk) — وهو كمان اسم التوافق مع الإصدارات القديمة.
                val variant = Build.SUPPORTED_ABIS.firstOrNull { abi ->
                    abi in KNOWN_ABIS && byName.containsKey("SCPlayer-$abi.apk")
                } ?: "universal"
                val apk = byName[if (variant == "universal") "SCPlayer.apk" else "SCPlayer-$variant.apk"]
                    ?: byName["SCPlayer.apk"]
                    ?: return@withContext null
                val effectiveVariant = if (apk === byName["SCPlayer.apk"] && variant != "universal") "universal" else variant
                // بصمة النسخة المختارة من ملاحظات الإصدار:
                // sha256-<variant> <hash>، والقديمة sha256 <hash> هي بصمة الـ universal.
                val sha = Regex("""sha256-${Regex.escape(effectiveVariant)}\s+([0-9a-fA-F]{64})""")
                    .find(label)?.groupValues?.get(1)?.lowercase()
                    ?: if (effectiveVariant == "universal") {
                        Regex("""sha256\s+([0-9a-fA-F]{64})""").find(label)?.groupValues?.get(1)?.lowercase()
                    } else {
                        null
                    }
                // الباتش لازم يكون لنفس النسخة: patch-<variant>-OLD-to-NEW.bsdiff
                // والاسم القديم patch-OLD-to-NEW.bsdiff هو باتش الـ universal.
                val old = currentVersionCode()
                val patch = byName["patch-$effectiveVariant-$old-to-$code.bsdiff"]
                    ?: if (effectiveVariant == "universal") byName["patch-$old-to-$code.bsdiff"] else null
                // الباتش بيشتغل بس لو النسخة المثبّتة حاليًا هي نفس نسخة الباتش:
                // اللي على universal وبيتنقل لنسخة معمارية بينزّلها كاملة مرة واحدة،
                // وبعدها باتشات المعمارية بتشتغل عادي.
                val canPatch = patch != null && sha != null && baseApk() != null &&
                    installedVariant() == effectiveVariant
                UpdateInfo(
                    code, apk.first, apk.second,
                    if (canPatch) patch?.first else null,
                    if (canPatch) (patch?.second ?: 0L) else 0L,
                    sha,
                    effectiveVariant,
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    /** نسخة الـ APK المثبّت حاليًا من مجلدات lib/ جواه: معمارية واحدة أو universal. */
    private fun installedVariant(): String {
        val base = baseApk() ?: return "universal"
        return try {
            val abis = HashSet<String>()
            java.util.zip.ZipFile(base).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    if (name.startsWith("lib/")) {
                        val abi = name.removePrefix("lib/").substringBefore('/')
                        if (abi in KNOWN_ABIS) abis.add(abi)
                    }
                }
            }
            if (abis.size == 1) abis.first() else "universal"
        } catch (e: Exception) {
            "universal"
        }
    }

    /** ملف الـ APK المثبّت حاليًا (لو مش مقسّم) عشان نطبّق عليه الباتش. */
    private fun baseApk(): File? {
        val ai = context.applicationInfo
        if (!ai.splitSourceDirs.isNullOrEmpty()) return null
        return File(ai.sourceDir).takeIf { it.isFile }
    }

    /** ينزّل التحديث (فروقات فقط لو متاحة وإلا الـ APK كامل) ويبلّغ بالتقدّم: النسبة والمحمّل والإجمالي. */
    suspend fun download(info: UpdateInfo, onProgress: (Float, Long, Long) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "SCPlayer-${info.versionCode}.apk")
        if (info.patchUrl != null && info.sha256 != null) {
            val patch = File(dir, "update.patch")
            try {
                fetchFast(info.patchUrl, patch, info.patchSize, onProgress)
                val base = baseApk() ?: throw IOException("no base apk")
                val built = BsPatch.apply(base.readBytes(), patch.readBytes())
                if (sha256(built) != info.sha256) throw IOException("hash mismatch")
                out.writeBytes(built)
                patch.delete()
                return@withContext out
            } catch (e: Throwable) {
                // أي فشل (ذاكرة/تحقق/شبكة) → نرجع للتحميل الكامل
                patch.delete()
                out.delete()
            }
        }
        fetchFast(info.url, out, info.size, onProgress)
        // تحقق من بصمة النسخة المختارة قبل فتح التثبيت (لو منشورة في ملاحظات الإصدار)
        if (info.sha256 != null && sha256(out.readBytes()) != info.sha256) {
            out.delete()
            throw IOException("hash mismatch")
        }
        out
    }

    /** تنزيل بـ 4 اتصالات متوازية (Range) — أسرع بكتير من اتصال واحد على GitHub؛ ولو مش مدعوم يرجع للتنزيل العادي. */
    private suspend fun fetchFast(url: String, out: File, fallbackTotal: Long, onProgress: (Float, Long, Long) -> Unit) {
        try {
            var total = 0L
            var finalUrl = url
            val probe = Request.Builder().url(url).header("User-Agent", "SCPlayer").header("Range", "bytes=0-0").build()
            client.newCall(probe).execute().use { r ->
                if (r.code == 206) {
                    total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: 0L
                    finalUrl = r.request.url.toString()
                }
            }
            if (total < 4L * 1024 * 1024) { fetch(url, out, fallbackTotal, onProgress); return }
            RandomAccessFile(out, "rw").use { it.setLength(total) }
            val parts = 4
            val chunk = (total + parts - 1) / parts
            val done = AtomicLong(0)
            val lastReport = AtomicLong(0)
            coroutineScope {
                (0 until parts).map { i ->
                    async(Dispatchers.IO) {
                        val start = i * chunk
                        val end = minOf(total - 1, start + chunk - 1)
                        if (start > end) return@async
                        var attempt = 0
                        var pos = start
                        while (pos <= end) {
                            try {
                                val req = Request.Builder().url(finalUrl).header("User-Agent", "SCPlayer")
                                    .header("Range", "bytes=$pos-$end").build()
                                client.newCall(req).execute().use { resp ->
                                    if (resp.code != 206) throw IOException("HTTP ${resp.code}")
                                    val body = resp.body ?: throw IOException("empty body")
                                    RandomAccessFile(out, "rw").use { raf ->
                                        raf.seek(pos)
                                        val buf = ByteArray(128 * 1024)
                                        body.byteStream().use { input ->
                                            while (true) {
                                                val n = input.read(buf)
                                                if (n < 0) break
                                                ensureActive()
                                                raf.write(buf, 0, n)
                                                pos += n
                                                val d = done.addAndGet(n.toLong())
                                                val now = System.currentTimeMillis()
                                                val last = lastReport.get()
                                                if (now - last > 120 && lastReport.compareAndSet(last, now)) {
                                                    onProgress((d.toFloat() / total).coerceIn(0f, 1f), d, total)
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: IOException) {
                                if (++attempt > 3) throw e
                            }
                        }
                    }
                }.awaitAll()
            }
            if (done.get() < total) throw IOException("incomplete")
            onProgress(1f, total, total)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            out.delete()
            fetch(url, out, fallbackTotal, onProgress)
        }
    }

    private fun fetch(url: String, out: File, fallbackTotal: Long, onProgress: (Float, Long, Long) -> Unit) {
        val request = Request.Builder().url(url).header("User-Agent", "SCPlayer").build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("empty body")
            val total = body.contentLength().takeIf { it > 0 } ?: fallbackTotal
            body.byteStream().use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f), read, total)
                    }
                }
            }
        }
    }

    private fun sha256(data: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** يفتح إعداد "السماح بالتثبيت من هذا التطبيق". */
    fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private companion object {
        const val API_URL = "https://api.github.com/repos/scplayeriptv/SCPlayer/releases/latest"
        val KNOWN_ABIS = setOf("arm64-v8a", "armeabi-v7a")
    }
}
