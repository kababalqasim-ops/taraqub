import { RoundMode, type LiveComment } from '../types/taraqqub';
import {
  MAX_ANSWER_CODE_POINTS,
  codePointCount,
  isValidHttpsUrl,
  normalizeRelayEndpoint,
  sanitizeDisplayText,
  sanitizeTikTokUsername,
  isValidTikTokUsername,
} from '../domain/arabicNormalizer';
import { nowNano, type IngressFrame, type IngressSource, type IngressTicket } from './ingressTypes';

export interface CompetitionIngressSink {
  begin(source: IngressSource, receivedNano: number): IngressTicket | null;
  complete(ticket: IngressTicket, frame: IngressFrame): void;
  sourceLost(source: IngressSource): void;
}

export type GatewayEvent =
  | { type: 'connecting' }
  | { type: 'reconnecting'; attempt: number; nextRetrySeconds: number; message: string }
  | { type: 'connected_live'; username: string; usingCustomRelay: boolean; latencyMs: number; relayLabel: string }
  | { type: 'connected_simulation'; username: string }
  | { type: 'disconnected' }
  | { type: 'error'; message: string };

export const EULER_PRIMARY_WSS = 'wss://ws.eulerstream.com';
export const TIKTOOL_SECONDARY_WSS = 'wss://api.tik.tools';

const BUILT_IN_HOSTS = new Set(['eulerstream.com', 'tik.tools']);
const ALLOWED_EVENT_TYPES = new Set(['chat', 'comment', 'webcastchatmessage', 'message', 'chatmessage']);
const MAX_FRAME_CHARS = 32_768;
const RECONNECT_DELAYS_MS = [1000, 2000, 4000, 8000, 15000];

const SIM_VIEWERS: ReadonlyArray<{ handle: string; name: string }> = [
  { handle: 'ali_baghdad', name: 'علي البغدادي' },
  { handle: 'noor_basra', name: 'نور البصراوية' },
  { handle: 'zaid_erbil', name: 'زيد الأربيلي' },
  { handle: 'fatima_iq', name: 'فاطمة العراقية' },
  { handle: 'hussein_k', name: 'حسين الكرخي' },
  { handle: 'sara_najaf', name: 'سارة النجفي' },
  { handle: 'mustafa_m', name: 'مصطفى الموصلي' },
  { handle: 'omar_samarra', name: 'عمر السامرائي' },
  { handle: 'zainab_h', name: 'زينب حيدر' },
  { handle: 'youssef_f', name: 'يوسف الفراتي' },
  { handle: 'layla_ar', name: 'ليلى قاسم' },
  { handle: 'hassan_r', name: 'حسن الربيعي' },
];

const SIM_DISTRACTORS = [
  'هلا',
  'منورين',
  'شلونكم',
  'سؤال صعب',
  'كفو',
  'استمر',
  'سرعة',
  'ممكن تلميح',
  'بغداد',
  'البصرة',
];

function extractHost(url: string): string | null {
  try {
    return new URL(url.trim()).hostname.toLowerCase().replace(/\.$/, '') || null;
  } catch {
    return null;
  }
}

export function isBuiltInRelay(url: string): boolean {
  const host = extractHost(url);
  if (host) {
    for (const b of BUILT_IN_HOSTS) {
      if (host === b || host.endsWith(`.${b}`)) return true;
    }
    return false;
  }
  const lower = url.trim().toLowerCase();
  return lower.includes('eulerstream') || lower.includes('tik.tools');
}

export function friendlyRelayLabel(url: string): string {
  const host = extractHost(url);
  if (host && (host === 'eulerstream.com' || host.endsWith('.eulerstream.com'))) return 'خادم سريع 1';
  if (host && (host === 'tik.tools' || host.endsWith('.tik.tools'))) return 'خادم سريع 2';
  if (url.toLowerCase().includes('eulerstream')) return 'خادم سريع 1';
  if (url.toLowerCase().includes('tik.tools')) return 'خادم سريع 2';
  return 'خادم مخصّص';
}

