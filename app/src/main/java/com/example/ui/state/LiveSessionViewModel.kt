package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.TaraqqubRepository
import com.example.data.live.GatewayEvent
import com.example.data.live.TikTokLiveGateway
import com.example.data.model.AnswerVisibilityState
import com.example.data.model.LiveComment
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.data.model.QueueItemStatus
import com.example.data.model.RoundHistory
import com.example.data.model.RoundMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.data.security.SecurePrefs
import com.example.domain.ArabicNormalizer
import com.example.domain.BulkQueueParser
import com.example.domain.LiveMatchEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.example.data.live.TikTokRelayPool
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import com.example.data.live.CompetitionIngressSink
import com.example.domain.RoundEventInbox
import com.example.domain.IngressSource
import com.example.domain.IngressTicket
import com.example.domain.IngressFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveBoardState(
    val connectionStatus: LiveConnectionStatus = LiveConnectionStatus.DISCONNECTED,
    val connectedUsername: String = "",
    val connectionError: String? = null,
    val activeQueueItemId: String? = null,
    val activeQueueItemInstanceId: String? = null,
    val activeQueueIndex: Int = 0,
    val roundStarted: Boolean = false,
    val roundRunning: Boolean = false,
    val answerVisibility: AnswerVisibilityState = AnswerVisibilityState.MASKED,
    val winners: List<MatchedWinner> = emptyList(),
    val processedCommentsCount: Int = 0,
    val commentsPerSecond: Int = 0,
    val latestCommentPreview: String = "",
    val latestCommentUser: String = "",
    val lastRoundSavedAtMs: Long? = null,
    val currentMode: RoundMode = RoundMode.SIMULATION,
    val simulationBurstMode: Boolean = false,
    val bridgeApiKeySet: Boolean = false,
    val screenPrivacyEnabled: Boolean = false,
    val lastWinnerTimestampMs: Long = 0L,
    val isSavingRound: Boolean = false,
    val isDeletingAccountData: Boolean = false,
    val activeRelayLabel: String = "",
    val activeRelayLatencyMs: Long = 0L,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val winnerDisplayMode: WinnerDisplayMode = WinnerDisplayMode.PYRAMID,
    val winnerLimit: Int = 200,
    val streamBrandName: String = "",
    val roundIntegrityError: String? = null,
    val roundFinished: Boolean = false,
    val roundPendingSave: Boolean = false,
    val uniqueParticipants: Int = 0,
    val inboxStats: com.example.domain.RoundInboxStats = com.example.domain.RoundInboxStats(),
    val streamLogoPath: String = "",
    val audienceBackground: String = "",
    val audienceDim: Float = .62f,
    val localPractice: Boolean = false,
    val resultRoundMode: RoundMode? = null,
    val resultQuestionLabel: String? = null
)

internal data class QuestionVersion(
    val id: String,
    val instanceId: String
) {
    fun matches(item: QueueItem): Boolean =
        id == item.id && instanceId == item.itemInstanceId.trim()

    fun matches(state: LiveBoardState): Boolean =
        id == state.activeQueueItemId && instanceId == (state.activeQueueItemInstanceId?.trim() ?: "")
}

internal fun resolveActiveQuestionByVersion(
    state: LiveBoardState,
    queue: List<QueueItem>
): QueueItem? {
    if (queue.isEmpty()) return null
    val activeId = state.activeQueueItemId
    if (activeId != null) {
        val activeInstance = state.activeQueueItemInstanceId?.trim() ?: ""
        return queue.firstOrNull { it.id == activeId && it.itemInstanceId.trim() == activeInstance }
    }
    return queue[state.activeQueueIndex.coerceIn(0, queue.lastIndex)]
}

internal sealed interface RevealOutcome {
    data object Success : RevealOutcome
    data object AbortedStaleVersion : RevealOutcome
    data class Failed(val error: Throwable?) : RevealOutcome
}

internal suspend fun executeConditionalRevealResult(
    captured: QuestionVersion,
    isVersionStillCurrent: () -> Boolean,
    markRevealed: suspend (QuestionVersion) -> Result<Unit>
): RevealOutcome {
    if (!isVersionStillCurrent()) return RevealOutcome.AbortedStaleVersion
    val result = markRevealed(captured)
    return if (result.isSuccess) {
        RevealOutcome.Success
    } else {
        RevealOutcome.Failed(result.exceptionOrNull())
    }
}

internal suspend fun executeConditionalReveal(
    captured: QuestionVersion,
    isVersionStillCurrent: () -> Boolean,
    markRevealed: suspend (QuestionVersion) -> Result<Unit>
): Boolean = executeConditionalRevealResult(
    captured = captured,
    isVersionStillCurrent = isVersionStillCurrent,
    markRevealed = markRevealed
) !is RevealOutcome.AbortedStaleVersion

internal enum class RoundCompletionOutcome {
    COMPLETED,
    SAVE_FAILED,
    STATUS_UPDATE_FAILED,
    ABORTED_BEFORE_SAVE,
    ABORTED_BEFORE_MARK_COMPLETED
}

internal suspend fun executeConditionalRoundCompletion(
    completedVersion: QuestionVersion,
    nextVersion: QuestionVersion?,
    isCompletedStillCurrent: () -> Boolean,
    isNextStillCurrent: () -> Boolean,
    saveRound: suspend () -> Result<Unit>,
    markCompleted: suspend (QuestionVersion) -> Result<Unit>,
    markNextActive: suspend (QuestionVersion) -> Result<Unit>,
    onRoundSaved: () -> Unit,
    alreadySaved: Boolean = false,
    onSaveFailure: (Throwable?) -> Unit = {},
    onStatusUpdateFailure: (step: String, error: Throwable?) -> Unit = { _, _ -> }
): RoundCompletionOutcome {
    if (!alreadySaved) {
        if (!isCompletedStillCurrent()) return RoundCompletionOutcome.ABORTED_BEFORE_SAVE
        val saveResult = saveRound()
        if (saveResult.isFailure) {
            onSaveFailure(saveResult.exceptionOrNull())
            return RoundCompletionOutcome.SAVE_FAILED
        }
        onRoundSaved()
    }
    if (!isCompletedStillCurrent()) return RoundCompletionOutcome.ABORTED_BEFORE_MARK_COMPLETED
    val completeRes = markCompleted(completedVersion)
    if (completeRes.isFailure) {
        onStatusUpdateFailure("completed", completeRes.exceptionOrNull())
        return RoundCompletionOutcome.STATUS_UPDATE_FAILED
    }
    if (nextVersion != null && nextVersion != completedVersion && isNextStillCurrent()) {
        val nextRes = markNextActive(nextVersion)
        if (nextRes.isFailure) {
            onStatusUpdateFailure("next_active", nextRes.exceptionOrNull())
            return RoundCompletionOutcome.STATUS_UPDATE_FAILED
        }
    }
    return RoundCompletionOutcome.COMPLETED
}

internal suspend fun executeVersionedQueueUpdate(
    targetVersion: QuestionVersion,
    isVersionStillCurrent: () -> Boolean,
    updateRemote: suspend (QuestionVersion) -> Result<Unit>
): RevealOutcome {
    if (!isVersionStillCurrent()) return RevealOutcome.AbortedStaleVersion
    val res = updateRemote(targetVersion)
    return if (res.isSuccess) {
        RevealOutcome.Success
    } else {
        RevealOutcome.Failed(res.exceptionOrNull())
    }
}

internal suspend fun executeSwapWithFeedback(
    swapRemote: suspend () -> Result<Unit>,
    onFailure: (Throwable?) -> Unit
): Boolean {
    val res = swapRemote()
    return if (res.isSuccess) {
        true
    } else {
        onFailure(res.exceptionOrNull())
        false
    }
}

