import type { LiveComment, MatchedWinner } from '../types/taraqqub';
import {
  MAX_WINNER_COMMENT_CODE_POINTS,
  MAX_WINNER_USERNAME_CODE_POINTS,
  answerKey,
  normalize,
  sanitizeDisplayText,
} from './arabicNormalizer';

export interface MatchSnapshot {
  generation: number;
  itemId: string | null;
  itemInstanceId: string | null;
  hasActiveTargets: boolean;
  winners: MatchedWinner[];
  processedCommentsCount: number;
  uniqueParticipants: number;
  duplicateComments: number;
  lateComments: number;
  correctComments: number;
  integrityLost: boolean;
}

export interface ProcessCommentResult {
  generation: number;
  itemId: string | null;
  itemInstanceId: string | null;
  matchedWinner: MatchedWinner | null;
  winnersSnapshot: MatchedWinner[] | null;
  processedCommentsCount: number;
}

export const DEFAULT_MAX_TRACKED_USERS = 50_000;
export const DEFAULT_MAX_WINNERS_PER_ROUND = 200;

export function nowNano(): number {
  return Math.round(performance.now() * 1_000_000);
}

function containsWholePhrase(haystack: string, needle: string): boolean {
  if (needle.length > haystack.length) return false;
  let startIdx = 0;
  while (startIdx <= haystack.length - needle.length) {
    const idx = haystack.indexOf(needle, startIdx);
    if (idx < 0) return false;
    const validStart = idx === 0 || haystack[idx - 1] === ' ';
    const endIdx = idx + needle.length;
    const validEnd = endIdx === haystack.length || haystack[endIdx] === ' ';
    if (validStart && validEnd) return true;
    startIdx = idx + 1;
  }
  return false;
}

export class LiveMatchEngine {
  private readonly maxTrackedUsers: number;
  private readonly maxWinnersPerRound: number;

  private roundGeneration = 0;
  private activeItemId: string | null = null;
  private activeItemInstanceId: string | null = null;
  private roundStartNano = 0;
  private firstWinnerNano: number | null = null;
  private activeRawAnswers: string[] = [];
  private activeNormalizedTargets: Array<[string, string]> = [];
  private exactTargetMap = new Map<string, string>();
  private smartArabic = true;
  private wholeMessageOnly = false;
  private equivalentDigits = true;
  private equivalentCommas = false;
  private roundWinnerLimit: number;

  private seenUsers = new Set<string>();
  private participants = new Set<string>();
  private eventIds = new Set<string>();
  private stableAliases = new Map<string, string>();
  private handleAliases = new Map<string, string>();
  private handleOwners = new Map<string, string>();
  private duplicateComments = 0;
  private lateComments = 0;
  private correctComments = 0;
  private integrityLost = false;
  private winners: MatchedWinner[] = [];
  private totalCommentsProcessed = 0;

  constructor(
    maxTrackedUsers = DEFAULT_MAX_TRACKED_USERS,
    maxWinnersPerRound = DEFAULT_MAX_WINNERS_PER_ROUND
  ) {
    this.maxTrackedUsers = maxTrackedUsers;
    this.maxWinnersPerRound = maxWinnersPerRound;
    this.roundWinnerLimit = maxWinnersPerRound;
  }