export function buildRelayCandidates(rawCustomRelays: string): string[] {
  if (!rawCustomRelays.trim()) return [EULER_PRIMARY_WSS];
  if (rawCustomRelays.length > 240) return [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const part of rawCustomRelays.split(/[,;\s]+/)) {
    const trimmed = part.trim();
    if (!trimmed) continue;
    const ep = normalizeRelayEndpoint(trimmed);
    if (!ep || seen.has(ep)) continue;
    seen.add(ep);
    out.push(trimmed);
    if (out.length >= 4) break;
  }
  return out;
}

function hasBoundedNesting(raw: string): boolean {
  let depth = 0;
  let quoted = false;
  let escaped = false;
  for (let i = 0; i < raw.length; i++) {
    const c = raw[i];
    if (quoted) {
      if (escaped) escaped = false;
      else if (c === '\\') escaped = true;
      else if (c === '"') quoted = false;
    } else if (c === '"') {
      quoted = true;
    } else if (c === '{' || c === '[') {
      depth++;
      if (depth > 24) return false;
    } else if (c === '}' || c === ']') {
      depth--;
      if (depth < 0) return false;
    }
  }
  return depth === 0 && !quoted;
}

function asRecord(value: unknown): Record<string, unknown> | null {
  return value && typeof value === 'object' && !Array.isArray(value) ? (value as Record<string, unknown>) : null;
}

function optString(obj: Record<string, unknown> | null, ...keys: string[]): string {
  if (!obj) return '';
  for (const key of keys) {
    const v = obj[key];
    if (typeof v === 'string') return v;
    if (typeof v === 'number' && Number.isFinite(v)) return String(v);
  }
  return '';
}

function extractSafeAvatarUrl(userObj: Record<string, unknown>): string {
  const direct = optString(userObj, 'profilePictureUrl', 'avatarUrl');
  if (direct.startsWith('https://') && isValidHttpsUrl(direct)) return direct;

  const nested = asRecord(userObj.profilePicture) ?? asRecord(userObj.avatarThumb);
  const urls = nested?.urls ?? nested?.urlList;
  if (Array.isArray(urls) && typeof urls[0] === 'string') {
    const first = urls[0];
    if (first.startsWith('https://') && isValidHttpsUrl(first)) return first;
  }
  return '';
}

function parseSingleObject(
  obj: Record<string, unknown>,
  nextSequence: () => number,
  arrivedNano: number,
  arrivedEpochMs: number
): LiveComment | null {
  const rawType = optString(obj, 'event', 'type').trim().toLowerCase();
  if (rawType && !ALLOWED_EVENT_TYPES.has(rawType)) return null;

  const payload = asRecord(obj.data) ?? obj;
  const userObj = asRecord(payload.user) ?? payload;

  const rawComment = optString(payload, 'comment', 'content', 'text');
  if (codePointCount(rawComment) > MAX_ANSWER_CODE_POINTS) return null;
  const commentText = sanitizeDisplayText(rawComment, MAX_ANSWER_CODE_POINTS);
  if (!commentText) return null;

  const rawHandle = optString(userObj, 'uniqueId', 'username');
  const providerUserId = optString(userObj, 'userId') || (userObj !== payload ? optString(userObj, 'id') : '');
  const stableId = sanitizeDisplayText(providerUserId, 64);
  const handle = sanitizeDisplayText(rawHandle, 40) || stableId.slice(0, 40);
  if (!handle) return null;

  const rawNickname = optString(userObj, 'nickname') || handle;
  const nickname = sanitizeDisplayText(rawNickname, 48) || handle;
  const userId = stableId || `handle:${handle.toLowerCase()}`;
  const providerEventId = sanitizeDisplayText(
    optString(payload, 'msgId', 'messageId') || optString(obj, 'eventId'),
    128
  );

  return {
    userId,
    uniqueUsername: handle,
    displayName: nickname,
    avatarUrl: extractSafeAvatarUrl(userObj),
    text: commentText,
    arrivedNano,
    arrivedEpochMs,
    sequenceNumber: nextSequence(),
    providerEventId: providerEventId || null,
  };
}

