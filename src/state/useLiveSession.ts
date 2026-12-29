import { useCallback, useEffect, useRef, useState } from 'react';
import {
  deleteAllAccountData,
  loadLocalPrefs,
  loadProfile,
  loadQueue,
  loadRounds,
  saveLocalPrefs,
  saveProfile,
  saveQueue,
  saveRounds,
  type AccountLocalPrefs,
} from '../data/storage';
import { TikTokLiveGatewayClient, type GatewayEvent } from '../data/tiktokLiveGateway';
import {
  answerKey,
  isValidTikTokUsername,
  isValidWssUrl,
  parseAnswerVariants,
  sanitizeDisplayText,
  sanitizePromptLabel,
  sanitizeTikTokUsername,
} from '../domain/arabicNormalizer';
import { resolveActiveQuestionByVersion } from '../domain/audiencePresentation';
import { MAX_QUEUE_ITEMS, parseLiteralLines } from '../domain/bulkQueueParser';
import { LiveMatchEngine, nowNano } from '../domain/liveMatchEngine';
import { RoundEventInbox } from '../domain/roundEventInbox';
import {
  AnswerVisibilityState,
  EMPTY_INBOX_STATS,
  LiveConnectionStatus,
  PRACTICE_QUESTION,
  QueueItemStatus,
  ROUND_TTL_MS,
  RoundMode,
  type AuthUser,
  type LiveBoardState,
  type QueueItem,
  type QuestionWriteState,
  type RoundHistory,
  type UserProfile,
  type WinnerDisplayMode,
} from '../types/taraqqub';

function createInitialLiveState(user: AuthUser, prefs: AccountLocalPrefs, profile: UserProfile): LiveBoardState {
  return {
    connectionStatus: LiveConnectionStatus.DISCONNECTED,
    connectedUsername: sanitizeTikTokUsername(profile.tiktokUsername || (user.provider === 'tiktok' ? user.displayName : '')),
    connectionError: null,
    activeQueueItemId: null,
    activeQueueItemInstanceId: null,
    activeQueueIndex: 0,
    roundStarted: false,
    roundRunning: false,
    answerVisibility: AnswerVisibilityState.MASKED,
    winners: [],
    processedCommentsCount: 0,
    commentsPerSecond: 0,
    latestCommentPreview: '',
    latestCommentUser: '',
    lastRoundSavedAtMs: null,
    currentMode: RoundMode.SIMULATION,
    simulationBurstMode: false,
    bridgeApiKeySet: prefs.bridgeApiKey.trim().length > 0,
    screenPrivacyEnabled: prefs.screenPrivacyEnabled,
    lastWinnerTimestampMs: 0,
    isSavingRound: false,
    isDeletingAccountData: false,
    activeRelayLabel: '',
    activeRelayLatencyMs: 0,
    isReconnecting: false,
    reconnectAttempt: 0,
    winnerDisplayMode: prefs.winnerDisplayMode,
    winnerLimit: prefs.winnerLimit,
    streamBrandName: prefs.streamBrandName,
    roundIntegrityError: null,
    roundFinished: false,
    roundPendingSave: false,
    uniqueParticipants: 0,
    inboxStats: { ...EMPTY_INBOX_STATS },
    streamLogoDataUrl: prefs.streamLogoDataUrl,
    audienceBackgroundDataUrl: prefs.audienceBackgroundDataUrl,
    audienceDim: prefs.audienceDim,
    localPractice: false,
    resultRoundMode: null,
    resultQuestionLabel: null,
  };
}

