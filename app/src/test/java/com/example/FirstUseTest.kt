package com.example

import com.example.data.live.CompetitionIngressSink
import com.example.data.live.DefaultTikTokLiveGateway
import com.example.data.model.*
import com.example.domain.*
import com.example.ui.screens.buildAudiencePresentation
import com.example.ui.state.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class FirstUseTest {
    @Test fun newAccountCanRunSampleWithoutFirestoreOrLiveStream() = runBlocking {
        val gateway = DefaultTikTokLiveGateway()
        val engine = LiveMatchEngine()
        val inbox = RoundEventInbox()
        val result = CompletableDeferred<MatchedWinner>()
        try {
            gateway.setCompetitionSink(object : CompetitionIngressSink {
                override fun begin(source: IngressSource, receivedNano: Long) = inbox.begin(source, receivedNano)
                override fun complete(ticket: IngressTicket, frame: IngressFrame) {
                    inbox.complete(ticket, frame)
                    while (true) {
                        val c = inbox.poll() ?: break
                        engine.processComment(c)?.let { result.complete(it) }
                        inbox.processed()
                    }
                }
                override fun sourceLost(source: IngressSource) = inbox.sourceLost(source)
            })
            gateway.startSimulation("local", { practiceQuestion.answers }, this, false)
            val source = requireNotNull(gateway.currentIngressSource())
            assertEquals(RoundMode.SIMULATION, source.mode)
            val start = System.nanoTime()
            inbox.reset(engine.startRound(practiceQuestion.answers, true, start), source, start, true)
            val first = withTimeout(6000) { result.await() }
            assertEquals(1, first.rank)
            val state = LiveBoardState(localPractice=true, activeQueueItemId=practiceQuestion.id,
                activeQueueItemInstanceId=practiceQuestion.itemInstanceId, roundStarted=true, roundRunning=true,
                resultRoundMode=source.mode, winners=listOf(first))
            val public = buildAudiencePresentation(state,listOf(practiceQuestion),UserProfile())
            assertTrue(public.simulation)
            assertFalse(public.invalid)
            assertEquals(1, public.winners.size)
            assertFalse(public.toString().contains(practiceQuestion.answers.single()))
            inbox.close()
        } finally { gateway.release() }
    }
}