export function parseFrameDetailed(
  rawJson: string,
  nextSequence: () => number,
  arrivedNano: number,
  arrivedEpochMs: number
): IngressFrame {
  if (!rawJson.trim() || rawJson.length > MAX_FRAME_CHARS || !hasBoundedNesting(rawJson)) {
    return { comments: [], observed: 0, unknownLoss: true };
  }
  try {
    const parsed = JSON.parse(rawJson) as unknown;
    const root = asRecord(parsed);
    if (!root) return { comments: [], observed: 0, unknownLoss: true };

    const batch = Array.isArray(root.messages) ? root.messages : null;
    if (batch && batch.length > 128) {
      return { comments: [], observed: batch.length, dropped: batch.length };
    }
    const items = batch ?? [root];
    const comments: LiveComment[] = [];
    let invalid = 0;

    for (const item of items) {
      const obj = asRecord(item);
      const comment = obj ? parseSingleObject(obj, nextSequence, arrivedNano, arrivedEpochMs) : null;
      if (comment) comments.push(comment);
      else invalid++;
    }
    return { comments, observed: items.length, invalid };
  } catch {
    return { comments: [], observed: 0, unknownLoss: true };
  }
}

export class TikTokLiveGatewayClient {
  private sequence = 0;
  private raceGeneration = 0;
  private competitionSink: CompetitionIngressSink | null = null;
  private ingressSource: IngressSource | null = null;
  private statusListeners = new Set<(event: GatewayEvent) => void>();

  private activeSocket: WebSocket | null = null;
  private racingSockets: WebSocket[] = [];
  private simulationTimer: number | null = null;
  private reconnectTimer: number | null = null;
  private userRequestedDisconnect = true;
  private reconnectAttempt = 0;
  private desiredUsername = '';
  private desiredWssBridgeUrl = '';

  setCompetitionSink(sink: CompetitionIngressSink | null): void {
    this.competitionSink = sink;
  }

  currentIngressSource(): IngressSource | null {
    return this.ingressSource;
  }

  onStatus(listener: (event: GatewayEvent) => void): () => void {
    this.statusListeners.add(listener);
    return () => {
      this.statusListeners.delete(listener);
    };
  }

  private emit(event: GatewayEvent): void {
    for (const listener of this.statusListeners) {
      listener(event);
    }
  }

  private loseSource(expected?: number): void {
    if (this.ingressSource && (expected === undefined || this.ingressSource.connectionId === expected)) {
      const lost = this.ingressSource;
      this.ingressSource = null;
      this.competitionSink?.sourceLost(lost);
    }
  }

  connectLive(username: string, wssBridgeUrl = ''): void {
    this.stopActiveResources();
    const cleanUser = sanitizeTikTokUsername(username);
    if (!isValidTikTokUsername(cleanUser)) {
      this.userRequestedDisconnect = true;
      this.desiredUsername = '';
      this.emit({ type: 'error', message: 'اكتب اسم حساب تيك توك صحيحاً أولاً.' });
      return;
    }

    this.desiredUsername = cleanUser;
    this.desiredWssBridgeUrl = wssBridgeUrl;
    this.userRequestedDisconnect = false;
    this.reconnectAttempt = 0;
    this.openRelayRace(cleanUser, wssBridgeUrl, false);
  }

