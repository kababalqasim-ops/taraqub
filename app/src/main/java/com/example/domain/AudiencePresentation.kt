package com.example.domain

import com.example.data.model.LiveConnectionStatus
import com.example.data.model.QueueItem
import com.example.data.model.QueueItemStatus
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.ui.state.LiveBoardState

/**
 * Public viewer-safe winner projection. Strictly excludes answer text, user email,
 * raw comment text, relay URLs, and API credentials.
 */
data class PublicWinnerItem(
    val rank: Int,
    val displayName: String,
    val avatarUrl: String,
    val deltaFromStartMs: Long
)

/**
 * Complete public-stage snapshot passed to BroadcastAudienceScreen.
 */
data class AudiencePresentation(
    val brandName: String,
    val logoPath: String,
    val backgroundPath: String,
    val backgroundDim: Float,
    val roundLabel: String,
    val roundCounter: String,
    val statusLabel: String,
    val isSimulation: Boolean,
    val isSaving: Boolean,
    val isRunning: Boolean,
    val roundStarted: Boolean,
    val winnerLimitReached: Boolean,
    val winnerLimit: Int,
    val effectiveMode: WinnerDisplayMode,
    val winners: List<PublicWinnerItem>,
    val canStart: Boolean,
    val canFinish: Boolean,
    val canNext: Boolean
)

/**
 * Pure projection helper guaranteeing strict information boundary between
 * creator workspace and public broadcast audience display.
 */
fun buildAudiencePresentation(
    state: LiveBoardState,
    queue: List<QueueItem>,
    profile: UserProfile,
    backgroundPath: String,
    backgroundDim: Float
): AudiencePresentation {
    val activeItem = if (queue.isEmpty()) {
        null
    } else {
        val activeId = state.activeQueueItemId
        val activeInstance = state.activeQueueItemInstanceId?.trim().orEmpty()
        if (activeId != null) {
            queue.firstOrNull { it.id == activeId && it.itemInstanceId.trim() == activeInstance }
        } else {
            queue[state.activeQueueIndex.coerceIn(0, queue.lastIndex)]
        }
    }
    val idx = activeItem?.let { item ->
        queue.indexOfFirst { it.id == item.id && it.itemInstanceId == item.itemInstanceId }
    } ?: -1

    val isConnected = state.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE ||
        state.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION
    val isSim = if (state.roundStarted) {
        state.currentMode == RoundMode.SIMULATION
    } else {
        state.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION
    }

    val statusLabel = when {
        state.isSavingRound -> "النتائج قيد الحفظ"
        state.roundRunning -> "الجولة جارية الآن"
        state.roundStarted -> "الجولة متوقفة مؤقتاً"
        state.connectionStatus == LiveConnectionStatus.CONNECTING -> "في انتظار الاتصال"
        else -> "في انتظار بدء الجولة"
    }

    val effectiveMode = if (state.winnerDisplayMode == WinnerDisplayMode.AUTO_SIZE) {
        when (state.winners.size) {
            0, 1 -> WinnerDisplayMode.CHAMPION
            2, 3 -> WinnerDisplayMode.PYRAMID
            in 4..8 -> WinnerDisplayMode.GRID
            else -> WinnerDisplayMode.SEQUENCE
        }
    } else {
        state.winnerDisplayMode
    }

    val safeWinners = if (!state.roundStarted) {
        emptyList()
    } else {
        state.winners.map { w ->
            PublicWinnerItem(
                rank = w.rank,
                displayName = ArabicNormalizer.sanitizeDisplayText(w.displayName.ifBlank { "مشارك" }, 48)
                    .ifBlank { "مشارك" },
                avatarUrl = if (profile.showAvatars && w.avatarUrl.startsWith("https://") && ArabicNormalizer.isValidHttpsUrl(w.avatarUrl)) {
                    w.avatarUrl
                } else {
                    ""
                },
                deltaFromStartMs = w.deltaFromStartMs
            )
        }
    }

    val hasNextWaiting = idx >= 0 && queue.drop(idx + 1).any { it.parsedStatus != QueueItemStatus.COMPLETED }

    return AudiencePresentation(
        brandName = ArabicNormalizer.sanitizeDisplayText(state.streamBrandName, 36).ifBlank { "ترقّب" },
        logoPath = state.streamLogoPath,
        backgroundPath = backgroundPath,
        backgroundDim = backgroundDim.coerceIn(0.25f, 0.90f),
        roundLabel = if (idx >= 0) "الجولة ${idx + 1}" else "الجولة القادمة",
        roundCounter = if (idx >= 0) "${idx + 1} من ${queue.size}" else "",
        statusLabel = statusLabel,
        isSimulation = isSim,
        isSaving = state.isSavingRound,
        isRunning = state.roundRunning,
        roundStarted = state.roundStarted,
        winnerLimitReached = state.roundWinnerLimitReached,
        winnerLimit = state.roundWinnerLimit,
        effectiveMode = effectiveMode,
        winners = safeWinners,
        canStart = !state.roundRunning && !state.isSavingRound && activeItem != null && isConnected,
        canFinish = state.roundStarted && !state.isSavingRound && activeItem != null,
        canNext = !state.isSavingRound && hasNextWaiting
    )
}
