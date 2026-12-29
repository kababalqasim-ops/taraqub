const TIKTOK_HANDLE_REGEX = /^[a-zA-Z0-9._]{2,32}$/;
const GMAIL_LOCAL_REGEX = /^[a-zA-Z0-9.+_-]{1,64}$/;
const HOST_PATTERN = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$/i;
const MAX_NORMALIZE_LEN = 480;
const ZERO_WIDTH_JOINER = 0x200d;
const EMOJI_CANCEL_TAG = 0xe007f;

export const MAX_ANSWER_CODE_POINTS = 240;
export const MAX_WINNER_USERNAME_CODE_POINTS = 40;
export const MAX_WINNER_COMMENT_CODE_POINTS = 120;
export const MAX_PROMPT_LABEL_CODE_POINTS = 100;

function isEmojiBase(cp: number): boolean {
  return (
    (cp >= 0x1f000 && cp <= 0x1faff) ||
    (cp >= 0x2600 && cp <= 0x27bf) ||
    (cp >= 0x2300 && cp <= 0x23ff) ||
    (cp >= 0x2b00 && cp <= 0x2bff) ||
    (cp >= 0x203c && cp <= 0x2049) ||
    cp === 0x2122 ||
    cp === 0x2139 ||
    cp === 0x00a9 ||
    cp === 0x00ae ||
    (cp >= 0x25aa && cp <= 0x25fe) ||
    (cp >= 0x3030 && cp <= 0x303d) ||
    cp === 0x3297 ||
    cp === 0x3299
  );
}

function isEmojiModifierOrSelector(cp: number): boolean {
  return cp === 0xfe0f || cp === 0x20e3 || (cp >= 0x1f3fb && cp <= 0x1f3ff);
}

function isValidEmojiZwjAt(codePoints: number[], index: number): boolean {
  if (index <= 0 || index >= codePoints.length - 1) return false;
  const prev = codePoints[index - 1];
  const next = codePoints[index + 1];
  if (prev === ZERO_WIDTH_JOINER || next === ZERO_WIDTH_JOINER) return false;
  const validBefore =
    isEmojiBase(prev) ||
    (isEmojiModifierOrSelector(prev) && index >= 2 && isEmojiBase(codePoints[index - 2])) ||
    (prev === EMOJI_CANCEL_TAG && index >= 2);
  return validBefore && isEmojiBase(next);
}

function isArabicDiacriticOrTatweel(code: number): boolean {
  return (
    (code >= 0x0610 && code <= 0x061a) ||
    (code >= 0x064b && code <= 0x065f) ||
    code === 0x0670 ||
    code === 0x0640 ||
    (code >= 0x06d6 && code <= 0x06ed)
  );
}

function isInvisibleOrBidiControlCodePoint(code: number): boolean {
  return (
    (code >= 0x0000 && code <= 0x001f) ||
    code === 0x007f ||
    (code >= 0x200b && code <= 0x200f) ||
    (code >= 0x202a && code <= 0x202e) ||
    (code >= 0x2066 && code <= 0x2069) ||
    code === 0xfeff
  );
}

const PUNCTUATION_REGEX = /[\p{P}]/u;

function isPunctuation(ch: string, code: number): boolean {
  if (
    code === 0x060c ||
    code === 0x061b ||
    code === 0x061f ||
    code === 0x066b ||
    code === 0x066c ||
    code === 0x06d4
  ) {
    return true;
  }
  return PUNCTUATION_REGEX.test(ch);
}

export function codePointCount(text: string): number {
  if (!text) return 0;
  let count = 0;
  for (let i = 0; i < text.length; ) {
    const cp = text.codePointAt(i)!;
    i += cp > 0xffff ? 2 : 1;
    count++;
  }
  return count;
}

export function takeCodePoints(text: string, maxCodePoints: number): string {
  if (maxCodePoints <= 0 || !text) return '';
  let count = 0;
  let i = 0;
  while (i < text.length && count < maxCodePoints) {
    const cp = text.codePointAt(i)!;
    i += cp > 0xffff ? 2 : 1;
    count++;
  }
  return text.slice(0, i);
}

function stripDanglingEdgeZwj(text: string): string {
  const cps = Array.from(text);
  let start = 0;
  let end = cps.length;
  while (start < end && cps[start].codePointAt(0) === ZERO_WIDTH_JOINER) start++;
  while (end > start && cps[end - 1].codePointAt(0) === ZERO_WIDTH_JOINER) end--;
  return start === 0 && end === cps.length ? text : cps.slice(start, end).join('');
}

