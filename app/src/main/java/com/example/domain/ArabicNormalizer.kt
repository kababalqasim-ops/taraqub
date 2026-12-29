package com.example.domain

/**
 * Independent, deterministic Arabic matching options (zero AI guessing).
 * Defaults match the legacy `smartArabic = true` normalization behavior identically.
 */
data class ArabicMatchingOptions(
    val ignoreHamza: Boolean = true,
    val unifyTaaAndYa: Boolean = true,
    val ignoreDiacritics: Boolean = true,
    val ignoreTatweel: Boolean = true,
    val collapseElongation: Boolean = false,
    val ignorePunctuation: Boolean = true,
    val equivalentCommas: Boolean = true,
    val equivalentDigits: Boolean = true,
    val stripAtSymbol: Boolean = false,
    val collapseWhitespace: Boolean = true,
    val ignoredWords: List<String> = emptyList()
) {
    /** Return a copy without ignored words (used to normalize ignored words safely without recursion). */
    fun withoutIgnoredWords(): ArabicMatchingOptions =
        if (ignoredWords.isEmpty()) this else copy(ignoredWords = emptyList())

    companion object {
        val DEFAULT_SMART = ArabicMatchingOptions()
        val EXACT = ArabicMatchingOptions(
            ignoreHamza = false,
            unifyTaaAndYa = false,
            ignoreDiacritics = false,
            ignoreTatweel = false,
            collapseElongation = false,
            ignorePunctuation = false,
            equivalentCommas = false,
            equivalentDigits = false,
            stripAtSymbol = false,
            collapseWhitespace = true,
            ignoredWords = emptyList()
        )
    }
}

/**
 * Deterministic preview result for the Settings rule tester.
 */
data class MatchTestResult(
    val matched: Boolean,
    val matchedVariant: String?,
    val normalizedComment: String,
    val normalizedVariants: List<String>
)

/**
 * High-speed, zero-regex Arabic text normalizer & strict security input validator.
 * Single-pass char loop eliminates regex & intermediate String allocations during live stream bursts.
 */
object ArabicNormalizer {

    private val TIKTOK_HANDLE_REGEX = Regex("^[a-zA-Z0-9._]{2,32}$")
    private val GMAIL_LOCAL_REGEX = Regex("^[a-zA-Z0-9.+_-]{1,64}$")
    private const val MAX_NORMALIZE_LEN = 240

    // Aligned with firestore.rules (isValidAnswerText): max 240 Unicode code points & 20 words.
    const val MAX_ANSWER_CODE_POINTS = 240
    const val MAX_ANSWER_WORDS = 20
    const val MAX_NORMALIZED_ANSWER_CODE_POINTS = 240
    const val MAX_IGNORED_WORDS = 15
    const val MAX_WINNER_USERNAME_CODE_POINTS = 40
    const val MAX_WINNER_COMMENT_CODE_POINTS = 120
    const val MAX_PROMPT_LABEL_CODE_POINTS = 100

    fun sanitizePromptLabel(raw: String, maxCodePoints: Int = MAX_PROMPT_LABEL_CODE_POINTS): String =
        sanitizeDisplayText(raw, maxCodePoints)

    fun codePointCount(text: String): Int =
        if (text.isEmpty()) 0 else text.codePointCount(0, text.length)

    /**
     * Counts whitespace-delimited words consistently with firestore.rules.
     */
    fun countWords(text: String): Int {
        var count = 0
        var inWord = false
        var idx = 0
        while (idx < text.length) {
            val cp = text.codePointAt(idx)
            val isSpace = Character.isWhitespace(cp) || Character.getType(cp) == Character.SPACE_SEPARATOR.toInt()
            if (isSpace) {
                inWord = false
            } else if (!inWord) {
                count++
                inWord = true
            }
            idx += Character.charCount(cp)
        }
        return count
    }

