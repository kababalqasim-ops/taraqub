package com.example

import com.example.data.live.GatewayEvent
import com.example.data.live.ReconnectBackoff
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.MatchedWinner
import com.example.ui.state.LiveBoardState
import com.example.ui.state.applyGatewayEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokLiveConnectionStabilityTest {

    private val sampleWinner = MatchedWinner(
        rank = 1,
        userId = "u_1",
        uniqueUsername = "ali_iq",
        displayName = "علي البغدادي",
        avatarUrl = "",
        commentText = "بغداد",
        matchedWord = "بغداد",
        arrivedEpochMs = 1_000L,
        deltaFromStartMs = 450L,
        deltaFromFirstMs = 0L
    )

    @Test
    fun reconnectBackoff_progressesExponentiallyAndCapsAt15Seconds() {
        assertEquals(1_000L, ReconnectBackoff.nextDelayMs(0))
        assertEquals(1_000L, ReconnectBackoff.nextDelayMs(1))
        assertEquals(2_000L, ReconnectBackoff.nextDelayMs(2))
        assertEquals(4_000L, ReconnectBackoff.nextDelayMs(3))
        assertEquals(8_000L, ReconnectBackoff.nextDelayMs(4))
        assertEquals(15_000L, ReconnectBackoff.nextDelayMs(5))
        assertEquals(15_000L, ReconnectBackoff.nextDelayMs(20))
    }

    @Test
    fun applyGatewayEvent_reconnectingPreservesRoundAndWinners() {
        val activeState = LiveBoardState(
            connectionStatus = LiveConnectionStatus.CONNECTED_LIVE,
            connectedUsername = "rabieealiraqi",
            roundRunning = true,
            winners = listOf(sampleWinner),
            processedCommentsCount = 128,
            commentsPerSecond = 14,
            activeRelayLabel = "خادم سريع 1",
            activeRelayLatencyMs = 85L
        )

        val updated = applyGatewayEvent(
            state = activeState,
            event = GatewayEvent.Reconnecting(
                attempt = 2,
                nextRetrySeconds = 2,
                message = "انقطع الاتصال مؤقتاً — إعادة الربط تلقائياً بعد 2ث"
            ),
            userInitiatedDisconnect = false
        )

        assertEquals(LiveConnectionStatus.CONNECTING, updated.connectionStatus)
        assertTrue(updated.isReconnecting)
        assertEquals(2, updated.reconnectAttempt)
        assertTrue(updated.roundRunning)
        assertEquals(listOf(sampleWinner), updated.winners)
        assertEquals(128, updated.processedCommentsCount)
        assertEquals(0, updated.commentsPerSecond)
    }

    @Test
    fun applyGatewayEvent_connectedAfterReconnectRestoresLiveAndKeepsWinners() {
        val reconnectingState = LiveBoardState(
            connectionStatus = LiveConnectionStatus.CONNECTING,
            connectedUsername = "rabieealiraqi",
            roundRunning = true,
            winners = listOf(sampleWinner),
            processedCommentsCount = 90,
            isReconnecting = true,
            reconnectAttempt = 3,
            connectionError = "إعادة الربط..."
        )

        val restored = applyGatewayEvent(
            state = reconnectingState,
            event = GatewayEvent.ConnectedLive(
                username = "rabieealiraqi",
                usingCustomRelay = false,
                latencyMs = 64L,
                relayLabel = "خادم سريع 2"
            ),
            userInitiatedDisconnect = false
        )

        assertEquals(LiveConnectionStatus.CONNECTED_LIVE, restored.connectionStatus)
        assertFalse(restored.isReconnecting)
        assertEquals(0, restored.reconnectAttempt)
        assertNull(restored.connectionError)
        assertEquals("خادم سريع 2", restored.activeRelayLabel)
        assertEquals(64L, restored.activeRelayLatencyMs)
        assertTrue(restored.roundRunning)
        assertEquals(listOf(sampleWinner), restored.winners)
    }

    @Test
    fun applyGatewayEvent_unexpectedDisconnectKeepsRoundRunningWhileUserDisconnectStopsIt() {
        val activeState = LiveBoardState(
            connectionStatus = LiveConnectionStatus.CONNECTED_LIVE,
            roundRunning = true,
            winners = listOf(sampleWinner)
        )

        val unexpected = applyGatewayEvent(
            state = activeState,
            event = GatewayEvent.Disconnected,
            userInitiatedDisconnect = false
        )
        assertEquals(LiveConnectionStatus.DISCONNECTED, unexpected.connectionStatus)
        assertTrue(unexpected.roundRunning)
        assertEquals(listOf(sampleWinner), unexpected.winners)

        val explicit = applyGatewayEvent(
            state = activeState,
            event = GatewayEvent.Disconnected,
            userInitiatedDisconnect = true
        )
        assertEquals(LiveConnectionStatus.DISCONNECTED, explicit.connectionStatus)
        assertFalse(explicit.roundRunning)
        assertEquals(listOf(sampleWinner), explicit.winners)
    }

    @Test
    fun applyGatewayEvent_errorPreservesWinnersAndRoundState() {
        val activeState = LiveBoardState(
            connectionStatus = LiveConnectionStatus.CONNECTED_LIVE,
            roundRunning = true,
            winners = listOf(sampleWinner)
        )

        val errored = applyGatewayEvent(
            state = activeState,
            event = GatewayEvent.Error("تعذّر قبول المفتاح"),
            userInitiatedDisconnect = false
        )

        assertEquals(LiveConnectionStatus.ERROR, errored.connectionStatus)
        assertEquals("تعذّر قبول المفتاح", errored.connectionError)
        assertTrue(errored.roundRunning)
        assertEquals(listOf(sampleWinner), errored.winners)
        assertFalse(errored.isReconnecting)
    }
}
