package com.example.domain

import com.example.data.model.RoundHistory

data class TopAnswererStat(
    val rank: Int,
    val username: String,
    val correctCount: Int,
    val bestDeltaMs: Long
)

data class FastestAnswerStat(
    val rank: Int,
    val username: String,
    val deltaMs: Long,
    val questionLabel: String
)

data class SessionAnalytics(
    val topAnswerers: List<TopAnswererStat> = emptyList(),
    val fastestAnswers: List<FastestAnswerStat> = emptyList()
) {
    val isEmpty: Boolean get() = topAnswerers.isEmpty() && fastestAnswers.isEmpty()
}

/**
 * Pure Kotlin analytics aggregator computing Top 5 most frequent winners
 * and Top 5 fastest unique participants across active round history.
 */
object RoundAnalytics {

    fun compute(rounds: List<RoundHistory>, limit: Int = 5): SessionAnalytics {
        if (rounds.isEmpty() || limit <= 0) return SessionAnalytics()

        val countByUser = HashMap<String, MutableAggregate>()
        val bestTimeByUser = HashMap<String, BestTimeEntry>()

        for (round in rounds) {
            val questionTitle = round.promptLabel.ifBlank { "سؤال" }
            val seenInRound = HashSet<String>()
            for (winner in round.parsedWinners()) {
                val rawName = winner.username.trim().trimStart('@').trim()
                if (rawName.isEmpty()) continue
                val key = rawName.lowercase()
                val safeDelta = winner.deltaMs.coerceAtLeast(0L)

                // Count at most once per question per participant
                if (seenInRound.add(key)) {
                    val agg = countByUser.getOrPut(key) {
                        MutableAggregate(displayUsername = rawName, count = 0, bestDeltaMs = safeDelta)
                    }
                    agg.count++
                    if (safeDelta < agg.bestDeltaMs) {
                        agg.bestDeltaMs = safeDelta
                    }
                }

                // Track each participant's single fastest answer overall
                val prevBest = bestTimeByUser[key]
                if (prevBest == null || safeDelta < prevBest.deltaMs) {
                    bestTimeByUser[key] = BestTimeEntry(
                        displayUsername = rawName,
                        deltaMs = safeDelta,
                        questionLabel = questionTitle
                    )
                }
            }
        }

        val topAnswerers = countByUser.values
            .sortedWith(
                compareByDescending<MutableAggregate> { it.count }
                    .thenBy { it.bestDeltaMs }
                    .thenBy { it.displayUsername.lowercase() }
            )
            .take(limit)
            .mapIndexed { idx, agg ->
                TopAnswererStat(
                    rank = idx + 1,
                    username = agg.displayUsername,
                    correctCount = agg.count,
                    bestDeltaMs = agg.bestDeltaMs
                )
            }

        val fastestAnswers = bestTimeByUser.values
            .sortedWith(
                compareBy<BestTimeEntry> { it.deltaMs }
                    .thenBy { it.displayUsername.lowercase() }
            )
            .take(limit)
            .mapIndexed { idx, entry ->
                FastestAnswerStat(
                    rank = idx + 1,
                    username = entry.displayUsername,
                    deltaMs = entry.deltaMs,
                    questionLabel = entry.questionLabel
                )
            }

        return SessionAnalytics(
            topAnswerers = topAnswerers,
            fastestAnswers = fastestAnswers
        )
    }

    private data class MutableAggregate(
        val displayUsername: String,
        var count: Int,
        var bestDeltaMs: Long
    )

    private data class BestTimeEntry(
        val displayUsername: String,
        val deltaMs: Long,
        val questionLabel: String
    )
}
