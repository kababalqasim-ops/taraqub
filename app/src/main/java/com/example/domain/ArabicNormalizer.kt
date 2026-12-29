package com.example.domain

import com.example.data.security.ExternalNetworkPolicy

/**
 * High-speed, zero-regex Arabic text normalizer & strict security input validator.
 * Single-pass char loop eliminates regex & intermediate String allocations during live stream bursts.
 */
object ArabicNormalizer {

    private val TIKTOK_HANDLE_REGEX = Regex("^[a-zA-Z0-9._]{2,32}$")
    private val GMAIL_LOCAL_REGEX = Regex("^[a-zA-Z0-9.+_-]{1,64}$")
    private const val MAX_NORMALIZE_LEN = 480

    const val MAX_ANSWER_CODE_POINTS = 240
    const val MAX_NORMALIZED_ANSWER_CODE_POINTS = 240
    const val MAX_WINNER_USERNAME_CODE_POINTS = 40
    const val MAX_WINNER_COMMENT_CODE_POINTS = 120
    const val MAX_PROMPT_LABEL_CODE_POINTS = 100

    fun sanitizePromptLabel(raw: String, maxCodePoints: Int = MAX_PROMPT_LABEL_CODE_POINTS): String =
        sanitizeDisplayText(raw, maxCodePoints)

    fun codePointCount(text: String): Int =
        if (text.isEmpty()) 0 else text.codePointCount(0, text.length)

    /**
     * Truncates a string to at most [maxCodePoints] Unicode code points without splitting surrogate pairs.
     */
    fun takeCodePoints(text: String, maxCodePoints: Int): String {
        if (maxCodePoints <= 0 || text.isEmpty()) return ""
        val count = text.codePointCount(0, text.length)
        if (count <= maxCodePoints) return text
        val endOffset = text.offsetByCodePoints(0, maxCodePoints)
        return text.substring(0, endOffset)
    }

    /**
     * Verifies a text field against the exact policy enforced in firestore.rules:
     * - Unicode code-point length <= [maxCodePoints]
     * - No CR/LF or ASCII control characters
     * - Trimmed (no leading/trailing whitespace)
     * - Non-empty unless [allowEmpty] is true
     */
    fun isValidTextField(text: String, maxCodePoints: Int, allowEmpty: Boolean): Boolean {
        if (text.isEmpty()) return allowEmpty
        if (text.length != text.trim().length) return false
        var cpCount = 0
        var idx = 0
        while (idx < text.length) {
            val cp = text.codePointAt(idx)
            if (cp == '\r'.code || cp == '\n'.code || cp in 0x0000..0x001F || cp == 0x007F) {
                return false
            }
            cpCount++
            if (cpCount > maxCodePoints) return false
            idx += Character.charCount(cp)
        }
        return cpCount > 0 || allowEmpty
    }

    // Answer format is separate from legacy search normalization. Keep punctuation and emoji
    // meaningful and never accept a truncated prefix of an oversized live comment.
    fun answerKey(input: String, smart: Boolean, equivalentDigits: Boolean = smart, equivalentCommas: Boolean = smart): String {
        if (input.codePointCount(0, input.length) > MAX_ANSWER_CODE_POINTS) return ""
        val clean = sanitizeDisplayText(input, MAX_ANSWER_CODE_POINTS)
        if (!smart && !equivalentDigits && !equivalentCommas) return clean
        val result = StringBuilder(clean.length)
        var space = false
        for (c in clean) {
            if (smart && isArabicDiacriticOrTatweel(c)) continue
            if (smart && c.isWhitespace()) { space = result.isNotEmpty(); continue }
            if (space) { result.append(' '); space = false }
            result.append(when (c) {
                'أ', 'إ', 'آ', 'ٱ' -> if (smart) 'ا' else c
                'ة' -> if (smart) 'ه' else c
                'ى', 'ئ' -> if (smart) 'ي' else c
                'ؤ' -> if (smart) 'و' else c
                in '٠'..'٩' -> if (equivalentDigits) ('0'.code + c.code - '٠'.code).toChar() else c
                in '۰'..'۹' -> if (equivalentDigits) ('0'.code + c.code - '۰'.code).toChar() else c
                '،' -> if (equivalentCommas) ',' else c
                else -> if (smart) c.lowercaseChar() else c
            })
        }
        return result.toString()
    }

