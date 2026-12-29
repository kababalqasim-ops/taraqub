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
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1ArabicMatchingOptionsTest {

    @Test
    fun normalize_independentHamzaAndTaaYaToggles() {
        val keepHamza = ArabicMatchingOptions.DEFAULT_SMART.copy(ignoreHamza = false)
        assertEquals("أحمد", ArabicNormalizer.normalize("أحمد", keepHamza))
        assertEquals("احمد", ArabicNormalizer.normalize("أحمد", ArabicMatchingOptions.DEFAULT_SMART))

        val keepTaa = ArabicMatchingOptions.DEFAULT_SMART.copy(unifyTaaAndYa = false)
        assertEquals("مدينة على", ArabicNormalizer.normalize("مدينة على", keepTaa))
        assertEquals("مدينه علي", ArabicNormalizer.normalize("مدينة على", ArabicMatchingOptions.DEFAULT_SMART))
    }

    @Test
    fun normalize_independentDiacriticsAndTatweelToggles() {
        val keepDiacriticsOnly = ArabicMatchingOptions.DEFAULT_SMART.copy(
            ignoreDiacritics = false,
            ignoreTatweel = true
        )
        assertEquals("مُحَمَّد", ArabicNormalizer.normalize("مُـحَـمَّـد", keepDiacriticsOnly))

        val keepTatweelOnly = ArabicMatchingOptions.DEFAULT_SMART.copy(
            ignoreDiacritics = true,
            ignoreTatweel = false
        )
        assertEquals("مـحـمـد", ArabicNormalizer.normalize("مُـحَـمَّـد", keepTatweelOnly))
    }

    @Test
    fun normalize_collapseElongationIsOptionalAndPreservesDoubleLetters() {
        val withElongation = ArabicMatchingOptions.DEFAULT_SMART.copy(collapseElongation = true)
        assertEquals("بغداد", ArabicNormalizer.normalize("بغدااااد", withElongation))
        assertEquals("الله محمد مكه", ArabicNormalizer.normalize("الله محمد مكة", withElongation))
        assertEquals("1000", ArabicNormalizer.normalize("1000", withElongation))

        // Default off
        assertEquals("بغدااااد", ArabicNormalizer.normalize("بغدااااد", ArabicMatchingOptions.DEFAULT_SMART))
    }

    @Test
    fun normalize_equivalentDigitsSupportsArabicIndicAndPersian() {
        val result = ArabicNormalizer.normalize("رقم ١٢٣ و ۴۵۶", ArabicMatchingOptions.DEFAULT_SMART)
        assertEquals("رقم 123 و 456", result)

        val keepDigits = ArabicMatchingOptions.DEFAULT_SMART.copy(equivalentDigits = false)
        assertEquals("رقم ١٢٣ و ۴۵۶", ArabicNormalizer.normalize("رقم ١٢٣ و ۴۵۶", keepDigits))
    }

    @Test
    fun normalize_equivalentCommasAndStripAtSymbol() {
        val preservePunct = ArabicMatchingOptions.DEFAULT_SMART.copy(
            ignorePunctuation = false,
            equivalentCommas = true
        )
        assertEquals("ا, ب;", ArabicNormalizer.normalize("أ، ب؛", preservePunct))

        val stripAt = ArabicMatchingOptions.DEFAULT_SMART.copy(stripAtSymbol = true)
        assertEquals("بغداد", ArabicNormalizer.normalize("@بغداد", stripAt))
    }

    @Test
    fun normalize_ignoredWordsRemovesWholeWordsAndPhrasesOnly() {
        val opts = ArabicMatchingOptions.DEFAULT_SMART.copy(
            ignoredWords = listOf("الجواب", "هو")
        )
        assertEquals("بغداد", ArabicNormalizer.normalize("الجواب هو بغداد", opts))
        assertEquals("هواء", ArabicNormalizer.normalize("هواء", opts))
    }

    @Test
    fun testMatch_returnsDeterministicResultAndNormalizedPreview() {
        val opts = ArabicMatchingOptions.DEFAULT_SMART.copy(
            collapseElongation = true,
            ignoredWords = listOf("الجواب")
        )
        val matched = ArabicNormalizer.testMatch(
            answerVariants = listOf("بغداد", "مدينة بغداد"),
            commentText = "الجواب: بغدااااد!",
            options = opts
        )
        assertTrue(matched.matched)
        assertEquals("بغداد", matched.matchedVariant)
        assertEquals("بغداد", matched.normalizedComment)

        val missed = ArabicNormalizer.testMatch(
            answerVariants = listOf("البصرة"),
            commentText = "الجواب: بغدااااد!",
            options = opts
        )
        assertFalse(missed.matched)
        assertNull(missed.matchedVariant)
    }

    @Test
    fun answerValidation_alignsWithFirestore240CharsAnd20Words() {
        assertEquals(240, ArabicNormalizer.MAX_ANSWER_CODE_POINTS)
        assertEquals(20, ArabicNormalizer.MAX_ANSWER_WORDS)

        val twentyWords = (1..20).joinToString(" ") { "كلمة$it" }
        assertTrue(ArabicNormalizer.isValidAnswerVariant(twentyWords))

        val twentyOneWords = (1..21).joinToString(" ") { "كلمة$it" }
        assertFalse(ArabicNormalizer.isValidAnswerVariant(twentyOneWords))
        assertEquals(20, ArabicNormalizer.countWords(ArabicNormalizer.clampWords(twentyOneWords, 20)))

        val parsed = BulkQueueParser.parseBulkEntries(twentyOneWords)
        assertEquals(1, parsed.size)
        assertEquals(20, ArabicNormalizer.countWords(parsed[0][0]))
    }

    @Test
    fun liveMatchEngine_enforcesStartTimestampWinnerLimitAndNoDuplicates() {
        val engine = LiveMatchEngine(maxWinnersPerRound = 2)
        val opts = ArabicMatchingOptions.DEFAULT_SMART.copy(collapseElongation = true)
        engine.startRound(
            itemId = "slot_0",
            itemInstanceId = "inst_1",
            rawAnswers = listOf("بغداد"),
            matchingOptions = opts,
            startNano = 10_000_000L,
            enforceStartTimestamp = true
        )

        // Pre-round buffered comment rejected
        assertNull(
            engine.processComment(
                LiveComment("u0", "early", "مبكر", "", "بغداد", 9_999_999L, 99L, 1L)
            )
        )

        val first = engine.processComment(
            LiveComment("u1", "ali", "علي", "", "بغدااااد!", 12_000_000L, 102L, 2L)
        )
        assertNotNull(first)
        assertEquals(1, first?.rank)

        // Duplicate ignored
        assertNull(
            engine.processComment(
                LiveComment("u1", "ali", "علي", "", "بغداد", 13_000_000L, 103L, 3L)
            )
        )

        val second = engine.processComment(
            LiveComment("u2", "noor", "نور", "", "بغداد", 14_000_000L, 104L, 4L)
        )
        assertNotNull(second)
        assertEquals(2, second?.rank)

        // Winner limit reached (2) -> closed for additional winners
        assertNull(
            engine.processComment(
                LiveComment("u3", "zaid", "زيد", "", "بغداد", 15_000_000L, 105L, 5L)
            )
        )
        assertEquals(2, engine.getCurrentWinners().size)
    }
}
