package com.example.domain
object BulkQueueParser {
  const val MAX_QUEUE_ITEMS = 40
  const val MAX_SYNONYMS_PER_ITEM = 10
  const val MAX_INPUT_CHARS = 30_000
  private const val MAX_ANSWER_CHARS = 60
  fun parseLiteralLines(raw: String): List<List<String>> {
    require(raw.length <= MAX_INPUT_CHARS) { "النص يتجاوز الحد المسموح" }
    val lines = raw.lines().filter { it.isNotBlank() }
    require(lines.size in 1..MAX_QUEUE_ITEMS) { "أدخل ما بين جولة واحدة و40 جولة" }
    return lines.map { ArabicNormalizer.parseAnswerVariants(it) }
  }
  fun parseBulkEntries(rawInput: String, maxItems: Int = MAX_QUEUE_ITEMS): List<List<String>> {
    if (rawInput.length > MAX_INPUT_CHARS || rawInput.isBlank() || maxItems <= 0) return emptyList()
    return rawInput.split('\n', '\r', ',', ';').mapNotNull { chunk ->
      val variants = chunk.split('|').map { ArabicNormalizer.sanitizeDisplayText(it, MAX_ANSWER_CHARS) }.filter { it.isNotEmpty() }.distinct().take(MAX_SYNONYMS_PER_ITEM)
      variants.ifEmpty { null }
    }.take(maxItems.coerceAtMost(MAX_QUEUE_ITEMS))
  }
}
