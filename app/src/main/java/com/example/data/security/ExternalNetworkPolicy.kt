package com.example.data.security

import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.net.UnknownHostException
import okhttp3.ConnectionSpec
import okhttp3.Dns
import okhttp3.OkHttpClient

/** Reject ambiguous URL authorities, local names and non-public DNS answers at connection time. */
internal object ExternalNetworkPolicy {
    private val hostPattern = Regex("(?i)^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:[.][a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
    fun validate(raw: String, scheme: String): URI? = runCatching {
        if (raw.length !in 1..240 || raw.any { it.code <= 32 || it.code >= 127 || it == '\\' }) return null
        val uri = URI(raw)
        val host = uri.host?.lowercase() ?: return null
        if (uri.scheme != scheme || uri.rawUserInfo != null || uri.rawFragment != null ||
            !hostPattern.matches(host) || host.substringAfterLast('.').none { it in 'a'..'z' } ||
            host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal") ||
            uri.port !in listOf(-1, 443) || (scheme == "wss" && uri.rawQuery != null)) return null
        uri
    }.getOrNull()

    fun endpoint(raw: String): String? = validate(raw, "wss")?.let { uri ->
        "wss://${uri.host.lowercase()}:443${uri.rawPath.ifEmpty { "/" }}"
    }

    fun isPublic(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return false
        val b = address.address.map { it.toInt() and 255 }
        if (b.size == 4) {
            val (a, c) = b
            return !(a == 0 || a == 10 || a == 127 || a >= 224 ||
                (a == 100 && c in 64..127) || (a == 169 && c == 254) ||
                (a == 172 && c in 16..31) || (a == 192 && c in listOf(0, 168)) ||
                (a == 198 && c in 18..19) || (a == 198 && c == 51 && b[2] == 100) ||
                (a == 203 && c == 0 && b[2] == 113))
        }
        // Allow globally routed IPv6 only; exclude documentation and transition prefixes.
        return b.size == 16 && b[0] in 0x20..0x3f &&
            !(b[0] == 0x20 && (b[1] == 0x02 || (b[1] == 0x01 && b[2] in listOf(0x00, 0x0d))))
    }

    fun dns(delegate: Dns = Dns.SYSTEM): Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = delegate.lookup(hostname)
            if (addresses.isEmpty() || addresses.any { !isPublic(it) }) throw UnknownHostException("Non-public destination")
            return addresses
        }
    }

    fun clientBuilder(): OkHttpClient.Builder = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
        .dns(dns()).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false)
}
