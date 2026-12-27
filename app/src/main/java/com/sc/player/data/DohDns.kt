package com.sc.player.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * DNS-over-HTTPS لطلبات الصور: شبكة مصطفى مش بتحل هوستات صور البوسترات
 * (UnknownHostException على gallery-images.me) فالتحميل بيقع قبل ما يبدأ.
 * بنحل الأسماء عبر Cloudflare DoH بـ bootstrap IPs ثابتة من غير DNS الشبكة،
 * ولو DoH فشل بنرجع لـ DNS النظام. بيُستخدم لعميل الصور وجلب البوسترات بس،
 * مش لباقي طلبات التطبيق.
 */
object DohDns : Dns {
    private val doh: DnsOverHttps by lazy {
        val bootstrap = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url(okhttp3.HttpUrl.Builder()
                .scheme("https").host("cloudflare-dns.com").addPathSegment("dns-query").build())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1"),
            )
            .includeIPv6(false)
            .build()
    }

    override fun lookup(hostname: String): List<InetAddress> {
        // هوستات محلية/IP مباشرة تروح للنظام على طول
        if (hostname == "localhost" || hostname.all { it.isDigit() || it == '.' }) {
            return Dns.SYSTEM.lookup(hostname)
        }
        return try {
            val result = doh.lookup(hostname)
            if (result.isNotEmpty()) result else Dns.SYSTEM.lookup(hostname)
        } catch (_: Exception) {
            Dns.SYSTEM.lookup(hostname)
        }
    }
}
