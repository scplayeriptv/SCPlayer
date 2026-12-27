package com.sc.player.data

import okhttp3.Cache
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.File
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * DNS-over-HTTPS لطلبات الصور: شبكة مصطفى مش بتحل هوستات صور البوسترات
 * (UnknownHostException على gallery-images.me) فالتحميل بيقع قبل ما يبدأ.
 *
 * النسخة الأولى كانت مزوّد واحد (cloudflare-dns.com) ولو وقع لأي سبب
 * (حجب SNI لاسم النطاق، مهلة، حجب 1.1.1.1) كانت ترجع بصمت لـ DNS النظام
 * الفاشل أصلًا، فالبوسترات فضلت placeholder.
 *
 * دلوقتي: 3 مزوّدين بعناوين IP مباشرة في رابط DoH نفسه (من غير اسم نطاق
 * في الـ SNI أصلًا): Cloudflare 1.1.1.1، Google 8.8.8.8، Quad9 9.9.9.9.
 * بنجرّبهم بالترتيب بمهلة قصيرة، ونكاش النتيجة في الذاكرة، وآخر حالة
 * بتتسجل في [status] عشان تظهر في سطر تشخيص البوستر. DNS النظام آخر حل.
 * بيُستخدم لعميل الصور وجلب البوسترات بس، مش لباقي طلبات التطبيق.
 */
object DohDns : Dns {
    /** آخر حالة: أنهي مزوّد اشتغل أو ليه وقعنا للنظام. للتشخيص بس. */
    @Volatile var status: String = "DoH: لسه ما اتجرّبش"
        private set

    private val resultCache = ConcurrentHashMap<String, List<InetAddress>>()

    private data class Provider(val name: String, val ip: String)

    private val providers = listOf(
        Provider("Cloudflare", "1.1.1.1"),
        Provider("Google", "8.8.8.8"),
        Provider("Quad9", "9.9.9.9"),
    )

    private val resolvers: List<Pair<Provider, DnsOverHttps>> by lazy {
        providers.map { p ->
            val bootstrap = OkHttpClient.Builder()
                .cache(Cache(File(System.getProperty("java.io.tmpdir"), "doh_cache_${p.name}"), 2L * 1024 * 1024))
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build()
            p to DnsOverHttps.Builder()
                .client(bootstrap)
                .url(
                    HttpUrl.Builder()
                        .scheme("https").host(p.ip).addPathSegment("dns-query").build(),
                )
                .bootstrapDnsHosts(InetAddress.getByName(p.ip))
                .includeIPv6(false)
                .build()
        }
    }

    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname == "localhost" || hostname.all { it.isDigit() || it == '.' }) {
            return Dns.SYSTEM.lookup(hostname)
        }
        resultCache[hostname]?.let { return it }
        val errors = StringBuilder()
        for ((provider, resolver) in resolvers) {
            try {
                val result = resolver.lookup(hostname)
                if (result.isNotEmpty()) {
                    resultCache[hostname] = result
                    status = "DoH: اشتغل عبر ${provider.name}"
                    return result
                }
                errors.append(provider.name).append(": فاضي، ")
            } catch (e: Exception) {
                errors.append(provider.name).append(": ")
                    .append(e.javaClass.simpleName).append("، ")
            }
        }
        status = "DoH: وقع للنظام (${errors.toString().trimEnd(' ', '،')})"
        return Dns.SYSTEM.lookup(hostname)
    }
}
