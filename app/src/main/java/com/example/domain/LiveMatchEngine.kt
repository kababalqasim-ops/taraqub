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
    val uniqueParticipants: Int = 0,
    val duplicateComments: Int = 0,
    val lateComments: Int = 0,
    val correctComments: Int = 0,
    val integrityLost: Boolean = false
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
    val processedCommentsCount: Int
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
    private var smartArabic: Boolean = true
    private var wholeMessageOnly = false
    private var equivalentDigits = true
    private var equivalentCommas = false
    private var roundWinnerLimit = maxWinnersPerRound

    private val seenUsers = HashSet<String>(512)
    private val participants = HashSet<String>(512)
    private val eventIds = HashSet<String>(512)
    private val stableAliases = HashMap<String, String>(512)
    private val handleAliases = HashMap<String, String>(512)
    private val handleOwners = HashMap<String, String>(512)
    private var duplicateComments = 0
    private var lateComments = 0
    private var correctComments = 0
    private var integrityLost = false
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
        startNano: Long = System.nanoTime(),
        wholeMessageOnly: Boolean = false,
        winnerLimit: Int = maxWinnersPerRound,
        equivalentDigits: Boolean = smartArabicMatch,
        equivalentCommas: Boolean = smartArabicMatch
    ): Long = synchronized(lock) {
        roundGeneration++
        activeItemId = itemId
        activeItemInstanceId = itemInstanceId?.trim()
        roundStartNano = startNano
        firstWinnerNano = null
        smartArabic = smartArabicMatch
        this.wholeMessageOnly = wholeMessageOnly
        this.equivalentDigits = equivalentDigits
        this.equivalentCommas = equivalentCommas
        roundWinnerLimit = winnerLimit.coerceIn(1, maxWinnersPerRound)
        activeRawAnswers = rawAnswers.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        exactTargetMap.clear()
        activeNormalizedTargets = activeRawAnswers.mapNotNull { raw ->
            val norm = if (wholeMessageOnly) ArabicNormalizer.answerKey(raw, smartArabic, equivalentDigits, equivalentCommas) else ArabicNormalizer.normalize(raw, smartArabic)
            if (norm.isEmpty()) {
                null
            } else {
                exactTargetMap.putIfAbsent(norm, raw)
                raw to norm
            }
        }
        seenUsers.clear()
        participants.clear()
        eventIds.clear(); stableAliases.clear(); handleAliases.clear(); handleOwners.clear()
        duplicateComments = 0
        lateComments = 0
        correctComments = 0
        integrityLost = false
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
        participants.clear()
        eventIds.clear(); stableAliases.clear(); handleAliases.clear(); handleOwners.clear()
        duplicateComments = 0
        lateComments = 0
        correctComments = 0
        integrityLost = false
        winners.clear()
        firstWinnerNano = null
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

    fun isIntegrityLost(): Boolean = synchronized(lock) { integrityLost }

    fun getSnapshot(): MatchSnapshot = synchronized(lock) {
        MatchSnapshot(
            generation = roundGeneration,
            itemId = activeItemId,
            itemInstanceId = activeItemInstanceId,
            hasActiveTargets = activeNormalizedTargets.isNotEmpty(),
            winners = winners.toList(),
            processedCommentsCount = totalCommentsProcessed,
            uniqueParticipants = participants.size, duplicateComments = duplicateComments,
            lateComments = lateComments, correctComments = correctComments, integrityLost = integrityLost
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

        fun noWinner(): ProcessCommentResult = ProcessCommentResult(roundGeneration, activeItemId, activeItemInstanceId,
            null, null, totalCommentsProcessed)
        totalCommentsProcessed++
        if (comment.arrivedNano < roundStartNano) { lateComments++; return noWinner() }
        val eventId = comment.providerEventId
        if (!eventId.isNullOrBlank()) {
            if (eventId in eventIds) { duplicateComments++; return noWinner() }
            if (eventIds.size >= maxTrackedUsers) { integrityLost = true; return noWinner() }
            eventIds.add(eventId)
        }
        val userKey = resolveIdentity(comment) ?: return noWinner()
        if (userKey !in participants) {
            if (participants.size >= maxTrackedUsers) { integrityLost = true; return noWinner() }
            participants.add(userKey)
        }
        // Only one rank per original identity; evaluate other commenters even after winner cap.
        if (userKey in seenUsers) { duplicateComments++; return noWinner() }

        val normalizedComment = if (wholeMessageOnly) ArabicNormalizer.answerKey(comment.text, smartArabic, equivalentDigits, equivalentCommas) else ArabicNormalizer.normalize(comment.text, smartArabic)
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
        if (matchedRaw == null && !wholeMessageOnly) {
            for (i in activeNormalizedTargets.indices) {
                val (raw, targetNorm) = activeNormalizedTargets[i]
                if (containsWholePhrase(normalizedComment, targetNorm)) {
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

        correctComments++
        seenUsers.add(userKey)
        if (winners.size >= roundWinnerLimit) return noWinner()
        val firstNano = firstWinnerNano ?: comment.arrivedNano.also { firstWinnerNano = it }
        val deltaFromStartMs = (comment.arrivedNano - roundStartNano) / 1_000_000L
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
            processedCommentsCount = totalCommentsProcessed
        )
    }

    // A relay may sometimes omit a stable ID. Link that handle to its already observed
    // identity. If two distinct stable IDs claim the same handle (or a late alias would
    // merge separate participants), invalidate rather than guessing at fairness.
    private fun resolveIdentity(comment: LiveComment): String? {
        val handle = comment.uniqueUsername.trim().lowercase()
        val stable = comment.userId.takeIf { it.isNotBlank() && !it.startsWith("handle:") }
        if (handle.isBlank() && stable == null) return null
        val byHandle = handleAliases[handle]
        val byStable = stable?.let(stableAliases::get)
        val owner = handleOwners[handle]
        if ((stable != null && owner != null && stable != owner) ||
            (byStable != null && byHandle != null && byStable != byHandle)) {
            integrityLost = true
            return null
        }
        val key = byStable ?: byHandle ?: stable?.let { "id:$it" } ?: "handle:$handle"
        if ((stable != null && byStable == null && stableAliases.size >= maxTrackedUsers) ||
            (handle.isNotBlank() && byHandle == null && handleAliases.size >= maxTrackedUsers)) {
            integrityLost = true
            return null
        }
        if (stable != null) stableAliases[stable] = key
        if (handle.isNotBlank()) {
            handleAliases[handle] = key
            if (stable != null) handleOwners[handle] = stable
        }
        return key
    }

    private fun containsWholePhrase(haystack: String, needle: String): Boolean {
        if (needle.length > haystack.length) return false
        var startIdx = 0
        while (startIdx <= haystack.length - needle.length) {
            val idx = haystack.indexOf(needle, startIdx)
            if (idx < 0) return false
            val validStart = idx == 0 || haystack[idx - 1] == ' '
            val endIdx = idx + needle.length
            val validEnd = endIdx == haystack.length || haystack[endIdx] == ' '
            if (validStart && validEnd) return true
            startIdx = idx + 1
        }
        return false
    }

    companion object {
        const val DEFAULT_MAX_TRACKED_USERS = 50_000
        const val DEFAULT_MAX_WINNERS_PER_ROUND = 200
    }
}