    /**
     * Trims text to at most [maxWords] whitespace-delimited words without breaking Unicode surrogate pairs.
     */
    fun clampWords(text: String, maxWords: Int = MAX_ANSWER_WORDS): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || maxWords <= 0) return ""
        var count = 0
        var inWord = false
        var idx = 0
        while (idx < trimmed.length) {
            val cp = trimmed.codePointAt(idx)
            val charLen = Character.charCount(cp)
            val isSpace = Character.isWhitespace(cp) || Character.getType(cp) == Character.SPACE_SEPARATOR.toInt()
            if (isSpace) {
                if (count >= maxWords) {
                    return trimmed.substring(0, idx).trim()
                }
                inWord = false
            } else if (!inWord) {
                count++
                inWord = true
            }
            idx += charLen
        }
        return trimmed
    }

    /**
     * Validates an answer variant against firestore.rules policy (1..240 code points, 1..20 words, no control chars).
     */
    fun isValidAnswerVariant(text: String): Boolean =
        isValidTextField(text, MAX_ANSWER_CODE_POINTS, allowEmpty = false) &&
            countWords(text) in 1..MAX_ANSWER_WORDS

    /**
     * Parses optional comma-separated ignored words from creator settings (capped safely).
     */
    fun parseIgnoredWords(raw: String, maxWords: Int = MAX_IGNORED_WORDS): List<String> {
        if (raw.isBlank() || maxWords <= 0) return emptyList()
        return raw.split(',', '،', ';', '؛', '\n', '\r')
            .map { sanitizeDisplayText(it, 32) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxWords)
    }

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

    /**
     * Backwards-compatible overload preserving legacy smart/exact matching behavior.
     */
    fun normalize(input: String, smartArabic: Boolean = true): String =
        normalize(input, if (smartArabic) ArabicMatchingOptions.DEFAULT_SMART else ArabicMatchingOptions.EXACT)

    /**
     * Single-pass Arabic normalizer supporting independent creator-controlled toggles.
     * Iterates by Unicode code points so surrogate pairs are never split.
     */
    fun normalize(input: String, options: ArabicMatchingOptions): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(minOf(input.length, MAX_NORMALIZE_LEN))
        var lastWasSpace = true
        var lastAppendedChar: Char = '\u0000'
        var repeatRunLength = 0
        var cpRead = 0
        var idx = 0

        while (idx < input.length && cpRead < MAX_NORMALIZE_LEN) {
            val cp = input.codePointAt(idx)
            val charLen = Character.charCount(cp)
            idx += charLen
            cpRead++

            if (isInvisibleOrBidiControlCodePoint(cp)) {
                if (cp == '\r'.code || cp == '\n'.code || cp == '\t'.code) {
                    if (!options.collapseWhitespace || !lastWasSpace) {
                        if (sb.isNotEmpty() || !options.collapseWhitespace) {
                            sb.append(' ')
                        }
                        lastWasSpace = true
                        lastAppendedChar = '\u0000'
                        repeatRunLength = 0
                    }
                }
                continue
            }

            if (charLen > 1) {
                sb.appendCodePoint(cp)
                lastWasSpace = false
                lastAppendedChar = '\u0000'
                repeatRunLength = 0
                continue
            }

            val ch = cp.toChar().lowercaseChar()
            if (options.ignoreDiacritics && isArabicDiacritic(ch)) continue
            if (options.ignoreTatweel && ch == '\u0640') continue
            if (options.stripAtSymbol && ch == '@') continue

            val mapped: Char = mapArabicChar(ch, options)

            val treatAsSpace = mapped.isWhitespace() || (options.ignorePunctuation && isPunctuation(mapped))
            if (treatAsSpace) {
                if (options.collapseWhitespace) {
                    if (!lastWasSpace) {
                        sb.append(' ')
                        lastWasSpace = true
                        lastAppendedChar = '\u0000'
                        repeatRunLength = 0
                    }
                } else {
                    sb.append(if (mapped.isWhitespace()) mapped else ' ')
                    lastWasSpace = true
                    lastAppendedChar = '\u0000'
                    repeatRunLength = 0
                }
            } else {
                if (options.collapseElongation && mapped.isLetter()) {
                    if (mapped == lastAppendedChar) {
                        repeatRunLength++
                        if (repeatRunLength >= 3) {
                            // Collapse 3+ consecutive identical letters down to a single base letter
                            // while leaving legitimate 2-letter Arabic words (e.g. محمد، مكة، الله) intact.
                            val runStart = sb.length - (repeatRunLength - 1)
                            if (runStart >= 0 && repeatRunLength == 3) {
                                sb.setLength(runStart + 1)
                            }
                            continue
                        }
                    } else {
                        lastAppendedChar = mapped
                        repeatRunLength = 1
                    }
                } else {
                    lastAppendedChar = mapped
                    repeatRunLength = if (mapped.isLetter()) 1 else 0
                }
                sb.append(mapped)
                lastWasSpace = false
            }
        }

        val rawResult = if (options.collapseWhitespace) {
            if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.setLength(sb.length - 1)
            sb.toString()
        } else {
            sb.toString().trim()
        }

        if (rawResult.isEmpty() || options.ignoredWords.isEmpty()) return rawResult
        return stripIgnoredWords(rawResult, options)
    }

    private fun mapArabicChar(ch: Char, options: ArabicMatchingOptions): Char {
        if (options.ignoreHamza) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> return 'ا'
                'ؤ' -> return 'و'
                'ئ' -> return 'ي'
            }
        }
        if (options.unifyTaaAndYa) {
            when (ch) {
                'ة' -> return 'ه'
                'ى' -> return 'ي'
            }
        }
        if (options.equivalentDigits) {
            when (ch) {
                '٠', '۰' -> return '0'
                '١', '۱' -> return '1'
                '٢', '۲' -> return '2'
                '٣', '۳' -> return '3'
                '٤', '۴' -> return '4'
                '٥', '۵' -> return '5'
                '٦', '۶' -> return '6'
                '٧', '۷' -> return '7'
                '٨', '۸' -> return '8'
                '٩', '۹' -> return '9'
            }
        }
        if (options.equivalentCommas) {
            when (ch) {
                '،' -> return ','
                '؛' -> return ';'
            }
        }
        return ch
    }

    private fun stripIgnoredWords(normalized: String, options: ArabicMatchingOptions): String {
        val baseOptions = options.withoutIgnoredWords()
        val ignoredSet = options.ignoredWords
            .asSequence()
            .take(MAX_IGNORED_WORDS)
            .map { normalize(it, baseOptions) }
            .filter { it.isNotEmpty() && !it.contains(' ') }
            .toSet()
        val ignoredPhrases = options.ignoredWords
            .asSequence()
            .take(MAX_IGNORED_WORDS)
            .map { normalize(it, baseOptions) }
            .filter { it.isNotEmpty() && it.contains(' ') }
            .toList()

        var working = normalized
        for (phrase in ignoredPhrases) {
            working = removeWholePhrase(working, phrase)
        }
        if (ignoredSet.isEmpty()) return working.trim()

        val tokens = working.split(' ').filter { it.isNotEmpty() && it !in ignoredSet }
        return tokens.joinToString(" ")
    }

    private fun removeWholePhrase(haystack: String, needle: String): String {
        if (needle.isEmpty() || needle.length > haystack.length) return haystack
        val sb = StringBuilder(haystack.length)
        var cursor = 0
        while (cursor < haystack.length) {
            val idx = haystack.indexOf(needle, cursor)
            if (idx < 0) {
                sb.append(haystack, cursor, haystack.length)
                break
            }
            val validStart = idx == 0 || haystack[idx - 1] == ' '
            val endIdx = idx + needle.length
            val validEnd = endIdx == haystack.length || haystack[endIdx] == ' '
            if (validStart && validEnd) {
                sb.append(haystack, cursor, idx)
                if (sb.isNotEmpty() && sb[sb.length - 1] != ' ' && endIdx < haystack.length) {
                    sb.append(' ')
                }
                cursor = if (endIdx < haystack.length && haystack[endIdx] == ' ') endIdx + 1 else endIdx
            } else {
                sb.append(haystack, cursor, idx + 1)
                cursor = idx + 1
            }
        }
        return sb.toString().trim().replace(Regex(" {2,}"), " ")
    }

    /**
     * Word-boundary phrase check shared across live engine and Settings rule tester.
     */
    fun containsWholePhrase(haystack: String, needle: String): Boolean {
        if (needle.isEmpty() || needle.length > haystack.length) return false
        var startIdx = 0
        while (startIdx <= haystack.length - needle.length) {
            val idx = haystack.indexOf(needle, startIdx)
            if (idx < 0) return false
            val validStart = idx == 0 || haystack[idx - 1] == ' '
            val endIdx = idx + needle.length
            val validEnd = endIdx == haystack.length || haystack[endIdx] == ' '
            if (validStart && validEnd) return true
            startIdx = idx + 1
        }
        return false
    }

    /**
     * Pure deterministic matcher tester for previewing how creator rules affect any answer/comment pair.
     */
    fun testMatch(
        answerVariants: List<String>,
        commentText: String,
        options: ArabicMatchingOptions = ArabicMatchingOptions.DEFAULT_SMART
    ): MatchTestResult {
        val cleanedVariants = answerVariants
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(10)
        val normPairs = cleanedVariants.mapNotNull { raw ->
            val norm = normalize(raw, options)
            if (norm.isEmpty()) null else raw to norm
        }
        val normComment = normalize(commentText, options)
        if (normComment.isEmpty() || normPairs.isEmpty()) {
            return MatchTestResult(
                matched = false,
                matchedVariant = null,
                normalizedComment = normComment,
                normalizedVariants = normPairs.map { it.second }
            )
        }
        val matchedRaw = normPairs.firstOrNull { (_, target) -> target == normComment }?.first
            ?: normPairs.firstOrNull { (_, target) -> containsWholePhrase(normComment, target) }?.first
        return MatchTestResult(
            matched = matchedRaw != null,
            matchedVariant = matchedRaw,
            normalizedComment = normComment,
            normalizedVariants = normPairs.map { it.second }
        )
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
        // Zero-allocation fast path for clean live comments (vast majority of stream traffic)
        if (raw.length <= maxLen && raw[0] > ' ' && raw[raw.length - 1] > ' ') {
            var needsSlowPath = false
            for (i in 0 until raw.length) {
                val c = raw[i]
                val code = c.code
                if (code < ' '.code ||
                    code == 0x007F ||
                    code in 0x200B..0x200F ||
                    code in 0x202A..0x202E ||
                    code in 0x2066..0x2069 ||
                    code == 0xFEFF
                ) {
                    needsSlowPath = true
                    break
                }
            }
            if (!needsSlowPath) return raw
        }

        val cap = minOf(raw.length, maxLen * 2)
        val filtered = IntArray(cap)
        var filteredSize = 0
        var idx = 0
        while (idx < raw.length && filteredSize < cap) {
            val cp = raw.codePointAt(idx)
            idx += Character.charCount(cp)
            if (cp == ZERO_WIDTH_JOINER || (!isInvisibleOrBidiControlCodePoint(cp) && cp >= ' '.code)) {
                filtered[filteredSize++] = cp
            }
        }
        val sb = StringBuilder(minOf(filteredSize * 2, maxLen * 2))
        for (i in 0 until filteredSize) {
            val cp = filtered[i]
            if (cp == ZERO_WIDTH_JOINER) {
                if (isValidEmojiZwjAt(filtered, filteredSize, i)) {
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

    private fun isValidEmojiZwjAt(codePoints: IntArray, size: Int, index: Int): Boolean {
        if (index <= 0 || index >= size - 1) return false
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

    private fun isArabicDiacritic(c: Char): Boolean {
        val code = c.code
        return code in 0x0610..0x061A ||
            code in 0x064B..0x065F ||
            code == 0x0670 ||
            code in 0x06D6..0x06ED
    }

    private fun isArabicDiacriticOrTatweel(c: Char): Boolean =
        c == '\u0640' || isArabicDiacritic(c)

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
     * Checks whether a lowercase host string targets localhost or a loopback/private/link-local IPv4 range.
     */
    private fun isDisallowedLocalOrPrivateHost(rawHost: String): Boolean {
        val host = rawHost.lowercase().trimEnd('.')
        if (host.isEmpty() || host == "localhost" || host.endsWith(".localhost")) return true
        if (host.startsWith("[") || host.contains(":")) {
            val bare = host.removePrefix("[").removeSuffix("]")
            if (bare == "::1" || bare == "::" || bare.startsWith("fe80:") || bare.startsWith("fc") || bare.startsWith("fd")) {
                return true
            }
        }
        val ipv4Parts = host.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { part -> part.isNotEmpty() && part.all { it.isDigit() } }) {
            val octets = ipv4Parts.mapNotNull { it.toIntOrNull() }
            if (octets.size == 4 && octets.all { it in 0..255 }) {
                val (a, b) = octets[0] to octets[1]
                if (a == 0 || a == 10 || a == 127) return true
                if (a == 169 && b == 254) return true
                if (a == 192 && b == 168) return true
                if (a == 172 && b in 16..31) return true
            }
        }
        return false
    }

    private fun isValidRemoteSchemeUrl(url: String, requiredScheme: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > 240) return false
        if (trimmed.any { it.isWhitespace() || isInvisibleOrBidiControl(it) }) return false
        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != requiredScheme) return false
        if (uri.rawUserInfo != null) return false
        val rawAuthority = uri.rawAuthority ?: return false
        if (rawAuthority.contains("@")) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (!host.contains('.') || isDisallowedLocalOrPrivateHost(host)) return false
        return true
    }

    /**
     * Validates external profile URL strictly allowing HTTPS without whitespace, userinfo, or private/loopback hosts.
     */
    fun isValidHttpsUrl(url: String): Boolean = isValidRemoteSchemeUrl(url, "https")

    /**
     * Validates WebSocket relay URL strictly allowing WSS encrypted scheme without credentials or private/loopback hosts.
     */
    fun isValidWssUrl(url: String): Boolean = isValidRemoteSchemeUrl(url, "wss")
}

