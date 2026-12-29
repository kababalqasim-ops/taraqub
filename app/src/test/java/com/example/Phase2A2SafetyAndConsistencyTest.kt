package com.example

import com.example.domain.ArabicNormalizer
import com.example.ui.state.QuestionVersion
import com.example.ui.state.RevealOutcome
import com.example.ui.state.RoundCompletionOutcome
import com.example.ui.state.executeConditionalRevealResult
import com.example.ui.state.executeConditionalRoundCompletion
import com.example.ui.state.executeLiveConnectWithPersist
import com.example.ui.state.executeSwapWithFeedback
import com.example.ui.state.executeVersionedQueueUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class Phase2A2SafetyAndConsistencyTest {

    // --- 1. Composite identity (id + itemInstanceId) on updateQueueItem paths ---

    @Test
    fun versionedUpdate_matchingVersion_succeeds() = runTest {
        val version = QuestionVersion("slot_0", "inst_v1")
        val updated = mutableListOf<QuestionVersion>()

        val outcome = executeVersionedQueueUpdate(
            targetVersion = version,
            isVersionStillCurrent = { true },
            updateRemote = { v -> updated.add(v); Result.success(Unit) }
        )
        assertEquals(RevealOutcome.Success, outcome)
        assertEquals(listOf(version), updated)
    }

    @Test
    fun versionedUpdate_replacedBeforeUpdate_abortsWithoutModifyingNewQuestion() = runTest {
        val staleVersion = QuestionVersion("slot_0", "inst_v1")
        val remoteWrites = AtomicInteger(0)

        val outcome = executeVersionedQueueUpdate(
            targetVersion = staleVersion,
            isVersionStillCurrent = { false },
            updateRemote = { remoteWrites.incrementAndGet(); Result.success(Unit) }
        )
        assertEquals(RevealOutcome.AbortedStaleVersion, outcome)
        assertEquals(0, remoteWrites.get())
    }

    @Test
    fun versionedUpdate_replacedDuringRemoteUpdate_returnsFailureAndProtectsNewStatus() = runTest {
        val staleVersion = QuestionVersion("slot_0", "inst_v1")

        val outcome = executeVersionedQueueUpdate(
            targetVersion = staleVersion,
            isVersionStillCurrent = { true },
            updateRemote = {
                // Simulates Firestore transaction rejecting stale expectedInstanceId
                Result.failure(IllegalStateException("version mismatch"))
            }
        )
        assertTrue(outcome is RevealOutcome.Failed)
    }

    // --- 2. Cloud failure handling & zero false success ---

    @Test
    fun completeRound_saveFails_preservesRoundWithoutUpdatingStatusesOrAdvancing() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        val log = mutableListOf<String>()
        var saveErr: Throwable? = null

        val outcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { true },
            isNextStillCurrent = { true },
            saveRound = {
                log.add("save_attempt")
                Result.failure(RuntimeException("network offline"))
            },
            markCompleted = { log.add("mark_completed"); Result.success(Unit) },
            markNextActive = { log.add("mark_next_active"); Result.success(Unit) },
            onRoundSaved = { log.add("saved_callback") },
            onSaveFailure = { saveErr = it }
        )
        assertEquals(RoundCompletionOutcome.SAVE_FAILED, outcome)
        assertEquals("network offline", saveErr?.message)
        assertEquals(listOf("save_attempt"), log)
    }

    @Test
    fun completeRound_saveSucceedsMarkCompletedFails_reportsPartialFailureAndRetrySkipsDuplicateSave() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        val saveCalls = AtomicInteger(0)
        val statusFailureSteps = mutableListOf<String>()
        val nextCalls = AtomicInteger(0)

        // First attempt: save succeeds, markCompleted fails
        val firstOutcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { true },
            isNextStillCurrent = { true },
            saveRound = { saveCalls.incrementAndGet(); Result.success(Unit) },
            markCompleted = { Result.failure(RuntimeException("transient tx abort")) },
            markNextActive = { nextCalls.incrementAndGet(); Result.success(Unit) },
            onRoundSaved = {},
            onStatusUpdateFailure = { step, _ -> statusFailureSteps.add(step) }
        )
        assertEquals(RoundCompletionOutcome.STATUS_UPDATE_FAILED, firstOutcome)
        assertEquals(1, saveCalls.get())
        assertEquals(listOf("completed"), statusFailureSteps)
        assertEquals(0, nextCalls.get())

        // Retry with alreadySaved = true MUST NOT re-create the round document
        val retryOutcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            alreadySaved = true,
            isCompletedStillCurrent = { true },
            isNextStillCurrent = { true },
            saveRound = { saveCalls.incrementAndGet(); Result.success(Unit) },
            markCompleted = { Result.success(Unit) },
            markNextActive = { nextCalls.incrementAndGet(); Result.success(Unit) },
            onRoundSaved = {}
        )
        assertEquals(RoundCompletionOutcome.COMPLETED, retryOutcome)
        assertEquals("Retry after save success must not duplicate round save", 1, saveCalls.get())
        assertEquals(1, nextCalls.get())
    }

    @Test
    fun completeRound_nextActiveFails_returnsStatusUpdateFailed() = runTest {
        val completed = QuestionVersion("slot_0", "inst_a")
        val next = QuestionVersion("slot_1", "inst_b")
        var failedStep: String? = null

        val outcome = executeConditionalRoundCompletion(
            completedVersion = completed,
            nextVersion = next,
            isCompletedStillCurrent = { true },
            isNextStillCurrent = { true },
            saveRound = { Result.success(Unit) },
            markCompleted = { Result.success(Unit) },
            markNextActive = { Result.failure(RuntimeException("offline")) },
            onRoundSaved = {},
            onStatusUpdateFailure = { step, _ -> failedStep = step }
        )
        assertEquals(RoundCompletionOutcome.STATUS_UPDATE_FAILED, outcome)
        assertEquals("next_active", failedStep)
    }

    @Test
    fun toggleReveal_cloudFailure_returnsFailedOutcome() = runTest {
        val version = QuestionVersion("slot_0", "inst_v1")
        val outcome = executeConditionalRevealResult(
            captured = version,
            isVersionStillCurrent = { true },
            markRevealed = { Result.failure(RuntimeException("permission denied")) }
        )
        assertTrue(outcome is RevealOutcome.Failed)
    }

    @Test
    fun moveQueueItem_failure_invokesFailureFeedbackAndReturnsFalse() = runTest {
        var failureNotified = false
        val ok = executeSwapWithFeedback(
            swapRemote = { Result.failure(RuntimeException("swap conflict")) },
            onFailure = { failureNotified = true }
        )
        assertFalse(ok)
        assertTrue(failureNotified)
    }

    @Test
    fun connectLiveStream_distinguishesStartFromPersistenceFailure() = runTest {
        val events = mutableListOf<String>()
        val ok = executeLiveConnectWithPersist(
            startConnection = { events.add("gateway_connect_started") },
            persistUsername = { events.add("persist_attempt"); Result.failure(RuntimeException("offline")) },
            onConnecting = { events.add("msg_connecting") },
            onPersistFailure = { events.add("msg_persist_failed") }
        )
        assertFalse(ok)
        assertEquals(
            listOf("msg_connecting", "gateway_connect_started", "persist_attempt", "msg_persist_failed"),
            events
        )
    }

    // --- 3. promptLabel Unicode code-point limits ---

    @Test
    fun promptLabel_enforces100CodePointsWithoutSplittingSurrogatesOrZwj() {
        val arabic100 = "س".repeat(100)
        val arabic101 = "س".repeat(101)
        assertEquals(arabic100, ArabicNormalizer.sanitizePromptLabel(arabic100))
        assertEquals(arabic100, ArabicNormalizer.sanitizePromptLabel(arabic101))
        assertEquals(100, ArabicNormalizer.codePointCount(ArabicNormalizer.sanitizePromptLabel(arabic101)))

        val emoji50 = "🔥".repeat(50)
        val emoji51 = "🔥".repeat(51)
        val emoji105 = "🔥".repeat(105)
        assertEquals(emoji50, ArabicNormalizer.sanitizePromptLabel(emoji50))
        assertEquals(emoji51, ArabicNormalizer.sanitizePromptLabel(emoji51))
        val cappedEmoji = ArabicNormalizer.sanitizePromptLabel(emoji105)
        assertEquals(100, ArabicNormalizer.codePointCount(cappedEmoji))
        assertFalse(Character.isHighSurrogate(cappedEmoji.last()))

        // Mixed Arabic + family ZWJ emoji truncated safely with no trailing dangling ZWJ
        val family = "👨‍👩‍👧‍👦"
        val mixed = "سؤال " + family.repeat(15) // 5 + 105 = 110 cp
        val cappedMixed = ArabicNormalizer.sanitizePromptLabel(mixed)
        assertTrue(ArabicNormalizer.codePointCount(cappedMixed) <= 100)
        assertFalse("Must never end with dangling ZWJ", cappedMixed.endsWith('\u200D'))
        assertFalse("Must never end with orphaned high surrogate", Character.isHighSurrogate(cappedMixed.last()))
    }

    // --- 4. Safe ZWJ preservation in sanitizeDisplayText vs stripping in normalize ---

    @Test
    fun sanitizeDisplayText_preservesValidEmojiZwjAndFlagsWhileStrippingAbusiveZwjAndBidi() {
        // Valid ZWJ emoji sequences MUST remain intact verbatim
        val family = "👨‍👩‍👧‍👦"
        val doctor = "👩‍⚕️"
        val coder = "👨‍💻"
        val skinDoctor = "👩🏻‍⚕️"
        assertEquals(family, ArabicNormalizer.sanitizeDisplayText(family, 60))
        assertEquals(doctor, ArabicNormalizer.sanitizeDisplayText(doctor, 60))
        assertEquals(coder, ArabicNormalizer.sanitizeDisplayText(coder, 60))
        assertEquals(skinDoctor, ArabicNormalizer.sanitizeDisplayText(skinDoctor, 60))

        // Flags MUST remain intact verbatim
        assertEquals("🇮🇶 🇸🇦", ArabicNormalizer.sanitizeDisplayText("🇮🇶 🇸🇦", 60))

        // Abusive / lone / edge / repeated / non-emoji ZWJ MUST be stripped
        assertEquals("", ArabicNormalizer.sanitizeDisplayText("\u200D", 60))
        assertEquals("🔥", ArabicNormalizer.sanitizeDisplayText("\u200D🔥", 60))
        assertEquals("🔥", ArabicNormalizer.sanitizeDisplayText("🔥\u200D", 60))
        assertEquals("محمد", ArabicNormalizer.sanitizeDisplayText("م\u200Dحمد", 60))
        assertEquals("ab", ArabicNormalizer.sanitizeDisplayText("a\u200Db", 60))
        assertEquals("ا  ب", ArabicNormalizer.sanitizeDisplayText("ا \u200D ب", 60))
        assertFalse(ArabicNormalizer.sanitizeDisplayText("ا \u200D ب", 60).contains('\u200D'))
        assertEquals("👨👩", ArabicNormalizer.sanitizeDisplayText("👨\u200D\u200D👩", 60))

        // Bidi overrides, ZWSP, BOM MUST still be stripped while preserving Arabic & diacritics
        val bidiDirty = "\u202Eمَرْحَبًا\u200B \u2066بِكَ\uFEFF"
        assertEquals("مَرْحَبًا بِكَ", ArabicNormalizer.sanitizeDisplayText(bidiDirty, 60))

        // Matching policy remains separate: normalize() STILL strips ZWJ
        assertFalse(ArabicNormalizer.normalize(family, smartArabic = true).contains('\u200D'))
    }
}
