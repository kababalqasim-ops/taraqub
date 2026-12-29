package com.example

import com.example.data.model.LiveComment
import com.example.domain.ArabicNormalizer
import com.example.domain.LiveMatchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaraqqubEngineUnitTest {

    @Test
    fun arabicNormalizer_unifiesVariantsAndDiacritics() {
        val raw = "  أَحْمَدُ  وَالرِّيَاضُ  ـ  مَدِينَةً  "
        val normalized = ArabicNormalizer.normalize(raw, smartArabic = true)
        assertEquals("احمد والرياض مدينه", normalized)
    }

    @Test
    fun gmailPolicy_acceptsNormalizedGmailAndRejectsOtherDomains() {
        val ok = ArabicNormalizer.validateAndNormalizeGmail("R.a.bie+live@Gmail.com")
        assertTrue(ok.isSuccess)
        assertEquals("rabie@gmail.com", ok.getOrNull())

        val bad = ArabicNormalizer.validateAndNormalizeGmail("fake@tempmail.org")
        assertTrue(bad.isFailure)
    }

    @Test
    fun liveMatchEngine_ranksFastestUniqueUsersAndNormalizesArabic() {
        val engine = LiveMatchEngine()
        engine.startRound(listOf("مدينة الرياض", "الرياض"), smartArabicMatch = true, startNano = 1_000_000L)

        // Distractor ignored
        assertNull(
            engine.processComment(
                LiveComment("u0", "viewer0", "زائر", "", "مرحبا بالجميع", 1_500_000L, 100L, 1)
            )
        )

        // First winner (variation without hamza/taa marbuta)
        val first = engine.processComment(
            LiveComment("u1", "ali_iq", "علي", "", "مدينه الرياض!", 2_500_000L, 101L, 2)
        )
        assertNotNull(first)
        assertEquals(1, first?.rank)
        assertEquals(1L, first?.deltaFromStartMs)
        assertEquals(0L, first?.deltaFromFirstMs)

        // Duplicate answer from same user ignored
        assertNull(
            engine.processComment(
                LiveComment("u1", "ali_iq", "علي", "", "الرياض", 3_000_000L, 102L, 3)
            )
        )

        // Second winner
        val second = engine.processComment(
            LiveComment("u2", "noura", "نورة", "", "الرياض", 5_500_000L, 105L, 4)
        )
        assertNotNull(second)
        assertEquals(2, second?.rank)
        assertEquals(3L, second?.deltaFromFirstMs)
    }

    @Test
    fun urlValidators_enforceEncryptedSchemesOnly() {
        assertTrue(ArabicNormalizer.isValidHttpsUrl("https://www.tiktok.com/@rabie"))
        assertTrue(!ArabicNormalizer.isValidHttpsUrl("http://www.tiktok.com/@rabie"))
        assertTrue(!ArabicNormalizer.isValidHttpsUrl("https://evil.com@tiktok.com/x"))
        assertTrue(ArabicNormalizer.isValidWssUrl("wss://relay.example.com/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("ws://relay.example.com/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://user:pass@relay.example.com/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://localhost/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://127.0.0.1/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://192.168.1.5/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://10.0.0.1/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://172.16.0.5/live"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://169.254.169.254/latest"))
        assertTrue(!ArabicNormalizer.isValidWssUrl("wss://[::1]/live"))
        assertTrue(!ArabicNormalizer.isValidHttpsUrl("https://127.0.0.1/test"))
        assertTrue(!ArabicNormalizer.isValidHttpsUrl("https://192.168.0.10/test"))
    }

    @Test
    fun sanitizeDisplayText_stripsBidiAndControlCharacters() {
        val spoofed = "علي\u202E\u200B\u0007 البغدادي\u2066"
        assertEquals("علي البغدادي", ArabicNormalizer.sanitizeDisplayText(spoofed))
    }

    @Test
    fun liveMatchEngine_handlesHeavyBurstDeterministically() {
        val engine = LiveMatchEngine()
        engine.startRound(listOf("بغداد", "مدينة بغداد"), smartArabicMatch = true, startNano = 1_000_000L)

        var matchedCount = 0
        val total = 5_000
        for (i in 0 until total) {
            val isAnswer = i % 50 == 0
            val text = if (isAnswer) "الجواب مدينه بغداد!" else "منورين يا شباب $i"
            val result = engine.processComment(
                LiveComment("u$i", "user_$i", "متابع $i", "", text, 1_000_000L + (i * 100_000L), 100L + i, i.toLong())
            )
            if (result != null) matchedCount++
        }

        assertEquals(total / 50, matchedCount)
        assertEquals(total, engine.getTotalCommentsProcessed())
        assertEquals(1, engine.getCurrentWinners().first().rank)
    }

    @Test
    fun relayPool_buildsDeduplicatedWssCandidatesAndRejectsInsecureUrls() {
        val candidates = com.example.data.live.TikTokRelayPool.buildCandidates(
            "wss://fast-a.example.com/live, ws://insecure.example.com/bad, https://wrong.example.com, wss://fast-a.example.com/live"
        )
        assertTrue(candidates.contains("wss://fast-a.example.com/live"))
        assertTrue(candidates.contains(com.example.data.live.TikTokRelayPool.EULER_PRIMARY_WSS))
        assertTrue(candidates.contains(com.example.data.live.TikTokRelayPool.TIKTOOL_SECONDARY_WSS))
        assertTrue(candidates.none { it.startsWith("ws://") || it.startsWith("https://") })
        assertEquals(3, candidates.size)
    }

    @Test
    fun bulkQueueParser_splits40AnswersSupportsSynonymsAndCapsAt40() {
        val raw = (1..48).joinToString("\n") { idx ->
            if (idx == 2) "بغداد | مدينة بغداد\u202E" else "كلمة$idx"
        }
        val parsed = com.example.domain.BulkQueueParser.parseBulkEntries(raw, maxItems = 40)
        assertEquals(40, parsed.size)
        assertEquals(listOf("كلمة1"), parsed[0])
        assertEquals(listOf("بغداد", "مدينة بغداد"), parsed[1])
        assertEquals(listOf("كلمة40"), parsed[39])
    }

    @Test
    fun winnerDisplayMode_parsesAndFallsBackToPyramid() {
        assertEquals(
            com.example.data.model.WinnerDisplayMode.SEQUENCE,
            com.example.data.model.WinnerDisplayMode.fromRaw("SEQUENCE")
        )
        assertEquals(
            com.example.data.model.WinnerDisplayMode.GRID,
            com.example.data.model.WinnerDisplayMode.fromRaw("grid")
        )
        assertEquals(
            com.example.data.model.WinnerDisplayMode.STRIP,
            com.example.data.model.WinnerDisplayMode.fromRaw("strip")
        )
        assertEquals(
            com.example.data.model.WinnerDisplayMode.AUTO_SIZE,
            com.example.data.model.WinnerDisplayMode.fromRaw("AUTO_SIZE")
        )
        assertEquals(
            com.example.data.model.WinnerDisplayMode.PYRAMID,
            com.example.data.model.WinnerDisplayMode.fromRaw("unknown")
        )
    }
}