  private openRelayRace(cleanUser: string, wssBridgeUrl: string, isReconnect: boolean): void {
    if (this.userRequestedDisconnect) return;
    const candidates = buildRelayCandidates(wssBridgeUrl);
    if (candidates.length === 0) {
      this.emit({ type: 'error', message: 'عنوان الوسيط غير صالح. استخدم wss:// فقط.' });
      return;
    }

    const genId = ++this.raceGeneration;
    let winnerChosen = false;
    let failedCount = 0;
    const startMs = performance.now();

    if (!isReconnect) {
      this.emit({ type: 'connecting' });
    }

    for (const baseUrl of candidates) {
      const builtIn = isBuiltInRelay(baseUrl);
      const separator = baseUrl.includes('?') ? '&' : '?';
      const url = `${baseUrl}${separator}uniqueId=${encodeURIComponent(cleanUser)}`;
      let socket: WebSocket;
      try {
        socket = new WebSocket(url);
      } catch {
        failedCount++;
        if (failedCount >= candidates.length && !winnerChosen) {
          this.scheduleReconnect(genId);
        }
        continue;
      }

      this.racingSockets.push(socket);

      const claimReady = () => {
        if (this.raceGeneration !== genId || this.userRequestedDisconnect) {
          socket.close();
          return;
        }
        if (winnerChosen) {
          socket.close();
          return;
        }
        winnerChosen = true;
        this.activeSocket = socket;
        this.ingressSource = { connectionId: genId, mode: RoundMode.LIVE };
        for (const other of this.racingSockets) {
          if (other !== socket) {
            try {
              other.close();
            } catch {
              // ignore
            }
          }
        }
        this.racingSockets = [];
        this.reconnectAttempt = 0;
        const latencyMs = Math.max(1, Math.round(performance.now() - startMs));
        this.emit({
          type: 'connected_live',
          username: cleanUser,
          usingCustomRelay: !builtIn,
          latencyMs,
          relayLabel: friendlyRelayLabel(baseUrl),
        });
      };

      socket.onmessage = (evt) => {
        if (typeof evt.data !== 'string') {
          const source = this.ingressSource;
          if (!source || source.connectionId !== genId || this.activeSocket !== socket) return;
          const ticket = this.competitionSink?.begin(source, nowNano());
          if (ticket) {
            this.competitionSink?.complete(ticket, { comments: [], observed: 0, unknownLoss: true });
          }
          return;
        }

        const nano = nowNano();
        const epoch = Date.now();
        if (!winnerChosen) {
          const readiness = parseFrameDetailed(evt.data, () => 0, nano, epoch);
          if (readiness.comments.length > 0) claimReady();
          return;
        }

        const source = this.ingressSource;
        if (!source || source.connectionId !== genId || source.mode !== RoundMode.LIVE || this.activeSocket !== socket) {
          return;
        }
        const ticket = this.competitionSink?.begin(source, nano);
        if (!ticket) return;
        const frame = parseFrameDetailed(evt.data, () => ++this.sequence, nano, epoch);
        this.competitionSink?.complete(ticket, frame);
      };

      socket.onerror = () => {
        // Handled in onclose
      };

      socket.onclose = () => {
        if (this.raceGeneration !== genId) return;
        this.racingSockets = this.racingSockets.filter((s) => s !== socket);
        if (this.activeSocket === socket) {
          this.activeSocket = null;
          this.loseSource(genId);
          if (this.userRequestedDisconnect) {
            this.emit({ type: 'disconnected' });
            return;
          }
          this.scheduleReconnect(genId);
          return;
        }
        if (!winnerChosen && !this.userRequestedDisconnect) {
          failedCount++;
          if (failedCount >= candidates.length) {
            this.scheduleReconnect(genId);
          }
        }
      };
    }
  }

  private scheduleReconnect(genId: number): void {
    if (this.raceGeneration !== genId || this.userRequestedDisconnect || !this.desiredUsername) return;
    this.reconnectAttempt++;
    const delayMs = RECONNECT_DELAYS_MS[Math.min(this.reconnectAttempt - 1, RECONNECT_DELAYS_MS.length - 1)];
    const seconds = Math.max(1, Math.ceil(delayMs / 1000));
    this.emit({
      type: 'reconnecting',
      attempt: this.reconnectAttempt,
      nextRetrySeconds: seconds,
      message: `تعذّر استقبال تعليق مباشر — إعادة المحاولة بعد ${seconds}ث (تحقق من الوسيط أو استخدم المحاكاة المحلية).`,
    });
    if (this.reconnectTimer !== null) window.clearTimeout(this.reconnectTimer);
    this.reconnectTimer = window.setTimeout(() => {
      if (this.raceGeneration === genId && !this.userRequestedDisconnect) {
        this.openRelayRace(this.desiredUsername, this.desiredWssBridgeUrl, true);
      }
    }, delayMs);
  }

