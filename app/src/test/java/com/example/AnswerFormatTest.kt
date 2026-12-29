package com.example

import com.example.domain.ArabicNormalizer
import com.example.domain.BulkQueueParser
import com.example.domain.LiveMatchEngine
import com.example.data.model.LiveComment
import org.junit.Assert.*
import org.junit.Test

class AnswerFormatTest {
    @Test fun punctuationIsLiteralAndVariantsAreSeparate() {
        assertEquals(listOf("،", "/", "|", "123"), ArabicNormalizer.parseAnswerVariants("،\n/\n|\n123"))
        assertEquals(listOf(listOf("،"), listOf("a,b"), listOf("a|b")), BulkQueueParser.parseLiteralLines("،\na,b\na|b"))
    }

    @Test fun limitsAndUnicode() {
        assertEquals(listOf("😀"), ArabicNormalizer.parseAnswerVariants("😀"))
        assertTrue(runCatching { ArabicNormalizer.parseAnswerVariants((1..21).joinToString(" ") {"a"}) }.isFailure)
        assertTrue(runCatching { ArabicNormalizer.parseAnswerVariants((1..11).joinToString("\n")) }.isFailure)
        assertEquals("", ArabicNormalizer.answerKey("x".repeat(241), true))
    }

    @Test fun independentMatchOptions() {
        assertEquals("121", ArabicNormalizer.answerKey("١٢۱", false, true, false))
        assertEquals("،", ArabicNormalizer.answerKey("،", true, true, false))
        assertEquals(",", ArabicNormalizer.answerKey("،", false, false, true))
        assertEquals("أ", ArabicNormalizer.answerKey("أ", false))
        assertEquals("ا", ArabicNormalizer.answerKey("أ", true))
    }
    @Test fun commaOnlyAndCommaInsideAnswer() {
        val arabicComma = "\u060C"
        assertEquals(listOf(arabicComma), ArabicNormalizer.parseAnswerVariants(arabicComma))
        assertEquals(listOf(listOf(","), listOf(arabicComma)), BulkQueueParser.parseLiteralLines(",\n$arabicComma"))
        for (smart in listOf(true, false)) {
            assertEquals(",", ArabicNormalizer.answerKey(arabicComma, smart, false, true))
            assertEquals(arabicComma, ArabicNormalizer.answerKey(arabicComma, smart, false, false))
            assertEquals("a,b", ArabicNormalizer.answerKey("a${arabicComma}b", smart, false, true))
        }
        val engine = LiveMatchEngine()
        engine.startRound("slot_0", "v1", listOf(arabicComma), false, 1L,
            wholeMessageOnly = true, winnerLimit = 10, equivalentDigits = false, equivalentCommas = true)
        assertNotNull(engine.processComment(LiveComment("u","u","u","",",",2L,2L,2L)))
        engine.startRound("slot_0", "v2", listOf(arabicComma), true, 3L,
            wholeMessageOnly = true, winnerLimit = 10, equivalentDigits = false, equivalentCommas = false)
        assertNull(engine.processComment(LiveComment("v","v","v","",",",4L,4L,4L)))
    }
    @Test fun wholeMessageAndWinnerLimit() {
        val engine=LiveMatchEngine()
        engine.startRound("slot_0", "v1", listOf("بغداد","،"), true, 1L,
            wholeMessageOnly=true,winnerLimit=1, equivalentDigits=true,equivalentCommas=false)
        fun comment(id:String,text:String,n:Long)=LiveComment(id,id,id,"",text,n,n,n)
        assertNull(engine.processComment(comment("a","مدينة بغداد",2L)))
        assertNotNull(engine.processComment(comment("b","،",3L)))
        assertNull(engine.processComment(comment("c","بغداد",4L)))
    }
}
