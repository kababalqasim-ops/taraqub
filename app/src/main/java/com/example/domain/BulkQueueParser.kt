package com.example.domain

/**
 * Parses bulk pasted answers into up to 40 ordered question entries.
 * - Supports separating questions by newline, comma (، / ,), or semicolon (؛ / ;).
 * - Optionally supports accepted synonyms inside a single question using `|`.
 */
object BulkQueueParser {
    const val MAX_QUEUE_ITEMS = 40
    const val MAX_SYNONYMS_PER_ITEM = 10
    private const val MAX_ANSWER_CHARS = ArabicNormalizer.MAX_ANSWER_CODE_POINTS

    fun parseBulkEntries(rawInput: String, maxItems: Int = MAX_QUEUE_ITEMS): List<List<String>> {
        if (rawInput.isBlank() || maxItems <= 0) return emptyList()
        return rawInput
            .split('\n', '\r', ',', '،', ';', '؛')
            .mapNotNull { chunk ->
                val variants = chunk
                    .split('|')
                    .map {
                        ArabicNormalizer.clampWords(
                            ArabicNormalizer.sanitizeDisplayText(it, MAX_ANSWER_CHARS),
                            ArabicNormalizer.MAX_ANSWER_WORDS
                        )
                    }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(MAX_SYNONYMS_PER_ITEM)
                variants.ifEmpty { null }
            }
            .take(maxItems.coerceAtMost(MAX_QUEUE_ITEMS))
    }

    /**
     * Parses accepted answer variants for a single question (up to 10 variants),
     * aligned with bulk limits (240 code points, 20 words) and Firestore rules.
     */
    fun parseSingleItemVariants(rawInput: String): List<String> {
        if (rawInput.isBlank()) return emptyList()
        return rawInput
            .split(',', '،', ';', '؛', '\n', '\r', '|', '/')
            .map {
                ArabicNormalizer.clampWords(
                    ArabicNormalizer.sanitizeDisplayText(it, MAX_ANSWER_CHARS),
                    ArabicNormalizer.MAX_ANSWER_WORDS
                )
            }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_SYNONYMS_PER_ITEM)
    }
}
