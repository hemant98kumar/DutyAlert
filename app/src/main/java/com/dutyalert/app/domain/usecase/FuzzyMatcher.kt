package com.dutyalert.app.domain.usecase

import com.dutyalert.app.domain.model.KeywordCategory
import com.dutyalert.app.domain.model.KeywordItem
import com.dutyalert.app.domain.model.MatchResult
import kotlin.math.max
import kotlin.math.min

/**
 * Case-insensitive + Unicode-safe (Latin & Devanagari) fuzzy matcher
 * powered by Levenshtein distance.
 *
 * Handles minor OCR typos such as "Hement" -> "Hemant" while protecting
 * numeric badge/PNO/phone numbers with stricter matching.
 */
object FuzzyMatcher {

    /**
     * Regex that preserves letters, Devanagari/combining marks (\p{M}), and digits.
     */
    private val TOKEN_SPLIT_REGEX = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    fun findBestMatch(
        text: String,
        keywords: List<KeywordItem>,
        similarityThreshold: Float = 0.80f
    ): MatchResult? {
        val matches = findAllMatches(text, keywords, similarityThreshold)
        return matches.maxByOrNull { it.similarity }
    }

    fun findAllMatches(
        text: String,
        keywords: List<KeywordItem>,
        similarityThreshold: Float = 0.80f
    ): List<MatchResult> {
        if (text.isBlank() || keywords.isEmpty()) return emptyList()

        val normalizedText = normalize(text)
        val tokens = tokenize(text)
        val results = mutableListOf<MatchResult>()

        for (keywordItem in keywords) {
            if (!keywordItem.isEnabled) continue
            val rawKeyword = keywordItem.value.trim()
            if (rawKeyword.isEmpty()) continue

            val normKeyword = normalize(rawKeyword)
            val isNumeric = keywordItem.category == KeywordCategory.BADGE ||
                keywordItem.category == KeywordCategory.PHONE ||
                normKeyword.all { it.isDigit() }

            // 1. Fast exact/substring match (case-insensitive)
            val exactIndex = normalizedText.indexOf(normKeyword)
            if (exactIndex >= 0) {
                results.add(
                    MatchResult(
                        keyword = rawKeyword,
                        matchedToken = rawKeyword,
                        similarity = 1.0f,
                        snippet = extractSnippet(text, exactIndex, rawKeyword.length)
                    )
                )
                continue
            }

            // 2. Fuzzy Levenshtein match against tokens (or multi-word sliding windows)
            val keywordWordCount = tokenize(rawKeyword).size.coerceAtLeast(1)
            val effectiveThreshold = if (isNumeric) max(similarityThreshold, 0.90f) else similarityThreshold

            var bestScore = 0.0f
            var bestToken = ""

            if (tokens.size >= keywordWordCount) {
                for (i in 0..(tokens.size - keywordWordCount)) {
                    val candidate = tokens.subList(i, i + keywordWordCount).joinToString(" ")
                    val normCandidate = normalize(candidate)
                    val score = similarityRatio(normKeyword, normCandidate)
                    if (score > bestScore) {
                        bestScore = score
                        bestToken = candidate
                    }
                }
            } else {
                // Fallback for single-token comparison
                for (token in tokens) {
                    val score = similarityRatio(normKeyword, normalize(token))
                    if (score > bestScore) {
                        bestScore = score
                        bestToken = token
                    }
                }
            }

            if (bestScore >= effectiveThreshold && bestToken.isNotEmpty()) {
                val snippetIndex = text.indexOf(bestToken, ignoreCase = true).coerceAtLeast(0)
                results.add(
                    MatchResult(
                        keyword = rawKeyword,
                        matchedToken = bestToken,
                        similarity = bestScore,
                        snippet = extractSnippet(text, snippetIndex, bestToken.length)
                    )
                )
            }
        }

        return results
    }

    /**
     * Normalized Levenshtein similarity in [0.0, 1.0].
     */
    fun similarityRatio(a: String, b: String): Float {
        if (a == b) return 1.0f
        if (a.isEmpty() || b.isEmpty()) return 0.0f
        val distance = levenshteinDistance(a, b)
        val maxLen = max(a.length, b.length)
        return (1.0f - distance.toFloat() / maxLen.toFloat()).coerceIn(0.0f, 1.0f)
    }

    /**
     * Memory-efficient Levenshtein edit distance (O(min(m, n)) space).
     */
    fun levenshteinDistance(source: String, target: String): Int {
        if (source == target) return 0
        if (source.isEmpty()) return target.length
        if (target.isEmpty()) return source.length

        val s = if (source.length <= target.length) source else target
        val t = if (source.length <= target.length) target else source

        var prev = IntArray(s.length + 1) { it }
        var curr = IntArray(s.length + 1)

        for (j in 1..t.length) {
            curr[0] = j
            val tChar = t[j - 1]
            for (i in 1..s.length) {
                val cost = if (s[i - 1] == tChar) 0 else 1
                curr[i] = min(
                    min(curr[i - 1] + 1, prev[i] + 1),
                    prev[i - 1] + cost
                )
            }
            val temp = prev
            prev = curr
            curr = temp
        }
        return prev[s.length]
    }

    private fun normalize(input: String): String =
        input.lowercase().replace(Regex("\\s+"), " ").trim()

    private fun tokenize(input: String): List<String> =
        input.split(TOKEN_SPLIT_REGEX).filter { it.isNotBlank() }

    private fun extractSnippet(originalText: String, matchStart: Int, matchLength: Int, radius: Int = 55): String {
        val safeStart = matchStart.coerceIn(0, originalText.length)
        val start = (safeStart - radius).coerceAtLeast(0)
        val end = (safeStart + matchLength + radius).coerceAtMost(originalText.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < originalText.length) "…" else ""
        val cleaned = originalText.substring(start, end).replace(Regex("\\s+"), " ").trim()
        return "$prefix$cleaned$suffix"
    }
}
