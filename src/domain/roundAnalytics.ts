import type { FastestAnswerStat, RoundHistory, SessionAnalytics, TopAnswererStat } from '../types/taraqqub';

interface MutableAggregate {
  displayUsername: string;
  count: number;
  bestDeltaMs: number;
}

interface BestTimeEntry {
  displayUsername: string;
  deltaMs: number;
  questionLabel: string;
}

export function computeRoundAnalytics(rounds: RoundHistory[], limit = 5): SessionAnalytics {
  if (rounds.length === 0 || limit <= 0) {
    return { topAnswerers: [], fastestAnswers: [] };
  }

  const countByUser = new Map<string, MutableAggregate>();
  const bestTimeByUser = new Map<string, BestTimeEntry>();

  for (const round of rounds) {
    const questionTitle = round.promptLabel || 'سؤال';
    const seenInRound = new Set<string>();
    for (const winner of round.topWinners) {
      const rawName = winner.username.trim();
      if (!rawName) continue;
      const key = rawName.toLowerCase();
      const safeDelta = Math.max(0, winner.deltaMs);

      if (!seenInRound.has(key)) {
        seenInRound.add(key);
        const existing = countByUser.get(key);
        if (existing) {
          existing.count++;
          if (safeDelta < existing.bestDeltaMs) existing.bestDeltaMs = safeDelta;
        } else {
          countByUser.set(key, {
            displayUsername: rawName,
            count: 1,
            bestDeltaMs: safeDelta,
          });
        }
      }

      const prevBest = bestTimeByUser.get(key);
      if (!prevBest || safeDelta < prevBest.deltaMs) {
        bestTimeByUser.set(key, {
          displayUsername: rawName,
          deltaMs: safeDelta,
          questionLabel: questionTitle,
        });
      }
    }
  }

  const topAnswerers: TopAnswererStat[] = Array.from(countByUser.values())
    .sort((a, b) => {
      if (b.count !== a.count) return b.count - a.count;
      if (a.bestDeltaMs !== b.bestDeltaMs) return a.bestDeltaMs - b.bestDeltaMs;
      return a.displayUsername.toLowerCase().localeCompare(b.displayUsername.toLowerCase());
    })
    .slice(0, limit)
    .map((agg, idx) => ({
      rank: idx + 1,
      username: agg.displayUsername,
      correctCount: agg.count,
      bestDeltaMs: agg.bestDeltaMs,
    }));

  const fastestAnswers: FastestAnswerStat[] = Array.from(bestTimeByUser.values())
    .sort((a, b) => {
      if (a.deltaMs !== b.deltaMs) return a.deltaMs - b.deltaMs;
      return a.displayUsername.toLowerCase().localeCompare(b.displayUsername.toLowerCase());
    })
    .slice(0, limit)
    .map((entry, idx) => ({
      rank: idx + 1,
      username: entry.displayUsername,
      deltaMs: entry.deltaMs,
      questionLabel: entry.questionLabel,
    }));

  return { topAnswerers, fastestAnswers };
}
