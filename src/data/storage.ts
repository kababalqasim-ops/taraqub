import {
  AppAppearance,
  CONSENT_VERSION,
  ROUND_TTL_MS,
  WinnerDisplayMode,
  createDefaultProfile,
  type AuthUser,
  type QueueItem,
  type RoundHistory,
  type UserProfile,
} from '../types/taraqqub';

const KEYS = {
  consentVersion: 'taraqqub_consent_version',
  appearance: 'taraqqub_appearance',
  activeUser: 'taraqqub_active_user',
  guidePrefix: 'taraqqub_guide_',
  profilePrefix: 'taraqqub_profile_',
  queuePrefix: 'taraqqub_queue_',
  roundsPrefix: 'taraqqub_rounds_',
  prefsPrefix: 'taraqqub_prefs_',
  supportPrefix: 'taraqqub_support_',
};

export interface AccountLocalPrefs {
  winnerDisplayMode: WinnerDisplayMode;
  winnerLimit: number;
  streamBrandName: string;
  streamLogoDataUrl: string;
  audienceBackgroundDataUrl: string;
  audienceDim: number;
  screenPrivacyEnabled: boolean;
  bridgeApiKey: string;
}

export const DEFAULT_LOCAL_PREFS: AccountLocalPrefs = {
  winnerDisplayMode: WinnerDisplayMode.PYRAMID,
  winnerLimit: 200,
  streamBrandName: '',
  streamLogoDataUrl: '',
  audienceBackgroundDataUrl: '',
  audienceDim: 0.62,
  screenPrivacyEnabled: false,
  bridgeApiKey: '',
};

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson(key: string, value: unknown): void {
  try {
    window.localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // quota or private browsing fallback
  }
}

export function loadConsentAccepted(): boolean {
  try {
    return Number(window.localStorage.getItem(KEYS.consentVersion) || '0') === CONSENT_VERSION;
  } catch {
    return false;
  }
}

export function saveConsentAccepted(): void {
  try {
    window.localStorage.setItem(KEYS.consentVersion, String(CONSENT_VERSION));
  } catch {
    // ignore
  }
}

export function loadAppearance(): AppAppearance {
  try {
    const raw = window.localStorage.getItem(KEYS.appearance);
    if (raw === AppAppearance.LIGHT || raw === AppAppearance.DARK || raw === AppAppearance.SYSTEM) {
      return raw;
    }
    return AppAppearance.SYSTEM;
  } catch {
    return AppAppearance.SYSTEM;
  }
}

export function saveAppearance(appearance: AppAppearance): void {
  try {
    window.localStorage.setItem(KEYS.appearance, appearance);
  } catch {
    // ignore
  }
}

export function loadActiveUser(): AuthUser | null {
  return readJson<AuthUser | null>(KEYS.activeUser, null);
}

export function saveActiveUser(user: AuthUser | null): void {
  if (!user) {
    try {
      window.localStorage.removeItem(KEYS.activeUser);
    } catch {
      // ignore
    }
    return;
  }
  writeJson(KEYS.activeUser, user);
}

export function loadGuideCompleted(uid: string): boolean {
  try {
    return window.localStorage.getItem(`${KEYS.guidePrefix}${uid}`) === '1';
  } catch {
    return false;
  }
}

export function saveGuideCompleted(uid: string): void {
  try {
    window.localStorage.setItem(`${KEYS.guidePrefix}${uid}`, '1');
  } catch {
    // ignore
  }
}

export function loadProfile(user: AuthUser): UserProfile {
  const saved = readJson<Partial<UserProfile> | null>(`${KEYS.profilePrefix}${user.uid}`, null);
  return { ...createDefaultProfile(user), ...(saved ?? {}) };
}

export function saveProfile(profile: UserProfile): void {
  writeJson(`${KEYS.profilePrefix}${profile.userId}`, { ...profile, updatedAtMs: Date.now() });
}

export function loadQueue(uid: string): QueueItem[] {
  const items = readJson<QueueItem[]>(`${KEYS.queuePrefix}${uid}`, []);
  return Array.isArray(items) ? items.slice().sort((a, b) => a.orderIndex - b.orderIndex) : [];
}

export function saveQueue(uid: string, items: QueueItem[]): void {
  writeJson(`${KEYS.queuePrefix}${uid}`, items);
}

export function loadRounds(uid: string): RoundHistory[] {
  const cutoff = Date.now() - ROUND_TTL_MS;
  const items = readJson<RoundHistory[]>(`${KEYS.roundsPrefix}${uid}`, []);
  if (!Array.isArray(items)) return [];
  return items
    .filter((r) => r.createdAtMs >= cutoff)
    .sort((a, b) => b.createdAtMs - a.createdAtMs);
}

export function saveRounds(uid: string, rounds: RoundHistory[]): void {
  const cutoff = Date.now() - ROUND_TTL_MS;
  writeJson(
    `${KEYS.roundsPrefix}${uid}`,
    rounds.filter((r) => r.createdAtMs >= cutoff)
  );
}

export function loadLocalPrefs(uid: string): AccountLocalPrefs {
  const saved = readJson<Partial<AccountLocalPrefs> | null>(`${KEYS.prefsPrefix}${uid}`, null);
  return { ...DEFAULT_LOCAL_PREFS, ...(saved ?? {}) };
}

export function saveLocalPrefs(uid: string, prefs: AccountLocalPrefs): void {
  writeJson(`${KEYS.prefsPrefix}${uid}`, prefs);
}

export function saveLocalSupportReport(uid: string, category: string, message: string): string {
  const reference = `TRQ-${Date.now().toString(36).toUpperCase().slice(-6)}`;
  const existing = readJson<Array<{ reference: string; category: string; message: string; createdAtMs: number }>>(
    `${KEYS.supportPrefix}${uid}`,
    []
  );
  existing.unshift({ reference, category, message, createdAtMs: Date.now() });
  writeJson(`${KEYS.supportPrefix}${uid}`, existing.slice(0, 20));
  return reference;
}

export function deleteAllAccountData(uid: string): void {
  try {
    window.localStorage.removeItem(`${KEYS.profilePrefix}${uid}`);
    window.localStorage.removeItem(`${KEYS.queuePrefix}${uid}`);
    window.localStorage.removeItem(`${KEYS.roundsPrefix}${uid}`);
    window.localStorage.removeItem(`${KEYS.prefsPrefix}${uid}`);
    window.localStorage.removeItem(`${KEYS.guidePrefix}${uid}`);
    window.localStorage.removeItem(`${KEYS.supportPrefix}${uid}`);
    window.localStorage.removeItem(KEYS.activeUser);
  } catch {
    // ignore
  }
}
