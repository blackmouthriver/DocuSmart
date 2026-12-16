package com.docsmart.core.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ResultSharingTest {
    @Test
    fun `un solo tipo se conserva exacto`() {
        assertEquals("application/pdf", commonMime(listOf("application/pdf", "application/pdf")))
    }

    @Test
    fun `mismo grupo usa el comodin del grupo`() {
        assertEquals("image/*", commonMime(listOf("image/png", "image/jpeg")))
    }

    @Test
    fun `grupos distintos usan el comodin total`() {
        assertEquals("*/*", commonMime(listOf("image/png", "application/pdf")))
    }
}
