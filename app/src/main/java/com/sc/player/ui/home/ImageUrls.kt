package com.sc.player.ui.home

/**
 * تطبيع روابط صور البوسترات/اللوجوهات وترتيب طرق تحميلها.
 *
 * الدليل من جهاز مصطفى (build 146): DoH حلّ gallery-images.me صح، لكن
 * الاتصال نفسه وقع SocketTimeout على IP السيرفر — شبكة WE حاجبة الـ IP،
 * فالحل لازم يعدي من وسيط. عشان كده المرشحين:
 *  - هوست معروف محجوب (gallery-images.me): البروكسي الأول، وبعده المباشر.
 *  - غيره: https المباشر، ثم http، ثم البروكسي.
 * البروكسي images.weserv.nl بيجيب الصورة من عنده ويبعتها WebP مضغوطة
 * بمقاس بوستر، فبيعدي حجب الـ IP وبيخفف الحجم في نفس الوقت.
 */
private val BLOCKED_IMAGE_HOSTS = setOf("gallery-images.me")

internal fun isBlockedImageHost(url: String): Boolean {
    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.lowercase().orEmpty()
    return BLOCKED_IMAGE_HOSTS.any { host == it || host.endsWith(".$it") }
}

/** رابط الصورة عبر بروكسي weserv: url=ssl:host/path من غير بروتوكول، بمقاس بوستر. */
internal fun proxiedImageUrl(httpsUrl: String): String {
    val noScheme = httpsUrl.removePrefix("https://").removePrefix("http://")
    val source = android.net.Uri.encode("ssl:$noScheme")
    return "https://images.weserv.nl/?url=$source&w=400&h=600&fit=cover&output=webp&q=82"
}

internal fun imageUrlCandidates(raw: String?): List<String> {
    var u = raw?.trim().orEmpty()
    if (u.isEmpty() || u.equals("null", ignoreCase = true)) return emptyList()
    u = u.replace("\\/", "/").replace('\\', '/').replace(" ", "%20")
    u = when {
        u.startsWith("//") -> "https:$u"
        u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true) -> u
        u.contains('.') && !u.startsWith("/") -> "https://$u"
        else -> return emptyList()
    }
    if (u.contains("images.weserv.nl")) return listOf(u)
    val https = "https://" + u.removePrefix("https://").removePrefix("http://")
    val http = "http://" + u.removePrefix("https://").removePrefix("http://")
    val proxy = proxiedImageUrl(https)
    return if (isBlockedImageHost(https)) {
        listOf(proxy, https, http)
    } else {
        listOf(https, http, proxy)
    }.distinct()
}

/** وصف طريق التحميل للتشخيص: بروكسي ولا مباشر. */
internal fun imageRouteLabel(model: String): String =
    if (model.contains("images.weserv.nl")) "بروكسي" else "مباشر"
