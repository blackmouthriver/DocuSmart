package com.docsmart.core.rating

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RatingPromptLogicTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `no pide nada con una sola herramienta usada`() {
        assertFalse(RatingPromptLogic.shouldPrompt(RatingState(successfulUses = 1), now = 0))
    }

    @Test
    fun `pide la primera vez al segundo uso`() {
        assertTrue(RatingPromptLogic.shouldPrompt(RatingState(successfulUses = 2), now = 0))
    }

    @Test
    fun `no pide a quien ya califico`() {
        assertFalse(RatingPromptLogic.shouldPrompt(RatingState(successfulUses = 10, rated = true), now = 0))
    }

    @Test
    fun `tras un mas tarde espera siete dias y tres usos`() {
        val shown = RatingState(successfulUses = 2, timesShown = 1, lastShownAt = 0, usesAtLastShown = 2)
        assertFalse(RatingPromptLogic.shouldPrompt(shown.copy(successfulUses = 5), now = 6 * day))
        assertFalse(RatingPromptLogic.shouldPrompt(shown.copy(successfulUses = 4), now = 8 * day))
        assertTrue(RatingPromptLogic.shouldPrompt(shown.copy(successfulUses = 5), now = 7 * day))
    }

    @Test
    fun `nunca pide mas de tres veces`() {
        val state = RatingState(successfulUses = 99, timesShown = RatingPromptLogic.MAX_PROMPTS, lastShownAt = 0)
        assertFalse(RatingPromptLogic.shouldPrompt(state, now = 365 * day))
    }
}