export function sanitizeDisplayText(raw: string, maxLen = 120): string {
  if (!raw || maxLen <= 0) return '';
  const filtered: number[] = [];
  for (let i = 0; i < raw.length; ) {
    const cp = raw.codePointAt(i)!;
    i += cp > 0xffff ? 2 : 1;
    if (cp === ZERO_WIDTH_JOINER || (!isInvisibleOrBidiControlCodePoint(cp) && cp >= 0x20)) {
      filtered.push(cp);
    }
  }
  const out: string[] = [];
  for (let i = 0; i < filtered.length; i++) {
    const cp = filtered[i];
    if (cp === ZERO_WIDTH_JOINER) {
      if (isValidEmojiZwjAt(filtered, i)) out.push(String.fromCodePoint(cp));
    } else {
      out.push(String.fromCodePoint(cp));
    }
  }
  const truncated = takeCodePoints(out.join('').trim(), maxLen);
  return stripDanglingEdgeZwj(truncated).trim();
}

export function sanitizePromptLabel(raw: string, maxCodePoints = MAX_PROMPT_LABEL_CODE_POINTS): string {
  return sanitizeDisplayText(raw, maxCodePoints);
}

export function isValidTextField(text: string, maxCodePoints: number, allowEmpty: boolean): boolean {
  if (!text) return allowEmpty;
  if (text.length !== text.trim().length) return false;
  let cpCount = 0;
  for (let i = 0; i < text.length; ) {
    const cp = text.codePointAt(i)!;
    if (cp === 0x0d || cp === 0x0a || (cp >= 0x0000 && cp <= 0x001f) || cp === 0x007f) {
      return false;
    }
    cpCount++;
    if (cpCount > maxCodePoints) return false;
    i += cp > 0xffff ? 2 : 1;
  }
  return cpCount > 0 || allowEmpty;
}

export function answerKey(
  input: string,
  smart: boolean,
  equivalentDigits = smart,
  equivalentCommas = smart
): string {
  if (codePointCount(input) > MAX_ANSWER_CODE_POINTS) return '';
  const clean = sanitizeDisplayText(input, MAX_ANSWER_CODE_POINTS);
  if (!smart && !equivalentDigits && !equivalentCommas) return clean;
  let result = '';
  let space = false;
  for (const ch of clean) {
    const code = ch.codePointAt(0)!;
    if (smart && isArabicDiacriticOrTatweel(code)) continue;
    if (smart && /\s/.test(ch)) {
      space = result.length > 0;
      continue;
    }
    if (space) {
      result += ' ';
      space = false;
    }
    if (smart && (ch === 'أ' || ch === 'إ' || ch === 'آ' || ch === 'ٱ')) {
      result += 'ا';
    } else if (smart && ch === 'ة') {
      result += 'ه';
    } else if (smart && (ch === 'ى' || ch === 'ئ')) {
      result += 'ي';
    } else if (smart && ch === 'ؤ') {
      result += 'و';
    } else if (equivalentDigits && code >= 0x0660 && code <= 0x0669) {
      result += String(code - 0x0660);
    } else if (equivalentDigits && code >= 0x06f0 && code <= 0x06f9) {
      result += String(code - 0x06f0);
    } else if (equivalentCommas && ch === '،') {
      result += ',';
    } else {
      result += smart ? ch.toLowerCase() : ch;
    }
  }
  return result;
}

export function parseAnswerVariants(raw: string): string[] {
  const lines = raw
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line.length > 0);
  if (lines.length < 1 || lines.length > 10) {
    throw new Error('أدخل من صيغة واحدة إلى عشر صيغ');
  }
  for (const line of lines) {
    const wordCount = line.split(/[\s\p{Z}]+/u).filter(Boolean).length;
    if (
      !isValidTextField(line, MAX_ANSWER_CODE_POINTS, false) ||
      wordCount > 20 ||
      line.includes('\u2028') ||
      line.includes('\u2029') ||
      sanitizeDisplayText(line, MAX_ANSWER_CODE_POINTS) !== line
    ) {
      throw new Error('كل صيغة لا تتجاوز 20 كلمة أو 240 حرفًا، دون محارف تحكم');
    }
  }
  return Array.from(new Set(lines));
}

