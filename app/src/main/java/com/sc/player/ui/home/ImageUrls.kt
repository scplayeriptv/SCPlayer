package com.sc.player.ui.home

/**
 * تطبيع روابط صور البوسترات/اللوجوهات اللي جاية من سيرفرات Xtream/M3U:
 * صيغ شائعة بتكسر Coil بصمت: `//host/img.jpg` من غير بروتوكول،
 * `https:\/\/host\/img.jpg` مهربّة، مسافات، وروابط من غير scheme.
 * بنرجّع قائمة مرشحين: الأصلي المطبّع، وبعده نفس الرابط بالبروتوكول التاني
 * (https ⇄ http) عشان لو واحد اترفض/اتحجب التاني يشتغل.
 */
internal fun imageUrlCandidates(raw: String?): List<String> {
    var u = raw?.trim().orEmpty()
    if (u.isEmpty() || u.equals("null", ignoreCase = true)) return emptyList()
    u = u.replace("\\/", "/").replace('\\', '/').replace(" ", "%20")
    u = when {
        u.startsWith("//") -> "https:$u"
        u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true) -> u
        // host/path من غير scheme (شائع في stream_icon عند بعض البانلات)
        u.contains('.') && !u.startsWith("/") -> "https://$u"
        else -> return emptyList()
    }
    val alt = when {
        u.startsWith("https://", ignoreCase = true) -> "http://" + u.substring(8)
        u.startsWith("http://", ignoreCase = true) -> "https://" + u.substring(7)
        else -> null
    }
    return listOfNotNull(u, alt).distinct()
}
