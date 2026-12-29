package com.example.domain

import com.example.data.model.LiveComment
import com.example.data.model.MatchedWinner

/**
 * Immutable atomic snapshot of the engine's current round state.
 */
data class MatchSnapshot(
    val generation: Long,
    val itemId: String?,
    val itemInstanceId: String? = null,
    val hasActiveTargets: Boolean,
    val winners: List<MatchedWinner>,
    val processedCommentsCount: Int,
    val winnerLimit: Int = LiveMatchEngine.DEFAULT_MAX_WINNERS_PER_ROUND,
    val winnerLimitReached: Boolean = false
)

/**
 * Atomic result produced when evaluating a single comment.
 * Carries the round generation, active itemId, and itemInstanceId so stale async flushes
 * can never bleed into a newer question or overwrite a reset/replaced slot round.
 */
data class ProcessCommentResult(
    val generation: Long,
    val itemId: String?,
    val itemInstanceId: String? = null,
    val matchedWinner: MatchedWinner?,
    val winnersSnapshot: List<MatchedWinner>?,
    val processedCommentsCount: Int,
    val winnerLimitReached: Boolean = false
)

/**
 * Thread-safe high-throughput matcher engineered for live comment storms.
 *
 * All reads and mutations of round targets, seenUsers, winners, counters,
 * active itemId, and roundGeneration are guarded by a single private monitor lock
 * so control commands (Main thread) and comment evaluation (Dispatchers.Default)
 * can never observe partial state, drop commands, duplicate winners, or crash.
 */