internal suspend fun executeLiveConnectWithPersist(
    startConnection: () -> Unit,
    persistUsername: suspend () -> Result<Unit>,
    onConnecting: () -> Unit,
    onPersistFailure: (Throwable?) -> Unit
): Boolean {
    onConnecting()
    startConnection()
    val res = persistUsername()
    return if (res.isSuccess) {
        true
    } else {
        onPersistFailure(res.exceptionOrNull())
        false
    }
}

internal sealed interface QueueEngineAction {
    data object None : QueueEngineAction
    data object ClearEngine : QueueEngineAction
    data class BindFreshRound(val item: QueueItem) : QueueEngineAction
}

internal data class QueueReconcileResult(
    val state: LiveBoardState,
    val action: QueueEngineAction
)

/**
 * Pure queue-identity reconciler.
 * Tracks the active question by stable Firestore document ID so deleting earlier items
 * or reordering the active item never desyncs UI from LiveMatchEngine or loses winners.
 * If the active item itself is deleted, stops the round and clears winners so they can
 * never be attributed to a replacement question.
 */
internal fun reconcileActiveQueueState(
    state: LiveBoardState,
    queue: List<QueueItem>
): QueueReconcileResult {
    if (queue.isEmpty()) {
        val needsReset = state.activeQueueItemId != null ||
            state.activeQueueItemInstanceId != null ||
            state.activeQueueIndex != 0 ||
            state.roundRunning ||
            state.roundStarted ||
            state.winners.isNotEmpty() ||
            state.processedCommentsCount > 0
        return if (!needsReset) {
            QueueReconcileResult(state, QueueEngineAction.None)
        } else {
            QueueReconcileResult(
                state = state.copy(
                    activeQueueItemId = null,
                    activeQueueItemInstanceId = null,
                    activeQueueIndex = 0,
                    roundRunning = false,
                    roundStarted = false,
                    answerVisibility = AnswerVisibilityState.MASKED,
                    winners = emptyList(),
                    processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
                    commentsPerSecond = 0
                ),
                action = QueueEngineAction.ClearEngine
            )
        }
    }

    val currentId = state.activeQueueItemId
    if (currentId != null) {
        val foundIndex = queue.indexOfFirst { it.id == currentId }
        if (foundIndex >= 0) {
            val foundItem = queue[foundIndex]
            val currentInstanceId = state.activeQueueItemInstanceId?.trim() ?: ""
            val foundInstanceId = foundItem.itemInstanceId.trim()
            if (currentInstanceId == foundInstanceId) {
                // Exact same question version (even if shifted due to reorder or deletion of an earlier item)
                val updated = if (foundIndex != state.activeQueueIndex) {
                    state.copy(activeQueueIndex = foundIndex)
                } else {
                    state
                }
                return QueueReconcileResult(updated, QueueEngineAction.None)
            }

            // Same slot_k was overwritten/replaced with a brand-new itemInstanceId:
            // stop the round and clear winners immediately so prior results never bleed into the new question.
            return QueueReconcileResult(
                state = state.copy(
                    activeQueueItemId = foundItem.id,
                    activeQueueItemInstanceId = foundInstanceId,
                    activeQueueIndex = foundIndex,
                    roundRunning = false,
                    roundStarted = false,
                    answerVisibility = AnswerVisibilityState.MASKED,
                    winners = emptyList(),
                    processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
                    commentsPerSecond = 0
                ),
                action = QueueEngineAction.BindFreshRound(foundItem)
            )
        }

        // Active item was deleted (or queue replaced): stop and clear so winners never bleed across questions
        val replacementIdx = state.activeQueueIndex.coerceIn(0, queue.lastIndex)
        val replacement = queue[replacementIdx]
        return QueueReconcileResult(
            state = state.copy(
                activeQueueItemId = replacement.id,
                activeQueueItemInstanceId = replacement.itemInstanceId.trim(),
                activeQueueIndex = replacementIdx,
                roundRunning = false,
                roundStarted = false,
                answerVisibility = AnswerVisibilityState.MASKED,
                winners = emptyList(),
                processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
                commentsPerSecond = 0
            ),
            action = QueueEngineAction.BindFreshRound(replacement)
        )
    }

    // Initial bind when activeQueueItemId is not yet set
    val safeIdx = state.activeQueueIndex.coerceIn(0, queue.lastIndex)
    val initialItem = queue[safeIdx]
    return QueueReconcileResult(
        state = state.copy(
            activeQueueItemId = initialItem.id,
            activeQueueItemInstanceId = initialItem.itemInstanceId.trim(),
            activeQueueIndex = safeIdx,
            roundStarted = false,
            roundRunning = false,
            answerVisibility = AnswerVisibilityState.MASKED,
            winners = emptyList(),
            processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
            commentsPerSecond = 0
        ),
        action = QueueEngineAction.BindFreshRound(initialItem)
    )
}

/**
 * Pure state reducer for TikTok Live gateway events.
 * Guarantees transient reconnects/drops never wipe winners or prematurely close the active round.
 */
internal fun applyGatewayEvent(
    state: LiveBoardState,
    event: GatewayEvent,
    userInitiatedDisconnect: Boolean
): LiveBoardState = when (event) {
    GatewayEvent.Connecting -> state.copy(
        connectionStatus = LiveConnectionStatus.CONNECTING,
        connectionError = null,
        isReconnecting = false,
        reconnectAttempt = 0
    )
    is GatewayEvent.Reconnecting -> state.copy(
        connectionStatus = LiveConnectionStatus.CONNECTING,
        connectionError = event.message,
        isReconnecting = true,
        reconnectAttempt = event.attempt,
        commentsPerSecond = 0
    )
    is GatewayEvent.ConnectedLive -> state.copy(
        connectionStatus = LiveConnectionStatus.CONNECTED_LIVE,
        connectedUsername = event.username,
        currentMode = RoundMode.LIVE,
        simulationBurstMode = false,
        connectionError = null,
        activeRelayLabel = event.relayLabel,
        activeRelayLatencyMs = event.latencyMs,
        isReconnecting = false,
        reconnectAttempt = 0
    )
    is GatewayEvent.ConnectedSimulation -> state.copy(
        connectionStatus = LiveConnectionStatus.CONNECTED_SIMULATION,
        connectedUsername = event.username,
        currentMode = RoundMode.SIMULATION,
        connectionError = null,
        activeRelayLabel = "تجربة محلية",
        activeRelayLatencyMs = 0L,
        isReconnecting = false,
        reconnectAttempt = 0
    )
    GatewayEvent.Disconnected -> state.copy(
        connectionStatus = LiveConnectionStatus.DISCONNECTED,
        roundRunning = if (userInitiatedDisconnect) false else state.roundRunning,
        commentsPerSecond = 0,
        activeRelayLabel = "",
        activeRelayLatencyMs = 0L,
        isReconnecting = false,
        reconnectAttempt = 0
    )
    is GatewayEvent.Error -> state.copy(
        connectionStatus = LiveConnectionStatus.ERROR,
        connectionError = event.message,
        commentsPerSecond = 0,
        activeRelayLabel = "",
        activeRelayLatencyMs = 0L,
        isReconnecting = false,
        reconnectAttempt = 0
    )
}

internal val practiceQuestion = QueueItem(
    id = "practice_local", itemInstanceId = "practice_v1",
    promptLabel = "ما عاصمة العراق؟", answers = listOf("بغداد")
)

