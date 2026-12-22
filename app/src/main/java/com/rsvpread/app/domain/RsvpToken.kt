package com.rsvpread.app.domain

/**
 * A single displayable token produced by [RsvpTokenizer].
 *
 * @property text The raw word token to render.
 * @property delayMultiplier Timing multiplier based on punctuation and word length.
 * @property orpIndex Zero-based index of the Optimal Recognition Point character within [text].
 */
data class RsvpToken(
    val text: String,
    val delayMultiplier: Float,
    val orpIndex: Int
)