  startRound(params: {
    itemId?: string | null;
    itemInstanceId?: string | null;
    rawAnswers: string[];
    smartArabicMatch: boolean;
    startNano?: number;
    wholeMessageOnly?: boolean;
    winnerLimit?: number;
    equivalentDigits?: boolean;
    equivalentCommas?: boolean;
  }): number {
    this.roundGeneration++;
    this.activeItemId = params.itemId ?? null;
    this.activeItemInstanceId = (params.itemInstanceId ?? '').trim();
    this.roundStartNano = params.startNano ?? nowNano();
    this.firstWinnerNano = null;
    this.smartArabic = params.smartArabicMatch;
    this.wholeMessageOnly = params.wholeMessageOnly ?? false;
    this.equivalentDigits = params.equivalentDigits ?? params.smartArabicMatch;
    this.equivalentCommas = params.equivalentCommas ?? params.smartArabicMatch;
    this.roundWinnerLimit = Math.max(1, Math.min(params.winnerLimit ?? this.maxWinnersPerRound, this.maxWinnersPerRound));
    this.activeRawAnswers = params.rawAnswers.map((a) => a.trim()).filter(Boolean).slice(0, 10);
    this.exactTargetMap.clear();
    this.activeNormalizedTargets = [];

    for (const raw of this.activeRawAnswers) {
      const norm = this.wholeMessageOnly
        ? answerKey(raw, this.smartArabic, this.equivalentDigits, this.equivalentCommas)
        : normalize(raw, this.smartArabic);
      if (norm) {
        if (!this.exactTargetMap.has(norm)) {
          this.exactTargetMap.set(norm, raw);
        }
        this.activeNormalizedTargets.push([raw, norm]);
      }
    }

    this.seenUsers.clear();
    this.participants.clear();
    this.eventIds.clear();
    this.stableAliases.clear();
    this.handleAliases.clear();
    this.handleOwners.clear();
    this.duplicateComments = 0;
    this.lateComments = 0;
    this.correctComments = 0;
    this.integrityLost = false;
    this.winners = [];
    this.totalCommentsProcessed = 0;
    return this.roundGeneration;
  }

  clearRound(): number {
    this.roundGeneration++;
    this.activeItemId = null;
    this.activeItemInstanceId = null;
    this.activeRawAnswers = [];
    this.activeNormalizedTargets = [];
    this.exactTargetMap.clear();
    this.seenUsers.clear();
    this.participants.clear();
    this.eventIds.clear();
    this.stableAliases.clear();
    this.handleAliases.clear();
    this.handleOwners.clear();
    this.duplicateComments = 0;
    this.lateComments = 0;
    this.correctComments = 0;
    this.integrityLost = false;
    this.winners = [];
    this.firstWinnerNano = null;
    this.totalCommentsProcessed = 0;
    return this.roundGeneration;
  }

  getTotalCommentsProcessed(): number {
    return this.totalCommentsProcessed;
  }

  isIntegrityLost(): boolean {
    return this.integrityLost;
  }

  getSnapshot(): MatchSnapshot {
    return {
      generation: this.roundGeneration,
      itemId: this.activeItemId,
      itemInstanceId: this.activeItemInstanceId,
      hasActiveTargets: this.activeNormalizedTargets.length > 0,
      winners: this.winners.slice(),
      processedCommentsCount: this.totalCommentsProcessed,
      uniqueParticipants: this.participants.size,
      duplicateComments: this.duplicateComments,
      lateComments: this.lateComments,
      correctComments: this.correctComments,
      integrityLost: this.integrityLost,
    };
  }