export function normalize(input: string, smartArabic = true): string {
  if (!input) return '';
  let out = '';
  let lastWasSpace = true;
  let cpRead = 0;

  for (let i = 0; i < input.length && cpRead < MAX_NORMALIZE_LEN; ) {
    const cp = input.codePointAt(i)!;
    const isPair = cp > 0xffff;
    i += isPair ? 2 : 1;
    cpRead++;

    if (isInvisibleOrBidiControlCodePoint(cp)) {
      if (cp === 0x0d || cp === 0x0a || cp === 0x09) {
        if (!lastWasSpace) {
          out += ' ';
          lastWasSpace = true;
        }
      }
      continue;
    }

    if (isPair) {
      out += String.fromCodePoint(cp);
      lastWasSpace = false;
      continue;
    }

    const ch = String.fromCodePoint(cp).toLowerCase();
    const code = ch.codePointAt(0)!;
    if (smartArabic && isArabicDiacriticOrTatweel(code)) continue;

    let mapped = ch;
    if (smartArabic) {
      if (ch === 'أ' || ch === 'إ' || ch === 'آ' || ch === 'ٱ') mapped = 'ا';
      else if (ch === 'ة') mapped = 'ه';
      else if (ch === 'ى' || ch === 'ئ') mapped = 'ي';
      else if (ch === 'ؤ') mapped = 'و';
      else if (code >= 0x0660 && code <= 0x0669) mapped = String(code - 0x0660);
      else if (code >= 0x06f0 && code <= 0x06f9) mapped = String(code - 0x06f0);
    }

    const mappedCode = mapped.codePointAt(0)!;
    if (/\s/.test(mapped) || (smartArabic && isPunctuation(mapped, mappedCode))) {
      if (!lastWasSpace) {
        out += ' ';
        lastWasSpace = true;
      }
    } else {
      out += mapped;
      lastWasSpace = false;
    }
  }

  return out.endsWith(' ') ? out.slice(0, -1) : out;
}

export function validateAndNormalizeGmail(email: string): { ok: true; value: string } | { ok: false; error: string } {
  const clean = email.trim().toLowerCase();
  if (!clean.endsWith('@gmail.com')) {
    return { ok: false, error: 'يُقبل بريد Gmail (@gmail.com) حصراً لمنع الحسابات الوهمية' };
  }
  const localRaw = clean.slice(0, -'@gmail.com'.length);
  if (!GMAIL_LOCAL_REGEX.test(localRaw)) {
    return { ok: false, error: 'صيغة بريد Gmail غير صالحة' };
  }
  const canonicalLocal = localRaw.split('+')[0].replaceAll('.', '');
  if (!canonicalLocal.trim()) {
    return { ok: false, error: 'صيغة بريد Gmail غير صالحة' };
  }
  return { ok: true, value: `${canonicalLocal}@gmail.com` };
}

export function sanitizeTikTokUsername(raw: string): string {
  const stripped = sanitizeDisplayText(raw, 40).replace(/^@+/, '');
  return stripped.replace(/\s+/g, '');
}

export function isValidTikTokUsername(raw: string): boolean {
  return TIKTOK_HANDLE_REGEX.test(sanitizeTikTokUsername(raw));
}

export function validateExternalUrl(raw: string, scheme: 'https' | 'wss'): URL | null {
  try {
    if (!raw || raw.length > 240) return null;
    for (let i = 0; i < raw.length; i++) {
      const code = raw.charCodeAt(i);
      if (code <= 32 || code >= 127 || raw[i] === '\\') return null;
    }
    const url = new URL(raw);
    const host = url.hostname.toLowerCase();
    if (
      url.protocol !== `${scheme}:` ||
      url.username !== '' ||
      url.password !== '' ||
      url.hash !== '' ||
      !HOST_PATTERN.test(host) ||
      !/[a-z]/.test(host.split('.').pop() || '') ||
      host.endsWith('.local') ||
      host.endsWith('.localhost') ||
      host.endsWith('.internal') ||
      (url.port !== '' && url.port !== '443') ||
      (scheme === 'wss' && url.search !== '')
    ) {
      return null;
    }
    return url;
  } catch {
    return null;
  }
}

export function isValidHttpsUrl(url: string): boolean {
  return url === '' || validateExternalUrl(url, 'https') !== null;
}

export function isValidWssUrl(url: string): boolean {
  if (!url.trim()) return true;
  const parts = url.trim().split(/[,;\s]+/).filter(Boolean);
  return url.length <= 240 && parts.length >= 1 && parts.length <= 4 && parts.every((p) => validateExternalUrl(p, 'wss') !== null);
}

export function normalizeRelayEndpoint(raw: string): string | null {
  const url = validateExternalUrl(raw.trim(), 'wss');
  if (!url) return null;
  return `wss://${url.hostname.toLowerCase()}:443${url.pathname || '/'}`;
}

export function formatDeltaSeconds(deltaMs: number): string {
  const safeMs = Math.max(0, Math.floor(deltaMs));
  const totalSeconds = safeMs / 1000;
  if (totalSeconds < 60) {
    return `${totalSeconds.toFixed(2)}s`;
  }
  const mins = Math.floor(safeMs / 60000);
  const secs = Math.floor((safeMs % 60000) / 1000);
  const hundredths = Math.floor((safeMs % 1000) / 10);
  return `${mins}:${String(secs).padStart(2, '0')}.${String(hundredths).padStart(2, '0')}`;
}
