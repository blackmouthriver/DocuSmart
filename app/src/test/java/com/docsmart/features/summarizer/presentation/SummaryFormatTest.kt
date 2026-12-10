package com.docsmart.features.summarizer.presentation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SummaryFormatTest {
    @Test
    fun `formato en vinetas o parrafos`() {
        assertEquals("• uno\n• dos", SummaryFormat.render(listOf("uno", "dos"), bullets = true))
        assertEquals("uno\n\ndos", SummaryFormat.render(listOf("uno", "dos"), bullets = false))
    }
}