  processCommentWithSnapshot(comment: LiveComment): ProcessCommentResult {
    const noWinner = (): ProcessCommentResult => ({
      generation: this.roundGeneration,
      itemId: this.activeItemId,
      itemInstanceId: this.activeItemInstanceId,
      matchedWinner: null,
      winnersSnapshot: null,
      processedCommentsCount: this.totalCommentsProcessed,
    });

    if (this.activeNormalizedTargets.length === 0) return noWinner();

    this.totalCommentsProcessed++;
    if (comment.arrivedNano < this.roundStartNano) {
      this.lateComments++;
      return noWinner();
    }

    const eventId = comment.providerEventId;
    if (eventId && eventId.trim()) {
      if (this.eventIds.has(eventId)) {
        this.duplicateComments++;
        return noWinner();
      }
      if (this.eventIds.size >= this.maxTrackedUsers) {
        this.integrityLost = true;
        return noWinner();
      }
      this.eventIds.add(eventId);
    }

    const userKey = this.resolveIdentity(comment);
    if (!userKey) return noWinner();

    if (!this.participants.has(userKey)) {
      if (this.participants.size >= this.maxTrackedUsers) {
        this.integrityLost = true;
        return noWinner();
      }
      this.participants.add(userKey);
    }

    if (this.seenUsers.has(userKey)) {
      this.duplicateComments++;
      return noWinner();
    }

    const normalizedComment = this.wholeMessageOnly
      ? answerKey(comment.text, this.smartArabic, this.equivalentDigits, this.equivalentCommas)
      : normalize(comment.text, this.smartArabic);
    if (!normalizedComment) return noWinner();

    let matchedRaw: string | undefined = this.exactTargetMap.get(normalizedComment);

    if (!matchedRaw && !this.wholeMessageOnly) {
      for (const [raw, targetNorm] of this.activeNormalizedTargets) {
        if (containsWholePhrase(normalizedComment, targetNorm)) {
          matchedRaw = raw;
          break;
        }
      }
    }

    if (!matchedRaw) return noWinner();

    this.correctComments++;
    this.seenUsers.add(userKey);
    if (this.winners.length >= this.roundWinnerLimit) return noWinner();

    if (this.firstWinnerNano === null) {
      this.firstWinnerNano = comment.arrivedNano;
    }

    const deltaFromStartMs = Math.max(0, Math.floor((comment.arrivedNano - this.roundStartNano) / 1_000_000));
    const deltaFromFirstMs = Math.max(0, Math.floor((comment.arrivedNano - this.firstWinnerNano) / 1_000_000));

    const safeDisplay =
      sanitizeDisplayText(comment.displayName || comment.uniqueUsername, 48) || 'متابع';
    const safeText = sanitizeDisplayText(comment.text, MAX_WINNER_COMMENT_CODE_POINTS);
    const safeUsername =
      sanitizeDisplayText(comment.uniqueUsername || comment.userId, MAX_WINNER_USERNAME_CODE_POINTS) || 'viewer';

    const winner: MatchedWinner = {
      rank: this.winners.length + 1,
      userId: comment.userId,
      uniqueUsername: safeUsername,
      displayName: safeDisplay,
      avatarUrl: comment.avatarUrl,
      commentText: safeText,
      matchedWord: matchedRaw,
      arrivedEpochMs: comment.arrivedEpochMs,
      deltaFromStartMs,
      deltaFromFirstMs,
    };

    this.winners.push(winner);
    return {
      generation: this.roundGeneration,
      itemId: this.activeItemId,
      itemInstanceId: this.activeItemInstanceId,
      matchedWinner: winner,
      winnersSnapshot: this.winners.slice(),
      processedCommentsCount: this.totalCommentsProcessed,
    };
  }

  private resolveIdentity(comment: LiveComment): string | null {
    const handle = comment.uniqueUsername.trim().toLowerCase();
    const stable = comment.userId && !comment.userId.startsWith('handle:') ? comment.userId : null;
    if (!handle && !stable) return null;

    const byHandle = handle ? this.handleAliases.get(handle) ?? null : null;
    const byStable = stable ? this.stableAliases.get(stable) ?? null : null;
    const owner = handle ? this.handleOwners.get(handle) ?? null : null;

    if ((stable && owner && stable !== owner) || (byStable && byHandle && byStable !== byHandle)) {
      this.integrityLost = true;
      return null;
    }

    const key = byStable ?? byHandle ?? (stable ? `id:${stable}` : `handle:${handle}`);
    if (
      (stable && !byStable && this.stableAliases.size >= this.maxTrackedUsers) ||
      (handle && !byHandle && this.handleAliases.size >= this.maxTrackedUsers)
    ) {
      this.integrityLost = true;
      return null;
    }

    if (stable) this.stableAliases.set(stable, key);
    if (handle) {
      this.handleAliases.set(handle, key);
      if (stable) this.handleOwners.set(handle, stable);
    }
    return key;
  }
}
