package com.rsvpread.app.domain

import kotlin.math.ceil

/**
 * Pure RSVP tokenization, Optimal Recognition Point (ORP) calculation, and timing utilities.
 */
object RsvpTokenizer {

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TRAILING_ENCLOSURES = charArrayOf('"', '\'', ')', ']', '}', '»', '”', '’')
    private const val SENTENCE_END_CHARS = ".!?"
    private const val CLAUSE_CHARS = ",;:"

    /**
     * Computes the Optimal Recognition Point (ORP) character index for [word].
     *
     * Leading and trailing punctuation are ignored when determining core word length, and the
     * resulting index is always coerced within valid character bounds of [word].
     */
    fun computeOrpIndex(word: String): Int {
        if (word.isEmpty()) return 0

        val leadingAlnum = word.indexOfFirst { it.isLetterOrDigit() }
        val coreLength = if (leadingAlnum == -1) {
            word.length
        } else {
            val trailingAlnum = word.indexOfLast { it.isLetterOrDigit() }
            (trailingAlnum - leadingAlnum + 1).coerceAtLeast(1)
        }

        val offset = when {
            coreLength <= 1 -> 0
            coreLength <= 5 -> 1
            coreLength <= 9 -> 2
            coreLength <= 13 -> 3
            else -> 4
        }

        val base = if (leadingAlnum == -1) 0 else leadingAlnum
        return (base + offset).coerceIn(0, word.lastIndex)
    }

    /**
     * Splits [raw] text on whitespace into [RsvpToken]s with punctuation/length delay multipliers
     * and precomputed ORP indices.
     */
    fun tokenize(raw: String): List<RsvpToken> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        return trimmed.split(WHITESPACE_REGEX)
            .filter { it.isNotEmpty() }
            .map { word ->
                RsvpToken(
                    text = word,
                    delayMultiplier = delayMultiplierFor(word),
                    orpIndex = computeOrpIndex(word)
                )
            }
    }

    /**
     * Linearly ramps speed from 0.6x to 1.0x over `0 until warmupWords`, returning 1.0f once
     * `step >= warmupWords` (or when `warmupWords <= 0`).
     */
    fun warmupFactorForStep(step: Int, warmupWords: Int = 15): Float {
        if (warmupWords <= 0 || step >= warmupWords) return 1.0f
        val clampedStep = step.coerceAtLeast(0)
        return 0.6f + 0.4f * (clampedStep.toFloat() / warmupWords.toFloat())
    }

    /**
     * Computes display duration in milliseconds for [token] at [wpm] with an optional [warmupFactor].
     */
    fun delayMs(token: RsvpToken, wpm: Int, warmupFactor: Float = 1.0f): Long {
        val effectiveWpm = (wpm.coerceIn(100, 900) * warmupFactor).coerceAtLeast(60f)
        return (60_000f / effectiveWpm * token.delayMultiplier).toLong()
    }

    /**
     * Estimates remaining reading time in whole seconds starting from [currentIndex].
     */
    fun estimateRemainingSeconds(
        tokens: List<RsvpToken>,
        currentIndex: Int,
        wpm: Int
    ): Int {
        if (tokens.isEmpty() || currentIndex >= tokens.size) return 0
        val start = currentIndex.coerceAtLeast(0)
        var totalMs = 0L
        for (i in start until tokens.size) {
            totalMs += delayMs(tokens[i], wpm, warmupFactor = 1.0f)
        }
        return ceil(totalMs / 1000.0).toInt()
    }

    /**
     * Returns `true` when [word] ends with sentence-terminating punctuation (`.`, `!`, `?`),
     * ignoring trailing quote/bracket enclosures.
     */
    fun isSentenceEnd(word: String): Boolean {
        val stripped = word.trimEnd(*TRAILING_ENCLOSURES)
        val lastChar = (if (stripped.isNotEmpty()) stripped else word).lastOrNull()
        return lastChar != null && lastChar in SENTENCE_END_CHARS
    }

    private fun delayMultiplierFor(word: String): Float {
        if (isSentenceEnd(word)) return 2.0f
        val stripped = word.trimEnd(*TRAILING_ENCLOSURES)
        val lastChar = (if (stripped.isNotEmpty()) stripped else word).lastOrNull()
        return when {
            lastChar != null && lastChar in CLAUSE_CHARS -> 1.4f
            word.length >= 10 -> 1.25f
            else -> 1.0f
        }
    }
}
