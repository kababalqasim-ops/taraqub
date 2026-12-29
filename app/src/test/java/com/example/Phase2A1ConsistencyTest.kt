package com.example

import com.example.data.model.LiveComment
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.domain.ArabicNormalizer
import com.example.domain.BulkQueueParser
import com.example.domain.LiveMatchEngine
import com.example.ui.state.LiveBoardState
import com.example.ui.state.QuestionVersion
import com.example.ui.state.RoundCompletionOutcome
import com.example.ui.state.executeConditionalReveal
import com.example.ui.state.executeConditionalRoundCompletion
import com.example.ui.state.resolveActiveQuestionByVersion
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class Phase2A1ConsistencyTest {

    // --- 1. Unified Unicode code-point text rules ---

    @Test
    fun unicodeCodePointLimits_matchArabicDiacriticsCombiningEmojiZwjAndBoundaries() {
        // Arabic letters & diacritics & combining marks (BMP: 1 code point == 1 UTF-16 unit)
        val arabic60 = "ب".repeat(60)
        val arabic61 = "ب".repeat(61)
        assertEquals(60, ArabicNormalizer.codePointCount(arabic60))
        assertTrue(ArabicNormalizer.isValidTextField(arabic60, 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField(arabic61, 60, allowEmpty = false))
        assertEquals(arabic60, ArabicNormalizer.sanitizeDisplayText(arabic61, 60))

        val diacritics60 = "بَ".repeat(30) // 60 code points
        val diacritics62 = "بَ".repeat(31) // 62 code points
        assertTrue(ArabicNormalizer.isValidTextField(diacritics60, 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField(diacritics62, 60, allowEmpty = false))

        val combining40 = "e\u0301".repeat(20)
        val combining42 = "e\u0301".repeat(21)
        assertTrue(ArabicNormalizer.isValidTextField(combining40, 40, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField(combining42, 40, allowEmpty = false))

        // Supplementary-plane emoji (1 code point == 2 UTF-16 code units)
        val singleEmoji = "🔥"
        assertEquals(1, ArabicNormalizer.codePointCount(singleEmoji))
        assertEquals(2, singleEmoji.length)

        val emoji40 = "😀".repeat(40) // 40 code points, 80 UTF-16 units
        val emoji41 = "😀".repeat(41) // 41 code points, 82 UTF-16 units
        assertEquals(40, ArabicNormalizer.codePointCount(emoji40))
        assertTrue(ArabicNormalizer.isValidTextField(emoji40, 40, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField(emoji41, 40, allowEmpty = false))
        assertEquals(emoji40, ArabicNormalizer.takeCodePoints(emoji41, 40))

        // Truncation must never leave an orphaned high surrogate
        val truncatedEmoji = ArabicNormalizer.sanitizeDisplayText("🔥".repeat(65), 60)
        assertEquals(60, ArabicNormalizer.codePointCount(truncatedEmoji))
        assertFalse(Character.isHighSurrogate(truncatedEmoji.last()))

        // ZWJ family emoji (7 code points: 4 people + 3 ZWJ)
        val family = "👨‍👩‍👧‍👦"
        assertEquals(7, ArabicNormalizer.codePointCount(family))
        val fiveFamilies = family.repeat(5) // 35 code points <= 40
        val sixFamilies = family.repeat(6) // 42 code points > 40
        assertTrue(ArabicNormalizer.isValidTextField(fiveFamilies, 40, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField(sixFamilies, 40, allowEmpty = false))
    }

    @Test
    fun unicodePolicy_rejectsNewlinesWhitespaceOnlyAndRespectsEmptyPolicyPerField() {
        // Newlines / CR rejected by validator and stripped by sanitizer
        assertFalse(ArabicNormalizer.isValidTextField("أ\nب", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("أ\rب", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("أ\r\nب", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("  بغداد", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("بغداد  ", 60, allowEmpty = false))

        val sanitizedMultiline = ArabicNormalizer.sanitizeDisplayText("  بغداد\nالبصرة\r\t ", 60)
        assertTrue(ArabicNormalizer.isValidTextField(sanitizedMultiline, 60, allowEmpty = false))
        assertFalse(sanitizedMultiline.contains('\n'))
        assertFalse(sanitizedMultiline.contains('\r'))

        // Answers & username MUST be non-empty; comment MAY be empty
        assertFalse(ArabicNormalizer.isValidTextField("", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("   ", 60, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("", 40, allowEmpty = false))
        assertFalse(ArabicNormalizer.isValidTextField("   \t ", 40, allowEmpty = false))
        assertTrue(ArabicNormalizer.isValidTextField("", 120, allowEmpty = true))
        assertFalse(ArabicNormalizer.isValidTextField("   ", 120, allowEmpty = true))

        // BulkQueueParser drops whitespace-only entries and caps at 60 code points
        val parsed = BulkQueueParser.parseBulkEntries("   \n" + "🎯".repeat(65) + "\nبغداد")
        assertEquals(2, parsed.size)
        assertEquals(60, ArabicNormalizer.codePointCount(parsed[0][0]))
        assertEquals("بغداد", parsed[1][0])

        // ArabicNormalizer.normalize preserves whole supplementary emoji without splitting surrogates
        val normEmoji = ArabicNormalizer.normalize("أحمد " + "🎉".repeat(130), smartArabic = true)
        val normCapped = ArabicNormalizer.takeCodePoints(normEmoji, 120)
        assertEquals(120, ArabicNormalizer.codePointCount(normCapped))
        assertFalse(Character.isHighSurrogate(normCapped.last()))

        // LiveMatchEngine never produces an empty winner username even when uniqueUsername is blank
        val engine = LiveMatchEngine()
        engine.startRound("slot_0", "inst_1", listOf("بغداد"), true, startNano = 0L)
        val winner = engine.processComment(
            LiveComment("uid_fallback_99", "   ", "ضيف", "", "بغداد", 10_000_000L, 1_000L, 1L)
        )
        assertNotNull(winner)
        assertEquals("uid_fallback_99", winner!!.uniqueUsername)
        assertTrue(ArabicNormalizer.isValidTextField(winner.uniqueUsername, 40, allowEmpty = false))
    }

    // --- 2. resolveActiveQuestionByVersion & toggleRevealAnswer replacement race ---

    @Test
    fun resolveActiveQuestion_rejectsReplacedInstanceInSameSlot() {
        val state = LiveBoardState(
            activeQueueItemId = "slot_0",
            activeQueueItemInstanceId = "inst_v1",
            activeQueueIndex = 0
        )
        val oldItem = QueueItem(id = "slot_0", orderIndex = 0, answers = listOf("بغداد"), itemInstanceId = "inst_v1")
        val newItem = QueueItem(id = "slot_0", orderIndex = 0, answers = listOf("دمشق"), itemInstanceId = "inst_v2")

        assertNotNull(resolveActiveQuestionByVersion(state, listOf(oldItem)))
        assertNull(
            "Must NOT return replaced inst_v2 when state still references inst_v1",
            resolveActiveQuestionByVersion(state, listOf(newItem))
        )
    }

    @Test
    fun toggleReveal_abortsWhenSlotReplacedBetweenCaptureAndCloudWrite() = runTest {
        val captured = QuestionVersion("slot_0", "inst_v1")
        val currentVersion = AtomicBoolean(true)
        val writes = mutableListOf<QuestionVersion>()

        // Simulate slot replacement happening immediately before cloud commit
        currentVersion.set(false)
        val executed = executeConditionalReveal(
            captured = captured,
            isVersionStillCurrent = { currentVersion.get() },
            markRevealed = { v -> writes.add(v); Result.success(Unit) }
        )
        assertFalse("Reveal write must be aborted when slot version changed", executed)
        assertTrue("New question version must never receive REVEALED", writes.isEmpty())

        // Positive control: unchanged version commits reveal
        currentVersion.set(true)
        val executedOk = executeConditionalReveal(
            captured = captured,
            isVersionStillCurrent = { currentVersion.get() },
            markRevealed = { v -> writes.add(v); Result.success(Unit) }
        )
        assertTrue(executedOk)
        assertEquals(listOf(captured), writes)
    }

    // --- 3. completeRoundAndAdvance: all 4 race scenarios ---

    @Test
    fun completeRound_normalCompletion_savesRoundAndUpdatesBothStatuses() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        val log = mutableListOf<String>()

        val outcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { true },
            isNextStillCurrent = { true },
            saveRound = { log.add("save:${completed.id}:${completed.instanceId}"); Result.success(Unit) },
            markCompleted = { v -> log.add("complete:${v.id}:${v.instanceId}"); Result.success(Unit) },
            markNextActive = { v -> log.add("active:${v.id}:${v.instanceId}"); Result.success(Unit) },
            onRoundSaved = { log.add("saved_callback") }
        )
        assertEquals(RoundCompletionOutcome.COMPLETED, outcome)
        assertEquals(
            listOf(
                "save:slot_0:inst_a",
                "saved_callback",
                "complete:slot_0:inst_a",
                "active:slot_1:inst_b"
            ),
            log
        )
    }

    @Test
    fun completeRound_replacedBeforeSave_abortsCompletelyWithoutSavingOrUpdating() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        val log = mutableListOf<String>()

        val outcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { false }, // replaced before save
            isNextStillCurrent = { true },
            saveRound = { log.add("save"); Result.success(Unit) },
            markCompleted = { log.add("complete"); Result.success(Unit) },
            markNextActive = { log.add("active"); Result.success(Unit) },
            onRoundSaved = { log.add("saved_callback") }
        )
        assertEquals(RoundCompletionOutcome.ABORTED_BEFORE_SAVE, outcome)
        assertTrue("No cloud write or callback may run after replacement before save", log.isEmpty())
    }

    @Test
    fun completeRound_replacedBetweenSaveAndMarkCompleted_neverMarksNewQuestionCompleted() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        val stillCurrent = AtomicBoolean(true)
        val log = mutableListOf<String>()

        val outcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { stillCurrent.get() },
            isNextStillCurrent = { true },
            saveRound = {
                log.add("save:${completed.instanceId}")
                // Slot replaced while saveRound is in flight
                stillCurrent.set(false)
                Result.success(Unit)
            },
            markCompleted = { v -> log.add("complete:${v.instanceId}"); Result.success(Unit) },
            markNextActive = { v -> log.add("active:${v.instanceId}"); Result.success(Unit) },
            onRoundSaved = { log.add("saved_callback") }
        )
        assertEquals(RoundCompletionOutcome.ABORTED_BEFORE_MARK_COMPLETED, outcome)
        assertEquals(listOf("save:inst_a", "saved_callback"), log)
    }

    @Test
    fun completeRound_concurrentReplacementRace_protectsNewVersionAndWinners() = runTest {
        val completed = QuestionVersion("slot_0", "inst_old")
        val next = QuestionVersion("slot_1", "inst_next")
        val activeSlotVersion = AtomicBoolean(true) // true = inst_old, false = inst_replaced
        val completedCalls = AtomicInteger(0)
        val savedCalls = AtomicInteger(0)

        val jobs = listOf(
            async {
                executeConditionalRoundCompletion(
                    completedVersion = completed,
                    nextVersion = next,
                    isCompletedStillCurrent = { activeSlotVersion.get() },
                    isNextStillCurrent = { activeSlotVersion.get() },
                    saveRound = {
                        delay(5)
                        savedCalls.incrementAndGet()
                        Result.success(Unit)
                    },
                    markCompleted = {
                        completedCalls.incrementAndGet()
                        Result.success(Unit)
                    },
                    markNextActive = { Result.success(Unit) },
                    onRoundSaved = {}
                )
            },
            async {
                delay(1)
                activeSlotVersion.set(false) // concurrent slot replacement
                RoundCompletionOutcome.COMPLETED
            }
        )

        val results = jobs.awaitAll()
        assertEquals(RoundCompletionOutcome.ABORTED_BEFORE_MARK_COMPLETED, results[0])
        assertEquals("Replacement must prevent COMPLETED write on new slot version", 0, completedCalls.get())
        assertEquals(1, savedCalls.get())
    }
}
