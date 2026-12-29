package com.example

import com.example.data.model.LiveComment
import com.example.data.model.RoundMode
import com.example.domain.IngressFrame
import com.example.domain.IngressSource
import com.example.domain.RoundEventInbox
import com.example.domain.LiveMatchEngine
import org.junit.Assert.*
import org.junit.Test

class RoundEventInboxTest {
    private val live = IngressSource(1, RoundMode.LIVE)
    private fun event(seq: Long, time: Long, id: String = "user$seq", eventId: String = "event$seq") =
        LiveComment(id, id, id, "", "answer", time, 0L, seq, eventId)

    @Test fun closesOnlyAfterOutstandingFrameAndAllAcceptedEventsAreProcessed() {
        val q = RoundEventInbox(2)
        q.reset(1, live, 100, true)
        assertNull(q.begin(live,99))
        assertNull(q.begin(IngressSource(2,RoundMode.SIMULATION),100))
        val ticket=q.begin(live,100)!!
        q.close()
        assertNull(q.begin(live,101))
        assertFalse(q.isDrained())
        q.complete(ticket,IngressFrame(listOf(event(1,100),event(2,100)),2))
        assertEquals(1L,q.poll()!!.sequenceNumber)
        q.processed()
        assertFalse(q.isDrained())
        assertEquals(2L,q.poll()!!.sequenceNumber)
        q.processed()
        assertTrue(q.isDrained())
    }

    @Test fun overflowAndMissingSourceFailClosedAndStaleFramesNeverEnterNewRound() {
        val q=RoundEventInbox(1)
        q.reset(1,live,100,true)
        val stale=q.begin(live,100)!!
        q.reset(2,live,101,true)
        q.complete(stale,IngressFrame(listOf(event(1,100)),1))
        assertEquals(0L,q.stats().accepted)
        val a=q.begin(live,101)!!
        q.complete(a,IngressFrame(listOf(event(2,101),event(3,101)),2))
        assertNotNull(q.invalidReason)
        assertTrue(q.stats().overload)
        assertEquals(2L,q.stats().dropped)
        assertNull(q.poll())
        q.reset(3,live,102,true)
        q.sourceLost(live)
        assertTrue(q.stats().unknownLoss)
        assertNotNull(q.invalidReason)
    }

    @Test fun pausedAdmissionsAndDuplicatesCannotChangeRanks() {
        val q=RoundEventInbox()
        val engine=LiveMatchEngine()
        q.reset(engine.startRound(listOf("answer"),true,100),live,100,true)
        assertNull(engine.processComment(event(0,99)))
        val ticket=q.begin(live,100)!!
        q.complete(ticket,IngressFrame(listOf(event(1,100,"first"),event(2,100,"first"),event(3,100,"second","event1")),3))
        q.pause()
        assertNull(q.begin(live,101))
        assertTrue(q.resume(live,102))
        assertNull(q.begin(live,101))
        val resumed=q.begin(live,102)!!
        q.complete(resumed,IngressFrame(listOf(event(4,102,"third")),1))
        while(true) { val next=q.poll()?:break; engine.processComment(next);q.processed() }
        assertEquals(listOf("first","third"),engine.getCurrentWinners().map{it.userId})
        assertEquals(2,engine.getSnapshot().uniqueParticipants)
    }
}
