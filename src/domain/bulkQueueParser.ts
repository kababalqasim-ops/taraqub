import { parseAnswerVariants, sanitizeDisplayText } from './arabicNormalizer';

export const MAX_QUEUE_ITEMS = 40;
export const MAX_SYNONYMS_PER_ITEM = 10;
export const MAX_INPUT_CHARS = 30_000;
const MAX_ANSWER_CHARS = 60;

export function parseLiteralLines(raw: string): string[][] {
  if (raw.length > MAX_INPUT_CHARS) {
    throw new Error('النص يتجاوز الحد المسموح');
  }
  const lines = raw.split(/\r?\n/).filter((line) => line.trim().length > 0);
  if (lines.length < 1 || lines.length > MAX_QUEUE_ITEMS) {
    throw new Error('أدخل ما بين جولة واحدة و40 جولة');
  }
  return lines.map((line) => parseAnswerVariants(line));
}

export function parseBulkEntries(rawInput: string, maxItems = MAX_QUEUE_ITEMS): string[][] {
  if (rawInput.length > MAX_INPUT_CHARS || !rawInput.trim() || maxItems <= 0) return [];
  const cap = Math.min(maxItems, MAX_QUEUE_ITEMS);
  const results: string[][] = [];
  for (const chunk of rawInput.split(/[\n\r,;]+/)) {
    const variants = Array.from(
      new Set(
        chunk
          .split('|')
          .map((part) => sanitizeDisplayText(part, MAX_ANSWER_CHARS))
          .filter((part) => part.length > 0)
      )
    ).slice(0, MAX_SYNONYMS_PER_ITEM);
    if (variants.length > 0) {
      results.push(variants);
      if (results.length >= cap) break;
    }
  }
  return results;
}
