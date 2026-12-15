package com.docsmart.core.pdf

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Chino, japonés y coreano salen de las fuentes del sistema Android (no de la app), así que
 * solo se pueden comprobar en un dispositivo. Inter cubre el resto y se prueba en el PC.
 */
class PdfFontChainDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun el_dispositivo_cubre_chino_japones_coreano_y_simbolos() {
        val fonts = PdfFontChain.create(context, Locale.JAPAN)

        assertTrue(fonts.supports("中文内容 日本語 한국어 ✓ ★ → ≤ ≥ ≈ Привет Γειά Łódź"))
    }

    @Test
    fun un_texto_mezclado_se_reparte_en_tramos_sin_perder_caracteres() {
        val fonts = PdfFontChain.create(context, Locale.KOREA)

        val text = "Hola 한국어 Привет 中文"

        assertEquals(text, fonts.runs(text).joinToString("") { it.text })
    }
}
