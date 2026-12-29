package com.example

import com.example.data.model.LiveComment
import com.example.domain.ArabicMatchingOptions
import com.example.domain.ArabicNormalizer
import com.example.domain.BulkQueueParser
import com.example.domain.LiveMatchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1FairnessAndSpeedTest {

    @Test
    fun sanitizeDisplayText_fastPathPreservesCleanArabicAndEmojiWithoutAllocation() {
        val cleanArabic = "بغداد_2026"
        val result = ArabicNormalizer.sanitizeDisplayText(cleanArabic, 40)
        assertSame(cleanArabic, result)

        val cleanEmoji = "\uD83D\uDE00\uD83C\uDDEE\uD83C\uDDF6"
        assertSame(cleanEmoji, ArabicNormalizer.sanitizeDisplayText(cleanEmoji, 16))
    }

    @Test
    fun sanitizeDisplayText_slowPathStripsBidiControlsAndPreservesValidEmojiZwj() {
        val dirty = "  \u202Eعلي\u200B\u0007 البغدادي\uFEFF\n  "
        assertEquals("علي البغدادي", ArabicNormalizer.sanitizeDisplayText(dirty, 40))

        // Valid emoji ZWJ sequence preserved; dangling ZWJ stripped
        val familyEmoji = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals(familyEmoji, ArabicNormalizer.sanitizeDisplayText("\u200D$familyEmoji\u200D", 16))
        assertEquals("اب", ArabicNormalizer.sanitizeDisplayText("ا\u200Dب", 16))
    }

    @Test
    fun sanitizeDisplayText_truncatesByCodePointsWithoutSplittingSurrogates() {
        val singleEmoji = "\uD83D\uDE00"
        assertEquals(singleEmoji, ArabicNormalizer.sanitizeDisplayText(singleEmoji, 1))
        assertEquals("بغ", ArabicNormalizer.sanitizeDisplayText("بغداد", 2))
    }

    @Test
    fun liveMatchEngine_dualDedupBlocksRenamedUserIdAndAtPrefixVariants() {
        val engine = LiveMatchEngine()
        engine.startRound(
            itemId = "q1",
            itemInstanceId = "inst1",
            rawAnswers = listOf("بغداد"),
            matchingOptions = ArabicMatchingOptions.DEFAULT_SMART,
            startNano = 1000L,
            enforceStartTimestamp = true
        )

        val first = engine.processCommentWithSnapshot(
            LiveComment(
                userId = "uid_42",
                uniqueUsername = "ali_iq",
                displayName = "علي",
                avatarUrl = "",
                text = "بغداد",
                arrivedNano = 2000L,
                arrivedEpochMs = 2000L,
                sequenceNumber = 1L
            )
        )
        assertNotNull(first.matchedWinner)
        assertEquals(1, first.matchedWinner?.rank)

        // Same userId changing uniqueUsername mid-round must NOT win again
        val renamedSameId = engine.processCommentWithSnapshot(
            LiveComment(
                userId = "uid_42",
                uniqueUsername = "ali_renamed_2",
                displayName = "علي ٢",
                avatarUrl = "",
                text = "بغداد",
                arrivedNano = 2100L,
                arrivedEpochMs = 2100L,
                sequenceNumber = 2L
            )
        )
        assertNull(renamedSameId.matchedWinner)

        // Different userId but same handle with @ prefix must NOT win again
        val atPrefixDuplicate = engine.processCommentWithSnapshot(
            LiveComment(
                userId = "uid_99",
                uniqueUsername = "@ali_iq",
                displayName = "علي آخر",
                avatarUrl = "",
                text = "بغداد",
                arrivedNano = 2200L,
                arrivedEpochMs = 2200L,
                sequenceNumber = 3L
            )
        )
        assertNull(atPrefixDuplicate.matchedWinner)

        // Generic "viewer" userId must NOT block distinct usernames from winning
        val viewerA = engine.processCommentWithSnapshot(
            LiveComment(
                userId = "viewer",
                uniqueUsername = "noor_one",
                displayName = "نور",
                avatarUrl = "",
                text = "بغداد",
                arrivedNano = 2300L,
                arrivedEpochMs = 2300L,
                sequenceNumber = 4L
            )
        )
        val viewerB = engine.processCommentWithSnapshot(
            LiveComment(
                userId = "viewer",
                uniqueUsername = "zaid_two",
                displayName = "زيد",
                avatarUrl = "",
                text = "بغداد",
                arrivedNano = 2400L,
                arrivedEpochMs = 2400L,
                sequenceNumber = 5L
            )
        )
        assertNotNull(viewerA.matchedWinner)
        assertNotNull(viewerB.matchedWinner)
        assertEquals(3, engine.getSnapshot().winners.size)
    }

    @Test
    fun liveMatchEngine_winnerLimitClosesImmediatelyAndResetsOnNewOrClearedRound() {
        val engine = LiveMatchEngine()
        engine.startRound(
            itemId = "q1",
            itemInstanceId = "inst1",
            rawAnswers = listOf("البصرة"),
            matchingOptions = ArabicMatchingOptions.DEFAULT_SMART,
            startNano = 0L,
            enforceStartTimestamp = false,
            winnerLimit = 1
        )

        val w1 = engine.processCommentWithSnapshot(
            LiveComment("u1", "first_user", "الأول", "", "البصرة", 1_000_000L, 100L, 1L)
        )
        assertNotNull(w1.matchedWinner)
        assertTrue(w1.winnerLimitReached)
        assertEquals(1, engine.getSnapshot().winnerLimit)
        assertTrue(engine.getSnapshot().winnerLimitReached)

        val w2 = engine.processCommentWithSnapshot(
            LiveComment("u2", "second_user", "الثاني", "", "البصرة", 2_000_000L, 200L, 2L)
        )
        assertNull(w2.matchedWinner)
        assertTrue(w2.winnerLimitReached)
        assertEquals(1, engine.getSnapshot().winners.size)

        // Limit = 3
        engine.startRound(
            itemId = "q2",
            itemInstanceId = "inst2",
            rawAnswers = listOf("الموصل"),
            matchingOptions = ArabicMatchingOptions.DEFAULT_SMART,
            startNano = 0L,
            enforceStartTimestamp = false,
            winnerLimit = 3
        )
        assertFalse(engine.getSnapshot().winnerLimitReached)
        assertEquals(3, engine.getSnapshot().winnerLimit)

        val r1 = engine.processCommentWithSnapshot(LiveComment("u1", "a", "أ", "", "الموصل", 10L, 10L, 1L))
        val r2 = engine.processCommentWithSnapshot(LiveComment("u2", "b", "ب", "", "الموصل", 20L, 20L, 2L))
        assertFalse(r1.winnerLimitReached)
        assertFalse(r2.winnerLimitReached)
        val r3 = engine.processCommentWithSnapshot(LiveComment("u3", "c", "ج", "", "الموصل", 30L, 30L, 3L))
        assertNotNull(r3.matchedWinner)
        assertTrue(r3.winnerLimitReached)
        val r4 = engine.processCommentWithSnapshot(LiveComment("u4", "d", "د", "", "الموصل", 40L, 40L, 4L))
        assertNull(r4.matchedWinner)
        assertTrue(r4.winnerLimitReached)
        assertEquals(3, engine.getSnapshot().winners.size)

        // clearRound resets limit and reached flag
        engine.clearRound()
        assertFalse(engine.getSnapshot().winnerLimitReached)
        assertEquals(LiveMatchEngine.DEFAULT_MAX_WINNERS_PER_ROUND, engine.getSnapshot().winnerLimit)
    }

    @Test
    fun parseSingleItemVariants_supportsAllSeparatorsLimitsAndDeduplication() {
        assertTrue(BulkQueueParser.parseSingleItemVariants(" , ، ; ؛ | / \n ").isEmpty())

        val parsed = BulkQueueParser.parseSingleItemVariants(
            "بغداد | مدينة بغداد، بغداد؛ عاصمة العراق\nدار السلام / أربيل, البصرة"
        )
        assertEquals(
            listOf("بغداد", "مدينة بغداد", "عاصمة العراق", "دار السلام", "أربيل", "البصرة"),
            parsed
        )

        // Supports >60 code points (aligned with bulk/Firestore 240 cp & 20 word limits)
        val longAnswer = "ا".repeat(90)
        assertEquals(listOf(longAnswer), BulkQueueParser.parseSingleItemVariants(longAnswer))

        // Caps at MAX_SYNONYMS_PER_ITEM (10)
        val twelve = (1..12).joinToString(" | ") { "إجابة$it" }
        assertEquals(10, BulkQueueParser.parseSingleItemVariants(twelve).size)
    }
}
