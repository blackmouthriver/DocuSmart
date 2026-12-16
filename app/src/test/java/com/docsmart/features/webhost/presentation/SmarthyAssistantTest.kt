package com.docsmart.features.webhost.presentation

import com.docsmart.features.webhost.data.WebHostScripts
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
}
