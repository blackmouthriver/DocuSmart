package com.docsmart.features.webhost.presentation

import com.docsmart.features.webhost.data.WebHostScripts
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmarthyAssistantTest {
    @Test
    fun `el boton no aparece en arranque, lectura ni camaras`() {
        val hidden = listOf(null, "splash_mouthblack", "splash_docusmart", "onboarding")
        val others = listOf("viewer/abc", "scanner", "qr_reader", "premium")
        (hidden + others).forEach { assertTrue(isSmarthyHiddenRoute(it), "$it") }
    }

    @Test
    fun `el boton aparece en el resto de pantallas`() {
        listOf("home", "library", "settings", "pdf_tools", "utilities", "webtool/word-a-pdf", "img_compress")
            .forEach { assertFalse(isSmarthyHiddenRoute(it), it) }
    }

    @Test
    fun `el script del panel usa el puente de Smarthy y oculta el resto de la pagina`() {
        val script = WebHostScripts.SMARTHY_HOST
        assertTrue(script.contains("window.${WebHostScripts.SMARTHY_BRIDGE_NAME}"))
        assertTrue(script.contains("bridge.ready()") && script.contains("bridge.close()"))
        assertTrue(script.contains(".assistant-fab") && script.contains("body > *:not(.assistant-root)"))
    }

    @Test
    fun `el guino llega entre 6 y 11 segundos despues del anterior`() {
        assertEquals(6000L, blinkDelayMs(0f))
        assertEquals(11000L, blinkDelayMs(1f))
        assertTrue(blinkDelayMs(0.5f) in 6000L..11000L)
        assertEquals(6000L, blinkDelayMs(-3f))
        assertEquals(11000L, blinkDelayMs(7f))
    }

    @Test
    fun `la burbuja sale a los 3 5 segundos y se va a los 8`() {
        assertEquals(3500L, TEASER_DELAY_MS)
        assertEquals(8000L, TEASER_VISIBLE_MS)
    }
}
