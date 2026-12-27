package com.sc.player.data

import android.content.Context
import java.security.MessageDigest

/** تفضيلات المستخدم المحلية: المفضلة (بالرابط) وآخر القنوات اللي اتشاهدت. */
class UserPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("sc_user", Context.MODE_PRIVATE)

    fun favorites(): Set<String> = sp.getStringSet(k("fav"), emptySet())?.toSet() ?: emptySet()

    /** يضيف القناة للمفضلة أو يشيلها، ويرجّع المجموعة الجديدة. */
    fun toggleFavorite(url: String): Set<String> {
        val cur = favorites().toMutableSet()
        if (!cur.add(url)) cur.remove(url)
        sp.edit().putStringSet(k("fav"), cur).apply()
        return cur
    }

    // ---- ترتيب التصنيفات والمفضلة (من اختيار المستخدم) ----
    fun catMode(kind: String): Int = sp.getInt(k("catmode_$kind"), 0)
    fun setCatMode(kind: String, mode: Int) { sp.edit().putInt(k("catmode_$kind"), mode).apply() }
    fun catOrder(kind: String): List<String> =
        sp.getString(k("catorder_$kind"), "").orEmpty().split("\n").filter { it.isNotEmpty() }
    fun setCatOrder(kind: String, list: List<String>) { sp.edit().putString(k("catorder_$kind"), list.joinToString("\n")).apply() }
    fun favOrder(): List<String> = sp.getString(k("favorder"), "").orEmpty().split("\n").filter { it.isNotEmpty() }
    fun setFavOrder(list: List<String>) { sp.edit().putString(k("favorder"), list.joinToString("\n")).apply() }

    /** القائمة اللي المستخدم فاتحها آخر مرة. */
    fun activePlaylist(): String? = sp.getString("active", null)

    fun setActive(id: String) {
        sp.edit().putString("active", id).apply()
    }

    /** آخر القنوات، الأحدث الأول. */
    fun recents(): List<String> =
        sp.getString(k("recent"), "").orEmpty().split("\n").filter { it.isNotBlank() }

    fun addRecent(url: String) {
        val list = (listOf(url) + recents().filter { it != url }).take(MAX_RECENT)
        sp.edit().putString(k("recent"), list.joinToString("\n")).apply()
    }

    // ---- البروفايلات: المفضلة والسجل لكل بروفايل (الأساسي بيستخدم المفاتيح القديمة) ----
    private fun k(base: String): String {
        val id = sp.getString("profile", MAIN) ?: MAIN
        return if (id == MAIN) base else "${base}_$id"
    }

    fun profiles(): List<Profile> {
        val parsed = sp.getString("profiles", null)?.split('\n')?.mapNotNull { line ->
            val p = line.split('|', limit = 4)
            if (p.size < 4 || p[0].isEmpty()) null else Profile(p[0], p[3], p[1] == "1", p[2].toIntOrNull() ?: 0)
        }.orEmpty()
        val main = parsed.firstOrNull { it.id == MAIN } ?: Profile(MAIN, "", false, 0)
        return listOf(main) + parsed.filter { it.id != MAIN }
    }

    private fun saveProfiles(list: List<Profile>) {
        val s = list.joinToString("\n") {
            "${it.id}|${if (it.kids) 1 else 0}|${it.avatar}|${it.name.replace('\n', ' ').replace('|', '/')}"
        }
        sp.edit().putString("profiles", s).apply()
    }

    fun activeProfile(): Profile {
        val id = sp.getString("profile", MAIN)
        val all = profiles()
        return all.firstOrNull { it.id == id } ?: all.first()
    }

    fun setActiveProfile(id: String) {
        sp.edit().putString("profile", id).apply()
    }

    fun saveProfile(p: Profile) {
        val l = profiles().toMutableList()
        val i = l.indexOfFirst { it.id == p.id }
        if (i >= 0) l[i] = p.copy(kids = p.kids && p.id != MAIN) else l += p.copy(kids = p.kids && p.id != MAIN)
        saveProfiles(l)
    }

    fun newProfileId(): String = System.currentTimeMillis().toString(36)

    fun deleteProfile(id: String) {
        if (id == MAIN) return
        val e = sp.edit().remove("fav_$id").remove("recent_$id")
        if (sp.getString("profile", MAIN) == id) e.putString("profile", MAIN)
        e.apply()
        saveProfiles(profiles().filter { it.id != id })
    }

    // ---- القفل الأبوي ----
    fun hasPin(): Boolean = sp.getString("pin", null) != null

    fun checkPin(pin: String): Boolean {
        val stored = sp.getString("pin", null) ?: return false
        // مقارنة ثابتة الزمن؛ الـ PIN نفسه مش بيتخزّن نص صريح أبدًا (SHA-256 بس)
        return MessageDigest.isEqual(stored.toByteArray(), hash(pin).toByteArray())
    }

    /** null = حذف الرمز (وبيمسح التصنيفات المقفولة كمان). */
    fun setPin(pin: String?) {
        val e = sp.edit()
        if (pin == null) e.remove("pin").remove("locked").remove("locked_sections") else e.putString("pin", hash(pin))
        e.apply()
    }

    // ---- تنظيف القائمة: مجموعات مخفية + إخفاء المكرر ----
    fun hiddenGroups(): Set<String> = sp.getStringSet("hidden_groups", emptySet())?.toSet() ?: emptySet()

    fun setHiddenGroups(groups: Set<String>) {
        sp.edit().putStringSet("hidden_groups", groups).apply()
    }

    fun dedupe(): Boolean = sp.getBoolean("dedupe", false)

    fun setDedupe(on: Boolean) {
        sp.edit().putBoolean("dedupe", on).apply()
    }

    // ---- إعادة تحميل تلقائية مرة واحدة لو بوسترات القائمة المحفوظة ناقصة ----
    fun posterRefreshDone(playlistId: String): Boolean =
        sp.getBoolean("poster_refresh_v3_$playlistId", false)

    fun markPosterRefreshDone(playlistId: String) {
        sp.edit().putBoolean("poster_refresh_v3_$playlistId", true).apply()
    }

    // ---- نتيجة اختبار القنوات ----
    fun deadUrls(): Set<String> = sp.getStringSet("dead_urls", emptySet())?.toSet() ?: emptySet()

    fun setDeadUrls(urls: Set<String>) {
        sp.edit().putStringSet("dead_urls", urls).apply()
    }

    fun hideDead(): Boolean = sp.getBoolean("hide_dead", false)

    fun setHideDead(on: Boolean) {
        sp.edit().putBoolean("hide_dead", on).apply()
    }

    /** الأقسام المقفولة بالـ PIN: أسماء Kind (Live/Movies/Series) زي ما اختارها المستخدم من الإعدادات. */
    fun lockedSections(): Set<String> = sp.getStringSet("locked_sections", emptySet())?.toSet() ?: emptySet()

    fun setLockedSections(sections: Set<String>) {
        sp.edit().putStringSet("locked_sections", sections).apply()
    }

    fun lockedGroups(): Set<String> = sp.getStringSet("locked", emptySet())?.toSet() ?: emptySet()

    fun setLockedGroups(groups: Set<String>) {
        sp.edit().putStringSet("locked", groups).apply()
    }

    // ---- رابط دليل البرامج المخصص لكل قائمة ----
    fun epgOverride(playlistId: String): String? = sp.getString("epg_$playlistId", null)

    fun setEpgOverride(playlistId: String, url: String?) {
        val e = sp.edit()
        if (url.isNullOrBlank()) e.remove("epg_$playlistId") else e.putString("epg_$playlistId", url.trim())
        e.apply()
    }

    // ---- التشغيل ----
    // التشغيل التلقائي لآخر قناة ملغي نهائيًا بطلب مصطفى، حتى لو كان مفعّل قبل كده

    fun hardwareDecoding(): Boolean = sp.getBoolean("hw_decoding", true)

    fun setHardwareDecoding(v: Boolean) {
        sp.edit().putBoolean("hw_decoding", v).apply()
    }

    /** 0 = Fit، 1 = Stretch، 2 = Zoom. */
    fun aspectMode(): Int = sp.getInt("aspect", 0)

    fun setAspectMode(v: Int) {
        sp.edit().putInt("aspect", v).apply()
    }

    fun pip(): Boolean = sp.getBoolean("pip", true)

    fun setPip(v: Boolean) {
        sp.edit().putBoolean("pip", v).apply()
    }

    /** التشغيل في الخلفية مقفول افتراضيًا، وبيشتغل بس لو المستخدم فعّله بنفسه من الإعدادات. */
    fun backgroundPlay(): Boolean = sp.getBoolean("bg_play_explicit", false)

    fun setBackgroundPlay(v: Boolean) {
        sp.edit().putBoolean("bg_play_explicit", v).apply()
    }

    fun onboarded(): Boolean = sp.getBoolean("onboarded", false)

    fun setOnboarded() {
        sp.edit().putBoolean("onboarded", true).apply()
    }

    fun theme(): String {
        // تحديث V7 Premium: الثيم الجديد بيبقى الافتراضي مرة واحدة، وبعدها اختيار المستخدم يفضل زي ما هو
        if (!sp.getBoolean("premium_theme_v7", false)) {
            sp.edit().putBoolean("premium_theme_v7", true).putString("theme", "premium").apply()
            return "premium"
        }
        return sp.getString("theme", "premium") ?: "premium"
    }

    fun setTheme(id: String) {
        sp.edit().putString("theme", id).apply()
    }

    fun autoReconnect(): Boolean = sp.getBoolean("auto_reconnect", true)

    fun setAutoReconnect(v: Boolean) {
        sp.edit().putBoolean("auto_reconnect", v).apply()
    }

    /** حجم البافر: 0 = صغير (تأخير أقل)، 1 = عادي، 2 = كبير (ثبات أكتر). */
    fun bufferMode(): Int = sp.getInt("buffer_mode", 1).coerceIn(0, 2)

    fun setBufferMode(v: Int) {
        sp.edit().putInt("buffer_mode", v).apply()
    }

    fun showStats(): Boolean = sp.getBoolean("show_stats", false)

    fun setShowStats(v: Boolean) {
        sp.edit().putBoolean("show_stats", v).apply()
    }

    /** يرجّع إعدادات التشغيل للوضع الافتراضي. */
    /** محرّك التشغيل: 0 = ExoPlayer، 1 = mpv. */
    fun playerEngine(): Int = sp.getInt("player_engine", 0).coerceIn(0, 1)

    fun setPlayerEngine(v: Int) {
        sp.edit().putInt("player_engine", v).apply()
    }

    /** المدة الافتراضية لتخطي المقدمة بالثواني (0 = الزر مقفول). دي نقطة البداية بس:
     *  أول ما المستخدم يظبط التخطي لفيلم/مسلسل معين، نهاية مقدمته بتتحفظ لوحدها
     *  (introEndFor) وبعد كده التخطي بيروح لنهايتها بالظبط، مش رقم ثابت للكل. */
    fun introSkip(): Int = sp.getInt("intro_skip", 85).coerceIn(0, 300)

    fun setIntroSkip(sec: Int) {
        sp.edit().putInt("intro_skip", sec).apply()
    }

    /** مفتاح ثابت للمحتوى: حلقات نفس المسلسل بتشارك نفس المفتاح (من غير رقم الحلقة)،
     *  والفيلم بمفتاحه، فمدة مقدمة كل مسلسل/فيلم بتتعلّم مرة وتتطبق على باقي الحلقات. */
    private fun introKey(ch: Channel): String {
        var base = ch.name.lowercase()
        base = base.replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ")
        base = base.replace(Regex("\\bs\\d{1,2}\\s*e\\d{1,3}\\b"), " ")
        base = base.replace(Regex("\\b\\d{1,2}x\\d{1,3}\\b"), " ")
        base = base.replace(Regex("\\b(episode|ep|season)\\s*\\d+\\b"), " ")
        base = base.replace(Regex("(الحلقة|حلقة|الموسم|موسم)\\s*\\d+"), " ")
        base = base.replace(Regex("\\b(2160p|1080p|720p|480p|360p|4k|fhd|hd|sd)\\b"), " ")
        base = base.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")
        if (base.isEmpty()) base = ch.url.lowercase()
        val raw = ch.kind().name + "|" + ch.group.lowercase().trim() + "|" + base
        return "intro_end_" + MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(24)
    }

    /** نهاية مقدمة المحتوى ده بالمللي ثانية لو اتعلّمت قبل كده، أو null. */
    fun introEndFor(ch: Channel): Long? =
        sp.getLong(introKey(ch), 0L).takeIf { it in 5_000L..900_000L }

    fun saveIntroEnd(ch: Channel, endMs: Long) {
        if (endMs in 5_000L..900_000L) sp.edit().putLong(introKey(ch), endMs).apply()
    }

    fun restoreDefaults() {
        sp.edit().remove("auto_reconnect").remove("buffer_mode").remove("show_stats").remove("auto_play").remove("hw_decoding").remove("bg_play").remove("bg_play_explicit").remove("pip").remove("aspect").remove("intro_skip").remove("player_engine").apply()
    }

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("sc:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

    /** يمسح المفضلة وآخر ما اتشاهد (القوائم نفسها لا تتأثر). */
    fun clearUserData() {
        sp.edit().remove(k("fav")).remove(k("recent")).apply()
    }

    companion object {
        const val MAIN = "main"
        const val MAX_PROFILES = 6
        private const val MAX_RECENT = 12
    }
}

/** حالة فتح القفل الأبوي طول ما التطبيق شغّال (بتتصفّر لما العملية تنتهي). */
object ParentalSession {
    @Volatile
    var unlocked = false
}

/** بيشتغل التشغيل التلقائي مرة واحدة بس في كل تشغيل للتطبيق. */

/** بروفايل مشاهدة. الاسم الفاضي = الاسم الافتراضي (بيتترجم في الواجهة). */
data class Profile(val id: String, val name: String, val kids: Boolean, val avatar: Int)

/** اختيار البروفايل بيتسأل عنه مرة واحدة في كل تشغيل. */
object ProfileSession {
    @Volatile
    var chosen = false
}
