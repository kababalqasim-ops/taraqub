package com.example.ui.screens

import com.example.data.model.LiveConnectionStatus
import com.example.data.model.QueueItem
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.domain.ArabicNormalizer
import com.example.ui.state.LiveBoardState
import com.example.ui.state.resolveActiveQuestionByVersion

/** Public-only projection. Never pass raw answer text, comment text, API keys,
 * relay diagnostics, account email or usernames to the presentation layout. */
internal data class AudienceWinner(
    val rank: Int,
    val name: String,
    val avatarUrl: String,
    val elapsedMs: Long
)
internal data class AudiencePresentation(
    val brand: String,
    val logoPath: String,
    val question: String,
    val questionCounter: String,
    val status: String,
    val simulation: Boolean,
    val invalid: Boolean,
    val pending: Boolean,
    val winners: List<AudienceWinner>,
    val layout: WinnerDisplayMode,
    val finished: Boolean = false,
    val canFinish: Boolean = false,
    val canNext: Boolean = false,
    val canStart: Boolean = false,
    val saving: Boolean = false
)
internal fun buildAudiencePresentation(
    state: LiveBoardState,
    queue: List<QueueItem>,
    profile: UserProfile
): AudiencePresentation {
    val item = resolveActiveQuestionByVersion(state, queue)
    val index = item?.let { active -> queue.indexOfFirst { it.id == active.id && it.itemInstanceId == active.itemInstanceId } } ?: -1
    val invalid = state.roundIntegrityError != null || ((state.roundStarted || state.roundFinished) && item == null)
    val pending = state.isSavingRound || state.roundPendingSave
    val simulation = if (state.roundStarted || state.roundFinished) {
        (state.resultRoundMode ?: state.currentMode) == RoundMode.SIMULATION
    } else state.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION
    val status = when {
        invalid -> "الجولة بحاجة إلى إعادة"
        pending -> "النتائج قيد التأكيد"
        state.roundFinished -> "النتائج النهائية"
        state.roundRunning -> "الجولة جارية"
        state.roundStarted -> "الجولة متوقفة مؤقتًا"
        state.connectionStatus == LiveConnectionStatus.CONNECTING -> "في انتظار الاتصال"
        else -> "في انتظار بدء الجولة"
    }
    return AudiencePresentation(
        brand = ArabicNormalizer.sanitizeDisplayText(state.streamBrandName, 36).ifBlank { "ترقّب" },
        logoPath = state.streamLogoPath,
        question = if (index >= 0) "الجولة ${index + 1}" else "الجولة القادمة",
        questionCounter = if (index >= 0) "${index + 1} من ${queue.size}" else "",
        status = status,
        simulation = simulation,
        invalid = invalid,
        pending = pending,
        winners = if (invalid || (!state.roundStarted && !state.roundFinished)) emptyList() else
            state.winners.map { winner ->
                AudienceWinner(winner.rank, winner.displayName.ifBlank { "مشارك" },
                    if (profile.showAvatars && ArabicNormalizer.isValidHttpsUrl(winner.avatarUrl)) winner.avatarUrl else "",
                    winner.deltaFromStartMs)
            },
        finished = state.roundFinished,
        canFinish = state.roundStarted && !state.roundFinished && !state.isSavingRound && !invalid,
        saving = state.isSavingRound,
        canStart = !invalid && !pending && !state.roundStarted && !state.roundFinished && item != null &&
            item.parsedStatus != com.example.data.model.QueueItemStatus.COMPLETED &&
            state.connectionStatus in setOf(LiveConnectionStatus.CONNECTED_LIVE, LiveConnectionStatus.CONNECTED_SIMULATION),
        canNext = state.roundFinished && !invalid && !pending && (state.localPractice ||
            (state.connectionStatus in setOf(LiveConnectionStatus.CONNECTED_LIVE, LiveConnectionStatus.CONNECTED_SIMULATION) &&
            queue.drop(index + 1).any { it.parsedStatus != com.example.data.model.QueueItemStatus.COMPLETED })),
        layout = when (state.winnerDisplayMode) {
            WinnerDisplayMode.AUTO_SIZE -> when (state.winners.size) {
                0, 1 -> WinnerDisplayMode.CHAMPION
                2, 3 -> WinnerDisplayMode.PYRAMID
                in 4..8 -> WinnerDisplayMode.GRID
                else -> WinnerDisplayMode.SEQUENCE
            }
            WinnerDisplayMode.AUTO_ROUND -> listOf(WinnerDisplayMode.PYRAMID, WinnerDisplayMode.GRID, WinnerDisplayMode.STRIP, WinnerDisplayMode.CHAMPION)[index.coerceAtLeast(0) % 4]
            else -> state.winnerDisplayMode
        }
    )
}

