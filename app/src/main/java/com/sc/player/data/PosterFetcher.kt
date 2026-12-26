package com.sc.player.data

import android.content.Context
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * تشخيص خفيف لفشل صور البوسترات: آخر خطأ (هوست الصورة + نوع الخطأ/الكود)
 * من غير الرابط الكامل، عشان يظهر في تفاصيل الفيلم ونعرف السبب من سكرين شوت.
 */
object PosterDiag {
    @Volatile var lastError: String = ""
    @Volatile var failures: Int = 0

    fun record(url: String, error: Throwable?) {
        failures++
        val host = runCatching { android.net.Uri.parse(url).host }.getOrNull().orEmpty()
        val code = (error as? coil.network.HttpException)?.response?.code
        lastError = buildString {
            if (host.isNotEmpty()) append(host).append(" · ")
            if (code != null) append("HTTP ").append(code)
            else append(error?.javaClass?.simpleName ?: "error")
            error?.message?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it.take(80)) }
        }
    }
}

/**
 * جلب بوستر فيلم/مسلسل من get_vod_info / get_series_info بشكل كسول:
 * بيتنادى بس للكروت الظاهرة اللي حقل الصورة عندها فاضي في القائمة
 * أو تحميل صورتها فشل. كاش في الذاكرة (نجاح وفشل) وحدّ تزامن صغير
 * عشان ما نعملش آلاف الطلبات ولا نضغط على البانل.
 */
object PosterFetcher {
    private const val NONE = ""
    private val cache = ConcurrentHashMap<String, String>()
    private val gate = Semaphore(3)

    fun cached(url: String): String? = cache[url]?.takeIf { it.isNotEmpty() }
    fun tried(url: String): Boolean = cache.containsKey(url)

    suspend fun fetch(context: Context, ch: Channel): String? {
        cache[ch.url]?.let { return it.takeIf { v -> v.isNotEmpty() } }
        val isVod = parseVodRef(ch.url) != null
        val isSeries = parseSeriesRef(ch.url) != null
        if (!isVod && !isSeries) return null
        return gate.withPermit {
            cache[ch.url]?.let { return@withPermit it.takeIf { v -> v.isNotEmpty() } }
            val client = XtreamClient(context.applicationContext)
            val poster = if (isVod) {
                client.vodInfo(ch).getOrNull()?.let { it.poster ?: it.backdrop }
            } else {
                client.seriesCover(ch).getOrNull()
            }
            cache[ch.url] = poster ?: NONE
            poster
        }
    }
}