class LiveMatchEngine(
    private val maxTrackedUsers: Int = DEFAULT_MAX_TRACKED_USERS,
    private val maxWinnersPerRound: Int = DEFAULT_MAX_WINNERS_PER_ROUND
) {

    private val lock = Any()

    private var roundGeneration: Long = 0L
    private var activeItemId: String? = null
    private var activeItemInstanceId: String? = null
    private var roundStartNano: Long = 0L
    private var firstWinnerNano: Long? = null
    private var activeRawAnswers: List<String> = emptyList()
    private var activeNormalizedTargets: List<Pair<String, String>> = emptyList()
    private val exactTargetMap = HashMap<String, String>(16)
    private var activeMatchingOptions: ArabicMatchingOptions = ArabicMatchingOptions.DEFAULT_SMART
    private var enforceStartTimestamp: Boolean = false
    private var activeWinnerLimit: Int = maxWinnersPerRound.coerceAtLeast(1)

    private val seenUsers = HashSet<String>(512)
    private val seenUserIds = HashSet<String>(512)
    private val winners = ArrayList<MatchedWinner>(64)
    private var totalCommentsProcessed: Int = 0

    fun startRound(
        rawAnswers: List<String>,
        smartArabicMatch: Boolean,
        startNano: Long = System.nanoTime()
    ): Long = startRound(
        itemId = null,
        itemInstanceId = null,
        rawAnswers = rawAnswers,
        smartArabicMatch = smartArabicMatch,
        startNano = startNano
    )

    fun startRound(
        itemId: String?,
        rawAnswers: List<String>,
        smartArabicMatch: Boolean,
        startNano: Long = System.nanoTime()
    ): Long = startRound(
        itemId = itemId,
        itemInstanceId = null,
        rawAnswers = rawAnswers,
        smartArabicMatch = smartArabicMatch,
        startNano = startNano
    )

    fun startRound(
        itemId: String?,
        itemInstanceId: String?,
        rawAnswers: List<String>,
        smartArabicMatch: Boolean,
        startNano: Long = System.nanoTime()
    ): Long = startRound(
        itemId = itemId,
        itemInstanceId = itemInstanceId,
        rawAnswers = rawAnswers,
        matchingOptions = if (smartArabicMatch) ArabicMatchingOptions.DEFAULT_SMART else ArabicMatchingOptions.EXACT,
        startNano = startNano,
        enforceStartTimestamp = false
    )

    fun startRound(
        itemId: String?,
        itemInstanceId: String?,
        rawAnswers: List<String>,
        matchingOptions: ArabicMatchingOptions,
        startNano: Long = System.nanoTime(),
        enforceStartTimestamp: Boolean = false,
        winnerLimit: Int = maxWinnersPerRound
    ): Long = synchronized(lock) {
        roundGeneration++
        activeItemId = itemId
        activeItemInstanceId = itemInstanceId?.trim()
        roundStartNano = startNano
        firstWinnerNano = null
        activeMatchingOptions = matchingOptions
        this.enforceStartTimestamp = enforceStartTimestamp
        activeWinnerLimit = winnerLimit.coerceIn(1, maxWinnersPerRound.coerceAtLeast(1))
        activeRawAnswers = rawAnswers.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        exactTargetMap.clear()
        activeNormalizedTargets = activeRawAnswers.mapNotNull { raw ->
            val norm = ArabicNormalizer.normalize(raw, activeMatchingOptions)
            if (norm.isEmpty()) {
                null
            } else {
                exactTargetMap.putIfAbsent(norm, raw)
                raw to norm
            }
        }
        seenUsers.clear()
        seenUserIds.clear()
        winners.clear()
        totalCommentsProcessed = 0
        roundGeneration
    }

    fun clearRound(): Long = synchronized(lock) {
        roundGeneration++
        activeItemId = null
        activeItemInstanceId = null
        activeRawAnswers = emptyList()
        activeNormalizedTargets = emptyList()
        exactTargetMap.clear()
        seenUsers.clear()
        seenUserIds.clear()
        winners.clear()
        firstWinnerNano = null
        enforceStartTimestamp = false
        activeWinnerLimit = maxWinnersPerRound.coerceAtLeast(1)
        totalCommentsProcessed = 0
        roundGeneration
    }

    fun hasActiveTargets(): Boolean = synchronized(lock) {
        activeNormalizedTargets.isNotEmpty()
    }

    fun hasActiveRoundFor(itemId: String?): Boolean = synchronized(lock) {
        itemId != null && activeItemId == itemId && activeNormalizedTargets.isNotEmpty()
    }

    fun hasActiveRoundFor(itemId: String?, itemInstanceId: String?): Boolean = synchronized(lock) {
        itemId != null &&
            activeItemId == itemId &&
            (activeItemInstanceId ?: "") == (itemInstanceId?.trim() ?: "") &&
            activeNormalizedTargets.isNotEmpty()
    }

    fun getCurrentGeneration(): Long = synchronized(lock) {
        roundGeneration
    }

    fun getActiveItemId(): String? = synchronized(lock) {
        activeItemId
    }

    fun getActiveItemInstanceId(): String? = synchronized(lock) {
        activeItemInstanceId
    }

    fun getCurrentWinners(): List<MatchedWinner> = synchronized(lock) {
        winners.toList()
    }

    fun getTotalCommentsProcessed(): Int = synchronized(lock) {
        totalCommentsProcessed
    }

    fun getSnapshot(): MatchSnapshot = synchronized(lock) {
        MatchSnapshot(
            generation = roundGeneration,
            itemId = activeItemId,
            itemInstanceId = activeItemInstanceId,
            hasActiveTargets = activeNormalizedTargets.isNotEmpty(),
            winners = winners.toList(),
            processedCommentsCount = totalCommentsProcessed,
            winnerLimit = activeWinnerLimit,
            winnerLimitReached = winners.size >= activeWinnerLimit
        )
    }

    /**
     * Evaluates a single comment in deterministic lock-acquisition order.
     * Returns the newly recorded [MatchedWinner] if matched and unique for this round.
     */
    fun processComment(comment: LiveComment): MatchedWinner? =
        processCommentWithSnapshot(comment).matchedWinner

    /**
     * Atomically evaluates a comment and returns the authoritative round generation,
     * itemId, processed counter, and (only when a new winner matches) an immutable winners snapshot.
     */
    fun processCommentWithSnapshot(comment: LiveComment): ProcessCommentResult = synchronized(lock) {
        if (activeNormalizedTargets.isEmpty()) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed
            )
        }

        if (enforceStartTimestamp && comment.arrivedNano < roundStartNano) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed
            )
        }

        totalCommentsProcessed++
        if (winners.size >= activeWinnerLimit) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed,
                winnerLimitReached = true
            )
        }

        val normalizedHandle = comment.uniqueUsername.trim().trimStart('@').trim().lowercase()
        val normalizedUserId = comment.userId.trim().lowercase()
        val userKey = normalizedHandle.ifBlank { normalizedUserId }
        val trackUserId = normalizedUserId.isNotEmpty() && normalizedUserId != "viewer"
        if (userKey.isBlank() || seenUsers.contains(userKey) || (trackUserId && seenUserIds.contains(normalizedUserId))) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed,
                winnerLimitReached = winners.size >= activeWinnerLimit
            )
        }

        val normalizedComment = ArabicNormalizer.normalize(comment.text, activeMatchingOptions)
        if (normalizedComment.isEmpty()) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed
            )
        }

        // O(1) exact match fast-path (covers ~85% of fast competitive answers)
        var matchedRaw: String? = exactTargetMap[normalizedComment]

        // Zero-allocation word-boundary scan fallback for answers inside short sentences
        if (matchedRaw == null) {
            for (i in activeNormalizedTargets.indices) {
                val (raw, targetNorm) = activeNormalizedTargets[i]
                if (ArabicNormalizer.containsWholePhrase(normalizedComment, targetNorm)) {
                    matchedRaw = raw
                    break
                }
            }
        }

        if (matchedRaw == null) {
            return ProcessCommentResult(
                generation = roundGeneration,
                itemId = activeItemId,
                itemInstanceId = activeItemInstanceId,
                matchedWinner = null,
                winnersSnapshot = null,
                processedCommentsCount = totalCommentsProcessed
            )
        }

        if (seenUsers.size < maxTrackedUsers) {
            seenUsers.add(userKey)
        }
        if (trackUserId && seenUserIds.size < maxTrackedUsers) {
            seenUserIds.add(normalizedUserId)
        }
        val firstNano = firstWinnerNano ?: comment.arrivedNano.also { firstWinnerNano = it }
        val deltaFromStartMs = ((comment.arrivedNano - roundStartNano).coerceAtLeast(0L)) / 1_000_000L
        val deltaFromFirstMs = ((comment.arrivedNano - firstNano).coerceAtLeast(0L)) / 1_000_000L

        val safeDisplay = ArabicNormalizer.sanitizeDisplayText(
            comment.displayName.ifBlank { comment.uniqueUsername },
            48
        ).ifBlank { "متابع" }
        val safeText = ArabicNormalizer.sanitizeDisplayText(
            comment.text,
            ArabicNormalizer.MAX_WINNER_COMMENT_CODE_POINTS
        )
        val safeUsername = ArabicNormalizer.sanitizeDisplayText(
            comment.uniqueUsername.ifBlank { comment.userId },
            ArabicNormalizer.MAX_WINNER_USERNAME_CODE_POINTS
        ).ifBlank { "viewer" }

        val winner = MatchedWinner(
            rank = winners.size + 1,
            userId = comment.userId,
            uniqueUsername = safeUsername,
            displayName = safeDisplay,
            avatarUrl = comment.avatarUrl,
            commentText = safeText,
            matchedWord = matchedRaw,
            arrivedEpochMs = comment.arrivedEpochMs,
            deltaFromStartMs = deltaFromStartMs,
            deltaFromFirstMs = deltaFromFirstMs
        )
        winners.add(winner)
        ProcessCommentResult(
            generation = roundGeneration,
            itemId = activeItemId,
            itemInstanceId = activeItemInstanceId,
            matchedWinner = winner,
            winnersSnapshot = winners.toList(),
            processedCommentsCount = totalCommentsProcessed,
            winnerLimitReached = winners.size >= activeWinnerLimit
        )
    }

    companion object {
        const val DEFAULT_MAX_TRACKED_USERS = 50_000
        const val DEFAULT_MAX_WINNERS_PER_ROUND = 200
    }
}
