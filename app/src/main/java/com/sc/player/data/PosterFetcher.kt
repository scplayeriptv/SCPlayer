package com.sc.player.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * تشخيص البوسترات: مصدر الصورة وسبب الفشل لكل عنصر + آخر خطأ،
 * من غير روابط كاملة أو بيانات حساسة، عشان يظهر في التفاصيل.
 */
object PosterDiag {
    @Volatile var lastError: String = ""
    @Volatile var failures: Int = 0
    private val perItem = ConcurrentHashMap<String, String>()

    fun record(url: String, error: Throwable?) {
        failures++
        val host = runCatching { Uri.parse(url).host }.getOrNull().orEmpty()
        val code = (error as? coil.network.HttpException)?.response?.code
        lastError = buildString {
            if (host.isNotEmpty()) append(host).append(" · ")
            if (code != null) append("HTTP ").append(code)
            else append(error?.javaClass?.simpleName ?: "error")
            error?.message?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it.take(80)) }
        }
    }

    fun note(itemUrl: String, text: String) { perItem[itemUrl] = text }

    @Volatile var lastRoute: String = ""

    /** الطريق اللي نجح فعلًا: مباشر/بروكسي/بحث بالعنوان. */
    fun recordRoute(itemUrl: String?, route: String) {
        lastRoute = "الطريق: $route"
        lastError = ""
        if (!itemUrl.isNullOrBlank()) perItem[itemUrl] = "الطريق: $route"
    }
    fun forItem(itemUrl: String): String = perItem[itemUrl].orEmpty()
}

/**
 * جلب بوستر فيلم/مسلسل للكروت الظاهرة اللي صورتها فاضية أو فشل تحميلها.
 *
 * ليه النسخة دي: النسخة اللي قبلها كانت بتنادي get_vod_info/get_series_info
 * بمهلات طويلة وإعادة محاولة بـ 4 هويات، ولو الـ info رجّع نفس رابط الصورة
 * البايظ اللي في القائمة كانت بتسلّم placeholder، والكاش السلبي في الذاكرة
 * بيمنع أي محاولة تانية طول الجلسة. النتيجة عند مصطفى: مسلسلات كلها
 * placeholder وأفلام قليلة بس ظهرت متأخر.
 *
 * دلوقتي: طلب info واحد سريع (مهلة قصيرة)، ولو مفيش بوستر أو هو نفسه
 * الرابط الفاشل، بديل بحث بالعنوان من مصادر عامة من غير مفتاح
 * (iTunes Search للأفلام والمسلسلات + TVmaze للمسلسلات)، وكاش دائم على
 * الجهاز للنجاح، وكاش سلبي بينتهي بعد 12 ساعة فالمحاولة بتتكرر.
 */
object PosterFetcher {
    private const val PREFS = "poster_cache_v5"
    private const val NEG_TTL_MS = 12L * 60 * 60 * 1000
    private val gate = Semaphore(6)
    private val mem = ConcurrentHashMap<String, String>()
    private val client = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun key(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }

