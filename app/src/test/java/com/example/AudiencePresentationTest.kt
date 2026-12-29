package com.example

import com.example.data.model.LiveConnectionStatus
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.ui.screens.buildAudiencePresentation
import com.example.ui.state.LiveBoardState
import org.junit.Assert.*
import org.junit.Test

class AudiencePresentationTest {
    private val item = QueueItem(id = "slot_0", itemInstanceId = "v1", promptLabel = "Question", answers = listOf("Question", "SECRET_ANSWER"))
    private val winner = MatchedWinner(1,"private-id","private-handle","Public Name","",
        "SECRET_COMMENT","SECRET_ANSWER",0,120,0)
    private val running = LiveBoardState(
        activeQueueItemId = item.id, activeQueueItemInstanceId = item.itemInstanceId,
        roundStarted = true, roundRunning = true, winners = listOf(winner),
        connectionStatus = LiveConnectionStatus.CONNECTED_LIVE, resultRoundMode = RoundMode.LIVE,
        bridgeApiKeySet = true, latestCommentPreview = "PRIVATE_PREVIEW", connectionError = "PRIVATE_ERROR"
    )

    @Test fun presentationOnlyContainsPublicFields() {
        val public = buildAudiencePresentation(running, listOf(item), UserProfile(email = "private@example.com"))
        assertEquals("الجولة 1", public.question)
        assertEquals("Public Name", public.winners.single().name)
        assertEquals(1, public.winners.single().rank)
        assertEquals(120L, public.winners.single().elapsedMs)
        val exported = public.toString()
        listOf("Question", "SECRET_ANSWER","SECRET_COMMENT","private-id","private-handle","PRIVATE_PREVIEW","PRIVATE_ERROR","private@example.com").forEach {
            assertFalse(exported.contains(it))
        }
    }

    @Test fun invalidAndStaleResultsAreNeverPresentedAsValid() {
        val invalid=buildAudiencePresentation(running.copy(roundIntegrityError = "internal error"), listOf(item), UserProfile())
        assertTrue(invalid.invalid)
        assertTrue(invalid.winners.isEmpty())
        assertFalse(invalid.status.contains("internal error"))
        val stale=buildAudiencePresentation(running.copy(activeQueueItemInstanceId = "v0"), listOf(item), UserProfile())
        assertTrue(stale.invalid)
        assertTrue(stale.winners.isEmpty())
        assertNotEquals("Question", stale.question)
    }

    @Test fun simulationStaysLabeledWhenConnectionModeChangesAndSaveIsPending() {
        val pending=buildAudiencePresentation(running.copy(resultRoundMode=RoundMode.SIMULATION, currentMode=RoundMode.LIVE,
            roundRunning=false, roundPendingSave=true, winnerDisplayMode=WinnerDisplayMode.GRID), listOf(item), UserProfile())
        assertTrue(pending.simulation)
        assertTrue(pending.pending)
        assertEquals(WinnerDisplayMode.GRID, pending.layout)
        assertEquals(1, pending.winners.size)
    }
}
