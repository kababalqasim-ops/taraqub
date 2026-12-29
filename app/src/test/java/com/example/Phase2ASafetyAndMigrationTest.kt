package com.example

import com.example.data.firestore.QueueSlotAllocator
import com.example.data.model.LiveComment
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.domain.LiveMatchEngine
import com.example.ui.state.LiveBoardState
import com.example.ui.state.QueueEngineAction
import com.example.ui.state.reconcileActiveQueueState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class Phase2ASafetyAndMigrationTest {

    private fun makeItem(
        id: String,
        order: Long,
        answer: String,
        instanceId: String
    ) = QueueItem(
        id = id,
        userId = "u1",
        orderIndex = order,
        promptLabel = "السؤال ${order + 1}",
        answers = listOf(answer),
        itemInstanceId = instanceId
    )

    private fun makeWinner(rank: Int, user: String) = MatchedWinner(
        rank = rank,
        userId = "id_$user",
        uniqueUsername = user,
        displayName = user,
        avatarUrl = "",
        commentText = "",
        matchedWord = "بغداد",
        arrivedEpochMs = 1_000L + rank,
        deltaFromStartMs = rank * 100L,
        deltaFromFirstMs = (rank - 1) * 100L
    )

    private fun makeComment(user: String, text: String, seq: Long) = LiveComment(
        userId = "id_$user",
        uniqueUsername = user,
        displayName = user,
        avatarUrl = "",
        text = text,
        arrivedNano = seq * 1_000_000L,
        arrivedEpochMs = 1_700_000_000_000L + seq,
        sequenceNumber = seq
    )

    // --- 1. Slot identity & replacement detection via itemInstanceId ---

    @Test
    fun reconcileQueue_sameSlotDifferentInstanceId_stopsRoundAndClearsWinners() {
        val original = makeItem("slot_0", 0, "بغداد", "inst_old_001")
        val state = LiveBoardState(
            activeQueueItemId = "slot_0",
            activeQueueItemInstanceId = "inst_old_001",
            activeQueueIndex = 0,
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "ali"), makeWinner(2, "noor")),
            processedCommentsCount = 25
        )

        // Simulate snapshot arriving BEFORE onSuccess OR remote replace on same slot_0
        // Even with the SAME answer text, rotated itemInstanceId proves it is a brand-new question version!
        val replaced = makeItem("slot_0", 0, "بغداد", "inst_new_002")
        val result = reconcileActiveQueueState(state, listOf(replaced))

        assertEquals("slot_0", result.state.activeQueueItemId)
        assertEquals("inst_new_002", result.state.activeQueueItemInstanceId)
        assertFalse("Round must stop on slot replacement", result.state.roundRunning)
        assertFalse("roundStarted must reset on slot replacement", result.state.roundStarted)
        assertTrue("Previous winners must NOT bleed into replaced question", result.state.winners.isEmpty())
        assertEquals(0, result.state.processedCommentsCount)
        assertTrue(result.action is QueueEngineAction.BindFreshRound)
        assertEquals("inst_new_002", (result.action as QueueEngineAction.BindFreshRound).item.itemInstanceId)
    }

    @Test
    fun reconcileQueue_sameSlotSameInstanceIdAfterReorder_preservesRoundAndWinners() {
        val q0 = makeItem("slot_0", 0, "بغداد", "inst_0")
        val q1 = makeItem("slot_1", 1, "البصرة", "inst_1")
        val state = LiveBoardState(
            activeQueueItemId = "slot_0",
            activeQueueItemInstanceId = "inst_0",
            activeQueueIndex = 0,
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "ali")),
            processedCommentsCount = 14
        )

        // Reordered: slot_0 moved to index 1 with SAME itemInstanceId
        val result = reconcileActiveQueueState(state, listOf(q1, q0))
        assertEquals("slot_0", result.state.activeQueueItemId)
        assertEquals("inst_0", result.state.activeQueueItemInstanceId)
        assertEquals(1, result.state.activeQueueIndex)
        assertTrue(result.state.roundRunning)
        assertEquals(1, result.state.winners.size)
        assertEquals(14, result.state.processedCommentsCount)
        assertEquals(QueueEngineAction.None, result.action)
    }

    @Test
    fun reconcileQueue_legacyBlankInstanceId_compatibleUntilReplaced() {
        val legacy = makeItem("legacy_doc_1", 0, "دجلة", "")
        val initial = reconcileActiveQueueState(LiveBoardState(), listOf(legacy))
        assertEquals("legacy_doc_1", initial.state.activeQueueItemId)
        assertEquals("", initial.state.activeQueueItemInstanceId)

        val running = initial.state.copy(
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "omar")),
            processedCommentsCount = 7
        )
        // Normal legacy edit preserves "" instanceId -> keeps winners
        val editedLegacy = legacy.copy(promptLabel = "تعديل عنوان")
        val kept = reconcileActiveQueueState(running, listOf(editedLegacy))
        assertTrue(kept.state.roundRunning)
        assertEquals(1, kept.state.winners.size)
        assertEquals(QueueEngineAction.None, kept.action)

        // Replacing legacy doc content with a versioned instanceId resets cleanly
        val upgraded = legacy.copy(itemInstanceId = "inst_upgraded_1")
        val reset = reconcileActiveQueueState(running, listOf(upgraded))
        assertFalse(reset.state.roundRunning)
        assertTrue(reset.state.winners.isEmpty())
        assertTrue(reset.action is QueueEngineAction.BindFreshRound)
    }

    @Test
    fun liveMatchEngine_tracksItemInstanceIdAndRejectsCrossVersionResume() {
        val engine = LiveMatchEngine()
        val gen1 = engine.startRound(
            itemId = "slot_0",
            itemInstanceId = "inst_v1",
            rawAnswers = listOf("بغداد"),
            smartArabicMatch = true,
            startNano = 0L
        )
        val r1 = engine.processCommentWithSnapshot(makeComment("ali", "بغداد", 1L))
        assertEquals("slot_0", r1.itemId)
        assertEquals("inst_v1", r1.itemInstanceId)
        assertEquals(gen1, r1.generation)
        assertNotNull(r1.matchedWinner)

        assertTrue(engine.hasActiveRoundFor("slot_0", "inst_v1"))
        assertFalse(
            "Must NOT resume a round if slot_0 was replaced by inst_v2",
            engine.hasActiveRoundFor("slot_0", "inst_v2")
        )
    }

    // --- 2. Lazy migration partial failure, idempotency, and >40 overflow preservation ---

    @Test
    fun migrateLegacyItems_partialFailurePreservesAllDataAndRetryCompletes() = runTest {
        val dbState = linkedMapOf(
            "legacy_1" to "بغداد",
            "legacy_2" to "البصرة",
            "legacy_3" to "الموصل",
            "legacy_4" to "أربيل",
            "legacy_5" to "كربلاء"
        )
        val attempts = AtomicInteger(0)

        suspend fun atomicMove(legacyId: String): QueueSlotAllocator.LegacyMoveResult {
            val step = attempts.incrementAndGet()
            if (step == 3) {
                throw IOException("Simulated network drop mid-migration")
            }
            val value = dbState[legacyId] ?: return QueueSlotAllocator.LegacyMoveResult.ALREADY_GONE
            val occupied = dbState.keys.filter { QueueSlotAllocator.isValidSlotId(it) }.toSet()
            val freeSlot = QueueSlotAllocator.nextFreeSlot(occupied)
                ?: return QueueSlotAllocator.LegacyMoveResult.NO_FREE_SLOT
            // Atomic set slot + delete legacy
            dbState[QueueSlotAllocator.slotDocId(freeSlot)] = value
            dbState.remove(legacyId)
            return QueueSlotAllocator.LegacyMoveResult.MOVED
        }

        val initialLegacy = dbState.keys.filter { !QueueSlotAllocator.isValidSlotId(it) }
        var caught = false
        try {
            QueueSlotAllocator.migrateLegacyItems(initialLegacy, ::atomicMove)
        } catch (_: IOException) {
            caught = true
        }
        assertTrue("Expected simulated partial failure", caught)
        assertEquals("Total question count MUST stay 5 after partial failure", 5, dbState.size)
        assertEquals(2, dbState.keys.count { QueueSlotAllocator.isValidSlotId(it) })
        assertEquals(3, dbState.keys.count { !QueueSlotAllocator.isValidSlotId(it) })

        // Retry migration (idempotent): completes remaining 3 without duplication or loss
        val remainingLegacy = dbState.keys.filter { !QueueSlotAllocator.isValidSlotId(it) }
        val retryPlan = QueueSlotAllocator.migrateLegacyItems(remainingLegacy, ::atomicMove)
        assertEquals(3, retryPlan.migratedCount)
        assertEquals(0, retryPlan.overflowLegacyCount)
        assertEquals(5, dbState.size)
        assertEquals(5, dbState.keys.count { QueueSlotAllocator.isValidSlotId(it) })
        assertEquals(
            setOf("بغداد", "البصرة", "الموصل", "أربيل", "كربلاء"),
            dbState.values.toSet()
        )
    }

    @Test
    fun migrateLegacyItems_overflowBeyond40_neverDeletesExtraLegacyDocs() = runTest {
        val occupiedSlots = (0 until 40).map { QueueSlotAllocator.slotDocId(it) }.toMutableSet()
        val legacyDocs = mutableSetOf("legacy_extra_1", "legacy_extra_2", "legacy_extra_3")

        val plan = QueueSlotAllocator.migrateLegacyItems(legacyDocs.toList()) { legacyId ->
            val freeSlot = QueueSlotAllocator.nextFreeSlot(occupiedSlots)
                ?: return@migrateLegacyItems QueueSlotAllocator.LegacyMoveResult.NO_FREE_SLOT
            occupiedSlots.add(QueueSlotAllocator.slotDocId(freeSlot))
            legacyDocs.remove(legacyId)
            QueueSlotAllocator.LegacyMoveResult.MOVED
        }

        assertEquals(0, plan.migratedCount)
        assertEquals(3, plan.overflowLegacyCount)
        assertEquals("Extra legacy items MUST NOT be deleted automatically", 3, legacyDocs.size)
        assertEquals(40, occupiedSlots.size)
    }

    // --- 3. Deterministic slot/order allocation & concurrent retry simulation ---

    @Test
    fun slotAllocator_concurrentAdditionsRetryIntoDistinctSlotsAndOrders() {
        val committedSlots = LinkedHashMap<String, Int>() // slotDocId -> orderIndex
        committedSlots["slot_0"] = 0
        committedSlots["slot_1"] = 1

        // Both callers initially read the same stale snapshot (slot_0, slot_1)
        val staleOccupied = committedSlots.keys.toSet()
        val staleOrders = committedSlots.values.toSet()

        val firstSlot = QueueSlotAllocator.nextFreeSlot(staleOccupied)!!
        val firstOrder = QueueSlotAllocator.nextFreeOrderIndex(staleOrders)!!
        // First writer commits slot_2 with order 2
        committedSlots[QueueSlotAllocator.slotDocId(firstSlot)] = firstOrder

        // Second writer's optimistic attempt collides on slot_2 and retries with fresh state
        val secondAttemptStaleSlot = QueueSlotAllocator.nextFreeSlot(staleOccupied)!!
        assertEquals(firstSlot, secondAttemptStaleSlot)

        val retrySlot = QueueSlotAllocator.nextFreeSlot(committedSlots.keys.toSet())!!
        val retryOrder = QueueSlotAllocator.nextFreeOrderIndex(committedSlots.values.toSet())!!
        committedSlots[QueueSlotAllocator.slotDocId(retrySlot)] = retryOrder

        assertNotEquals(firstSlot, retrySlot)
        assertNotEquals(firstOrder, retryOrder)
        assertEquals(4, committedSlots.size)
        assertEquals(4, committedSlots.values.toSet().size)
        assertTrue(QueueSlotAllocator.isValidSlotId("slot_0"))
        assertTrue(QueueSlotAllocator.isValidSlotId("slot_39"))
        assertFalse(QueueSlotAllocator.isValidSlotId("slot_40"))
        assertFalse(QueueSlotAllocator.isValidSlotId("random_id"))
        assertNotEquals(
            QueueSlotAllocator.generateInstanceId(avoid = "inst_abc"),
            "inst_abc"
        )
    }

    @Test
    fun slotAllocator_generateInstanceId_matchesRulesFormat() {
        val regex = Regex("^[a-zA-Z0-9_\\-]{1,64}$")
        repeat(20) {
            val id = QueueSlotAllocator.generateInstanceId()
            assertTrue("Generated instanceId must match rules regex: $id", regex.matches(id))
        }
    }
}
