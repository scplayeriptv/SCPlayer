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

/** خطوة باتش واحدة: من إصدار لإصدار، لنفس نسخة المعمارية. */
class PatchStep(val from: Long, val to: Long, val url: String, val size: Long)

/** طريقة التنزيل — الكامل لا يحدث إلا باختيار صريح من المستخدم. */
enum class UpdateMode { PATCH, FULL, TRANSITION }

class UpdateInfo(
    val versionCode: Long,
    /** رابط الـ APK الكامل لنسخة الهدف (لزر التنزيل الكامل الصريح فقط). */
    val url: String,
    val size: Long = 0L,
    /** سلسلة باتشات صغيرة من الإصدار المثبّت لحد الإصدار الجديد (ممكن خطوة أو أكتر لو فاتته نسخ). */
    val patchChain: List<PatchStep> = emptyList(),
    val sha256: String? = null,
    /** نسخة الهدف: نفس النسخة المثبّتة لو فيه باتش، وإلا نسخة معمارية الجهاز. */
    val variant: String = "universal",
    val installedVariant: String = "universal",
    /** انتقالة اختيارية صريحة من universal لنسخة معمارية الجهاز (تنزيل كامل مرة واحدة). */
    val transitionUrl: String? = null,
    val transitionSize: Long = 0L,
    val transitionSha256: String? = null,
    val transitionVariant: String? = null,
) {
    val isDelta: Boolean get() = patchChain.isNotEmpty()
    val patchSize: Long get() = patchChain.sumOf { it.size }
    /** الحجم الصادق اللي هيتحمّل فعليًا حسب الطريقة المختارة. */
    fun downloadSize(mode: UpdateMode): Long = when (mode) {
        UpdateMode.PATCH -> patchSize
        UpdateMode.FULL -> size
        UpdateMode.TRANSITION -> transitionSize
    }
    val downloadSize: Long get() = if (isDelta) patchSize else size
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
                val old = currentVersionCode()
                val installed = installedVariant()
                fun shaFor(v: String): String? =
                    Regex("""sha256-${Regex.escape(v)}\s+([0-9a-fA-F]{64})""")
                        .find(label)?.groupValues?.get(1)?.lowercase()
                        ?: if (v == "universal") {
                            Regex("""sha256\s+([0-9a-fA-F]{64})""").find(label)?.groupValues?.get(1)?.lowercase()
                        } else null
                fun apkFor(v: String) = byName[if (v == "universal") "SCPlayer.apk" else "SCPlayer-$v.apk"]
                // سلسلة باتشات لنفس النسخة المثبّتة: patch-<variant>-FROM-to-TO.bsdiff
                // (والاسم القديم patch-FROM-to-TO.bsdiff هو باتش الـ universal).
                // الـ workflow بيحتفظ بباتشات آخر 5 انتقالات، فلو فاتت نسخة أو أكتر
                // الباتشات بتتطبق ورا بعض وكلها صغيرة.
                fun patchChainFor(v: String): List<PatchStep> {
                    val steps = ArrayList<PatchStep>()
                    val re = Regex("""patch-${Regex.escape(v)}-(\d+)-to-(\d+)\.bsdiff""")
                    val legacy = Regex("""patch-(\d+)-to-(\d+)\.bsdiff""")
                    for ((name, asset) in byName) {
                        val m = re.matchEntire(name) ?: if (v == "universal") legacy.matchEntire(name) else null
                        if (m != null) steps.add(PatchStep(m.groupValues[1].toLong(), m.groupValues[2].toLong(), asset.first, asset.second))
                    }
                    // أقصر سلسلة متصلة من old لحد code (بحث بالعرض)
                    val prev = HashMap<Long, PatchStep>()
                    val seen = HashSet<Long>().apply { add(old) }
                    var frontier = listOf(old)
                    while (frontier.isNotEmpty() && code !in seen) {
                        val next = ArrayList<Long>()
                        for (cur in frontier) for (st in steps) {
                            if (st.from == cur && st.to !in seen) { seen.add(st.to); prev[st.to] = st; next.add(st.to) }
                        }
                        frontier = next
                    }
                    if (code !in prev) return emptyList()
                    val chain = ArrayList<PatchStep>()
                    var cur = code
                    while (cur != old) { val st = prev[cur] ?: return emptyList(); chain.add(st); cur = st.from }
                    return chain.reversed()
                }
                val chain = if (baseApk() != null && shaFor(installed) != null) patchChainFor(installed) else emptyList()
                // الهدف: نفس النسخة المثبّتة لو فيه باتش (مفيش تنزيل كامل)،
                // وإلا نسخة معمارية الجهاز — وساعتها الكامل اختيار صريح بس.
                val deviceVariant = Build.SUPPORTED_ABIS.firstOrNull { it in KNOWN_ABIS && apkFor(it) != null } ?: "universal"
                val target = if (chain.isNotEmpty()) installed else deviceVariant
                val apk = apkFor(target) ?: apkFor("universal") ?: return@withContext null
                val effectiveTarget = if (apk === apkFor("universal") && target != "universal") "universal" else target
                // انتقالة universal → معمارية الجهاز: اختيارية وصريحة فقط، مش إجبارية.
                val transition = if (installed == "universal" && deviceVariant != "universal") apkFor(deviceVariant) else null
                UpdateInfo(
                    versionCode = code,
                    url = apk.first,
                    size = apk.second,
                    patchChain = if (effectiveTarget == installed) chain else emptyList(),
                    sha256 = shaFor(effectiveTarget),
                    variant = effectiveTarget,
                    installedVariant = installed,
                    transitionUrl = transition?.first,
                    transitionSize = transition?.second ?: 0L,
                    transitionSha256 = if (transition != null) shaFor(deviceVariant) else null,
                    transitionVariant = if (transition != null) deviceVariant else null,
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

    /**
     * ينزّل التحديث بالطريقة المختارة صراحةً:
     * - PATCH: سلسلة الباتشات الصغيرة بس. أي فشل = استثناء، ومفيش رجوع صامت للكامل أبدًا.
     * - FULL / TRANSITION: تنزيل كامل، وده بيحصل بس لو المستخدم داس زره الواضح.
     */
    suspend fun download(info: UpdateInfo, mode: UpdateMode, onProgress: (Float, Long, Long) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "SCPlayer-${info.versionCode}.apk")
        when (mode) {
            UpdateMode.PATCH -> {
                if (info.patchChain.isEmpty() || info.sha256 == null) throw IOException("no patch available")
                var current = (baseApk() ?: throw IOException("no base apk")).readBytes()
                val total = info.patchSize.coerceAtLeast(1L)
                var doneBefore = 0L
                for ((i, step) in info.patchChain.withIndex()) {
                    val patch = File(dir, "update-$i.patch")
                    try {
                        fetchFast(step.url, patch, step.size) { _, d, _ ->
                            val done = doneBefore + d
                            onProgress((done.toFloat() / total).coerceIn(0f, 1f), done, total)
                        }
                        current = BsPatch.apply(current, patch.readBytes())
                    } finally {
                        patch.delete()
                    }
                    doneBefore += step.size
                }
                if (sha256(current) != info.sha256) throw IOException("hash mismatch")
                out.writeBytes(current)
                onProgress(1f, total, total)
                out
            }
            UpdateMode.FULL, UpdateMode.TRANSITION -> {
                val url = if (mode == UpdateMode.TRANSITION) info.transitionUrl ?: throw IOException("no transition") else info.url
                val size = info.downloadSize(mode)
                val sha = if (mode == UpdateMode.TRANSITION) info.transitionSha256 else info.sha256
                fetchFast(url, out, size, onProgress)
                if (sha != null && sha256(out.readBytes()) != sha) {
                    out.delete()
                    throw IOException("hash mismatch")
                }
                out
            }
        }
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
