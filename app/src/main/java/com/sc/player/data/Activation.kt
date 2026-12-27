package com.sc.player.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sc.player.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * نظام التفعيل زي IBO/CR Player:
 * - كل جهاز له MAC ثابت (Premium.deviceCode) + Device Key سري ثابت.
 * - أول تشغيل بيتسجل في السيرفر وتبدأ تجربة 7 أيام.
 * - مصطفى يفعّل من لوحة التحكم شهر/سنة/مدى الحياة ويضيف playlist للعميل بالـ MAC،
 *   والتطبيق يستلمها تلقائيًا عند التشغيل.
 *
 * القفل ورا BuildConfig.ACTIVATION_LOCK: نسخة مصطفى الحالية (release) مقفولة=false
 * فمش هيتقفل عليه أبدًا، ونسخة المتجر (play) بس هي اللي تقفل بعد انتهاء التجربة.
 * الفحص (device_check) شغال دايمًا طول ما السيرفر متوصل، حتى لو القفل مقفول،
 * عشان حالة التفعيل من اللوحة تظهر في التطبيق. لو URL/KEY فاضيين، مفيش فحص ولا قفل.
 */
object Activation {
    /**
     * رابط موقع التفعيل (اللي العميل يفعّل منه بعد لوحة أدمن التفعيل).
     * فاضي دلوقتي لحد ما الموقع يتنشر: الـ QR بيظهر مكانه المحجوز الأنيق.
     * أول ما يتحط الرابط هنا، الـ QR واسم الموقع تحته يشتغلوا على طول
     * في شاشة الترحيب وحسابي من غير أي تعديل تاني.
     */
    const val ACTIVATE_URL = ""

    enum class State { UNKNOWN, TRIAL, ACTIVE, EXPIRED, BLOCKED, OFFLINE }

    var state by mutableStateOf(State.UNKNOWN)
        private set
    var plan by mutableStateOf("")
        private set
    var expiresAt by mutableStateOf(0L) // epoch ms، 0 = مدى الحياة/غير معروف
        private set
    var checking by mutableStateOf(false)
        private set

    private const val PREFS = "sc_activation"

    /** السيرفر متوصل؟ الفحص بيشتغل على أساس ده بس، من غير علاقة بالقفل. */
    val serverEnabled: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    /** القفل مفعّل بس في نسخة المتجر (play)؛ نسخة مصطفى عمرها ما تتقفل. */
    val lockEnabled: Boolean
        get() = BuildConfig.ACTIVATION_LOCK && serverEnabled

    /** هل الشاشة مقفولة دلوقتي؟ أوفلاين ما يقفلش لو آخر حالة معروفة كانت شغالة. */
    val locked: Boolean
        get() = lockEnabled && (state == State.EXPIRED || state == State.BLOCKED)

    /**
     * تفعيل اللوحة (شهر/سنة/مدى الحياة) يفتح مزايا Pro كلها زي اشتراك Pro بالظبط.
     * التجربة المجانية لوحدها ما تفتحش Pro. مدى الحياة expiresAt=0.
     */
    val proActive: Boolean
        get() = state == State.ACTIVE &&
            (expiresAt == 0L || expiresAt > System.currentTimeMillis())

    fun mac(ctx: Context): String = Premium.deviceCode(ctx)

    // التفعيل بالـ MAC Device + PIN Device فقط (طلب مصطفى 2026-12-27).
    /**
     * Device Key سري ثابت للجهاز، بيتولد مرة ويتحفظ، وبيتبعت للسيرفر بس
     * (مش بيظهر للعميل). الـ PIN اللي العميل بيبعته مع الـ MAC هو pin() تحت.
     */
    fun deviceKey(ctx: Context): String {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sp.getString("device_key", null)?.let { return it }
        val key = UUID.randomUUID().toString().replace("-", "").take(12).uppercase()
            .chunked(4).joinToString("-")
        sp.edit().putString("device_key", key).apply()
        return key
    }

