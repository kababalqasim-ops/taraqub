export enum QueueItemStatus {
  WAITING = 'WAITING',
  ACTIVE = 'ACTIVE',
  REVEALED = 'REVEALED',
  COMPLETED = 'COMPLETED',
}

export enum RoundMode {
  LIVE = 'LIVE',
  SIMULATION = 'SIMULATION',
}

export enum AnswerVisibilityState {
  MASKED = 'MASKED',
  PEEKING = 'PEEKING',
  REVEALED = 'REVEALED',
}

export enum LiveConnectionStatus {
  DISCONNECTED = 'DISCONNECTED',
  CONNECTING = 'CONNECTING',
  CONNECTED_LIVE = 'CONNECTED_LIVE',
  CONNECTED_SIMULATION = 'CONNECTED_SIMULATION',
  ERROR = 'ERROR',
}

export enum WinnerDisplayMode {
  PYRAMID = 'PYRAMID',
  SEQUENCE = 'SEQUENCE',
  CHAMPION = 'CHAMPION',
  GRID = 'GRID',
  AUTO_SIZE = 'AUTO_SIZE',
  AUTO_ROUND = 'AUTO_ROUND',
  STRIP = 'STRIP',
}

export const WINNER_DISPLAY_MODES: ReadonlyArray<{ mode: WinnerDisplayMode; label: string }> = [
  { mode: WinnerDisplayMode.PYRAMID, label: 'هرمي' },
  { mode: WinnerDisplayMode.SEQUENCE, label: 'تسلسلي' },
  { mode: WinnerDisplayMode.CHAMPION, label: 'البطل' },
  { mode: WinnerDisplayMode.GRID, label: 'شبكة' },
  { mode: WinnerDisplayMode.AUTO_SIZE, label: 'حسب العدد' },
  { mode: WinnerDisplayMode.AUTO_ROUND, label: 'حسب الجولة' },
  { mode: WinnerDisplayMode.STRIP, label: 'صفوف' },
];

export enum AppAppearance {
  SYSTEM = 'SYSTEM',
  LIGHT = 'LIGHT',
  DARK = 'DARK',
}

export const APP_APPEARANCE_OPTIONS: ReadonlyArray<{ value: AppAppearance; label: string }> = [
  { value: AppAppearance.SYSTEM, label: 'تلقائي' },
  { value: AppAppearance.LIGHT, label: 'فاتح' },
  { value: AppAppearance.DARK, label: 'داكن' },
];

export enum TabDestination {
  LIVE = 'LIVE',
  QUEUE = 'QUEUE',
  HISTORY = 'HISTORY',
  SETTINGS = 'SETTINGS',
}

export const DEFAULT_DEV_TIKTOK_URL = 'https://www.tiktok.com/@rabieealiraqi';
export const ROUND_TTL_MS = 30 * 60 * 1000;
export const CONSENT_VERSION = 3;
export const APP_VERSION_NAME = '1.0';

export interface AuthUser {
  uid: string;
  displayName: string;
  email: string;
  provider: 'google' | 'gmail_code' | 'gmail_password' | 'tiktok';
  verified: boolean;
}

