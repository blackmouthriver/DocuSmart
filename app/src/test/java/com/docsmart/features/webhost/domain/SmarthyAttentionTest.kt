package com.docsmart.features.webhost.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmarthyAttentionTest {
    @Test
    fun `al empezar la sesion toca presentarse`() {
        assertTrue(SmarthyAttention().shouldTease())
    }

    @Test
    fun `la burbuja sale una sola vez por sesion`() {
        val attention = SmarthyAttention()

        attention.markTeased()

        assertFalse(attention.shouldTease())
    }

    @Test
    fun `si ya abrio el asistente no vuelve a presentarse`() {
        val attention = SmarthyAttention()

        attention.markOpened()

        assertFalse(attention.shouldTease())
    }

    @Test
    fun `cada instancia lleva su propia cuenta`() {
        SmarthyAttention().markTeased()

        assertTrue(SmarthyAttention().shouldTease())
    }
}