    fun parseAnswerVariants(raw: String): List<String> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        require(lines.size in 1..10) { "أدخل من صيغة واحدة إلى عشر صيغ" }
        require(lines.all { isValidTextField(it, MAX_ANSWER_CODE_POINTS, false) &&
            it.split(Regex("[\\s\\p{Z}]+")).size <= 20 &&
            '\u2028' !in it && '\u2029' !in it &&
            sanitizeDisplayText(it, MAX_ANSWER_CODE_POINTS) == it }) {
            "كل صيغة لا تتجاوز 20 كلمة أو 240 حرفًا، دون محارف تحكم"
        }
        return lines.distinct()
    }

    /**
     * Single-pass Arabic normalizer: unifies hamza/taa marbuta/alif maqsura/digits,
     * strips diacritics/tatweel/bidi overrides, collapses punctuation & whitespace,
     * and iterates by Unicode code points so surrogate pairs are never split.
     */
    fun normalize(input: String, smartArabic: Boolean = true): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(minOf(input.length, MAX_NORMALIZE_LEN))
        var lastWasSpace = true
        var cpRead = 0
        var idx = 0

        while (idx < input.length && cpRead < MAX_NORMALIZE_LEN) {
            val cp = input.codePointAt(idx)
            val charLen = Character.charCount(cp)
            idx += charLen
            cpRead++

            if (isInvisibleOrBidiControlCodePoint(cp)) {
                if (cp == '\r'.code || cp == '\n'.code || cp == '\t'.code) {
                    if (!lastWasSpace) {
                        sb.append(' ')
                        lastWasSpace = true
                    }
                }
                continue
            }

            if (charLen > 1) {
                sb.appendCodePoint(cp)
                lastWasSpace = false
                continue
            }

            val ch = cp.toChar().lowercaseChar()
            if (smartArabic && isArabicDiacriticOrTatweel(ch)) continue

            val mapped: Char = if (smartArabic) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ؤ' -> 'و'
                    'ئ' -> 'ي'
                    '٠' -> '0'
                    '١' -> '1'
                    '٢' -> '2'
                    '٣' -> '3'
                    '٤' -> '4'
                    '٥' -> '5'
                    '٦' -> '6'
                    '٧' -> '7'
                    '٨' -> '8'
                    '٩' -> '9'
                    else -> ch
                }
            } else {
                ch
            }

            if (mapped.isWhitespace() || (smartArabic && isPunctuation(mapped))) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(mapped)
                lastWasSpace = false
            }
        }

        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    /**
     * Strips Unicode bidi-override/isolate, newlines (\r/\n), and ASCII control characters from text,
     * preserves ZWJ (U+200D) ONLY inside valid emoji ZWJ sequences (e.g. family/profession emojis),
     * strips lone/repeated/non-emoji ZWJ, trims leading/trailing whitespace, and enforces [maxLen]
     * in Unicode code points (never UTF-16 units) without splitting surrogate pairs.
     *
     * Limitation: emoji participation uses standard Unicode emoji blocks rather than a full ICU
     * grapheme dictionary, so future emoji blocks beyond 0x1FAFF would require updating the range list.
     */
    fun sanitizeDisplayText(raw: String, maxLen: Int = 120): String {
        if (raw.isEmpty() || maxLen <= 0) return ""
        val filtered = ArrayList<Int>(minOf(raw.length, maxLen * 2))
        var idx = 0
        while (idx < raw.length) {
            val cp = raw.codePointAt(idx)
            idx += Character.charCount(cp)
            if (cp == ZERO_WIDTH_JOINER || (!isInvisibleOrBidiControlCodePoint(cp) && cp >= ' '.code)) {
                filtered.add(cp)
            }
        }
        val sb = StringBuilder(minOf(filtered.size * 2, maxLen * 2))
        for (i in filtered.indices) {
            val cp = filtered[i]
            if (cp == ZERO_WIDTH_JOINER) {
                if (isValidEmojiZwjAt(filtered, i)) {
                    sb.appendCodePoint(cp)
                }
            } else {
                sb.appendCodePoint(cp)
            }
        }
        val trimmed = sb.toString().trim()
        val truncated = takeCodePoints(trimmed, maxLen)
        return stripDanglingEdgeZwj(truncated).trim()
    }

    private fun stripDanglingEdgeZwj(text: String): String {
        if (text.isEmpty()) return ""
        var start = 0
        var end = text.length
        while (start < end && text.codePointAt(start) == ZERO_WIDTH_JOINER) {
            start += Character.charCount(ZERO_WIDTH_JOINER)
        }
        while (end > start && text.codePointBefore(end) == ZERO_WIDTH_JOINER) {
            end -= Character.charCount(ZERO_WIDTH_JOINER)
        }
        return if (start == 0 && end == text.length) text else text.substring(start, end)
    }

    private fun isValidEmojiZwjAt(codePoints: List<Int>, index: Int): Boolean {
        if (index <= 0 || index >= codePoints.lastIndex) return false
        val prev = codePoints[index - 1]
        val next = codePoints[index + 1]
        if (prev == ZERO_WIDTH_JOINER || next == ZERO_WIDTH_JOINER) return false
        val validBefore = isEmojiBase(prev) ||
            (isEmojiModifierOrSelector(prev) && index >= 2 && isEmojiBase(codePoints[index - 2])) ||
            (prev == EMOJI_CANCEL_TAG && index >= 2)
        return validBefore && isEmojiBase(next)
    }

    private fun isEmojiBase(cp: Int): Boolean =
        cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2300..0x23FF ||
            cp in 0x2B00..0x2BFF ||
            cp in 0x203C..0x2049 ||
            cp == 0x2122 || cp == 0x2139 || cp == 0x00A9 || cp == 0x00AE ||
            cp in 0x25AA..0x25FE ||
            cp in 0x3030..0x303D ||
            cp == 0x3297 || cp == 0x3299

    private fun isEmojiModifierOrSelector(cp: Int): Boolean =
        cp == 0xFE0F || cp == 0x20E3 || cp in 0x1F3FB..0x1F3FF

    private const val ZERO_WIDTH_JOINER = 0x200D
    private const val EMOJI_CANCEL_TAG = 0xE007F

    private fun isArabicDiacriticOrTatweel(c: Char): Boolean {
        val code = c.code
        return code in 0x0610..0x061A ||
            code in 0x064B..0x065F ||
            code == 0x0670 ||
            code == 0x0640 ||
            code in 0x06D6..0x06ED
    }

    private fun isInvisibleOrBidiControl(c: Char): Boolean =
        isInvisibleOrBidiControlCodePoint(c.code)

    private fun isInvisibleOrBidiControlCodePoint(code: Int): Boolean =
        code in 0x0000..0x001F ||
            code == 0x007F ||
            code in 0x200B..0x200F || // ZWSP, ZWNJ, ZWJ, LRM, RLM
            code in 0x202A..0x202E || // LRE..RLO bidi overrides
            code in 0x2066..0x2069 || // LRI..PDI bidi isolates
            code == 0xFEFF

    private fun isPunctuation(c: Char): Boolean {
        val code = c.code
        if (code == 0x060C || code == 0x061B || code == 0x061F || code == 0x066B || code == 0x066C || code == 0x06D4) {
            return true
        }
        return when (Character.getType(c)) {
            Character.CONNECTOR_PUNCTUATION.toInt(),
            Character.DASH_PUNCTUATION.toInt(),
            Character.START_PUNCTUATION.toInt(),
            Character.END_PUNCTUATION.toInt(),
            Character.INITIAL_QUOTE_PUNCTUATION.toInt(),
            Character.FINAL_QUOTE_PUNCTUATION.toInt(),
            Character.OTHER_PUNCTUATION.toInt() -> true
            else -> false
        }
    }

    /**
     * Normalizes a Gmail address (strips dots & +alias in local part) and enforces strict @gmail.com policy.
     */
    fun validateAndNormalizeGmail(email: String): Result<String> {
        val clean = email.trim().lowercase()
        if (!clean.endsWith("@gmail.com")) {
            return Result.failure(IllegalArgumentException("يُقبل بريد Gmail (@gmail.com) حصراً لمنع الحسابات الوهمية"))
        }
        val localRaw = clean.removeSuffix("@gmail.com")
        if (!GMAIL_LOCAL_REGEX.matches(localRaw)) {
            return Result.failure(IllegalArgumentException("صيغة بريد Gmail غير صالحة"))
        }
        val canonicalLocal = localRaw.substringBefore("+").replace(".", "")
        if (canonicalLocal.isBlank()) {
            return Result.failure(IllegalArgumentException("صيغة بريد Gmail غير صالحة"))
        }
        return Result.success("$canonicalLocal@gmail.com")
    }

    fun sanitizeTikTokUsername(raw: String): String {
        val stripped = sanitizeDisplayText(raw, 40).removePrefix("@")
        val sb = StringBuilder(stripped.length)
        for (c in stripped) {
            if (!c.isWhitespace()) sb.append(c)
        }
        return sb.toString()
    }

    fun isValidTikTokUsername(raw: String): Boolean {
        val clean = sanitizeTikTokUsername(raw)
        return TIKTOK_HANDLE_REGEX.matches(clean)
    }

    /**
     * Validates external profile URL strictly allowing HTTPS without whitespace or embedded userinfo credentials.
     */
    fun isValidHttpsUrl(url: String): Boolean =
        url.isEmpty() || ExternalNetworkPolicy.validate(url, "https") != null

    fun isValidWssUrl(url: String): Boolean {
        if (url.isBlank()) return true
        val urls = url.trim().split(Regex("[,;\\s]+"))
        return url.length <= 240 && urls.size in 1..4 &&
            urls.all { ExternalNetworkPolicy.validate(it, "wss") != null }
    }
}
