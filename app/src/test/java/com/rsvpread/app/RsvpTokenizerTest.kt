package com.rsvpread.app

import com.rsvpread.app.domain.RsvpToken
import com.rsvpread.app.domain.RsvpTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RsvpTokenizerTest {

    @Test
    fun computeOrpIndex_coversAllLengthBuckets() {
        assertEquals(0, RsvpTokenizer.computeOrpIndex(""))
        assertEquals(0, RsvpTokenizer.computeOrpIndex("a"))
        assertEquals(1, RsvpTokenizer.computeOrpIndex("to"))
        assertEquals(1, RsvpTokenizer.computeOrpIndex("world"))
        assertEquals(2, RsvpTokenizer.computeOrpIndex("reading"))
        assertEquals(2, RsvpTokenizer.computeOrpIndex("speedread"))
        assertEquals(3, RsvpTokenizer.computeOrpIndex("comprehend"))
        assertEquals(3, RsvpTokenizer.computeOrpIndex("extraordinary"))
        assertEquals(4, RsvpTokenizer.computeOrpIndex("internationalization"))
    }

    @Test
    fun computeOrpIndex_handlesPunctuationAndStaysInBounds() {
        // Core word "Hello" (length 5 -> offset 1) starts at index 1 -> index 2 ('e')
        assertEquals(2, RsvpTokenizer.computeOrpIndex("\"Hello,\""))
        // Single quoted letter "a" -> index 1 ('a')
        assertEquals(1, RsvpTokenizer.computeOrpIndex("\"a\""))
        // Trailing period doesn't inflate core length of "cat." (core length 3 -> offset 1)
        assertEquals(1, RsvpTokenizer.computeOrpIndex("cat."))
        // Pure punctuation stays within bounds
        val punct = "..."
        val punctIndex = RsvpTokenizer.computeOrpIndex(punct)
        assertTrue(punctIndex in punct.indices)
    }

    @Test
    fun tokenize_emptyAndWhitespaceReturnEmptyList() {
        assertTrue(RsvpTokenizer.tokenize("").isEmpty())
        assertTrue(RsvpTokenizer.tokenize("   \n\t  ").isEmpty())
    }

    @Test
    fun tokenize_assignsMultipliersAndOrpIndices() {
        val tokens = RsvpTokenizer.tokenize(
            "Hello, world! This is extraordinarily fast; really: \"done.\""
        )

        assertEquals(8, tokens.size)
        assertEquals("Hello,", tokens[0].text)
        assertEquals(1.4f, tokens[0].delayMultiplier, 0.001f)

        assertEquals("world!", tokens[1].text)
        assertEquals(2.0f, tokens[1].delayMultiplier, 0.001f)

        assertEquals("This", tokens[2].text)
        assertEquals(1.0f, tokens[2].delayMultiplier, 0.001f)

        assertEquals("extraordinarily", tokens[4].text)
        assertEquals(1.25f, tokens[4].delayMultiplier, 0.001f)

        assertEquals("fast;", tokens[5].text)
        assertEquals(1.4f, tokens[5].delayMultiplier, 0.001f)

        assertEquals("really:", tokens[6].text)
        assertEquals(1.4f, tokens[6].delayMultiplier, 0.001f)

        assertEquals("\"done.\"", tokens[7].text)
        assertEquals(2.0f, tokens[7].delayMultiplier, 0.001f)

        tokens.forEach { token ->
            assertEquals(RsvpTokenizer.computeOrpIndex(token.text), token.orpIndex)
            assertTrue(token.orpIndex in token.text.indices)
        }
    }

    @Test
    fun warmupFactorForStep_rampsLinearlyFrom06To10() {
        assertEquals(0.6f, RsvpTokenizer.warmupFactorForStep(-1, 15), 0.0001f)
        assertEquals(0.6f, RsvpTokenizer.warmupFactorForStep(0, 15), 0.0001f)
        assertEquals(0.8f, RsvpTokenizer.warmupFactorForStep(5, 10), 0.0001f)
        assertEquals(1.0f, RsvpTokenizer.warmupFactorForStep(15, 15), 0.0001f)
        assertEquals(1.0f, RsvpTokenizer.warmupFactorForStep(25, 15), 0.0001f)
        assertEquals(1.0f, RsvpTokenizer.warmupFactorForStep(0, 0), 0.0001f)
    }

    @Test
    fun delayMs_calculatesExpectedDurationsWithClamping() {
        val normal = RsvpToken("word", 1.0f, 1)
        val sentenceEnd = RsvpToken("end.", 2.0f, 1)

        // 300 WPM -> 200ms per normal word, 400ms for sentence end
        assertEquals(200L, RsvpTokenizer.delayMs(normal, wpm = 300, warmupFactor = 1.0f))
        assertEquals(400L, RsvpTokenizer.delayMs(sentenceEnd, wpm = 300, warmupFactor = 1.0f))

        // Warm-up factor 0.6 at 300 WPM -> effective 180 WPM -> 333ms
        assertEquals(333L, RsvpTokenizer.delayMs(normal, wpm = 300, warmupFactor = 0.6f))

        // Below 100 WPM clamps to 100 WPM, and warmup 0.5 hits the 60f effective WPM floor -> 1000ms
        assertEquals(1000L, RsvpTokenizer.delayMs(normal, wpm = 50, warmupFactor = 0.5f))

        // Above 900 WPM clamps to 900 WPM -> 66ms
        assertEquals(66L, RsvpTokenizer.delayMs(normal, wpm = 1500, warmupFactor = 1.0f))
    }

    @Test
    fun estimateRemainingSeconds_computesTotalRemainingTime() {
        assertEquals(0, RsvpTokenizer.estimateRemainingSeconds(emptyList(), 0, 300))

        val tokens = List(30) { RsvpToken("word", 1.0f, 1) }
        // 30 words at 300 WPM = 6000ms = 6s
        assertEquals(6, RsvpTokenizer.estimateRemainingSeconds(tokens, 0, 300))
        // Halfway (15 words left) = 3000ms = 3s
        assertEquals(3, RsvpTokenizer.estimateRemainingSeconds(tokens, 15, 300))
        // Past end = 0s
        assertEquals(0, RsvpTokenizer.estimateRemainingSeconds(tokens, 30, 300))
    }
}
