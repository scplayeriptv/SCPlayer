package com.sc.player.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class HttpStatusException(val code: Int) : Exception("HTTP $code")
class EmptyPlaylistException : Exception("no channels")
class InvalidCredentialsException : Exception("bad credentials")

/** Builds the standard Xtream Codes M3U URL from server + credentials. */
fun xtreamUrl(server: String, user: String, pass: String): String {
    var s = server.trim().trimEnd('/')
    if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
    return "$s/get.php?username=${Uri.encode(user.trim())}&password=${Uri.encode(pass.trim())}&type=m3u_plus&output=ts"
}

/** نص تقدّم بسيط بيظهر في شاشة إضافة القائمة (حجم متنزّل / المرحلة). */
object AddProgress {
    val text = kotlinx.coroutines.flow.MutableStateFlow("")
    @Volatile var t0 = 0L
    fun phase(label: String) {
        if (t0 == 0L) t0 = System.currentTimeMillis()
        text.value = label + "  " + (System.currentTimeMillis() - t0) / 1000 + "s"
    }
}

class PlaylistRepository(private val context: Context) {
    private val partialPrefs get() = context.getSharedPreferences("sc_partial", Context.MODE_PRIVATE)
    private fun setPartial(id: String, on: Boolean) { partialPrefs.edit().putBoolean(id, on).apply() }
    /** القائمة اتضافت بسرعة (قنوات مباشرة بس) والأفلام والمسلسلات لسه هتتحمّل في الخلفية. */
    fun isPartial(id: String) = partialPrefs.getBoolean(id, false)
    fun cancelAll() { client.dispatcher.cancelAll() }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(300, TimeUnit.SECONDS)
        .build()

    private val metaFile get() = File(context.filesDir, "playlists.json")
    private fun listFile(id: String) = File(context.filesDir, "playlist_$id.m3u")

