package com.example

import com.example.data.live.TikTokRelayPool
import com.example.data.model.LiveComment
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.domain.LiveMatchEngine
import com.example.ui.state.LiveBoardState
import com.example.ui.state.QueueEngineAction
import com.example.ui.state.reconcileActiveQueueState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class Phase1SafetyAndSyncTest {

    private fun makeComment(
        user: String,
        text: String,
        seq: Long,
        nano: Long = seq * 1_000_000L
    ) = LiveComment(
        userId = "id_$user",
        uniqueUsername = user,
        displayName = "Name $user",
        avatarUrl = "",
        text = text,
        arrivedNano = nano,
        arrivedEpochMs = 1_700_000_000_000L + seq,
        sequenceNumber = seq
    )

    private fun makeItem(id: String, order: Long, answer: String) = QueueItem(
        id = id,
        userId = "u1",
        orderIndex = order,
        promptLabel = "السؤال ${order + 1}",
        answers = listOf(answer)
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

    // --- 1. LiveMatchEngine concurrency safety ---

    @Test
    fun liveMatchEngine_concurrentCommentsAndControlCommands_neverCrashOrDuplicate() {
        val engine = LiveMatchEngine(maxTrackedUsers = 50_000, maxWinnersPerRound = 200)
        engine.startRound(itemId = "q1", rawAnswers = listOf("بغداد"), smartArabicMatch = true, startNano = 0L)

        val workers = 6
        val pool = Executors.newFixedThreadPool(workers)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(workers)
        val failure = AtomicReference<Throwable?>(null)

        // 4 producer threads blasting comments (including intentional duplicates)
        repeat(4) { threadIdx ->
            pool.submit {
                try {
                    startGate.await()
                    for (i in 1..600) {
                        val user = "user_${i % 150}" // Heavy duplicate overlap across threads
                        val text = if (i % 2 == 0) "بغداد" else "مرحبا $threadIdx"
                        engine.processCommentWithSnapshot(
                            makeComment(user = user, text = text, seq = (threadIdx * 1000L) + i)
                        )
                    }
                } catch (t: Throwable) {
                    failure.compareAndSet(null, t)
                } finally {
                    doneGate.countDown()
                }
            }
        }

        // 1 reader thread hammering atomic snapshots
        pool.submit {
            try {
                startGate.await()
                repeat(400) {
                    val snap = engine.getSnapshot()
                    val seen = HashSet<String>()
                    snap.winners.forEachIndexed { idx, w ->
                        assertEquals("Rank must be contiguous", idx + 1, w.rank)
                        assertTrue("Winner must be unique within snapshot", seen.add(w.uniqueUsername.lowercase()))
                    }
                }
            } catch (t: Throwable) {
                failure.compareAndSet(null, t)
            } finally {
                doneGate.countDown()
            }
        }

        // 1 control thread cycling startRound/clearRound
        pool.submit {
            try {
                startGate.await()
                repeat(40) { step ->
                    if (step % 5 == 0) {
                        engine.clearRound()
                    } else {
                        engine.startRound(
                            itemId = "q_${step % 3}",
                            rawAnswers = listOf("بغداد"),
                            smartArabicMatch = true,
                            startNano = step.toLong()
                        )
                    }
                    Thread.yield()
                }
            } catch (t: Throwable) {
                failure.compareAndSet(null, t)
            } finally {
                doneGate.countDown()
            }
        }

        startGate.countDown()
        assertTrue("Concurrent stress test timed out", doneGate.await(15, TimeUnit.SECONDS))
        pool.shutdownNow()

        assertNull("Unexpected concurrency error: ${failure.get()}", failure.get())
        val finalSnap = engine.getSnapshot()
        assertEquals(finalSnap.winners.size, finalSnap.winners.map { it.uniqueUsername.lowercase() }.toSet().size)
    }

    @Test
    fun liveMatchEngine_parallelDuplicateWinners_recordedExactlyOnce() {
        val engine = LiveMatchEngine()
        engine.startRound(itemId = "q_dup", rawAnswers = listOf("دجلة"), smartArabicMatch = true, startNano = 0L)

        val threads = 8
        val pool = Executors.newFixedThreadPool(threads)
        val ready = CountDownLatch(threads)
        val go = CountDownLatch(1)
        val done = CountDownLatch(threads)

        repeat(threads) { idx ->
            pool.submit {
                ready.countDown()
                go.await()
                engine.processCommentWithSnapshot(makeComment("SameUser", "دجلة", seq = idx.toLong() + 1L))
                done.countDown()
            }
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS))
        go.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        pool.shutdownNow()

        val snap = engine.getSnapshot()
        assertEquals(1, snap.winners.size)
        assertEquals(1, snap.winners.first().rank)
        assertEquals(threads, snap.processedCommentsCount)
    }

    @Test
    fun liveMatchEngine_generationIncrementsAndTagsResults() {
        val engine = LiveMatchEngine()
        val gen1 = engine.startRound(itemId = "q1", rawAnswers = listOf("بغداد"), smartArabicMatch = true, startNano = 0L)
        val r1 = engine.processCommentWithSnapshot(makeComment("ali", "بغداد", seq = 1L, nano = 500_000_000L))
        assertEquals(gen1, r1.generation)
        assertEquals("q1", r1.itemId)
        assertNotNull(r1.matchedWinner)
        assertEquals(1, r1.processedCommentsCount)

        val gen2 = engine.startRound(itemId = "q2", rawAnswers = listOf("البصرة"), smartArabicMatch = true, startNano = 0L)
        assertTrue(gen2 > gen1)
        assertEquals("q2", engine.getActiveItemId())
        assertEquals(0, engine.getSnapshot().winners.size)
        assertEquals(0, engine.getSnapshot().processedCommentsCount)

        val gen3 = engine.clearRound()
        assertTrue(gen3 > gen2)
        assertNull(engine.getActiveItemId())
        assertFalse(engine.hasActiveTargets())
    }

    // --- 2. Pause & Resume semantics ---

    @Test
    fun pauseAndResume_preservesWinnersCountersAndDeduplication() {
        val engine = LiveMatchEngine()
        val gen = engine.startRound(itemId = "q1", rawAnswers = listOf("بغداد"), smartArabicMatch = true, startNano = 1_000_000_000L)

        // Two comments before pause (1 winner, 1 miss)
        val w1 = engine.processCommentWithSnapshot(makeComment("ali", "بغداد", seq = 1L, nano = 2_000_000_000L))
        engine.processCommentWithSnapshot(makeComment("omar", "خطأ", seq = 2L, nano = 2_500_000_000L))
        assertNotNull(w1.matchedWinner)
        assertEquals(1, engine.getSnapshot().winners.size)
        assertEquals(2, engine.getSnapshot().processedCommentsCount)

        // Pause -> Resume (must NOT call startRound again!)
        assertTrue(engine.hasActiveRoundFor("q1"))
        val snapDuringPause = engine.getSnapshot()
        assertEquals(gen, snapDuringPause.generation)
        assertEquals(1, snapDuringPause.winners.size)
        assertEquals(2, snapDuringPause.processedCommentsCount)

        // Repeat duplicate from ali after resume -> ignored; new winner noor -> rank 2
        val dup = engine.processCommentWithSnapshot(makeComment("ali", "بغداد", seq = 3L, nano = 4_000_000_000L))
        val w2 = engine.processCommentWithSnapshot(makeComment("noor", "بغداد", seq = 4L, nano = 5_000_000_000L))
        assertNull(dup.matchedWinner)
        assertNotNull(w2.matchedWinner)
        assertEquals(2, w2.matchedWinner!!.rank)
        assertEquals(4, engine.getSnapshot().processedCommentsCount)
        assertEquals(2, engine.getSnapshot().winners.size)
        assertEquals(gen, w2.generation)
    }

    // --- 3. Queue identity reconciliation ---

    @Test
    fun reconcileQueue_initialBindAndPreservesWhenQuestionAddedAfter() {
        val q1 = makeItem("id_1", 0, "بغداد")
        val q2 = makeItem("id_2", 1, "البصرة")

        val initial = reconcileActiveQueueState(LiveBoardState(), listOf(q1, q2))
        assertEquals("id_1", initial.state.activeQueueItemId)
        assertEquals(0, initial.state.activeQueueIndex)
        assertTrue(initial.action is QueueEngineAction.BindFreshRound)
        assertEquals("id_1", (initial.action as QueueEngineAction.BindFreshRound).item.id)

        // Simulate running with winners, then adding q3 at the end
        val activeState = initial.state.copy(
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "ali")),
            processedCommentsCount = 12
        )
        val q3 = makeItem("id_3", 2, "أربيل")
        val afterAdd = reconcileActiveQueueState(activeState, listOf(q1, q2, q3))
        assertEquals("id_1", afterAdd.state.activeQueueItemId)
        assertEquals(0, afterAdd.state.activeQueueIndex)
        assertTrue(afterAdd.state.roundRunning)
        assertEquals(1, afterAdd.state.winners.size)
        assertEquals(12, afterAdd.state.processedCommentsCount)
        assertEquals(QueueEngineAction.None, afterAdd.action)
    }

    @Test
    fun reconcileQueue_deleteEarlierOrMoveActive_updatesIndexAndKeepsWinners() {
        val q1 = makeItem("id_1", 0, "بغداد")
        val q2 = makeItem("id_2", 1, "البصرة")
        val q3 = makeItem("id_3", 2, "الموصل")

        val activeOnQ2 = LiveBoardState(
            activeQueueItemId = "id_2",
            activeQueueIndex = 1,
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "noor"), makeWinner(2, "zaid")),
            processedCommentsCount = 34
        )

        // Delete q1 (earlier than active q2)
        val afterDeleteEarlier = reconcileActiveQueueState(activeOnQ2, listOf(q2, q3))
        assertEquals("id_2", afterDeleteEarlier.state.activeQueueItemId)
        assertEquals(0, afterDeleteEarlier.state.activeQueueIndex)
        assertTrue(afterDeleteEarlier.state.roundRunning)
        assertEquals(2, afterDeleteEarlier.state.winners.size)
        assertEquals(34, afterDeleteEarlier.state.processedCommentsCount)
        assertEquals(QueueEngineAction.None, afterDeleteEarlier.action)

        // Move active q2 down past q3
        val afterMove = reconcileActiveQueueState(activeOnQ2, listOf(q1, q3, q2))
        assertEquals("id_2", afterMove.state.activeQueueItemId)
        assertEquals(2, afterMove.state.activeQueueIndex)
        assertTrue(afterMove.state.roundRunning)
        assertEquals(2, afterMove.state.winners.size)
        assertEquals(QueueEngineAction.None, afterMove.action)
    }

    @Test
    fun reconcileQueue_deleteActiveOrLastOrAll_stopsRoundAndClearsWinners() {
        val q1 = makeItem("id_1", 0, "بغداد")
        val q2 = makeItem("id_2", 1, "البصرة")

        val activeOnQ1 = LiveBoardState(
            activeQueueItemId = "id_1",
            activeQueueIndex = 0,
            roundStarted = true,
            roundRunning = true,
            winners = listOf(makeWinner(1, "ali")),
            processedCommentsCount = 10
        )

        // Delete active q1 -> switches cleanly to q2, stops round, clears winners
        val afterDeleteActive = reconcileActiveQueueState(activeOnQ1, listOf(q2))
        assertEquals("id_2", afterDeleteActive.state.activeQueueItemId)
        assertEquals(0, afterDeleteActive.state.activeQueueIndex)
        assertFalse(afterDeleteActive.state.roundRunning)
        assertFalse(afterDeleteActive.state.roundStarted)
        assertTrue(afterDeleteActive.state.winners.isEmpty())
        assertEquals(0, afterDeleteActive.state.processedCommentsCount)
        assertTrue(afterDeleteActive.action is QueueEngineAction.BindFreshRound)
        assertEquals("id_2", (afterDeleteActive.action as QueueEngineAction.BindFreshRound).item.id)

        // Delete last item when it was active
        val activeOnLast = activeOnQ1.copy(activeQueueItemId = "id_2", activeQueueIndex = 1)
        val afterDeleteLast = reconcileActiveQueueState(activeOnLast, listOf(q1))
        assertEquals("id_1", afterDeleteLast.state.activeQueueItemId)
        assertEquals(0, afterDeleteLast.state.activeQueueIndex)
        assertFalse(afterDeleteLast.state.roundRunning)
        assertTrue(afterDeleteLast.state.winners.isEmpty())

        // Empty entire queue
        val afterEmpty = reconcileActiveQueueState(activeOnQ1, emptyList())
        assertNull(afterEmpty.state.activeQueueItemId)
        assertEquals(0, afterEmpty.state.activeQueueIndex)
        assertFalse(afterEmpty.state.roundRunning)
        assertFalse(afterEmpty.state.roundStarted)
        assertTrue(afterEmpty.state.winners.isEmpty())
        assertEquals(QueueEngineAction.ClearEngine, afterEmpty.action)
    }

    // --- 4. API key containment & relay request specs ---

    @Test
    fun relayPool_neverSendsApiKeyToBuiltInRelaysOrInQueryUrl() {
        val secret = "test_relay_secret_value_12345"
        val candidates = listOf("wss://primary-custom.example.com/ws", "wss://secondary-custom.example.org/ws", "wss://WS.EULERSTREAM.COM/", "wss://primary-custom.example.com/other")
        val specs = TikTokRelayPool.buildRequestSpecs(
            candidates = candidates,
            cleanUsername = "creator_iq",
            apiKey = secret
        )

        assertTrue(specs.isNotEmpty())
        for (spec in specs) {
            // Rule 1: NEVER place API key in URL query string for ANY relay
            assertFalse("Secret must never appear in URL", spec.url.contains(secret))
            assertFalse("apiKey query param must not be appended", spec.url.contains("apiKey=", ignoreCase = true))

            if (spec.isBuiltIn) {
                // Rule 2: Built-in relays must NEVER receive the API key in headers either
                assertFalse(spec.keyAttached)
                assertTrue("Built-in relay headers must be empty", spec.headers.isEmpty())
            }
        }

        // Rule 3: Only the PRIMARY (first) custom relay host receives header-based auth
        val primaryCustom = specs.first { it.url.contains("primary-custom.example.com") }
        assertTrue(primaryCustom.keyAttached)
        assertEquals("Bearer $secret", primaryCustom.headers["Authorization"])
        assertEquals(secret, primaryCustom.headers["x-api-key"])

        assertFalse(specs.first { it.url.contains("/other?") }.keyAttached)
        val secondaryCustom = specs.first { it.url.contains("secondary-custom.example.org") }
        assertFalse(secondaryCustom.keyAttached)
        assertTrue("Secondary unrelated custom host must not receive primary host key", secondaryCustom.headers.isEmpty())

        // Built-in host case variation must still be classified as built-in
        assertTrue(TikTokRelayPool.isBuiltInRelay("wss://WS.EULERSTREAM.COM/"))
        assertTrue(TikTokRelayPool.isBuiltInRelay("wss://sub.tik.tools/ws?v=2"))
        // Custom host containing the substring "eulerstream" must NOT be misclassified as built-in
        assertFalse(TikTokRelayPool.isBuiltInRelay("wss://my-eulerstream-proxy.example.com/ws"))
    }
}
