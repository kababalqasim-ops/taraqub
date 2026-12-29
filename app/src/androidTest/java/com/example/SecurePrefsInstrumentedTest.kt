package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.security.SecurePrefs
import java.security.MessageDigest
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurePrefsInstrumentedTest {
    @Test fun validPhotoCanBeSavedAndInvalidReplacementPreservesPreviousPhoto() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "image-test-${UUID.randomUUID()}"
        val otherUid = "image-test-${UUID.randomUUID()}"
        val prefs = SecurePrefs(context, uid)
        val other = SecurePrefs(context, otherUid)
        val dir = SecurePrefs.logoDirectory(context, uid).apply { mkdirs() }
        val otherDir = SecurePrefs.logoDirectory(context, otherUid).apply { mkdirs() }
        val valid = java.io.File(dir, "stream_logo_a.jpg").apply { writeText("synthetic") }
        val invalid = java.io.File(otherDir, "stream_logo_b.jpg").apply { writeText("synthetic") }
        try {
            prefs.setStreamLogoPath(valid.absolutePath)
            assertEquals(valid.canonicalPath, prefs.getStreamLogoPath())
            assertTrue(runCatching { prefs.setStreamLogoPath(invalid.absolutePath) }.isFailure)
            assertEquals(valid.canonicalPath, prefs.getStreamLogoPath())
            assertTrue(valid.exists())
            prefs.setStreamLogoPath("")
            assertEquals("", prefs.getStreamLogoPath())
            assertFalse(valid.exists())
        } finally { prefs.clearAll(); other.clearAll() }
    }

    @Test fun keyIsEncryptedIsolatedAndBoundToEndpoint() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aUid = "security-test-a-${UUID.randomUUID()}"
        val bUid = "security-test-b-${UUID.randomUUID()}"
        val a = SecurePrefs(context, aUid)
        val b = SecurePrefs(context, bUid)
        val endpoint = "wss://relay.example.com:443/ws"
        val key = "synthetic-test-key"
        try {
            assertTrue(a.saveBridgeApiKey(key, endpoint).isSuccess)
            assertEquals(key, a.getBridgeApiKey(endpoint))
            assertEquals("", b.getBridgeApiKey(endpoint))
            assertEquals("", a.getBridgeApiKey("wss://relay.example.com:443/other"))
            assertTrue(a.saveBridgeApiKey("bad\r\nheader", endpoint).isFailure)
            assertEquals(key, a.getBridgeApiKey(endpoint))
            // Corrupt only the synthetic account's encrypted entry, never real user data.
            val digest = MessageDigest.getInstance("SHA-256").digest(aUid.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            val prefs = context.getSharedPreferences("taraqqub_secure_prefs_$digest", Context.MODE_PRIVATE)
            val encrypted = requireNotNull(prefs.getString("bridge_api_key_enc", null))
            assertFalse(encrypted.contains(key))
            assertTrue(prefs.edit().putString("bridge_api_key_enc", "invalid:invalid").commit())
            assertEquals("", a.getBridgeApiKey(endpoint))
        } finally {
            a.clearAll()
            b.clearAll()
        }
    }
}