    fun playlists(): List<Playlist> {
        if (!metaFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(metaFile.readText())
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Playlist(o.getString("id"), o.getString("name"), o.getString("url"))
            }
        }.getOrDefault(emptyList())
    }

    private fun save(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url))
        }
        metaFile.writeText(arr.toString())
    }

    private fun parseFile(f: File): List<Channel> = f.bufferedReader().useLines { M3uParser.parse(it) }

    // كاش ثنائي بعد الـ parse: فتح التطبيق بيقرا الملف ده بدل ما يحلّل الـ M3U من الأول (والتصنيف محفوظ فيه)
    private fun binFile(id: String) = File(context.filesDir, "playlist_$id.bin")

    private fun readBin(f: File, stamp: Long): List<Channel>? {
        if (!f.exists()) return null
        return runCatching {
            java.io.DataInputStream(f.inputStream().buffered(65536)).use { inp ->
                if (inp.readInt() != BIN_VERSION || inp.readLong() != stamp) return null
                val n = inp.readInt()
                val kinds = Kind.values()
                val out = ArrayList<Channel>(n)
                repeat(n) {
                    val name = inp.readUTF()
                    val url = inp.readUTF()
                    val group = inp.readUTF()
                    val logo = if (inp.readBoolean()) inp.readUTF() else null
                    val tvg = if (inp.readBoolean()) inp.readUTF() else null
                    val kd = inp.readByte().toInt()
                    val c = Channel(name, url, group, logo, tvg)
                    if (kd in kinds.indices) c.kindCache = kinds[kd]
                    out.add(c)
                }
                out as List<Channel>
            }
        }.getOrNull()
    }

    private fun writeBin(f: File, stamp: Long, list: List<Channel>) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        val ok = runCatching {
            java.io.DataOutputStream(tmp.outputStream().buffered(65536)).use { out ->
                out.writeInt(BIN_VERSION)
                out.writeLong(stamp)
                out.writeInt(list.size)
                for (c in list) {
                    out.writeUTF(c.name)
                    out.writeUTF(c.url)
                    out.writeUTF(c.group)
                    out.writeBoolean(c.logo != null)
                    if (c.logo != null) out.writeUTF(c.logo)
                    out.writeBoolean(c.tvgId != null)
                    if (c.tvgId != null) out.writeUTF(c.tvgId)
                    out.writeByte(c.kind().ordinal)
                }
            }
        }.isSuccess
        f.delete()
        if (!ok || !tmp.renameTo(f)) tmp.delete()
    }

    /**
     * ينزّل القائمة مباشرة في ملف (من غير ما تتحمّل كلها في الذاكرة)، ويحلّلها بالسطر،
     * وبعدين يستبدل الملف القديم. يرجّع القنوات.
     */
    private fun download(url: String, id: String, liveOnly: Boolean = false, fastReload: Boolean = false): List<Channel> {
        val dest = listFile(id)
        val tmp = File(dest.parentFile, dest.name + ".tmp")
        try {
            AddProgress.t0 = System.currentTimeMillis()
            AddProgress.text.value = "0 MB"
            var channels: List<Channel> = emptyList()
            var failure: Exception? = null
            var partial = false
            // سيرفرات Xtream الكبيرة بتبطّأ/بتقطع تحميل get.php: نبدأ بـ player_api.php (أخف) وبعدين نرجع للقديم
            if (isXtreamUrl(url)) {
                try {
                    val keepOld = fastReload && dest.exists()
                    // إعادة التحميل السريعة: قنوات + أفلام بس دلوقتي، والمسلسلات القديمة تفضل لحد ما تتحدّث في الخلفية
                    buildFromApi(url, tmp, liveOnly, skipSeries = keepOld)
                    if (keepOld) {
                        val old = runCatching { splitM3u(dest).second }.getOrDefault("")
                        if (old.isNotEmpty()) tmp.appendText(old)
                        setSeriesPending(id, true)
                    }
                    AddProgress.phase("parse")
                    channels = parseFile(tmp)
                    partial = liveOnly && channels.isNotEmpty()
                } catch (e: InvalidCredentialsException) {
                    throw e
                } catch (e: Exception) {
                    channels = emptyList()
                    tmp.delete()
                }
            }
            if (channels.isEmpty()) {
                AddProgress.text.value = "0 MB"
                try {
                    fetchTo(url, tmp)
                    channels = parseFile(tmp)
                } catch (e: HttpStatusException) {
                    failure = e
                }
            }
            // get.php عادةً مبيرجّعش المسلسلات: نكمّلها من player_api.php (best effort)
            if (!partial && channels.isNotEmpty() && isXtreamUrl(url) && channels.none { it.kind() == Kind.Series }) {
                if (runCatching { addSeriesFromApi(url, tmp) }.getOrDefault(false)) {
                    channels = runCatching { parseFile(tmp) }.getOrDefault(channels)
                }
            }
            if (channels.isEmpty()) {
                if (isXtreamUrl(url)) {
                    // get.php مقفول أو بيرجّع 404/فاضي: نجرّب player_api.php (بيفرّق بين باسورد غلط وسيرفر مش Xtream)
                    AddProgress.text.value = "API…"
                    buildFromApi(url, tmp)
                    channels = parseFile(tmp)
                } else {
                    throw failure ?: EmptyPlaylistException()
                }
            }
            if (channels.isEmpty()) throw EmptyPlaylistException()
            dest.delete()
            if (!tmp.renameTo(dest)) throw java.io.IOException("could not store playlist")
            AddProgress.phase("save ${channels.size}")
            setPartial(id, partial)
            ChannelCache.put(id, dest.lastModified(), channels)
            writeBin(binFile(id), dest.lastModified(), channels)
            return channels
        } finally {
            tmp.delete()
        }
    }

    /** Downloads, validates and stores a playlist. */
    suspend fun add(name: String, url: String): Result<Playlist> = withContext(Dispatchers.IO) {
        runCatching {
            val playlist = Playlist(UUID.randomUUID().toString(), name, url)
            download(url, playlist.id, liveOnly = isXtreamUrl(url))
            save(playlists() + playlist)
            playlist
        }
    }

    /** يعيد تحميل قائمة موجودة من رابطها. يرجّع عدد القنوات الجديد. */

    private val userAgents = listOf(
        "SCPlayer/0.1 (Android)", "VLC/3.0.18 LibVLC/3.0.18", "IPTVSmartersPro",
        "okhttp/4.12.0", "Dalvik/2.1.0 (Linux; U; Android 13; Pixel 7 Build/TQ3A.230901.001)",
    )
    @Volatile private var preferredUa: String? = null
    @Volatile private var lastSnippet: String = ""

    /** GET بنص كامل؛ لو السيرفر رفض (403/404) بنعيد بـ User-Agent تاني. */
    private fun httpGet(url: String, sink: (okhttp3.ResponseBody) -> Unit) {
        var last: HttpStatusException? = null
        val order = listOfNotNull(preferredUa) + userAgents.filter { it != preferredUa }
        for (ua in order) {
            val request = Request.Builder().url(url).header("User-Agent", ua).build()
            var attempt = 0
            while (true) {
                try {
                    client.newCall(request).execute().use { resp ->
                        if (resp.isSuccessful) {
                            sink(resp.body ?: throw EmptyPlaylistException())
                            return
                        }
                        last = HttpStatusException(resp.code)
                        if (resp.code != 403 && resp.code != 404) throw last!!
                    }
                    break
                } catch (e: java.net.SocketException) {
                    // الاتصال اتقطع في النص (سيرفرات IPTV كتير بتعمل كده): نعيد المحاولة مرتين
                    if (++attempt > 2 || e.message == "Socket closed" || e.message == "Canceled") throw e
                    Thread.sleep(1500)
                }
            }
        }
        throw last ?: HttpStatusException(404)
    }

    private fun fetchTo(url: String, tmp: File) {
        httpGet(url) { body ->
            body.byteStream().use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(65536)
                    var total = 0L
                    var lastShown = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        if (total - lastShown >= 262144) {
                            lastShown = total
                            AddProgress.text.value = "%.1f MB".format(total / 1048576.0)
                        }
                    }
                }
            }
        }
    }

    private fun apiGet(base: String, user: String, pass: String, action: String?): String {
        val url = "$base/player_api.php?username=${Uri.encode(user)}&password=${Uri.encode(pass)}" +
            (action?.let { "&action=$it" } ?: "")
        var text = ""
        httpGet(url) { text = it.string() }
        lastSnippet = text.take(80).replace('\n', ' ')
        AddProgress.phase((action ?: "login") + " ${text.length / 1024}KB")
        return text
    }

    private fun optionalArray(base: String, user: String, pass: String, action: String): JSONArray? =
        runCatching { JSONArray(apiGet(base, user, pass, action)) }.getOrNull()

    /** يضيف عناصر المسلسلات لآخر ملف M3U نازل من get.php. بيرجّع true لو اتضاف حاجة. */
    private fun addSeriesFromApi(url: String, tmp: File): Boolean {
        val u = Uri.parse(url)
        val user = u.getQueryParameter("username") ?: return false
        val pass = u.getQueryParameter("password") ?: return false
        for (base in candidateBases(url)) {
            val series = optionalArray(base, user, pass, "get_series") ?: continue
            if (series.length() == 0) return false
            val cats = optionalArray(base, user, pass, "get_series_categories")
            java.io.FileWriter(tmp, true).buffered().use {
                it.append('\n')
                writeSeriesEntries(it, base, user, pass, cats, series)
            }
            return true
        }
        return false
    }

    /** يبني ملف M3U من player_api.php لو get.php مش شغّال. */
    private fun buildFromApi(url: String, tmp: File, liveOnly: Boolean = false, skipSeries: Boolean = false, seriesOnly: Boolean = false) {
        val u = Uri.parse(url)
        val user = u.getQueryParameter("username") ?: throw InvalidCredentialsException()
        val pass = u.getQueryParameter("password") ?: throw InvalidCredentialsException()
        var firstError: Exception? = null
        for (base in candidateBases(url)) {
            try {
                // بعض السيرفرات بترد بحاجة تانية حسب اسم التطبيق (User-Agent): نجرّب الأسماء لحد ما واحد يرد صح
                var loggedIn = false
                for (ua in userAgents) {
                    preferredUa = ua
                    try {
                        checkAuth(apiGet(base, user, pass, null))
                        loggedIn = true
                        break
                    } catch (e: InvalidCredentialsException) {
                        throw e
                    } catch (e: HttpStatusException) {
                    } catch (e: java.io.IOException) {
                    }
                }
                if (!loggedIn) throw HttpStatusException(404)
                // الستة طلبات بالتوازي بدل واحد ورا التاني (أسرع بكتير)
                val actions = if (liveOnly) listOf("get_live_categories", "get_live_streams", "", "", "", "")
                else if (skipSeries) listOf("get_live_categories", "get_live_streams", "get_vod_categories", "get_vod_streams", "", "")
                else if (seriesOnly) listOf("", "", "", "", "get_series_categories", "get_series")
                else listOf("get_live_categories", "get_live_streams", "get_vod_categories",
                    "get_vod_streams", "get_series_categories", "get_series")
                val pool = java.util.concurrent.Executors.newFixedThreadPool(3)
                val res = try {
                    actions.map { a -> pool.submit<JSONArray?> { if (a.isEmpty()) null else optionalArray(base, user, pass, a) } }.map { it.get() }
                } finally { pool.shutdown() }
                val liveCats = res[0]; val live = res[1]; val vodCats = res[2]
                val vod = res[3]; val seriesCats = res[4]; val series = res[5]
                tmp.bufferedWriter().use { w ->
                    xtreamToM3u(w, base, user, pass, liveCats, live, vodCats, vod, seriesCats, series)
                }
                return
            } catch (e: InvalidCredentialsException) {
                throw e
            } catch (e: HttpStatusException) {
                if (firstError == null) firstError = e
            } catch (e: java.io.IOException) {
                if (firstError == null) firstError = e
            }
        }
        // مشكلة شبكة حقيقية (DNS/مهلة) نظهرها زي ما هي، وغير كده نقول إن العنوان مش سيرفر Xtream
        val err = firstError
        if (err is java.net.UnknownHostException || err is java.net.SocketTimeoutException) throw err
        throw NotXtreamPanelException(lastSnippet)
    }

    suspend fun refresh(id: String, fast: Boolean = false): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val p = playlists().firstOrNull { it.id == id } ?: throw IllegalArgumentException("missing")
            download(p.url, id, fastReload = fast).size
        }
    }

    /** يقسم ملف M3U لـ (كل حاجة غير المسلسلات + الهيدر) و(عناصر المسلسلات). */
    private fun splitM3u(f: File): Pair<String, String> {
        val rest = StringBuilder()
        val ser = StringBuilder()
        f.bufferedReader().useLines { lines ->
            val block = StringBuilder()
            var inEntry = false
            for (line in lines) {
                if (line.startsWith("#EXTINF")) {
                    if (inEntry) { rest.append(block); block.setLength(0) }
                    inEntry = true
                    block.append(line).append('\n')
                } else if (inEntry && line.startsWith("#")) {
                    block.append(line).append('\n')
                } else if (inEntry) {
                    block.append(line).append('\n')
                    (if (line.contains("/seriesinfo/")) ser else rest).append(block)
                    block.setLength(0)
                    inEntry = false
                } else {
                    rest.append(line).append('\n')
                }
            }
            if (inEntry) rest.append(block)
        }
        return rest.toString() to ser.toString()
    }

    private val seriesPrefs get() = context.getSharedPreferences("sc_series_pending", Context.MODE_PRIVATE)
    private fun setSeriesPending(id: String, on: Boolean) { seriesPrefs.edit().putBoolean(id, on).apply() }
    fun isSeriesPending(id: String) = seriesPrefs.getBoolean(id, false)

    /** تحديث المسلسلات لوحدها في الخلفية بعد إعادة التحميل السريعة. */
    suspend fun refreshSeries(id: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val p = playlists().firstOrNull { it.id == id } ?: throw IllegalArgumentException("missing")
            val dest = listFile(id)
            val tmpS = File(dest.parentFile, dest.name + ".series.tmp")
            val tmp = File(dest.parentFile, dest.name + ".merge.tmp")
            try {
                buildFromApi(p.url, tmpS, seriesOnly = true)
                val rest = splitM3u(dest).first
                val newSeries = tmpS.readLines().filter { !it.startsWith("#EXTM3U") }.joinToString("\n")
                tmp.writeText(rest + newSeries + "\n")
                val channels = parseFile(tmp)
                if (channels.isEmpty()) throw EmptyPlaylistException()
                dest.delete()
                if (!tmp.renameTo(dest)) throw java.io.IOException("could not store playlist")
                ChannelCache.put(id, dest.lastModified(), channels)
                writeBin(binFile(id), dest.lastModified(), channels)
                setSeriesPending(id, false)
                channels.size
            } finally {
                tmpS.delete(); tmp.delete()
            }
        }
    }

    fun delete(id: String) {
        listFile(id).delete()
        binFile(id).delete()
        ChannelCache.remove(id)
        save(playlists().filter { it.id != id })
    }

    suspend fun channels(id: String): List<Channel> = withContext(Dispatchers.IO) {
        val f = listFile(id)
        if (!f.exists()) return@withContext emptyList()
        val stamp = f.lastModified()
        ChannelCache.get(id, stamp)
            ?: (readBin(binFile(id), stamp)
                ?: parseFile(f).also { list ->
                    // نسخّن كاش التصنيف هنا (خيط الخلفية) بدل أول رسم للواجهة
                    for (c in list) c.kind()
                    writeBin(binFile(id), stamp, list)
                }
                ).also { ChannelCache.put(id, stamp, it) }
    }

    private companion object {
        const val BIN_VERSION = 1
    }
}
