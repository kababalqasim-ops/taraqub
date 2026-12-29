package com.example

import com.example.data.model.RoundHistory
import com.example.domain.RoundAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundAnalyticsUnitTest {

    private fun makeRound(id: String, label: String, winners: List<Pair<String, Long>>): RoundHistory {
        val maps = winners.mapIndexed { idx, (user, delta) ->
            mapOf<String, Any>(
                "rank" to (idx + 1).toLong(),
                "username" to user,
                "comment" to "",
                "deltaMs" to delta
            )
        }
        return RoundHistory(id = id, promptLabel = label, topWinners = maps)
    }

    @Test
    fun emptyRounds_returnsEmptyAnalytics() {
        val result = RoundAnalytics.compute(emptyList())
        assertTrue(result.isEmpty)
        assertTrue(result.topAnswerers.isEmpty())
        assertTrue(result.fastestAnswers.isEmpty())
    }

    @Test
    fun compute_ranksTop5MostFrequentAndFastest5UniqueUsers() {
        val rounds = listOf(
            makeRound("r1", "السؤال 1", listOf("ali" to 900L, "noor" to 1200L, "zaid" to 1500L, "ali" to 950L)),
            makeRound("r2", "السؤال 2", listOf("sara" to 420L, "ali" to 800L, "omar" to 1100L, "hasan" to 1800L)),
            makeRound("r3", "السؤال 3", listOf("noor" to 600L, "ali" to 1000L, "fatima" to 510L, "  " to 10L)),
            makeRound("r4", "السؤال 4", listOf("zaid" to 350L, "omar" to 700L))
        )

        val analytics = RoundAnalytics.compute(rounds, limit = 5)

        // Most frequent: ali(3), then tied at 2 -> zaid(best 350) > noor(best 600) > omar(best 700), then sara(1, 420)
        assertEquals(5, analytics.topAnswerers.size)
        assertEquals("ali", analytics.topAnswerers[0].username)
        assertEquals(3, analytics.topAnswerers[0].correctCount)
        assertEquals("zaid", analytics.topAnswerers[1].username)
        assertEquals(2, analytics.topAnswerers[1].correctCount)
        assertEquals("noor", analytics.topAnswerers[2].username)
        assertEquals("omar", analytics.topAnswerers[3].username)
        assertEquals("sara", analytics.topAnswerers[4].username)

        // Fastest 5 unique: zaid(350), sara(420), fatima(510), noor(600), omar(700)
        assertEquals(5, analytics.fastestAnswers.size)
        assertEquals("zaid", analytics.fastestAnswers[0].username)
        assertEquals(350L, analytics.fastestAnswers[0].deltaMs)
        assertEquals("السؤال 4", analytics.fastestAnswers[0].questionLabel)
        assertEquals("sara", analytics.fastestAnswers[1].username)
        assertEquals("fatima", analytics.fastestAnswers[2].username)
        assertEquals("noor", analytics.fastestAnswers[3].username)
        assertEquals("omar", analytics.fastestAnswers[4].username)
    }

    @Test
    fun compute_mergesAtPrefixAndPlainUsernamesIntoOneEntry() {
        val rounds = listOf(
            makeRound("r1", "السؤال 1", listOf("@ali_iq" to 500L)),
            makeRound("r2", "السؤال 2", listOf("ali_iq" to 300L, "@@noor" to 400L))
        )
        val analytics = RoundAnalytics.compute(rounds, limit = 5)
        val ali = analytics.topAnswerers.firstOrNull { it.username.equals("ali_iq", ignoreCase = true) }
        assertTrue(ali != null)
        assertEquals(2, ali?.correctCount)
        assertEquals(300L, ali?.bestDeltaMs)
        assertEquals("ali_iq", analytics.fastestAnswers[0].username)
        assertEquals(1, analytics.fastestAnswers.count { it.username.equals("ali_iq", ignoreCase = true) })
        assertTrue(analytics.topAnswerers.none { it.username.startsWith("@") })
    }
}