function makeId(prefix: string): string {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 8)}`;
}

export function useLiveSession(user: AuthUser, onSignedOut: () => void) {
  const initialPrefs = useRef<AccountLocalPrefs | null>(null);
  const initialProfile = useRef<UserProfile | null>(null);

  if (!initialPrefs.current) {
    initialPrefs.current = loadLocalPrefs(user.uid);
  }
  if (!initialProfile.current) {
    initialProfile.current = loadProfile(user);
  }

  const [profile, setProfile] = useState<UserProfile>(initialProfile.current);
  const [queueItems, setQueueItems] = useState<QueueItem[]>(() => loadQueue(user.uid));
  const [rounds, setRounds] = useState<RoundHistory[]>(() => loadRounds(user.uid));
  const [prefs, setPrefs] = useState<AccountLocalPrefs>(initialPrefs.current);
  const [liveState, setLiveState] = useState<LiveBoardState>(() =>
    createInitialLiveState(user, initialPrefs.current!, initialProfile.current!)
  );
  const [writeState, setWriteState] = useState<QuestionWriteState>({ busy: false, error: null, completed: 0 });
  const [notice, setNotice] = useState<string | null>(null);
  const [developerTools] = useState(true);

  const matchEngineRef = useRef(new LiveMatchEngine());
  const inboxRef = useRef(new RoundEventInbox());
  const gatewayRef = useRef(new TikTokLiveGatewayClient());

  const profileRef = useRef(profile);
  const queueRef = useRef(queueItems);
  const liveRef = useRef(liveState);
  const roundsRef = useRef(rounds);
  const prefsRef = useRef(prefs);

  const frozenItemRef = useRef<QueueItem | null>(null);
  const frozenModeRef = useRef<RoundMode>(RoundMode.SIMULATION);
  const frozenUsernameRef = useRef('');
  const latestCommentRef = useRef<{ user: string; text: string } | null>(null);
  const userRequestedDisconnectRef = useRef(false);
  const beforePracticeRef = useRef<{ id: string; instanceId: string } | null>(null);
  const beforePracticeUserRef = useRef('');
  const cpsTrackerRef = useRef({ gen: -1, count: 0, nano: nowNano() });

  profileRef.current = profile;
  queueRef.current = queueItems;
  liveRef.current = liveState;
  roundsRef.current = rounds;
  prefsRef.current = prefs;

  const showMessage = useCallback((msg: string) => {
    setNotice(msg);
  }, []);

  useEffect(() => {
    if (!notice) return;
    const t = window.setTimeout(() => setNotice(null), 4200);
    return () => window.clearTimeout(t);
  }, [notice]);

  const updatePrefs = useCallback(
    (patch: Partial<AccountLocalPrefs>) => {
      const next = { ...prefsRef.current, ...patch };
      prefsRef.current = next;
      setPrefs(next);
      saveLocalPrefs(user.uid, next);
    },
    [user.uid]
  );

  const persistProfile = useCallback((next: UserProfile) => {
    profileRef.current = next;
    setProfile(next);
    saveProfile(next);
  }, []);

  const persistQueue = useCallback(
    (next: QueueItem[]) => {
      queueRef.current = next;
      setQueueItems(next);
      saveQueue(user.uid, next);
    },
    [user.uid]
  );

  const persistRounds = useCallback(
    (next: RoundHistory[]) => {
      const cutoff = Date.now() - ROUND_TTL_MS;
      const pruned = next.filter((r) => r.createdAtMs >= cutoff).sort((a, b) => b.createdAtMs - a.createdAtMs);
      roundsRef.current = pruned;
      setRounds(pruned);
      saveRounds(user.uid, pruned);
    },
    [user.uid]
  );

  const publishIntegrity = useCallback(() => {
    if (inboxRef.current.invalidReason !== null && liveRef.current.roundIntegrityError === null) {
      const msg = 'تعذر ضمان اكتمال التعليقات؛ الجولة غير صالحة للحفظ. أعد ضبطها.';
      setLiveState((prev) => ({
        ...prev,
        roundIntegrityError: msg,
        roundRunning: false,
        commentsPerSecond: 0,
        inboxStats: inboxRef.current.stats(),
      }));
      showMessage(msg);
    }
  }, [showMessage]);

  const publishSnapshot = useCallback((cps?: number, winnerArrived = false) => {
    const snap = matchEngineRef.current.getSnapshot();
    const latest = latestCommentRef.current;
    setLiveState((prev) => ({
      ...prev,
      winners: snap.winners,
      processedCommentsCount: snap.processedCommentsCount,
      uniqueParticipants: snap.uniqueParticipants,
      inboxStats: inboxRef.current.stats(),
      commentsPerSecond: prev.roundRunning ? (cps ?? prev.commentsPerSecond) : 0,
      latestCommentUser: latest?.user ?? '',
      latestCommentPreview: prev.answerVisibility === AnswerVisibilityState.REVEALED ? latest?.text ?? '' : '',
      lastWinnerTimestampMs: winnerArrived ? Date.now() : prev.lastWinnerTimestampMs,
    }));
  }, []);

  const clearEngine = useCallback(() => {
    const gen = matchEngineRef.current.clearRound();
    inboxRef.current.reset(gen, null, nowNano(), false);
    frozenItemRef.current = null;
    latestCommentRef.current = null;
  }, []);

  const bindEngine = useCallback((item: QueueItem, running: boolean) => {
    const now = nowNano();
    const source = running ? gatewayRef.current.currentIngressSource() : null;
    const p = profileRef.current;
    const gen = matchEngineRef.current.startRound({
      itemId: item.id,
      itemInstanceId: item.itemInstanceId.trim(),
      rawAnswers: item.answers,
      smartArabicMatch: p.smartArabicMatch,
      startNano: now,
      wholeMessageOnly: true,
      winnerLimit: liveRef.current.winnerLimit,
      equivalentDigits: p.equivalentDigits,
      equivalentCommas: p.equivalentCommas,
    });
    inboxRef.current.reset(gen, source, now, running);
    if (running && !source) {
      inboxRef.current.invalidate('No active source');
    }
    frozenItemRef.current = { ...item, answers: [...item.answers] };
    frozenModeRef.current = source?.mode ?? RoundMode.SIMULATION;
    frozenUsernameRef.current = liveRef.current.connectedUsername;
    latestCommentRef.current = null;
    cpsTrackerRef.current = { gen, count: 0, nano: now };
  }, []);

  // Wire gateway ingress + status events + 100ms consumer/CPS flush loop
  useEffect(() => {
    const gateway = gatewayRef.current;
    const inbox = inboxRef.current;
    const engine = matchEngineRef.current;

    gateway.setCompetitionSink({
      begin(source, receivedNano) {
        const cur = gateway.currentIngressSource();
        if (!cur || cur.connectionId !== source.connectionId || cur.mode !== source.mode) return null;
        const ticket = inbox.begin(source, receivedNano);
        if (!ticket) publishIntegrity();
        return ticket;
      },
      complete(ticket, frame) {
        inbox.complete(ticket, frame);
        publishIntegrity();
        // Drain FIFO synchronously in micro-batch to avoid waiting on timers
        let matched = false;
        while (true) {
          const comment = inbox.poll();
          if (!comment) break;
          const res = engine.processCommentWithSnapshot(comment);
          inbox.processed();
          latestCommentRef.current = {
            user: comment.displayName || comment.uniqueUsername,
            text: comment.text.slice(0, 40),
          };
          if (engine.isIntegrityLost()) inbox.invalidate('Participant/event tracking limit');
          if (res.matchedWinner) matched = true;
        }
        if (matched) publishSnapshot(undefined, true);
        publishIntegrity();
      },
      sourceLost(source) {
        inbox.sourceLost(source);
        publishIntegrity();
      },
    });

    const unsubStatus = gateway.onStatus((event: GatewayEvent) => {
      setLiveState((prev) => {
        switch (event.type) {
          case 'connecting':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.CONNECTING,
              connectionError: null,
              isReconnecting: false,
              reconnectAttempt: 0,
            };
          case 'reconnecting':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.CONNECTING,
              connectionError: event.message,
              isReconnecting: true,
              reconnectAttempt: event.attempt,
              commentsPerSecond: 0,
            };
          case 'connected_live':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.CONNECTED_LIVE,
              connectedUsername: event.username,
              currentMode: RoundMode.LIVE,
              simulationBurstMode: false,
              connectionError: null,
              activeRelayLabel: event.relayLabel,
              activeRelayLatencyMs: event.latencyMs,
              isReconnecting: false,
              reconnectAttempt: 0,
            };
          case 'connected_simulation':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.CONNECTED_SIMULATION,
              connectedUsername: event.username,
              currentMode: RoundMode.SIMULATION,
              connectionError: null,
              activeRelayLabel: 'تجربة محلية',
              activeRelayLatencyMs: 0,
              isReconnecting: false,
              reconnectAttempt: 0,
            };
          case 'disconnected':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.DISCONNECTED,
              roundRunning: userRequestedDisconnectRef.current ? false : prev.roundRunning,
              commentsPerSecond: 0,
              activeRelayLabel: '',
              activeRelayLatencyMs: 0,
              isReconnecting: false,
              reconnectAttempt: 0,
            };
          case 'error':
            return {
              ...prev,
              connectionStatus: LiveConnectionStatus.ERROR,
              connectionError: event.message,
              commentsPerSecond: 0,
              activeRelayLabel: '',
              activeRelayLatencyMs: 0,
              isReconnecting: false,
              reconnectAttempt: 0,
            };
        }
      });
    });

    const interval = window.setInterval(() => {
      const cur = liveRef.current;
      if (!cur.roundStarted || cur.roundFinished) return;
      const now = nowNano();
      const count = engine.getTotalCommentsProcessed();
      const tracker = cpsTrackerRef.current;
      let cps: number | undefined;
      if (now - tracker.nano >= 1_000_000_000) {
        cps = Math.round(((count - tracker.count) * 1_000_000_000) / (now - tracker.nano));
        tracker.count = count;
        tracker.nano = now;
      }
      publishSnapshot(cps);
    }, 100);

    return () => {
      window.clearInterval(interval);
      unsubStatus();
      gateway.disconnect();
    };
  }, [publishIntegrity, publishSnapshot]);

  // Reconcile active queue item when queue changes
  useEffect(() => {
    const cur = liveRef.current;
    if (cur.localPractice || cur.isSavingRound || cur.roundPendingSave) return;

    if (queueItems.length === 0) {
      if (
        cur.activeQueueItemId !== null ||
        cur.roundStarted ||
        cur.winners.length > 0 ||
        cur.processedCommentsCount > 0
      ) {
        clearEngine();
        setLiveState((prev) => ({
          ...prev,
          activeQueueItemId: null,
          activeQueueItemInstanceId: null,
          activeQueueIndex: 0,
          roundRunning: false,
          roundStarted: false,
          roundFinished: false,
          roundIntegrityError: null,
          answerVisibility: AnswerVisibilityState.MASKED,
          winners: [],
          processedCommentsCount: 0,
          uniqueParticipants: 0,
          commentsPerSecond: 0,
        }));
      }
      return;
    }

    if (cur.roundStarted && !cur.roundFinished) {
      const frozen = frozenItemRef.current;
      const match = queueItems.find((q) => frozen && q.id === frozen.id && q.itemInstanceId === frozen.itemInstanceId);
      if (
        !frozen ||
        !match ||
        match.promptLabel !== frozen.promptLabel ||
        match.answers.join('\0') !== frozen.answers.join('\0')
      ) {
        inboxRef.current.invalidate('Question changed during round');
        publishIntegrity();
      }
      return;
    }

    if (cur.activeQueueItemId) {
      const idx = queueItems.findIndex((q) => q.id === cur.activeQueueItemId);
      if (idx >= 0) {
        const found = queueItems[idx];
        if (found.itemInstanceId.trim() === (cur.activeQueueItemInstanceId ?? '').trim()) {
          if (idx !== cur.activeQueueIndex) {
            setLiveState((prev) => ({ ...prev, activeQueueIndex: idx }));
          }
          return;
        }
        bindEngine(found, false);
        setLiveState((prev) => ({
          ...prev,
          activeQueueItemId: found.id,
          activeQueueItemInstanceId: found.itemInstanceId.trim(),
          activeQueueIndex: idx,
          roundRunning: false,
          roundStarted: false,
          roundFinished: false,
          roundIntegrityError: null,
          answerVisibility: AnswerVisibilityState.MASKED,
          winners: [],
          processedCommentsCount: 0,
          uniqueParticipants: 0,
          commentsPerSecond: 0,
        }));
        return;
      }
    }

    const safeIdx = Math.max(0, Math.min(cur.activeQueueIndex, queueItems.length - 1));
    const target = queueItems[safeIdx];
    bindEngine(target, false);
    setLiveState((prev) => ({
      ...prev,
      activeQueueItemId: target.id,
      activeQueueItemInstanceId: target.itemInstanceId.trim(),
      activeQueueIndex: safeIdx,
      roundStarted: false,
      roundRunning: false,
      roundFinished: false,
      roundIntegrityError: null,
      answerVisibility: AnswerVisibilityState.MASKED,
      winners: [],
      processedCommentsCount: 0,
      uniqueParticipants: 0,
      commentsPerSecond: 0,
    }));
  }, [queueItems, bindEngine, clearEngine, publishIntegrity]);

  const currentActiveItem = useCallback((): QueueItem | null => {
    if (liveRef.current.localPractice) return PRACTICE_QUESTION;
    return resolveActiveQuestionByVersion(liveRef.current, queueRef.current);
  }, []);

  const startFreshRound = useCallback(
    (item: QueueItem, running: boolean) => {
      if (liveRef.current.isSavingRound || liveRef.current.roundPendingSave) return;
      if (running && !gatewayRef.current.currentIngressSource()) {
        showMessage('اتصل بالبث أولاً');
        return;
      }
      bindEngine(item, running);
      const isPractice = item.id === PRACTICE_QUESTION.id;
      const idx = isPractice ? 0 : Math.max(0, queueRef.current.findIndex((q) => q.id === item.id));
      setLiveState((prev) => ({
        ...prev,
        activeQueueItemId: item.id,
        activeQueueItemInstanceId: item.itemInstanceId.trim(),
        activeQueueIndex: idx,
        localPractice: isPractice,
        roundStarted: running,
        roundRunning: running,
        roundFinished: false,
        resultRoundMode: running ? frozenModeRef.current : null,
        resultQuestionLabel: running ? item.promptLabel || `السؤال ${idx + 1}` : null,
        roundPendingSave: false,
        roundIntegrityError: null,
        answerVisibility: AnswerVisibilityState.MASKED,
        winners: [],
        processedCommentsCount: 0,
        uniqueParticipants: 0,
        inboxStats: inboxRef.current.stats(),
        commentsPerSecond: 0,
        latestCommentUser: '',
        latestCommentPreview: '',
        lastWinnerTimestampMs: 0,
      }));
      publishIntegrity();
    },
    [bindEngine, publishIntegrity, showMessage]
  );

  const verifyAndSaveOwnership = useCallback(
    (usernameInput: string): boolean => {
      const clean = sanitizeTikTokUsername(usernameInput);
      if (!isValidTikTokUsername(clean)) return false;
      persistProfile({
        ...profileRef.current,
        tiktokUsername: clean,
        verifiedHandle: clean,
      });
      setLiveState((prev) => ({ ...prev, connectedUsername: clean }));
      return true;
    },
    [persistProfile]
  );

  const connectLiveStream = useCallback(
    (usernameInput: string) => {
      const cur = liveRef.current;
      if (cur.isSavingRound || (cur.roundStarted && !cur.roundFinished)) {
        showMessage('أنهِ الجولة الحالية أو أعد ضبطها قبل تغيير الاتصال');
        return;
      }
      const clean = sanitizeTikTokUsername(usernameInput);
      if (!isValidTikTokUsername(clean)) {
        showMessage('اكتب اسم حسابك على تيك توك بشكل صحيح');
        return;
      }
      if (!profileRef.current.verifiedHandle || profileRef.current.verifiedHandle.toLowerCase() !== clean.toLowerCase()) {
        setLiveState((prev) => ({
          ...prev,
          connectionError: 'لم يتم إثبات ملكية الحساب. تحقق قبل تشغيل البث.',
        }));
        showMessage('يتطلب تشغيل البث إثبات ملكية الحساب');
        return;
      }
      userRequestedDisconnectRef.current = false;
      setLiveState((prev) => ({ ...prev, connectedUsername: clean, connectionError: null, isReconnecting: false }));
      persistProfile({ ...profileRef.current, tiktokUsername: clean });
      showMessage('جارٍ بدء الاتصال بالبث المباشر…');
      gatewayRef.current.connectLive(clean, profileRef.current.wssBridgeUrl);
    },
    [persistProfile, showMessage]
  );

  const startSimulationStream = useCallback(
    (usernameInput: string, burstMode = false, sample = false) => {
      const cur = liveRef.current;
      if (cur.isSavingRound || (cur.roundStarted && !cur.roundFinished)) {
        showMessage('أنهِ الجولة أو أعد ضبطها أولًا');
        return;
      }
      if (gatewayRef.current.currentIngressSource()?.mode === RoundMode.LIVE) {
        showMessage('افصل البث المباشر قبل المحاكاة');
        return;
      }
      const active = sample ? PRACTICE_QUESTION : currentActiveItem() ?? PRACTICE_QUESTION;
      const isLocal = active.id === PRACTICE_QUESTION.id;
      if (isLocal) {
        const curItem = currentActiveItem();
        beforePracticeRef.current = curItem ? { id: curItem.id, instanceId: curItem.itemInstanceId.trim() } : null;
        beforePracticeUserRef.current = cur.connectedUsername;
      }
      userRequestedDisconnectRef.current = false;
      const cleanUser = sanitizeTikTokUsername(usernameInput) || profileRef.current.tiktokUsername || 'taraqqub_live';
      setLiveState((prev) => ({
        ...prev,
        connectedUsername: cleanUser,
        simulationBurstMode: burstMode,
        connectionError: null,
        isReconnecting: false,
      }));
      gatewayRef.current.startSimulation(
        cleanUser,
        () => (isLocal ? PRACTICE_QUESTION.answers : currentActiveItem()?.answers ?? []),
        burstMode
      );
      startFreshRound(active, true);
    },
    [currentActiveItem, showMessage, startFreshRound]
  );

  const endPractice = useCallback(() => {
    if (!liveRef.current.localPractice) return;
    inboxRef.current.close();
    clearEngine();
    gatewayRef.current.disconnect();
    const prevUser = beforePracticeUserRef.current;
    const prevRef = beforePracticeRef.current;
    beforePracticeRef.current = null;
    setLiveState((prev) => ({
      ...prev,
      localPractice: false,
      roundStarted: false,
      roundRunning: false,
      roundFinished: false,
      roundIntegrityError: null,
      resultQuestionLabel: null,
      resultRoundMode: null,
      activeQueueItemId: null,
      activeQueueItemInstanceId: null,
      activeQueueIndex: 0,
      winners: [],
      uniqueParticipants: 0,
      processedCommentsCount: 0,
      commentsPerSecond: 0,
      latestCommentPreview: '',
      latestCommentUser: '',
      connectionStatus: LiveConnectionStatus.DISCONNECTED,
      connectedUsername: prevUser,
      simulationBurstMode: false,
      connectionError: null,
    }));
    const restore =
      queueRef.current.find((q) => prevRef && q.id === prevRef.id && q.itemInstanceId.trim() === prevRef.instanceId) ??
      queueRef.current[0];
    if (restore) startFreshRound(restore, false);
  }, [clearEngine, startFreshRound]);

  const disconnectStream = useCallback(() => {
    if (liveRef.current.localPractice) {
      endPractice();
      return;
    }
    userRequestedDisconnectRef.current = true;
    gatewayRef.current.disconnect();
    setLiveState((prev) => ({
      ...prev,
      roundRunning: false,
      commentsPerSecond: 0,
      isReconnecting: false,
      reconnectAttempt: 0,
    }));
  }, [endPractice]);

  const startOrResumeRound = useCallback(() => {
    const cur = liveRef.current;
    if (cur.isSavingRound || cur.roundFinished || cur.roundIntegrityError !== null || cur.roundRunning) return;
    const source = gatewayRef.current.currentIngressSource();
    if (!source) {
      showMessage('افحص اتصال البث أولاً أو شغّل المحاكاة المحلية');
      return;
    }
    const active = currentActiveItem();
    if (!active) return;
    if (cur.roundStarted) {
      if (inboxRef.current.resume(source, nowNano())) {
        setLiveState((prev) => ({ ...prev, roundRunning: true }));
      } else {
        inboxRef.current.invalidate('Source changed');
        publishIntegrity();
      }
    } else {
      if (active.status === QueueItemStatus.COMPLETED && source.mode === RoundMode.LIVE) {
        showMessage('هذا السؤال مكتمل. اختر سؤالًا آخر من القائمة');
        return;
      }
      startFreshRound(active, true);
    }
  }, [currentActiveItem, publishIntegrity, showMessage, startFreshRound]);

  const pauseRound = useCallback(() => {
    inboxRef.current.pause();
    publishSnapshot();
    setLiveState((prev) => ({ ...prev, roundRunning: false, commentsPerSecond: 0 }));
  }, [publishSnapshot]);

  const resetCurrentRound = useCallback(() => {
    if (liveRef.current.localPractice) {
      endPractice();
      return;
    }
    const active = currentActiveItem() ?? queueRef.current[0];
    if (active) {
      startFreshRound(active, false);
    } else {
      clearEngine();
      setLiveState((prev) => ({
        ...prev,
        activeQueueItemId: null,
        activeQueueItemInstanceId: null,
        activeQueueIndex: 0,
        roundStarted: false,
        roundRunning: false,
        roundFinished: false,
        roundIntegrityError: null,
        winners: [],
        processedCommentsCount: 0,
        uniqueParticipants: 0,
        answerVisibility: AnswerVisibilityState.MASKED,
        latestCommentPreview: '',
        latestCommentUser: '',
        commentsPerSecond: 0,
      }));
    }
  }, [clearEngine, currentActiveItem, endPractice, startFreshRound]);

  const completeRound = useCallback(
    (advanceAutomatically: boolean) => {
      const cur = liveRef.current;
      if (cur.localPractice) {
        endPractice();
        return;
      }
      if (!cur.roundStarted || cur.roundFinished || cur.isSavingRound || cur.roundIntegrityError !== null) return;

      inboxRef.current.close();
      const snap = matchEngineRef.current.getSnapshot();
      const frozen = frozenItemRef.current;
      if (!frozen) return;

      const roundRecord: RoundHistory = {
        id: makeId('round'),
        userId: user.uid,
        promptLabel: frozen.promptLabel || `الجولة ${cur.activeQueueIndex + 1}`,
        revealedAnswer: frozen.answers[0] || '',
        tiktokUsername: frozenUsernameRef.current || cur.connectedUsername,
        totalParticipants: snap.uniqueParticipants,
        topWinners: snap.winners.map((w) => ({
          rank: w.rank,
          username: w.displayName || w.uniqueUsername,
          comment: w.commentText,
          deltaMs: w.deltaFromStartMs,
        })),
        mode: frozenModeRef.current,
        createdAtMs: Date.now(),
      };

      persistRounds([roundRecord, ...roundsRef.current]);

      const nextQueue = queueRef.current.map((q) =>
        q.id === frozen.id && q.itemInstanceId === frozen.itemInstanceId
          ? { ...q, status: QueueItemStatus.COMPLETED, updatedAtMs: Date.now() }
          : q
      );
      persistQueue(nextQueue);

      setLiveState((prev) => ({
        ...prev,
        winners: snap.winners,
        uniqueParticipants: snap.uniqueParticipants,
        processedCommentsCount: snap.processedCommentsCount,
        roundRunning: false,
        roundFinished: true,
        isSavingRound: false,
        roundPendingSave: false,
        commentsPerSecond: 0,
        lastRoundSavedAtMs: Date.now(),
      }));
      showMessage('تم حفظ نتائج الجولة في السجل');

      if (advanceAutomatically) {
        const nextItem = nextQueue.slice(cur.activeQueueIndex + 1).find((q) => q.status !== QueueItemStatus.COMPLETED);
        if (nextItem) {
          startFreshRound(nextItem, false);
        }
      }
    },
    [endPractice, persistQueue, persistRounds, showMessage, startFreshRound, user.uid]
  );

  const startNextAudienceRound = useCallback(() => {
    if (liveRef.current.localPractice) {
      endPractice();
      return;
    }
    const cur = liveRef.current;
    if (!cur.roundFinished || cur.roundIntegrityError !== null || !gatewayRef.current.currentIngressSource()) return;
    const next = queueRef.current.slice(cur.activeQueueIndex + 1).find((q) => q.status !== QueueItemStatus.COMPLETED);
    if (next) startFreshRound(next, true);
    else showMessage('لا توجد جولة أخرى في الطابور');
  }, [endPractice, showMessage, startFreshRound]);

  const setWinnerDisplayMode = useCallback(
    (mode: WinnerDisplayMode) => {
      updatePrefs({ winnerDisplayMode: mode });
      setLiveState((prev) => ({ ...prev, winnerDisplayMode: mode }));
    },
    [updatePrefs]
  );

  const setWinnerLimit = useCallback(
    (limit: number) => {
      const clamped = Math.max(1, Math.min(200, Math.floor(limit)));
      updatePrefs({ winnerLimit: clamped });
      setLiveState((prev) => ({ ...prev, winnerLimit: clamped }));
      showMessage(clamped === 200 ? 'تم ضبط الحد على 200 فائز' : `تم ضبط حد الفائزين: ${clamped}`);
    },
    [showMessage, updatePrefs]
  );

  const saveStreamBrand = useCallback(
    (name: string, logoDataUrl?: string | null) => {
      const cleanName = sanitizeDisplayText(name, 36);
      const patch: Partial<AccountLocalPrefs> = { streamBrandName: cleanName };
      if (logoDataUrl !== undefined && logoDataUrl !== null) {
        patch.streamLogoDataUrl = logoDataUrl;
      }
      updatePrefs(patch);
      setLiveState((prev) => ({
        ...prev,
        streamBrandName: cleanName,
        streamLogoDataUrl: logoDataUrl !== undefined && logoDataUrl !== null ? logoDataUrl : prev.streamLogoDataUrl,
      }));
      showMessage('تم حفظ هوية صفحة العرض');
    },
    [showMessage, updatePrefs]
  );

  const setAudienceBackground = useCallback(
    (dataUrl: string) => {
      updatePrefs({ audienceBackgroundDataUrl: dataUrl });
      setLiveState((prev) => ({ ...prev, audienceBackgroundDataUrl: dataUrl }));
    },
    [updatePrefs]
  );

  const setAudienceDim = useCallback(
    (dim: number) => {
      const clamped = Math.max(0.5, Math.min(0.85, dim));
      updatePrefs({ audienceDim: clamped });
      setLiveState((prev) => ({ ...prev, audienceDim: clamped }));
    },
    [updatePrefs]
  );

  const setScreenPrivacyEnabled = useCallback(
    (enabled: boolean) => {
      updatePrefs({ screenPrivacyEnabled: enabled });
      setLiveState((prev) => ({ ...prev, screenPrivacyEnabled: enabled }));
    },
    [updatePrefs]
  );

  const updateToggleSetting = useCallback(
    (key: keyof Pick<UserProfile, 'showAvatars' | 'autoAdvanceQueue' | 'smartArabicMatch' | 'equivalentDigits' | 'equivalentCommas' | 'privacyMaskInQueue'>, value: boolean) => {
      persistProfile({ ...profileRef.current, [key]: value });
    },
    [persistProfile]
  );

  const saveConnectionSettings = useCallback(
    (tiktokUser: string, wssUrl: string, apiKey: string) => {
      const cleanHandle = sanitizeTikTokUsername(tiktokUser);
      if (cleanHandle && !isValidTikTokUsername(cleanHandle)) {
        showMessage('اسم حساب TikTok غير صالح');
        return;
      }
      const trimmedWss = wssUrl.trim();
      if (trimmedWss && !isValidWssUrl(trimmedWss)) {
        showMessage('عنوان الوسيط غير صالح (استخدم wss:// فقط، بحد أقصى 4 عناوين)');
        return;
      }
      persistProfile({
        ...profileRef.current,
        tiktokUsername: cleanHandle,
        wssBridgeUrl: trimmedWss,
      });
      updatePrefs({ bridgeApiKey: apiKey.trim() });
      setLiveState((prev) => ({
        ...prev,
        connectedUsername: cleanHandle,
        bridgeApiKeySet: apiKey.trim().length > 0,
      }));
      showMessage('تم حفظ إعدادات الحساب والاتصال');
    },
    [persistProfile, showMessage, updatePrefs]
  );

  // Queue operations
  const addQueueAnswer = useCallback(
    (promptLabel: string, rawAnswers: string) => {
      if (queueRef.current.length >= MAX_QUEUE_ITEMS) {
        setWriteState((s) => ({ ...s, error: 'الحد الأقصى للطابور هو 40 جولة' }));
        return;
      }
      try {
        const answers = parseAnswerVariants(rawAnswers);
        const now = Date.now();
        const item: QueueItem = {
          id: makeId('q'),
          userId: user.uid,
          orderIndex: queueRef.current.length,
          promptLabel: sanitizePromptLabel(promptLabel) || `الجولة ${queueRef.current.length + 1}`,
          answers,
          normalizedAnswers: answers.map((a) => answerKey(a, profileRef.current.smartArabicMatch)),
          status: QueueItemStatus.WAITING,
          itemInstanceId: makeId('v'),
          createdAtMs: now,
          updatedAtMs: now,
        };
        persistQueue([...queueRef.current, item]);
        setWriteState((s) => ({ busy: false, error: null, completed: s.completed + 1 }));
        showMessage('تمت إضافة الإجابة إلى الطابور');
      } catch (err) {
        setWriteState((s) => ({
          ...s,
          busy: false,
          error: err instanceof Error ? err.message : 'تحقق من صيغة الإجابة',
        }));
      }
    },
    [persistQueue, showMessage, user.uid]
  );

  const addBulkQueueAnswers = useCallback(
    (rawText: string, replaceExisting: boolean) => {
      try {
        const parsed = parseLiteralLines(rawText);
        const base = replaceExisting ? [] : queueRef.current;
        if (base.length + parsed.length > MAX_QUEUE_ITEMS) {
          setWriteState((s) => ({
            ...s,
            error: `يتجاوز العدد الحد الأقصى (40 جولة). المتاح حالياً: ${MAX_QUEUE_ITEMS - base.length}`,
          }));
          return;
        }
        const now = Date.now();
        const created: QueueItem[] = parsed.map((answers, i) => ({
          id: makeId(`qb${i}`),
          userId: user.uid,
          orderIndex: base.length + i,
          promptLabel: `الجولة ${base.length + i + 1}`,
          answers,
          normalizedAnswers: answers.map((a) => answerKey(a, profileRef.current.smartArabicMatch)),
          status: QueueItemStatus.WAITING,
          itemInstanceId: makeId(`vb${i}`),
          createdAtMs: now,
          updatedAtMs: now,
        }));
        persistQueue([...base, ...created]);
        setWriteState((s) => ({ busy: false, error: null, completed: s.completed + 1 }));
        showMessage(`تمت إضافة ${created.length} جولة بنجاح`);
      } catch (err) {
        setWriteState((s) => ({
          ...s,
          busy: false,
          error: err instanceof Error ? err.message : 'تعذّر تحليل النص الجماعي',
        }));
      }
    },
    [persistQueue, showMessage, user.uid]
  );

  const updateQueueAnswer = useCallback(
    (item: QueueItem, promptLabel: string, rawAnswers: string) => {
      try {
        const answers = parseAnswerVariants(rawAnswers);
        const next = queueRef.current.map((q) =>
          q.id === item.id
            ? {
                ...q,
                promptLabel: sanitizePromptLabel(promptLabel) || q.promptLabel,
                answers,
                normalizedAnswers: answers.map((a) => answerKey(a, profileRef.current.smartArabicMatch)),
                itemInstanceId: makeId('v'),
                updatedAtMs: Date.now(),
              }
            : q
        );
        persistQueue(next);
        setWriteState((s) => ({ busy: false, error: null, completed: s.completed + 1 }));
        showMessage('تم تحديث الإجابات');
      } catch (err) {
        setWriteState((s) => ({
          ...s,
          busy: false,
          error: err instanceof Error ? err.message : 'تحقق من صيغة الإجابة',
        }));
      }
    },
    [persistQueue, showMessage]
  );

  const moveQueueItem = useCallback(
    (item: QueueItem, moveUp: boolean) => {
      const list = [...queueRef.current];
      const idx = list.findIndex((q) => q.id === item.id);
      const swapIdx = moveUp ? idx - 1 : idx + 1;
      if (idx < 0 || swapIdx < 0 || swapIdx >= list.length) return;
      [list[idx], list[swapIdx]] = [list[swapIdx], list[idx]];
      persistQueue(list.map((q, i) => ({ ...q, orderIndex: i })));
    },
    [persistQueue]
  );

  const deleteQueueItem = useCallback(
    (item: QueueItem) => {
      const next = queueRef.current.filter((q) => q.id !== item.id).map((q, i) => ({ ...q, orderIndex: i }));
      persistQueue(next);
      showMessage('تم حذف الجولة');
    },
    [persistQueue, showMessage]
  );

  const selectQueueIndex = useCallback(
    (index: number) => {
      const cur = liveRef.current;
      if (cur.isSavingRound || (cur.roundStarted && !cur.roundFinished)) {
        showMessage('أنهِ الجولة الحالية أو أعد ضبطها قبل التبديل');
        return false;
      }
      const item = queueRef.current[index];
      if (!item) return false;
      startFreshRound(item, false);
      return true;
    },
    [showMessage, startFreshRound]
  );

  const deleteRoundHistory = useCallback(
    (roundId: string) => {
      persistRounds(roundsRef.current.filter((r) => r.id !== roundId));
      showMessage('تم حذف الجولة من السجل');
    },
    [persistRounds, showMessage]
  );

  const toggleRevealAnswer = useCallback(() => {
    setLiveState((prev) => ({
      ...prev,
      answerVisibility:
        prev.answerVisibility === AnswerVisibilityState.REVEALED
          ? AnswerVisibilityState.MASKED
          : AnswerVisibilityState.REVEALED,
      latestCommentPreview: '',
    }));
  }, []);

  const signOut = useCallback(() => {
    gatewayRef.current.disconnect();
    onSignedOut();
  }, [onSignedOut]);

  const deleteAllData = useCallback(() => {
    setLiveState((prev) => ({ ...prev, isDeletingAccountData: true }));
    gatewayRef.current.disconnect();
    deleteAllAccountData(user.uid);
    onSignedOut();
  }, [onSignedOut, user.uid]);

  return {
    profile,
    queueItems,
    rounds,
    prefs,
    liveState,
    writeState,
    clearWriteError: () => setWriteState((s) => ({ ...s, error: null })),
    notice,
    dismissNotice: () => setNotice(null),
    developerTools,
    verifyAndSaveOwnership,
    connectLiveStream,
    startSimulationStream,
    disconnectStream,
    startOrResumeRound,
    pauseRound,
    resetCurrentRound,
    completeRoundAndAdvance: () => completeRound(true),
    finishAudienceRound: () => completeRound(false),
    startNextAudienceRound,
    setWinnerDisplayMode,
    setWinnerLimit,
    saveStreamBrand,
    setAudienceBackground,
    setAudienceDim,
    setScreenPrivacyEnabled,
    updateToggleSetting,
    saveConnectionSettings,
    addQueueAnswer,
    addBulkQueueAnswers,
    updateQueueAnswer,
    moveQueueItem,
    deleteQueueItem,
    selectQueueIndex,
    deleteRoundHistory,
    toggleRevealAnswer,
    signOut,
    deleteAllData,
  };
}
