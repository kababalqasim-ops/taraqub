package com.example.domain

import com.example.data.model.LiveComment
import com.example.data.model.RoundMode
import java.util.ArrayDeque

/** One connection generation and mode; IDs are never interpreted as provider timestamps. */
data class IngressSource(val connectionId: Long, val mode: RoundMode)

data class IngressFrame(val comments: List<LiveComment>, val observed: Int, val invalid: Int = 0,
                        val dropped: Int = 0, val unknownLoss: Boolean = false)

data class IngressTicket(val generation: Long, val source: IngressSource,
                                             val receivedNano: Long, internal val serial: Long)

data class RoundInboxStats(val received: Long = 0, val accepted: Long = 0, val invalid: Long = 0,
                          val late: Long = 0, val rejected: Long = 0, val processed: Long = 0,
                          val dropped: Long = 0, val unknownLoss: Boolean = false,
                          val peakBacklog: Int = 0, val overload: Boolean = false)

/** Single bounded FIFO for a competition round. A frame is admitted before JSON parsing.
 * Caller serializes polling+matching and final snapshot with round transitions.
 * On any gap/overflow, the round is permanently ineligible for finalization until reset.
 */
class RoundEventInbox(private val capacity: Int = 4096) {
    init { require(capacity > 0) }
    private val queue = ArrayDeque<LiveComment>()
    private var generation = Long.MIN_VALUE
    private var source: IngressSource? = null
    private var openedAt = Long.MAX_VALUE
    private var accepting = false
    private var closing = false
    private var serial = 0L
    private var pending: IngressTicket? = null
    private var lastSequence: Long? = null
    private var lastArrival: Long? = null
    private var counters = RoundInboxStats()
    @Volatile var invalidReason: String? = null
        private set

    @Synchronized fun reset(gen: Long, stream: IngressSource?, startNano: Long, open: Boolean) {
        generation = gen; source = stream; openedAt = startNano
        accepting = open && stream != null; closing = false; pending = null
        queue.clear(); counters = RoundInboxStats(); invalidReason = null; lastSequence = null; lastArrival = null
    }
    @Synchronized fun begin(stream: IngressSource, receivedNano: Long): IngressTicket? {
        if (stream != source || !accepting || closing || invalidReason != null) {
            counters = counters.copy(rejected = counters.rejected + 1)
            return null
        }
        if (receivedNano < openedAt) {
            counters = counters.copy(late = counters.late + 1)
            return null
        }
        if (pending != null) { invalidate("Concurrent frames: source order is uncertain", true); return null }
        return IngressTicket(generation, stream, receivedNano, ++serial).also { pending = it }
    }
    @Synchronized fun complete(ticket: IngressTicket, frame: IngressFrame) {
        if (pending != ticket || ticket.generation != generation || ticket.source != source) return
        pending = null
        counters = counters.copy(received = counters.received + frame.observed,
            invalid = counters.invalid + frame.invalid, dropped = counters.dropped + frame.dropped,
            unknownLoss = counters.unknownLoss || frame.unknownLoss)
        if (frame.unknownLoss || frame.dropped > 0) invalidate("Incomplete or oversized relay frame", frame.unknownLoss)
        if (invalidReason != null) { counters = counters.copy(dropped = counters.dropped + frame.comments.size); return }
        if (frame.comments.size > capacity - queue.size) {
            counters = counters.copy(dropped = counters.dropped + frame.comments.size, overload = true)
            invalidate("Comment capacity exceeded", false); return
        }
        // WS callback order, then array order; never sort by wall-clock or processing time.
        for (comment in frame.comments) {
            val previous = lastSequence
            if (comment.arrivedNano != ticket.receivedNano || (previous != null && comment.sequenceNumber <= previous) ||
                (lastArrival?.let { comment.arrivedNano < it } == true)) {
                invalidate("Non-monotonic local event sequence", true)
                counters = counters.copy(dropped = counters.dropped + frame.comments.size)
                return
            }
            lastSequence = comment.sequenceNumber
            lastArrival = comment.arrivedNano
        }
        for (comment in frame.comments) queue.addLast(comment)
        counters = counters.copy(accepted = counters.accepted + frame.comments.size,
            peakBacklog = maxOf(counters.peakBacklog, queue.size))
    }
    @Synchronized fun poll(): LiveComment? = if (invalidReason == null) queue.pollFirst() else null
    @Synchronized fun processed() { counters = counters.copy(processed = counters.processed + 1) }
    @Synchronized fun pause() { accepting = false }
    @Synchronized fun resume(stream: IngressSource?, now: Long): Boolean {
        if (stream == null || stream != source || closing || invalidReason != null) return false
        openedAt = now; accepting = true; return true
    }
    @Synchronized fun close() { accepting = false; closing = true }
    @Synchronized fun isDrained(): Boolean = pending == null && queue.isEmpty() && counters.accepted == counters.processed
    @Synchronized fun stats(): RoundInboxStats = counters
    @Synchronized fun sourceLost(stream: IngressSource) {
        if (source == stream && !closing) invalidate("Connection interrupted; replay not guaranteed", true)
    }
    @Synchronized fun matches(stream: IngressSource?): Boolean = stream != null && source == stream
    @Synchronized fun invalidate(reason: String, unknown: Boolean = false) {
        if (invalidReason == null) invalidReason = reason
        accepting = false
        counters = counters.copy(dropped = counters.dropped + queue.size,
            unknownLoss = counters.unknownLoss || unknown)
        queue.clear()
    }
}