    /** بوستر محفوظ من قبل (ذاكرة أو جهاز) أو null. */
    fun cached(context: Context, url: String): String? {
        mem[url]?.takeIf { it.isNotEmpty() }?.let { return it }
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(url), null) ?: return null
        val poster = raw.substringBefore('|')
        if (poster.isEmpty()) return null
        mem[url] = poster
        return poster
    }

    private fun negativeFresh(context: Context, url: String): Boolean {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(url), null) ?: return false
        if (raw.substringBefore('|').isNotEmpty()) return false
        val ts = raw.substringAfter('|', "0").substringBefore('|').toLongOrNull() ?: 0L
        return System.currentTimeMillis() - ts < NEG_TTL_MS
    }

    private fun store(context: Context, url: String, poster: String?, source: String) {
        mem[url] = poster.orEmpty()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key(url), "${poster.orEmpty()}|${System.currentTimeMillis()}|$source")
            .apply()
        PosterDiag.note(url, if (poster != null) "المصدر: $source" else "مفيش بوستر: $source")
    }

    private fun get(url: String): String? {
        for (ua in listOf("VLC/3.0.18 LibVLC/3.0.18", "IPTVSmartersPro")) {
            try {
                client.newCall(Request.Builder().url(url).header("User-Agent", ua).build())
                    .execute().use { resp ->
                        if (resp.isSuccessful) return resp.body?.string()
                        if (resp.code != 403) return null
                    }
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }

    private fun norm(u: String?): String =
        u.orEmpty().trim().replace("\\/", "/").lowercase()
            .removePrefix("https://").removePrefix("http://").trimEnd('/')

    /** يطلع أول رابط صورة من بلوك info بكل الحقول المعروفة، ويحل الروابط النسبية. */
    private fun posterFromInfo(info: JSONObject?, base: String): String? {
        if (info == null) return null
        for (k in listOf("movie_image", "cover", "cover_big", "stream_icon", "backdrop_path", "image", "poster")) {
            val a = info.optJSONArray(k)
            var v = if (a != null && a.length() > 0) a.optString(0) else info.optString(k)
            v = v.trim().replace("\\/", "/")
            if (v.isBlank() || v == "null") continue
            return when {
                v.startsWith("http://", true) || v.startsWith("https://", true) -> v
                v.startsWith("//") -> "https:$v"
                v.startsWith("/") -> base.trimEnd('/') + v
                v.contains('.') -> "https://$v"
                else -> continue
            }
        }
        return null
    }

    private fun cleanTitle(name: String): Pair<String, String> {
        val year = Regex("(19|20)\\d{2}").find(name)?.value.orEmpty()
        var t = name
            .replace(Regex("\\[[^]]*]|\\([^)]*\\)"), " ")
            .replace(Regex("(?i)\\b(4k|1080p|720p|480p|bluray|blu-ray|web[- ]?dl|webrip|hdrip|dvdrip|x264|x265|hevc|hdr|multi|sub|dubbed|uncut)\\b"), " ")
            .replace(Regex("(19|20)\\d{2}"), " ")
            .replace(Regex("[|_\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        // عناوين البانلات ساعات بتبدأ بتصنيف زي "AR:" أو "EN -"
        t = t.replace(Regex("^[A-Za-z]{2,3}\\s*[:.-]\\s*"), "").trim()
        return t to year
    }

    private fun titleMatches(result: String, wanted: String): Boolean {
        fun n(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ").trim()
        val r = n(result); val w = n(wanted)
        if (r.isEmpty() || w.isEmpty()) return false
        if (r == w || r.contains(w) || w.contains(r)) return true
        val rw = r.split(' ').toSet(); val ww = w.split(' ').filter { it.length > 2 }
        return ww.isNotEmpty() && ww.count { it in rw } >= (ww.size + 1) / 2
    }

    /** بحث بوستر بالعنوان من iTunes (من غير مفتاح) — أفلام ومسلسلات. */
    private fun itunesPoster(title: String, year: String, series: Boolean): String? {
        val media = if (series) "tvShow" else "movie"
        val term = Uri.encode(if (year.isEmpty()) title else "$title $year")
        val termNoYear = Uri.encode(title)
        val json = get("https://itunes.apple.com/search?term=$term&media=$media&limit=8&country=EG")
            ?: get("https://itunes.apple.com/search?term=$termNoYear&media=$media&limit=8&country=EG")
            ?: get("https://itunes.apple.com/search?term=$term&media=$media&limit=8")
            ?: return null
        val results = runCatching { JSONObject(json).optJSONArray("results") }.getOrNull() ?: return null
        var fallback: String? = null
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val art = o.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: continue
            val big = art.replace("100x100bb", "600x600bb").replace("100x100", "600x600")
            val name = o.optString("trackName").ifBlank { o.optString("collectionName") }
            if (titleMatches(name, title)) return big
            if (fallback == null) fallback = big
        }
        return fallback
    }

    /** بحث بوستر مسلسل من TVmaze (من غير مفتاح). */
    private fun tvmazePoster(title: String): String? {
        val json = get("https://api.tvmaze.com/search/shows?q=${Uri.encode(title)}") ?: return null
        val arr = runCatching { org.json.JSONArray(json) }.getOrNull() ?: return null
        var fallback: String? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)?.optJSONObject("show") ?: continue
            val img = o.optJSONObject("image") ?: continue
            val url = img.optString("original").ifBlank { img.optString("medium") }
                .takeIf { it.isNotBlank() } ?: continue
            if (titleMatches(o.optString("name"), title)) return url
            if (fallback == null) fallback = url
        }
        return fallback
    }

    /** بحث بالعنوان مباشرة (لما بوستر السيرفر يفشل حتى عبر البروكسي). */
    suspend fun fetchByTitle(context: Context, ch: Channel): String? {
        val ctx = context.applicationContext
        val isSeries = parseSeriesRef(ch.url) != null || isSeriesEntry(ch.url) ||
            ch.kind() == Kind.Series
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                val (title, year) = cleanTitle(ch.name)
                if (title.length < 2) return@withContext null
                val poster = if (isSeries) {
                    tvmazePoster(title) ?: itunesPoster(title, year, true)
                } else {
                    itunesPoster(title, year, false)
                }
                if (poster != null) {
                    store(ctx, ch.url, poster, "بحث بالعنوان")
                    PosterDiag.recordRoute(ch.url, "بحث بالعنوان")
                }
                poster
            }
        }
    }

    suspend fun fetch(context: Context, ch: Channel): String? {
        val ctx = context.applicationContext
        cached(ctx, ch.url)?.let { return it }
        if (negativeFresh(ctx, ch.url)) return null
        val vodRef = parseVodRef(ch.url)
        val seriesRef = if (vodRef == null) parseSeriesRef(ch.url) else null
        val isSeries = seriesRef != null || isSeriesEntry(ch.url) ||
            ch.kind() == Kind.Series
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                cached(ctx, ch.url)?.let { return@withContext it }
                if (negativeFresh(ctx, ch.url)) return@withContext null

                // 1) بوستر الـ info من البانل، بشرط ما يكونش نفس الرابط الفاشل
                val ref = vodRef ?: seriesRef
                if (ref != null) {
                    val action = if (vodRef != null) "get_vod_info&vod_id=${ref.id}"
                    else "get_series_info&series_id=${ref.id}"
                    val api = "${ref.base}/player_api.php?username=${Uri.encode(ref.user)}" +
                        "&password=${Uri.encode(ref.pass)}&action=$action"
                    val info = get(api)?.let {
                        runCatching { JSONObject(it).optJSONObject("info") }.getOrNull()
                    }
                    val poster = posterFromInfo(info, ref.base)
                    if (poster != null) {
                        // حتى لو نفس رابط القائمة: PosterImage هيمرره عبر البروكسي
                        // لو الهوست محجوب، فده طريق نجاح مش فشل.
                        store(ctx, ch.url, poster, "بيانات السيرفر")
                        return@withContext poster
                    }
                }

                // 2) بديل: بحث بالعنوان من مصادر عامة
                val (title, year) = cleanTitle(ch.name)
                if (title.length >= 2) {
                    val poster = itunesPoster(title, year, isSeries)
                        ?: if (isSeries) tvmazePoster(title) else null
                    if (poster != null) {
                        store(ctx, ch.url, poster, "بحث بالعنوان")
                        return@withContext poster
                    }
                }

                store(ctx, ch.url, null, "السيرفر والبحث بالعنوان")
                null
            }
        }
    }
}