  startSimulation(
    username: string,
    activeAnswersProvider: () => string[],
    burstMode = false
  ): void {
    this.userRequestedDisconnect = true;
    this.desiredUsername = '';
    this.desiredWssBridgeUrl = '';
    this.stopActiveResources();

    const source: IngressSource = { connectionId: this.raceGeneration, mode: RoundMode.SIMULATION };
    this.ingressSource = source;
    const cleanUser = sanitizeTikTokUsername(username) || 'taraqqub_demo';
    this.emit({ type: 'connected_simulation', username: cleanUser });

    let tick = 0;

    const scheduleNext = () => {
      if (this.ingressSource !== source) return;
      if (burstMode) {
        for (let i = 0; i < 5; i++) {
          tick++;
          this.emitSimulatedComment(source, tick, activeAnswersProvider(), tick);
        }
        this.simulationTimer = window.setTimeout(scheduleNext, 110);
      } else {
        const delay = 260 + Math.floor(Math.random() * 420);
        this.simulationTimer = window.setTimeout(() => {
          tick++;
          this.emitSimulatedComment(source, tick, activeAnswersProvider(), null);
          scheduleNext();
        }, delay);
      }
    };

    scheduleNext();
  }

  private emitSimulatedComment(
    source: IngressSource,
    tick: number,
    targets: string[],
    stressId: number | null
  ): void {
    if (this.ingressSource !== source || !this.competitionSink) return;
    const baseViewer = SIM_VIEWERS[Math.floor(Math.random() * SIM_VIEWERS.length)];
    const handle = stressId !== null && tick % 3 === 0 ? `${baseViewer.handle}_${stressId}` : baseViewer.handle;
    const displayName = stressId !== null && tick % 3 === 0 ? `${baseViewer.name} ${stressId}` : baseViewer.name;

    let commentText: string;
    if (targets.length > 0 && tick % (stressId !== null ? 7 : 2) === 0) {
      const chosen = targets[Math.floor(Math.random() * targets.length)];
      const variant = Math.floor(Math.random() * 4);
      if (variant === 0) commentText = chosen;
      else if (variant === 1) commentText = chosen.replaceAll('ة', 'ه').replaceAll('أ', 'ا');
      else if (variant === 2) commentText = `  ${chosen}  `;
      else commentText = chosen;
    } else {
      commentText = SIM_DISTRACTORS[Math.floor(Math.random() * SIM_DISTRACTORS.length)];
    }

    const nano = nowNano();
    const ticket = this.competitionSink.begin(source, nano);
    if (!ticket) return;
    this.competitionSink.complete(ticket, {
      observed: 1,
      comments: [
        {
          userId: `sim_${handle}`,
          uniqueUsername: handle,
          displayName,
          avatarUrl: '',
          text: commentText,
          arrivedNano: nano,
          arrivedEpochMs: Date.now(),
          sequenceNumber: ++this.sequence,
        },
      ],
    });
  }

  private stopActiveResources(): void {
    this.raceGeneration++;
    this.loseSource();
    if (this.reconnectTimer !== null) {
      window.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    if (this.simulationTimer !== null) {
      window.clearTimeout(this.simulationTimer);
      this.simulationTimer = null;
    }
    for (const s of this.racingSockets) {
      try {
        s.close();
      } catch {
        // ignore
      }
    }
    this.racingSockets = [];
    if (this.activeSocket) {
      try {
        this.activeSocket.close();
      } catch {
        // ignore
      }
      this.activeSocket = null;
    }
  }

  disconnect(): void {
    this.userRequestedDisconnect = true;
    this.desiredUsername = '';
    this.desiredWssBridgeUrl = '';
    this.reconnectAttempt = 0;
    this.stopActiveResources();
    this.emit({ type: 'disconnected' });
  }
}
