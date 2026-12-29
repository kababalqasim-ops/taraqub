package com.example

import com.example.data.security.AccountSession
import com.example.data.security.ExternalNetworkPolicy
import com.example.data.security.SecurePrefs
import com.example.data.live.TikTokRelayPool
import com.example.domain.BulkQueueParser
import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import org.junit.Assert.*
import org.junit.Test

class SecurityBoundaryTest {
    @Test fun oldAccountCannotFollowNewAccountOrBeReactivated() {
        var uid: String? = "accountA"
        val a = AccountSession { uid }
        assertEquals("accountA", a.requireUid())
        uid = "accountB"
        assertFalse(a.isActive())
        uid = "accountA"
        assertFalse(a.isActive())
        assertThrows(IllegalStateException::class.java) { a.requireUid() }
        val newA = AccountSession { uid }
        assertTrue(newA.isActive())
        newA.close()
        assertFalse(newA.isActive())
    }

    @Test fun relayPolicyRejectsAmbiguousUrlsAndSecretQueries() {
        val invalid = listOf("ws://relay.example.com", "wss://user@relay.example.com", "wss://127.0.0.1",
            "wss://[::1]", "wss://2130706433", "wss://0x7f.0.0.1", "wss://relay.local", "wss://relay.example.com:8443",
            "wss://relay.example.com?secret=x", "wss://relay.example.com/#fragment", "wss://relay.example.com/\r\n")
        invalid.forEach { assertNull(ExternalNetworkPolicy.endpoint(it)) }
        assertEquals("wss://relay.example.com:443/ws", ExternalNetworkPolicy.endpoint("wss://RELAY.example.com/ws"))
    }

    @Test fun rejectsMixedDnsAndPrivateAddressesWithoutNetwork() {
        val public = InetAddress.getByAddress(byteArrayOf(8, 8, 8, 8))
        val private = InetAddress.getByAddress(byteArrayOf(10, 0, 0, 1))
        val metadata = InetAddress.getByAddress(byteArrayOf(169.toByte(), 254.toByte(), 169.toByte(), 254.toByte()))
        assertTrue(ExternalNetworkPolicy.isPublic(public))
        assertFalse(ExternalNetworkPolicy.isPublic(private))
        assertFalse(ExternalNetworkPolicy.isPublic(metadata))
        assertThrows(UnknownHostException::class.java) {
            ExternalNetworkPolicy.dns(object : Dns { override fun lookup(hostname: String) = listOf(public, private) }).lookup("example.com")
        }
    }

    @Test fun keyValidationAndRelayPrivacy() {
        assertTrue(SecurePrefs.isValidBridgeKey("test-key"))
        assertFalse(SecurePrefs.isValidBridgeKey("test\r\nX-Injected: x"))
        assertFalse(SecurePrefs.isValidBridgeKey("a".repeat(241)))
        assertTrue(TikTokRelayPool.buildCandidates("wss://localhost").isEmpty())
        val candidates = TikTokRelayPool.buildCandidates("wss://primary.example.com/ws, wss://secondary.example.org/ws")
        assertEquals(listOf("wss://primary.example.com/ws", "wss://secondary.example.org/ws"), candidates)
        assertTrue(TikTokRelayPool.buildRequestSpecs(candidates, "host", "bad\nkey").none { it.keyAttached })
        assertTrue(TikTokRelayPool.buildRequestSpecs(listOf(TikTokRelayPool.EULER_PRIMARY_WSS), "host", "test-key").none { it.keyAttached })
    }

    @Test fun oversizedBulkInputRejectedBeforeSplitting() {
        assertTrue(BulkQueueParser.parseBulkEntries("a".repeat(BulkQueueParser.MAX_INPUT_CHARS + 1)).isEmpty())
    }
}