export interface UserProfile {
  userId: string;
  displayName: string;
  email: string;
  tiktokUsername: string;
  verifiedHandle: string;
  developerTiktokUrl: string;
  wssBridgeUrl: string;
  showAvatars: boolean;
  autoAdvanceQueue: boolean;
  smartArabicMatch: boolean;
  equivalentDigits: boolean;
  equivalentCommas: boolean;
  privacyMaskInQueue: boolean;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface QueueItem {
  id: string;
  userId: string;
  orderIndex: number;
  promptLabel: string;
  answers: string[];
  normalizedAnswers: string[];
  status: QueueItemStatus;
  itemInstanceId: string;
  createdAtMs: number;
  updatedAtMs: number;
}

export interface WinnerSummary {
  rank: number;
  username: string;
  comment: string;
  deltaMs: number;
}

export interface RoundHistory {
  id: string;
  userId: string;
  promptLabel: string;
  revealedAnswer: string;
  tiktokUsername: string;
  totalParticipants: number;
  topWinners: WinnerSummary[];
  mode: RoundMode;
  createdAtMs: number;
}

export interface LiveComment {
  userId: string;
  uniqueUsername: string;
  displayName: string;
  avatarUrl: string;
  text: string;
  arrivedNano: number;
  arrivedEpochMs: number;
  sequenceNumber: number;
  providerEventId?: string | null;
}

export interface MatchedWinner {
  rank: number;
  userId: string;
  uniqueUsername: string;
  displayName: string;
  avatarUrl: string;
  commentText: string;
  matchedWord: string;
  arrivedEpochMs: number;
  deltaFromStartMs: number;
  deltaFromFirstMs: number;
}

export interface RoundInboxStats {
  received: number;
  accepted: number;
  invalid: number;
  late: number;
  rejected: number;
  processed: number;
  dropped: number;
  unknownLoss: boolean;
  peakBacklog: number;
  overload: boolean;
}

export const EMPTY_INBOX_STATS: RoundInboxStats = {
  received: 0,
  accepted: 0,
  invalid: 0,
  late: 0,
  rejected: 0,
  processed: 0,
  dropped: 0,
  unknownLoss: false,
  peakBacklog: 0,
  overload: false,
};

export interface LiveBoardState {
  connectionStatus: LiveConnectionStatus;
  connectedUsername: string;
  connectionError: string | null;
  activeQueueItemId: string | null;
  activeQueueItemInstanceId: string | null;
  activeQueueIndex: number;
  roundStarted: boolean;
  roundRunning: boolean;
  answerVisibility: AnswerVisibilityState;
  winners: MatchedWinner[];
  processedCommentsCount: number;
  commentsPerSecond: number;
  latestCommentPreview: string;
  latestCommentUser: string;
  lastRoundSavedAtMs: number | null;
  currentMode: RoundMode;
  simulationBurstMode: boolean;
  bridgeApiKeySet: boolean;
  screenPrivacyEnabled: boolean;
  lastWinnerTimestampMs: number;
  isSavingRound: boolean;
  isDeletingAccountData: boolean;
  activeRelayLabel: string;
  activeRelayLatencyMs: number;
  isReconnecting: boolean;
  reconnectAttempt: number;
  winnerDisplayMode: WinnerDisplayMode;
  winnerLimit: number;
  streamBrandName: string;
  roundIntegrityError: string | null;
  roundFinished: boolean;
  roundPendingSave: boolean;
  uniqueParticipants: number;
  inboxStats: RoundInboxStats;
  streamLogoDataUrl: string;
  audienceBackgroundDataUrl: string;
  audienceDim: number;
  localPractice: boolean;
  resultRoundMode: RoundMode | null;
  resultQuestionLabel: string | null;
}

export interface AudienceWinner {
  rank: number;
  name: string;
  avatarUrl: string;
  elapsedMs: number;
}

export interface AudiencePresentation {
  brand: string;
  logoPath: string;
  question: string;
  questionCounter: string;
  status: string;
  simulation: boolean;
  invalid: boolean;
  pending: boolean;
  winners: AudienceWinner[];
  layout: WinnerDisplayMode;
  finished: boolean;
  canFinish: boolean;
  canNext: boolean;
  canStart: boolean;
  saving: boolean;
}

export interface QuestionWriteState {
  busy: boolean;
  error: string | null;
  completed: number;
}

export interface TopAnswererStat {
  rank: number;
  username: string;
  correctCount: number;
  bestDeltaMs: number;
}

export interface FastestAnswerStat {
  rank: number;
  username: string;
  deltaMs: number;
  questionLabel: string;
}

export interface SessionAnalytics {
  topAnswerers: TopAnswererStat[];
  fastestAnswers: FastestAnswerStat[];
}

export enum LegalDocKey {
  TERMS = 'terms',
  PRIVACY = 'privacy',
  RIGHTS = 'rights',
}

export const LEGAL_DOCUMENTS: ReadonlyArray<{ key: LegalDocKey; title: string }> = [
  { key: LegalDocKey.TERMS, title: 'اتفاقية المستخدم وسياسة الاستخدام' },
  { key: LegalDocKey.PRIVACY, title: 'سياسة الخصوصية' },
  { key: LegalDocKey.RIGHTS, title: 'حقوق الملكية الفكرية' },
];

export const PRACTICE_QUESTION: QueueItem = {
  id: 'practice_local',
  userId: 'local',
  orderIndex: 0,
  promptLabel: 'ما عاصمة العراق؟',
  answers: ['بغداد'],
  normalizedAnswers: ['بغداد'],
  status: QueueItemStatus.WAITING,
  itemInstanceId: 'practice_v1',
  createdAtMs: 0,
  updatedAtMs: 0,
};

export function createDefaultProfile(user: AuthUser): UserProfile {
  const now = Date.now();
  return {
    userId: user.uid,
    displayName: user.displayName || 'مضيف ترقب',
    email: user.email || '',
    tiktokUsername: user.provider === 'tiktok' ? user.displayName : '',
    verifiedHandle: '',
    developerTiktokUrl: DEFAULT_DEV_TIKTOK_URL,
    wssBridgeUrl: '',
    showAvatars: true,
    autoAdvanceQueue: false,
    smartArabicMatch: true,
    equivalentDigits: true,
    equivalentCommas: false,
    privacyMaskInQueue: true,
    createdAtMs: now,
    updatedAtMs: now,
  };
}