internal fun cloudMessage(error: Throwable, fallback: String): String {
    val code = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code
    val detail = when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "رفضت الخدمة الوصول. راجع صلاحيات الحساب وإعدادات Firebase."
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> "انتهت صلاحية الدخول. سجّل الدخول مجددًا."
        FirebaseFirestoreException.Code.NOT_FOUND -> "تعذّر العثور على البيانات المطلوبة."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> "بلغت الخدمة حد الاستخدام. حاول لاحقًا."
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "تحقق من الإنترنت ثم أعد المحاولة."
        else -> "أعد المحاولة بعد التحقق من الاتصال."
    }
    return "$fallback. $detail" + if (com.example.BuildConfig.DEBUG && code != null) " ($code)" else ""
}

data class QuestionWrite(val busy: Boolean = false, val error: String? = null, val completed: Long = 0)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveSessionViewModel(
    private val userId: String,
    private val displayName: String,
    private val email: String,
    private val initialTiktokUsername: String,
    private val repository: TaraqqubRepository,
    private val liveGateway: TikTokLiveGateway,
    private val securePrefs: SecurePrefs,
    private val appContext: android.content.Context? = null
) : ViewModel() {

    @Volatile private var deletingOrDeleted = false
    private fun canUseSession() = !deletingOrDeleted && repository.isSessionActive()

    private val matchEngine = LiveMatchEngine()

    private val inbox = RoundEventInbox()
    // Only a wake-up signal is conflated; competition data is never conflated.
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var roundId = ""
    private var frozenItem: QueueItem? = null
    private var frozenMode = RoundMode.SIMULATION
    private var frozenUsername = ""
    private var pendingCompletion: CompletedRoundTransition? = null
    private var latestAccepted: LiveComment? = null
    private var beforePractice: QuestionVersion? = null
    private var beforePracticeUser = ""

    private val _liveState = MutableStateFlow(
        LiveBoardState(
            connectedUsername = ArabicNormalizer.sanitizeTikTokUsername(initialTiktokUsername),
            bridgeApiKeySet = securePrefs.getBridgeApiKey().isNotBlank(),
            screenPrivacyEnabled = securePrefs.isScreenPrivacyEnabled(),
            winnerDisplayMode = securePrefs.getWinnerDisplayMode(),
        winnerLimit = securePrefs.getWinnerLimit(),
            streamBrandName = securePrefs.getStreamBrandName(),
            streamLogoPath = securePrefs.getStreamLogoPath(),
            audienceBackground = securePrefs.getAudienceBackground(),
            audienceDim = securePrefs.getAudienceDim()
        )
    )
    val liveState: StateFlow<LiveBoardState> = _liveState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val reload = MutableStateFlow(0)
    private val _profileIssue = MutableStateFlow<String?>(null)
    val profileIssue = _profileIssue.asStateFlow()
    private val _developerTools = MutableStateFlow(false)
    val developerTools = _developerTools.asStateFlow()
    private var setupJob: Job? = null
    private val _questionWrite = MutableStateFlow(QuestionWrite())
    val questionWrite = _questionWrite.asStateFlow()
    fun clearWriteError() { _questionWrite.update { it.copy(error = null) } }

    private fun <T> observeCloud(message: String, source: () -> kotlinx.coroutines.flow.Flow<T>): StateFlow<UiState<T>> =
        reload.flatMapLatest {
            source().map<T, UiState<T>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error -> handleStreamError(error, message) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profileState = observeCloud("تعذّر تحميل الحساب", repository::observeProfile)
    val queueState = observeCloud("تعذّر تحميل الأسئلة", repository::observeQueue)
    val roundsState = observeCloud("تعذّر تحميل السجل", repository::observeRounds)

    fun retryCloud() {
        if (!canUseSession() || setupJob?.isActive == true) return
        prepareAccount("", refreshToken = true)
    }

    private fun prepareAccount(initial: String, refreshToken: Boolean = false) {
        _profileIssue.value = null
        setupJob = viewModelScope.launch {
            if (refreshToken) {
                try { FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await() }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    _profileIssue.value = "تعذر تجديد جلسة الحساب. تحقق من الإنترنت أو سجل الدخول مجدداً."
                    return@launch
                }
            }
            if (!canUseSession()) return@launch
            repository.ensureProfileExists(displayName, email, initial)
                .onFailure { _profileIssue.value = cloudMessage(it, "تعذر تهيئة الحساب") }
                .onSuccess { repository.pruneExpiredRounds() }
            if (refreshToken && canUseSession()) reload.update { it + 1 }
        }
    }

    private val consumerErrorHandler = CoroutineExceptionHandler { _, _ ->
        _messages.tryEmit("حدث خطأ غير متوقع أثناء معالجة التعليقات — تم الحفاظ على الجلسة")
    }

    private val roundTransitionLock = Any()

    @Volatile
    private var activeRoundGeneration: Long = 0L


    @Volatile
    private var userRequestedDisconnect: Boolean = false

    init {
        prepareAccount(initialTiktokUsername, refreshToken = true)
        if (com.example.BuildConfig.DEBUG) viewModelScope.launch {
            try {
                val user = FirebaseAuth.getInstance().currentUser
                _developerTools.value = user != null && user.uid == userId &&
                    user.getIdToken(true).await().claims["taraqub_developer"] == true
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _developerTools.value = false }
        }
        startCommentConsumer()
        observeGatewayEvents()
        observeQueueReconciliation()
    }

    private fun observeQueueReconciliation() {
        viewModelScope.launch {
            queueState.collect { state ->
                if (state is UiState.Success) {
                    val list = state.data
                    synchronized(roundTransitionLock) {
                        val current = _liveState.value
                        if (current.localPractice || current.isSavingRound || current.roundPendingSave) return@synchronized
                        if (current.roundStarted && !current.roundFinished) {
                            val frozen = frozenItem
                            val item = list.firstOrNull { frozen != null && it.id == frozen.id && it.itemInstanceId == frozen.itemInstanceId }
                            if (frozen == null || item == null || item.answers != frozen.answers || item.promptLabel != frozen.promptLabel) {
                                inbox.invalidate("Question changed during round")
                                publishIntegrity()
                                return@synchronized
                            }
                        }
                        val reconciled = reconcileActiveQueueState(current, list)
                        when (val action = reconciled.action) {
                            QueueEngineAction.None -> {
                                if (reconciled.state != current) {
                                    _liveState.value = reconciled.state
                                }
                            }
                            QueueEngineAction.ClearEngine -> {
                                clearEngine()
                                _liveState.value = reconciled.state
                            }
                            is QueueEngineAction.BindFreshRound -> {
                                bindEngine(action.item, false)
                                _liveState.value = reconciled.state
                            }
                        }
                    }
                }
            }
        }
    }

    private fun clearEngine() {
        activeRoundGeneration = matchEngine.clearRound()
        inbox.reset(activeRoundGeneration, null, System.nanoTime(), false)
        frozenItem = null
        latestAccepted = null
    }

    private fun bindEngine(item: QueueItem, running: Boolean) {
        val now = System.nanoTime()
        val source = if (running) liveGateway.currentIngressSource() else null
        // Freeze all matching options from one profile snapshot for this round.
        val matchProfile = currentProfile()
        activeRoundGeneration = matchEngine.startRound(
            itemId = item.id, itemInstanceId = item.itemInstanceId.trim(),
            rawAnswers = item.answers, smartArabicMatch = matchProfile.smartArabicMatch,
            startNano = now, wholeMessageOnly = true, winnerLimit = _liveState.value.winnerLimit,
            equivalentDigits = matchProfile.equivalentDigits, equivalentCommas = matchProfile.equivalentCommas
        )
        inbox.reset(activeRoundGeneration, source, now, running)
        if (running && source == null) inbox.invalidate("No active source")
        frozenItem = item.copy(answers = item.answers.toList())
        frozenMode = source?.mode ?: RoundMode.SIMULATION
        frozenUsername = _liveState.value.connectedUsername
        roundId = UUID.randomUUID().toString()
        latestAccepted = null
    }

    private fun publishIntegrity() {
        if (inbox.invalidReason != null && _liveState.value.roundIntegrityError == null) {
            val message = "تعذر ضمان اكتمال التعليقات؛ الجولة غير صالحة للحفظ. أعد ضبطها."
            _liveState.update { it.copy(roundIntegrityError = message, roundRunning = false, commentsPerSecond = 0, inboxStats = inbox.stats()) }
            _messages.tryEmit(message)
        }
    }

    private fun publishSnapshot(cps: Int? = null, winner: Boolean = false) {
        val snapshot = matchEngine.getSnapshot()
        val comment = latestAccepted
        _liveState.update { current ->
            current.copy(winners = snapshot.winners, processedCommentsCount = snapshot.processedCommentsCount,
                inboxStats = inbox.stats(),
                uniqueParticipants = snapshot.uniqueParticipants,
                commentsPerSecond = if (current.roundRunning) (cps ?: current.commentsPerSecond) else 0,
                latestCommentUser = comment?.let { it.displayName.ifBlank { it.uniqueUsername } }.orEmpty(),
                latestCommentPreview = if (current.answerVisibility == AnswerVisibilityState.REVEALED)
                    ArabicNormalizer.takeCodePoints(comment?.text.orEmpty(), 40) else "",
                lastWinnerTimestampMs = if (winner) System.currentTimeMillis() else current.lastWinnerTimestampMs)
        }
    }

    private fun startCommentConsumer() {
        liveGateway.setCompetitionSink(object : CompetitionIngressSink {
            override fun begin(source: IngressSource, receivedNano: Long): IngressTicket? = synchronized(roundTransitionLock) {
                if (!canUseSession() || liveGateway.currentIngressSource() != source) null
                else inbox.begin(source, receivedNano).also { publishIntegrity() }
            }
            override fun complete(ticket: IngressTicket, frame: IngressFrame) {
                synchronized(roundTransitionLock) {
                    if (!canUseSession()) return
                    inbox.complete(ticket, frame)
                    publishIntegrity()
                }
                wake.trySend(Unit)
            }
            override fun sourceLost(source: IngressSource) {
                synchronized(roundTransitionLock) {
                    inbox.sourceLost(source)
                    publishIntegrity()
                }
            }
        })
        viewModelScope.launch(Dispatchers.Default + consumerErrorHandler) {
            try {
                for (signal in wake) {
                    while (canUseSession()) {
                        val consumed = synchronized(roundTransitionLock) {
                            val comment = inbox.poll() ?: return@synchronized false
                            val result = matchEngine.processCommentWithSnapshot(comment)
                            inbox.processed()
                            latestAccepted = comment
                            if (matchEngine.isIntegrityLost()) inbox.invalidate("Participant/event tracking limit")
                            if (result.matchedWinner != null) publishSnapshot(winner = true)
                            publishIntegrity()
                            true
                        }
                        if (!consumed) break
                    }
                }
            } finally {
                synchronized(roundTransitionLock) {
                    if (canUseSession() && _liveState.value.roundStarted && !_liveState.value.roundFinished) {
                        inbox.invalidate("Consumer stopped", true)
                        publishIntegrity()
                    }
                }
            }
        }
        viewModelScope.launch(Dispatchers.Default + consumerErrorHandler) {
            var oldGeneration = Long.MIN_VALUE
            var oldCount = 0
            var oldNano = System.nanoTime()
            while (canUseSession()) {
                delay(100)
                synchronized(roundTransitionLock) {
                    if (oldGeneration != activeRoundGeneration) {
                        oldGeneration = activeRoundGeneration; oldCount = 0; oldNano = System.nanoTime()
                    }
                    if (_liveState.value.roundStarted && !_liveState.value.roundFinished) {
                        val now = System.nanoTime()
                        val count = matchEngine.getTotalCommentsProcessed()
                        val cps = if (now - oldNano >= 1_000_000_000L) {
                            ((count - oldCount) * 1_000_000_000L / (now - oldNano)).toInt().also {
                                oldCount = count; oldNano = now
                            }
                        } else null
                        publishSnapshot(cps)
                    }
                }
            }
        }
    }

    private fun controlsLocked(): Boolean = _liveState.value.let { it.isSavingRound || it.roundPendingSave }
    private fun queueEditBlocked(): Boolean = controlsLocked() || _liveState.value.let { it.roundStarted && !it.roundFinished }

    private fun observeGatewayEvents() {
        viewModelScope.launch {
            liveGateway.statusEvents.collect { event ->
                if (!canUseSession()) return@collect
                if (event is GatewayEvent.Error || event is GatewayEvent.Disconnected) appContext?.let { com.example.background.LiveConnectionService.stop(it) }
                synchronized(roundTransitionLock) { _liveState.update { state ->
                    applyGatewayEvent(
                        state = state,
                        event = event,
                        userInitiatedDisconnect = userRequestedDisconnect
                    )
                } }
            }
        }
    }

    private fun currentQueueItems(): List<QueueItem> =
        (queueState.value as? UiState.Success)?.data.orEmpty()

    private fun currentProfile(): UserProfile =
        (profileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = userId,
            displayName = displayName,
            email = email,
            tiktokUsername = _liveState.value.connectedUsername
        )

    fun currentActiveItem(): QueueItem? {
        if (_liveState.value.localPractice) return practiceQuestion
        val list = currentQueueItems()
        return resolveActiveQuestionByVersion(_liveState.value, list)
    }

    private fun isVersionPresentInQueue(version: QuestionVersion): Boolean =
        currentQueueItems().any { version.matches(it) }

    suspend fun verifyAndSaveOwnership(usernameInput: String): Boolean {
        if (!canUseSession()) return false
        val clean = ArabicNormalizer.sanitizeTikTokUsername(usernameInput)
        if (!ArabicNormalizer.isValidTikTokUsername(clean)) return false
        if (!repository.hasVerifiedBroadcastHandle(clean)) return false
        if (currentProfile().tiktokUsername != clean) repository.updateProfileSettings(mapOf("tiktokUsername" to clean)).getOrThrow()
        return canUseSession()
    }

    fun connectLiveStream(usernameInput: String) {
        if (!canUseSession()) return
        if (queueEditBlocked()) { _messages.tryEmit("أنهِ الجولة الحالية أو أعد ضبطها قبل تغيير الاتصال"); return }
        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(usernameInput)
        if (!ArabicNormalizer.isValidTikTokUsername(cleanUser)) {
            _messages.tryEmit("اكتب اسم حسابك على تيك توك بشكل صحيح")
            return
        }
        val profile = currentProfile()
        val endpoint = TikTokRelayPool.keyEndpoint(profile.wssBridgeUrl)
        val apiKey = endpoint?.let { securePrefs.getBridgeApiKey(it) }.orEmpty()
        userRequestedDisconnect = false
        viewModelScope.launch {
            val verified = try { repository.hasVerifiedBroadcastHandle(cleanUser) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { false }
            if (!verified || !canUseSession() || queueEditBlocked()) {
                _liveState.update { it.copy(connectionError = "لم يتم إثبات ملكية الحساب. تحقق رسميًا قبل تشغيل البث.") }
                _messages.tryEmit("يتطلب تشغيل البث إثبات ملكية الحساب")
                return@launch
            }
            if (appContext != null && !com.example.background.LiveConnectionService.start(appContext)) {
                _messages.tryEmit("تعذر تشغيل حماية الاتصال في الخلفية. افتح التطبيق وحاول مجدداً.")
                return@launch
            }
            _liveState.update { it.copy(connectedUsername = cleanUser, connectionError = null, isReconnecting = false) }
            executeLiveConnectWithPersist(
                startConnection = { liveGateway.connectLive(cleanUser, profile.wssBridgeUrl, apiKey) },
                persistUsername = { repository.updateProfileSettings(mapOf("tiktokUsername" to cleanUser)) },
                onConnecting = { _messages.tryEmit("جارٍ بدء الاتصال بالبث المباشر...") },
                onPersistFailure = {
                    _messages.tryEmit("تعذّر حفظ اسم الحساب في السحابة — سيستمر الاتصال محلياً")
                }
            )
        }
    }

    fun startSimulationStream(usernameInput: String, burstMode: Boolean = false, sample: Boolean = false) {
        if (!canUseSession() || !_developerTools.value) return
        if (queueEditBlocked() || _questionWrite.value.busy) {
            _messages.tryEmit("أنهِ الجولة أو أعد ضبطها وانتظر اكتمال الحفظ أولًا")
            return
        }
        if (liveGateway.currentIngressSource()?.mode == RoundMode.LIVE) {
            _messages.tryEmit("افصل البث المباشر قبل المحاكاة")
            return
        }
        val active = if (sample) practiceQuestion else currentActiveItem() ?: practiceQuestion
        val local = active === practiceQuestion
        if (local) {
            beforePractice = currentActiveItem()?.let { QuestionVersion(it.id, it.itemInstanceId.trim()) }
            beforePracticeUser = _liveState.value.connectedUsername
        }
        userRequestedDisconnect = false
        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(usernameInput)
            .ifBlank { currentProfile().tiktokUsername.ifBlank { "taraqqub_live" } }
        _liveState.update {
            it.copy(
                connectedUsername = cleanUser,
                simulationBurstMode = burstMode,
                connectionError = null,
                isReconnecting = false
            )
        }
        liveGateway.startSimulation(
            username = cleanUser,
            activeAnswersProvider = { if (local) practiceQuestion.answers else currentActiveItem()?.answers.orEmpty() },
            scope = viewModelScope,
            burstMode = burstMode
        )
        startFreshRoundInternal(active, running = true)
    }

    fun endPractice() {
        if (!_liveState.value.localPractice || controlsLocked()) return
        synchronized(roundTransitionLock) {
            inbox.close()
            clearEngine()
            val old = _liveState.value
            _liveState.value = old.copy(localPractice = false, roundStarted = false, roundRunning = false,
                roundFinished = false, roundIntegrityError = null, resultQuestionLabel = null, resultRoundMode = null,
                activeQueueItemId = null, activeQueueItemInstanceId = null, activeQueueIndex = 0,
                winners = emptyList(), uniqueParticipants = 0, processedCommentsCount = 0, commentsPerSecond = 0,
                latestCommentPreview = "", latestCommentUser = "", connectionStatus = LiveConnectionStatus.DISCONNECTED,
                connectedUsername = beforePracticeUser, simulationBurstMode = false, connectionError = null)
            val questions = currentQueueItems()
            (questions.firstOrNull { beforePractice?.matches(it) == true } ?: questions.firstOrNull())
                ?.let { startFreshRoundInternal(it, false) }
            beforePractice = null
        }
        liveGateway.disconnect()
    }

    fun stopLiveFromNotification() {
        userRequestedDisconnect = true
        liveGateway.disconnect()
        _liveState.update { it.copy(roundRunning = false, commentsPerSecond = 0, isReconnecting = false, reconnectAttempt = 0) }
        appContext?.let { com.example.background.LiveConnectionService.stop(it) }
    }

    fun disconnectStream() {
        if (!canUseSession() || controlsLocked()) return
        if (_liveState.value.localPractice) { endPractice(); return }
        userRequestedDisconnect = true
        liveGateway.disconnect()
        appContext?.let { com.example.background.LiveConnectionService.stop(it) }
        _liveState.update {
            it.copy(
                roundRunning = false,
                commentsPerSecond = 0,
                isReconnecting = false,
                reconnectAttempt = 0
            )
        }
    }

    private fun startFreshRoundInternal(item: QueueItem, running: Boolean) {
        synchronized(roundTransitionLock) {
            if (controlsLocked()) return
            if (running && liveGateway.currentIngressSource() == null) {
                _messages.tryEmit("اتصل بالبث أولاً")
                return
            }
            bindEngine(item, running)
            val idx = currentQueueItems().indexOfFirst { it.id == item.id }.coerceAtLeast(0)
            _liveState.update { it.copy(activeQueueItemId = item.id,
                activeQueueItemInstanceId = item.itemInstanceId.trim(), activeQueueIndex = idx,
                localPractice = item === practiceQuestion, roundStarted = running, roundRunning = running, roundFinished = false,
                resultRoundMode = if (running) frozenMode else null,
                resultQuestionLabel = if (running) item.promptLabel.ifBlank { "السؤال ${idx + 1}" } else null,
                roundPendingSave = false, roundIntegrityError = null,
                answerVisibility = AnswerVisibilityState.MASKED, winners = emptyList(),
                processedCommentsCount = 0, uniqueParticipants = 0, inboxStats = inbox.stats(), commentsPerSecond = 0,
                latestCommentUser = "", latestCommentPreview = "", lastWinnerTimestampMs = 0L) }
            publishIntegrity()
        }
    }

    fun startOrResumeRound() {
        if (!canUseSession()) return
        synchronized(roundTransitionLock) {
            val state = _liveState.value
            if (controlsLocked() || state.roundFinished || state.roundIntegrityError != null || state.roundRunning) return
            if (liveGateway.currentIngressSource() == null) {
                _messages.tryEmit("افحص اتصال البث أولاً")
                return
            }
            val active = currentActiveItem() ?: return
            if (state.roundStarted) {
                if (inbox.resume(liveGateway.currentIngressSource(), System.nanoTime())) {
                    _liveState.update { it.copy(roundRunning = true) }
                } else {
                    inbox.invalidate("Source changed")
                    publishIntegrity()
                }
            } else {
                if (active.parsedStatus == QueueItemStatus.COMPLETED && liveGateway.currentIngressSource()?.mode == RoundMode.LIVE) {
                    _messages.tryEmit("هذا السؤال مكتمل. اختر سؤالًا آخر من القائمة")
                    return
                }
                startFreshRoundInternal(active, running = true)
            }
        }
    }

    fun pauseRound() {
        if (!canUseSession()) return
        synchronized(roundTransitionLock) {
            if (controlsLocked()) return
            inbox.pause()
            publishSnapshot()
            _liveState.update { it.copy(roundRunning = false, commentsPerSecond = 0) }
        }
    }

    fun resetCurrentRound() {
        if (!canUseSession()) return
        if (_liveState.value.localPractice) { endPractice(); return }
        synchronized(roundTransitionLock) {
            if (controlsLocked()) return
            val active = currentActiveItem() ?: currentQueueItems().firstOrNull()
            if (active != null) {
                startFreshRoundInternal(active, running = false)
            } else {
                clearEngine()
                _liveState.update { it.copy(activeQueueItemId = null, activeQueueItemInstanceId = null,
                    activeQueueIndex = 0, roundStarted = false, roundRunning = false, roundFinished = false,
                    roundIntegrityError = null, winners = emptyList(), processedCommentsCount = 0,
                    uniqueParticipants = 0, answerVisibility = AnswerVisibilityState.MASKED,
                    latestCommentPreview = "", latestCommentUser = "", commentsPerSecond = 0) }
            }
        }
    }

    fun toggleRevealAnswer() {
        if (!canUseSession() || controlsLocked()) return
        synchronized(roundTransitionLock) {
            _liveState.update { current ->
                val next = if (current.answerVisibility == AnswerVisibilityState.REVEALED)
                    AnswerVisibilityState.MASKED else AnswerVisibilityState.REVEALED
                current.copy(answerVisibility = next, latestCommentPreview = "")
            }
        }
    }

    fun setPeeking(peeking: Boolean) {
        if (!canUseSession() || controlsLocked()) return
        _liveState.update { state ->
            if (state.answerVisibility == AnswerVisibilityState.REVEALED) state
            else state.copy(
                answerVisibility = if (peeking) AnswerVisibilityState.PEEKING else AnswerVisibilityState.MASKED
            )
        }
    }

    fun completeRoundAndAdvance() = completeRound(advanceAutomatically = true)

    fun finishAudienceRound() = completeRound(advanceAutomatically = false)

    fun startNextAudienceRound() {
        if (!canUseSession() || controlsLocked()) return
        if (_liveState.value.localPractice) { endPractice(); return }
        synchronized(roundTransitionLock) {
            val state = _liveState.value
            if (!state.roundFinished || state.roundIntegrityError != null || liveGateway.currentIngressSource() == null) return
            val next = currentQueueItems().drop(state.activeQueueIndex + 1).firstOrNull { it.parsedStatus != QueueItemStatus.COMPLETED }
            if (next != null) startFreshRoundInternal(next, running = true)
            else _messages.tryEmit("لا توجد جولة أخرى في الطابور")
        }
    }

    private fun completeRound(advanceAutomatically: Boolean) {
        if (!canUseSession()) return
        if (_liveState.value.localPractice) {
            if (advanceAutomatically) endPractice()
            else synchronized(roundTransitionLock) {
                inbox.pause()
                publishSnapshot()
                _liveState.update { it.copy(roundRunning = false, roundFinished = true, commentsPerSecond = 0) }
            }
            return
        }
        synchronized(roundTransitionLock) {
            val current = _liveState.value
            if (current.isSavingRound || !current.roundStarted || current.roundFinished || current.roundIntegrityError != null) return
            if (pendingCompletion == null) {
                if (!inbox.matches(liveGateway.currentIngressSource())) {
                    inbox.invalidate("Source lost before close", true); publishIntegrity(); return
                }
                inbox.close()
            }
            _liveState.update { it.copy(isSavingRound = true, roundRunning = false, commentsPerSecond = 0) }
        }
        viewModelScope.launch {
            try {
                val drained = withTimeoutOrNull(3000L) {
                    while (!synchronized(roundTransitionLock) { inbox.isDrained() || inbox.invalidReason != null }) delay(5)
                    true
                } ?: false
                val transition = synchronized(roundTransitionLock) {
                    if (!drained) inbox.invalidate("Drain deadline exceeded", true)
                    if (inbox.invalidReason != null) { publishIntegrity(); return@synchronized null }
                    pendingCompletion ?: run {
                        val frozen = frozenItem ?: return@synchronized null
                        val list = currentQueueItems()
                        val idx = list.indexOfFirst { it.id == frozen.id && it.itemInstanceId == frozen.itemInstanceId }
                        val actual = list.getOrNull(idx)
                        if (actual == null || actual.answers != frozen.answers || actual.promptLabel != frozen.promptLabel) {
                            inbox.invalidate("Question version changed"); publishIntegrity(); return@synchronized null
                        }
                        val snapshot = matchEngine.getSnapshot()
                        val next = if (advanceAutomatically && currentProfile().autoAdvanceQueue) list.getOrNull(idx + 1)?.takeIf {
                            it.parsedStatus != QueueItemStatus.COMPLETED
                        } else null
                        publishSnapshot()
                        CompletedRoundTransition(roundId, frozen, next, snapshot.winners.toList(),
                            snapshot.uniqueParticipants, frozenMode, frozenUsername, idx).also {
                            pendingCompletion = it
                            _liveState.update { state -> state.copy(roundPendingSave = true) }
                        }
                    }
                } ?: return@launch
                val result = repository.saveCompletedRound(
                    promptLabel = transition.item.promptLabel.ifBlank { "السؤال ${transition.index + 1}" },
                    revealedAnswer = "",
                    tiktokUsername = transition.username,
                    totalParticipants = transition.participants,
                    winners = transition.winners,
                    mode = transition.mode,
                    roundId = transition.id,
                    completedItem = transition.item,
                    nextItem = transition.next
                )
                if (result.isSuccess) {
                    synchronized(roundTransitionLock) {
                        pendingCompletion = null
                        _liveState.update { it.copy(roundPendingSave = false, roundFinished = true,
                            lastRoundSavedAtMs = System.currentTimeMillis(), isSavingRound = false) }
                        val next = transition.next
                        if (next != null && currentQueueItems().any { it.id == next.id && it.itemInstanceId == next.itemInstanceId && it.answers == next.answers && it.promptLabel == next.promptLabel }) {
                            startFreshRoundInternal(next, running = false)
                        }
                    }
                    _messages.tryEmit("تم حفظ الجولة بنجاح")
                } else {
                    _messages.tryEmit("تعذر تأكيد الحفظ؛ أعد المحاولة بنفس النتيجة دون بدء جولة جديدة")
                }
            } finally {
                _liveState.update { it.copy(isSavingRound = false) }
            }
        }
    }

    private data class CompletedRoundTransition(
        val id: String, val item: QueueItem, val next: QueueItem?,
        val winners: List<MatchedWinner>, val participants: Int, val mode: RoundMode,
        val username: String, val index: Int
    )

    fun selectQueueIndex(index: Int) {
        if (!canUseSession() || queueEditBlocked()) { _messages.tryEmit("أنهِ الجولة الحالية قبل اختيار سؤال آخر"); return }
        val item = currentQueueItems().getOrNull(index) ?: return
        synchronized(roundTransitionLock) {
            if (_liveState.value.activeQueueItemId == item.id &&
                _liveState.value.activeQueueItemInstanceId == item.itemInstanceId) return
            startFreshRoundInternal(item, running = false)
        }
    }

    fun setWinnerLimit(limit: Int) {
        if (!canUseSession() || queueEditBlocked()) return
        val safe = limit.coerceIn(1, 200)
        securePrefs.setWinnerLimit(safe)
        _liveState.update { it.copy(winnerLimit = safe) }
    }

    fun setWinnerDisplayMode(mode: WinnerDisplayMode) {
        if (!canUseSession()) return
        securePrefs.setWinnerDisplayMode(mode)
        _liveState.update { it.copy(winnerDisplayMode = mode) }
    }

    fun setAudienceBackground(path: String) {
        if (!canUseSession()) return
        runCatching { securePrefs.setAudienceBackground(path) }
            .onSuccess { _liveState.update { it.copy(audienceBackground = securePrefs.getAudienceBackground()) } }
            .onFailure { _messages.tryEmit("تعذر حفظ خلفية العرض") }
    }
    fun setAudienceDim(value: Float) {
        if (!canUseSession()) return
        securePrefs.setAudienceDim(value)
        _liveState.update { it.copy(audienceDim = value.coerceIn(.5f, .85f)) }
    }

    fun saveStreamBrand(name: String, logoPath: String?) {
        if (!canUseSession()) return
        val cleanName = ArabicNormalizer.sanitizeDisplayText(name, 36)
        runCatching {
            if (logoPath != null) securePrefs.setStreamLogoPath(logoPath)
            securePrefs.setStreamBrandName(cleanName)
            _liveState.update { current ->
                current.copy(streamBrandName = cleanName, streamLogoPath = securePrefs.getStreamLogoPath())
            }
        }.onSuccess { _messages.tryEmit("تم تحديث واجهة البث") }
            .onFailure { _messages.tryEmit("تعذّر حفظ صورة البث. حاول اختيار صورة أخرى.") }
    }

    private fun writeFailed(message: String) {
        _questionWrite.update { it.copy(busy = false, error = message) }
    }

    private fun writeSucceeded() {
        _questionWrite.update { QuestionWrite(completed = it.completed + 1) }
        if (queueState.value is UiState.Error) reload.update { it + 1 }
    }

    private fun allowWrite(): Boolean {
        if (_questionWrite.value.busy) return false
        if (!canUseSession()) { writeFailed("انتهت الجلسة. سجّل الدخول مجددًا"); return false }
        if (queueEditBlocked()) { writeFailed("أنهِ الجولة أو أعد ضبطها قبل تعديل الأسئلة"); return false }
        return true
    }

    fun addBulkQueueAnswers(rawInput: String, replaceExisting: Boolean) {
        if (!allowWrite()) return
        val parsed = runCatching { BulkQueueParser.parseLiteralLines(rawInput) }.getOrElse {
            writeFailed(it.message ?: "راجع الإجابات")
            return
        }
        if (parsed.isEmpty()) {
            writeFailed("اكتب إجابة واحدة على الأقل؛ كل جولة في سطر مستقل")
            return
        }
        val smart = currentProfile().smartArabicMatch
        val (preReplaceItemId, preReplaceInstanceId, preReplaceGen) = synchronized(roundTransitionLock) {
            Triple(
                _liveState.value.activeQueueItemId,
                _liveState.value.activeQueueItemInstanceId?.trim() ?: "",
                activeRoundGeneration
            )
        }
        _questionWrite.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            repository.addBulkQueueItems(
                entries = parsed,
                replaceExisting = replaceExisting,
                smartArabic = smart
            ).onSuccess { count ->
                writeSucceeded()
                if (replaceExisting) {
                    synchronized(roundTransitionLock) {
                        val currentGenAtSuccess = activeRoundGeneration
                        val currentId = _liveState.value.activeQueueItemId
                        // If snapshot reconciliation already bound a replacement question, do not clear it again;
                        // otherwise clear the pre-replacement round cleanly.
                        if (!queueEditBlocked() && (currentId == null || currentId == preReplaceItemId &&
                            (_liveState.value.activeQueueItemInstanceId?.trim() ?: "") == preReplaceInstanceId &&
                            currentGenAtSuccess == preReplaceGen)
                        ) {
                            clearEngine()
                            _liveState.update {
                                it.copy(
                                    activeQueueItemId = null,
                                    activeQueueItemInstanceId = null,
                                    activeQueueIndex = 0,
                                    roundStarted = false,
                                    roundRunning = false,
                                    winners = emptyList(),
                                    processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
                                    commentsPerSecond = 0
                                )
                            }
                        }
                    }
                }
                _messages.tryEmit("تم توزيع $count إجابة على $count سؤال بنجاح")
            }.onFailure {
                writeFailed(cloudMessage(it, "تعذّر حفظ الإجابات"))
            }
        }
    }

    fun addQueueAnswer(promptLabel: String, rawAnswersInput: String) {
        if (!allowWrite()) return
        val list = currentQueueItems()
        if (list.size >= 40) {
            writeFailed("وصل الطابور للحد الأقصى (40 سؤالاً)")
            return
        }
        if (rawAnswersInput.length > 4_000) {
            writeFailed("النص أطول من الحد المسموح")
            return
        }
        val answers = runCatching { ArabicNormalizer.parseAnswerVariants(rawAnswersInput) }.getOrElse {
            writeFailed(it.message ?: "راجع صيغ الإجابة")
            return
        }
        if (answers.isEmpty()) {
            writeFailed("أدخل صيغة واحدة على الأقل؛ كل صيغة في سطر مستقل")
            return
        }
        // Pick lowest unused slot within 0..39 to avoid colliding orderIndex after deletions
        val usedIndices = list.map { it.orderIndex.toInt() }.toSet()
        val safeOrder = (0..39).firstOrNull { it !in usedIndices } ?: list.size.coerceIn(0, 39)
        val smart = currentProfile().smartArabicMatch

        _questionWrite.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            repository.addQueueItem(
                orderIndex = safeOrder,
                promptLabel = ArabicNormalizer.sanitizeDisplayText(promptLabel, 80).ifBlank { "السؤال ${list.size + 1}" },
                answers = answers,
                smartArabic = smart
            ).onSuccess {
                writeSucceeded()
                _messages.tryEmit("أُضيف السؤال (${list.size + 1} من 40)")
            }.onFailure {
                writeFailed(cloudMessage(it, "تعذّر حفظ السؤال"))
            }
        }
    }

    fun updateQueueAnswer(item: QueueItem, promptLabel: String, rawAnswersInput: String) {
        if (!allowWrite()) return
        if (rawAnswersInput.length > 4_000) {
            writeFailed("النص أطول من الحد المسموح")
            return
        }
        val answers = runCatching { ArabicNormalizer.parseAnswerVariants(rawAnswersInput) }.getOrElse {
            writeFailed(it.message ?: "راجع صيغ الإجابة")
            return
        }
        if (answers.isEmpty()) {
            writeFailed("أدخل إجابة واحدة على الأقل")
            return
        }
        val smart = currentProfile().smartArabicMatch
        val capturedVersion = QuestionVersion(item.id, item.itemInstanceId.trim())
        val safePrompt = ArabicNormalizer.sanitizePromptLabel(
            promptLabel,
            ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
        ).ifBlank { item.promptLabel }

        _questionWrite.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val outcome = executeVersionedQueueUpdate(
                targetVersion = capturedVersion,
                isVersionStillCurrent = { isVersionPresentInQueue(capturedVersion) },
                updateRemote = { version ->
                    repository.updateQueueItem(
                        itemId = version.id,
                        promptLabel = safePrompt,
                        answers = answers,
                        smartArabic = smart,
                        expectedInstanceId = version.instanceId
                    )
                }
            )
            when (outcome) {
                RevealOutcome.Success -> {
                    writeSucceeded()
                    synchronized(roundTransitionLock) {
                        if (capturedVersion.matches(_liveState.value) && !queueEditBlocked()) {
                            bindEngine(item.copy(answers = answers, promptLabel = safePrompt), false)
                            _liveState.update {
                                it.copy(
                                    roundStarted = it.roundRunning,
                                    winners = emptyList(),
                                    processedCommentsCount = 0,
                    uniqueParticipants = 0, roundFinished = false, roundIntegrityError = null,
                                    commentsPerSecond = 0
                                )
                            }
                        }
                    }
                    _messages.tryEmit("تم تحديث الإجابة بأمان")
                }
                RevealOutcome.AbortedStaleVersion -> {
                    writeFailed("تغيّرت نسخة السؤال — أُلغي التعديل لحماية السؤال الجديد")
                }
                is RevealOutcome.Failed -> {
                    writeFailed("فشل تحديث الإجابة — تحقّق من الاتصال وأعد المحاولة")
                }
            }
        }
    }

    fun moveQueueItem(item: QueueItem, moveUp: Boolean) {
        if (!canUseSession() || queueEditBlocked()) { _messages.tryEmit("أوقف الجولة وأعد ضبطها قبل تعديل الأسئلة"); return }
        val list = currentQueueItems()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx == -1) return
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in list.indices) return
        viewModelScope.launch {
            executeSwapWithFeedback(
                swapRemote = {
                    repository.swapQueueOrder(
                        first = list[idx],
                        second = list[targetIdx],
                        firstNewIndex = targetIdx.coerceIn(0, 39),
                        secondNewIndex = idx.coerceIn(0, 39)
                    )
                },
                onFailure = {
                    _messages.tryEmit("تعذّر حفظ ترتيب الطابور — تحقّق من الاتصال وأعد المحاولة")
                }
            )
        }
    }

    fun deleteQueueItem(item: QueueItem) {
        if (!canUseSession() || queueEditBlocked()) { _messages.tryEmit("أوقف الجولة وأعد ضبطها قبل تعديل الأسئلة"); return }
        viewModelScope.launch {
            repository.deleteQueueItem(item.id)
                .onSuccess { _messages.tryEmit("تم حذف الإجابة من الطابور") }
                .onFailure { _messages.tryEmit("تعذّر الحذف") }
        }
    }

    fun deleteRoundHistory(roundId: String) {
        if (!canUseSession() || controlsLocked()) return
        viewModelScope.launch {
            repository.deleteRound(roundId)
                .onFailure { _messages.tryEmit("تعذّر حذف الجولة") }
        }
    }

    fun updateToggleSetting(key: String, value: Boolean) {
        if (!canUseSession() || controlsLocked()) return
        if (key in setOf("smartArabicMatch", "equivalentDigits", "equivalentCommas") &&
            _liveState.value.let { it.roundStarted && !it.roundFinished }) {
            _messages.tryEmit("أنهِ الجولة قبل تغيير قواعد المطابقة حفاظًا على العدالة")
            return
        }
        viewModelScope.launch {
            repository.updateProfileSettings(mapOf(key to value))
                .onFailure { _messages.tryEmit("تعذّر حفظ الإعداد") }
        }
    }

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        if (!canUseSession()) return
        securePrefs.setScreenPrivacyEnabled(enabled)
        _liveState.update { it.copy(screenPrivacyEnabled = enabled) }
        _messages.tryEmit(
            if (enabled) "تم تفعيل حماية الشاشة ضد التصوير واللقطات"
            else "تم إيقاف حماية الشاشة"
        )
    }

    fun saveConnectionSettings(
        tiktokUsername: String,
        wssBridgeUrl: String,
        developerTiktokUrl: String,
        bridgeApiKey: String
    ) {
        if (!canUseSession() || controlsLocked()) return
        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(tiktokUsername)
        val cleanWss = wssBridgeUrl.trim()
        val normalizedDev = developerTiktokUrl.trim().trimEnd('/')
        val cleanDevUrl = if (normalizedDev.isEmpty() || normalizedDev == "https://www.tiktok.com") {
            UserProfile.DEFAULT_DEV_TIKTOK_URL
        } else {
            developerTiktokUrl.trim()
        }

        if (cleanWss.length > 240) {
            _messages.tryEmit("طول قائمة روابط الخوادم يتجاوز الحد المسموح (240 حرفاً) — اختصر القائمة دون حذف أي جزء تلقائياً")
            return
        }
        if (!ArabicNormalizer.isValidWssUrl(cleanWss)) {
            _messages.tryEmit("أدخل من وسيط واحد إلى أربعة وسطاء WSS آمنين، يفصل بينهم سطر أو فاصلة")
            return
        }
        if (cleanDevUrl.length > 200) {
            _messages.tryEmit("رابط صفحة تيك توك طويل جداً (الحد الأقصى 200 حرف)")
            return
        }
        if (!ArabicNormalizer.isValidHttpsUrl(cleanDevUrl)) {
            _messages.tryEmit("رابط صفحة تيك توك يجب أن يبدأ بـ https:// فقط")
            return
        }

        val endpoint = TikTokRelayPool.keyEndpoint(cleanWss).orEmpty()
        if (securePrefs.saveBridgeApiKey(bridgeApiKey, endpoint).isFailure) {
            _messages.tryEmit("\u062a\u0639\u0630\u0631 \u062d\u0641\u0638 \u0645\u0641\u062a\u0627\u062d \u0627\u0644\u0648\u0633\u064a\u0637. \u062a\u062d\u0642\u0642 \u0645\u0646 \u0627\u0644\u0645\u0641\u062a\u0627\u062d \u0648\u0627\u0644\u0631\u0627\u0628\u0637.")
            return
        }
        _liveState.update {
            it.copy(
                connectedUsername = cleanUser,
                bridgeApiKeySet = bridgeApiKey.isNotBlank()
            )
        }

        viewModelScope.launch {
            repository.updateProfileSettings(
                mapOf(
                    "tiktokUsername" to cleanUser.take(40),
                    "wssBridgeUrl" to cleanWss,
                    "developerTiktokUrl" to cleanDevUrl
                )
            ).onSuccess {
                _messages.tryEmit("تم حفظ الإعدادات بنجاح")
            }.onFailure {
                _messages.tryEmit("تعذّر حفظ الإعدادات")
            }
        }
    }

    fun loadBridgeApiKey(): String = if (canUseSession()) securePrefs.getBridgeApiKey() else ""

    fun deleteAllUserDataAndSignOut(reauthenticate: suspend (FirebaseUser) -> Unit) {
        if (_liveState.value.isDeletingAccountData || !repository.isSessionActive()) return
        val user = FirebaseAuth.getInstance().currentUser?.takeIf { it.uid == userId } ?: return
        deletingOrDeleted = true
        _liveState.update { it.copy(isDeletingAccountData = true, roundRunning = false, connectionStatus = LiveConnectionStatus.DISCONNECTED, commentsPerSecond = 0) }
        liveGateway.disconnect()
        appContext?.let { com.example.background.LiveConnectionService.stop(it) }
        // Quiesce all pending session work. If deletion fails, retry or sign out and re-enter.
        viewModelScope.coroutineContext.cancelChildren()
        viewModelScope.launch {
            try {
                reauthenticate(user)
                check(repository.isSessionActive())
                com.example.auth.AccountVerificationApi.call("deleteAccountProofs", org.json.JSONObject())
                repository.deleteAllUserData().getOrThrow()
                check(repository.isSessionActive())
                securePrefs.clearAll()
                check(repository.isSessionActive())
                user.delete().await()
                teardownBeforeSignOut()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _messages.tryEmit("\u062a\u0639\u0630\u0631 \u0625\u0643\u0645\u0627\u0644 \u062d\u0630\u0641 \u0627\u0644\u062d\u0633\u0627\u0628. \u0623\u0639\u062f \u0627\u0644\u0645\u062d\u0627\u0648\u0644\u0629 \u0623\u0648 \u0633\u062c\u0651\u0644 \u0627\u0644\u062e\u0631\u0648\u062c.")
            } finally {
                _liveState.update { it.copy(isDeletingAccountData = false) }
            }
        }
    }

    fun teardownBeforeSignOut() {
        appContext?.let { com.example.background.LiveConnectionService.stop(it) }
        repository.closeSession()
        userRequestedDisconnect = true
        viewModelScope.cancel()
        liveGateway.release()
        liveGateway.setCompetitionSink(null)
        wake.cancel()
        synchronized(roundTransitionLock) {
            clearEngine()
            _liveState.value = LiveBoardState()
        }
    }

    override fun onCleared() {
        teardownBeforeSignOut()
        super.onCleared()
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.handleStreamError(
        error: Throwable,
        fallbackMessage: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val msg = cloudMessage(error, fallbackMessage)
        emit(UiState.Error(msg))
    }
}