    /**
     * PIN Device: 6 أرقام بس (طلب مصطفى 2026-12-27)، ثابت للجهاز.
     * مشتق من الـ Device Key السري بـ SHA-256 (أول 4 بايت mod مليون)،
     * فاللوحة تقدر تتحقق منه من الـ device_key المخزّن عندها بنفس الحساب،
     * والأجهزة الحالية تفعيلها ما يقعش لأن الـ Device Key نفسه ما اتغيرش.
     */
    fun pin(ctx: Context): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(deviceKey(ctx).toByteArray(Charsets.UTF_8))
        val n = ((digest[0].toLong() and 0xFF) shl 24) or
            ((digest[1].toLong() and 0xFF) shl 16) or
            ((digest[2].toLong() and 0xFF) shl 8) or
            (digest[3].toLong() and 0xFF)
        return "%06d".format(Locale.US, n % 1_000_000L)
    }

    fun daysLeft(): Long =
        if (expiresAt <= 0L) -1 else ((expiresAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)

    /** بداية التجربة المحلية: أول تشغيل للجهاز، بتتحفظ مرة واحدة. */
    fun trialStart(ctx: Context): Long {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var t = sp.getLong("trial_start", 0L)
        if (t <= 0L) {
            t = System.currentTimeMillis()
            sp.edit().putLong("trial_start", t).apply()
        }
        return t
    }

    /**
     * تاريخ الانتهاء الفعلي للعرض: من السيرفر لو وصل، وإلا بداية التجربة + 7 أيام
     * (عشان ما يظهرش «—» قبل ما السيرفر يتوصل). مدى الحياة = 0.
     */
    fun effectiveExpiresAt(ctx: Context): Long = when {
        state == State.ACTIVE && plan == "lifetime" -> 0L
        expiresAt > 0L -> expiresAt
        else -> trialStart(ctx) + 7L * 86_400_000L
    }

    fun effectiveDaysLeft(ctx: Context): Long {
        val exp = effectiveExpiresAt(ctx)
        return if (exp <= 0L) -1 else ((exp - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)
    }

    /** يتحقق من الحالة عند التشغيل ويزامن الـ playlist. آمن يتنادى دايمًا. */
    fun check(ctx: Context, onDone: () -> Unit = {}) {
        val app = ctx.applicationContext
        trialStart(app) // تثبيت بداية التجربة من أول تشغيل حتى قبل توصيل السيرفر
        restore(app)
        if (!serverEnabled) { onDone(); return }
        if (checking) { onDone(); return }
        checking = true
        Thread {
            var result: JSONObject? = null
            try {
                val body = JSONObject()
                    .put("p_mac", mac(app))
                    .put("p_device_key", deviceKey(app))
                    .toString()
                val c = URL("${BuildConfig.SUPABASE_URL.trimEnd('/')}/rest/v1/rpc/device_check")
                    .openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 10_000
                c.readTimeout = 10_000
                c.doOutput = true
                c.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON_KEY)
                c.setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
                if (c.responseCode in 200..299) {
                    result = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                }
                c.disconnect()
            } catch (_: Exception) {
            }
            val r = result
            if (r != null && r.optBoolean("ok", false)) {
                applyResult(app, r)
                syncPlaylist(app, r.optJSONObject("playlist"))
            } else if (state == State.UNKNOWN) {
                // أول مرة ومن غير نت: ما نقفلش، التجربة تبدأ لما السيرفر يرد
                post { state = State.OFFLINE }
            }
            post { checking = false; onDone() }
        }.start()
    }

    private fun applyResult(ctx: Context, r: JSONObject) {
        val st = when (r.optString("status")) {
            "trial" -> State.TRIAL
            "active" -> State.ACTIVE
            "blocked" -> State.BLOCKED
            else -> State.EXPIRED
        }
        val pl = r.optString("plan")
        val exp = parseIso(r.optString("expires_at"))
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("state", st.name).putString("plan", pl).putLong("expires_at", exp)
            .apply()
        post { state = st; plan = pl; expiresAt = exp }
    }

    private fun restore(ctx: Context) {
        if (state != State.UNKNOWN) return
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = sp.getString("state", null) ?: return
        state = runCatching { State.valueOf(saved) }.getOrDefault(State.UNKNOWN)
        plan = sp.getString("plan", "") ?: ""
        expiresAt = sp.getLong("expires_at", 0L)
        // لو آخر حالة تجربة/مفعّل وتاريخها عدى واحنا أوفلاين، تبقى منتهية
        if ((state == State.TRIAL || state == State.ACTIVE) &&
            expiresAt in 1 until System.currentTimeMillis()
        ) state = State.EXPIRED
    }

    /** يستلم playlist العميل من اللوحة ويضيفها/يحدّثها تلقائيًا لو اتغيرت. */
    private fun syncPlaylist(ctx: Context, p: JSONObject?) {
        if (p == null) return
        val url = when (p.optString("type")) {
            "xtream" -> {
                val host = p.optString("host"); val user = p.optString("username")
                val pass = p.optString("password")
                if (host.isBlank() || user.isBlank()) return
                xtreamUrl(host, user, pass)
            }
            "m3u" -> p.optString("url").ifBlank { return }
            else -> return
        }
        val name = p.optString("name").ifBlank { "SC Player" }
        val hash = sha256(url)
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (sp.getString("playlist_hash", null) == hash) return
        val repo = PlaylistRepository(ctx)
        if (repo.playlists().any { it.url == url }) {
            sp.edit().putString("playlist_hash", hash).apply(); return
        }
        kotlinx.coroutines.runBlocking {
            repo.add(name, url).onSuccess {
                sp.edit().putString("playlist_hash", hash).apply()
                UserPrefs(ctx).setActive(it.id)
            }
        }
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun parseIso(raw: String): Long {
        if (raw.isBlank() || raw == "null") return 0L
        // Postgres ممكن يبعت كسور ثانية 6 أرقام؛ SimpleDateFormat عايز 3 بس
        val s = raw.replace(Regex("\\.(\\d{3})\\d+"), ".$1")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pat in patterns) {
            runCatching {
                val f = SimpleDateFormat(pat, Locale.US)
                if (pat.endsWith("'Z'")) f.timeZone = TimeZone.getTimeZone("UTC")
                return f.parse(s)!!.time
            }
        }
        return 0L
    }

    private fun post(block: () -> Unit) {
        android.os.Handler(android.os.Looper.getMainLooper()).post(block)
    }
}
