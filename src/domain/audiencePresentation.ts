import {
  LiveConnectionStatus,
  QueueItemStatus,
  RoundMode,
  WinnerDisplayMode,
  type AudiencePresentation,
  type LiveBoardState,
  type QueueItem,
  type UserProfile,
} from '../types/taraqqub';
import { isValidHttpsUrl, sanitizeDisplayText } from './arabicNormalizer';

export function resolveActiveQuestionByVersion(
  state: LiveBoardState,
  queue: QueueItem[]
): QueueItem | null {
  if (queue.length === 0) return null;
  if (state.activeQueueItemId) {
    const activeInstance = (state.activeQueueItemInstanceId ?? '').trim();
    return (
      queue.find(
        (item) => item.id === state.activeQueueItemId && item.itemInstanceId.trim() === activeInstance
      ) ?? null
    );
  }
  const safeIdx = Math.max(0, Math.min(state.activeQueueIndex, queue.length - 1));
  return queue[safeIdx] ?? null;
}

export function buildAudiencePresentation(
  state: LiveBoardState,
  queue: QueueItem[],
  profile: UserProfile
): AudiencePresentation {
  const item = resolveActiveQuestionByVersion(state, queue);
  const index = item
    ? queue.findIndex((q) => q.id === item.id && q.itemInstanceId === item.itemInstanceId)
    : -1;
  const invalid = state.roundIntegrityError !== null || ((state.roundStarted || state.roundFinished) && item === null);
  const pending = state.isSavingRound || state.roundPendingSave;
  const simulation =
    state.roundStarted || state.roundFinished
      ? (state.resultRoundMode ?? state.currentMode) === RoundMode.SIMULATION
      : state.connectionStatus === LiveConnectionStatus.CONNECTED_SIMULATION;

  let status: string;
  if (invalid) status = 'الجولة بحاجة إلى إعادة';
  else if (pending) status = 'النتائج قيد التأكيد';
  else if (state.roundFinished) status = 'النتائج النهائية';
  else if (state.roundRunning) status = 'الجولة جارية';
  else if (state.roundStarted) status = 'الجولة متوقفة مؤقتًا';
  else if (state.connectionStatus === LiveConnectionStatus.CONNECTING) status = 'في انتظار الاتصال';
  else status = 'في انتظار بدء الجولة';

  let layout: WinnerDisplayMode = state.winnerDisplayMode;
  if (state.winnerDisplayMode === WinnerDisplayMode.AUTO_SIZE) {
    const count = state.winners.length;
    if (count <= 1) layout = WinnerDisplayMode.CHAMPION;
    else if (count <= 3) layout = WinnerDisplayMode.PYRAMID;
    else if (count <= 8) layout = WinnerDisplayMode.GRID;
    else layout = WinnerDisplayMode.SEQUENCE;
  } else if (state.winnerDisplayMode === WinnerDisplayMode.AUTO_ROUND) {
    const cycle = [
      WinnerDisplayMode.PYRAMID,
      WinnerDisplayMode.GRID,
      WinnerDisplayMode.STRIP,
      WinnerDisplayMode.CHAMPION,
    ];
    layout = cycle[Math.max(0, index) % cycle.length];
  }

  const connected =
    state.connectionStatus === LiveConnectionStatus.CONNECTED_LIVE ||
    state.connectionStatus === LiveConnectionStatus.CONNECTED_SIMULATION;

  return {
    brand: sanitizeDisplayText(state.streamBrandName, 36) || 'ترقّب',
    logoPath: state.streamLogoDataUrl,
    question: index >= 0 ? `الجولة ${index + 1}` : 'الجولة القادمة',
    questionCounter: index >= 0 ? `${index + 1} من ${queue.length}` : '',
    status,
    simulation,
    invalid,
    pending,
    winners:
      invalid || (!state.roundStarted && !state.roundFinished)
        ? []
        : state.winners.map((w) => ({
            rank: w.rank,
            name: w.displayName || 'مشارك',
            avatarUrl: profile.showAvatars && isValidHttpsUrl(w.avatarUrl) ? w.avatarUrl : '',
            elapsedMs: w.deltaFromStartMs,
          })),
    layout,
    finished: state.roundFinished,
    canFinish: state.roundStarted && !state.roundFinished && !state.isSavingRound && !invalid,
    saving: state.isSavingRound,
    canStart:
      !invalid &&
      !pending &&
      !state.roundStarted &&
      !state.roundFinished &&
      item !== null &&
      item.status !== QueueItemStatus.COMPLETED &&
      connected,
    canNext:
      state.roundFinished &&
      !invalid &&
      !pending &&
      (state.localPractice ||
        (connected && queue.slice(index + 1).some((q) => q.status !== QueueItemStatus.COMPLETED))),
  };
}
