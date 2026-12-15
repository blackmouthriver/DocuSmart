package com.docsmart.core.pdf

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.docsmart.features.pdftools.domain.model.PdfToolResult
import com.docsmart.features.pdftools.domain.usecase.WatermarkMessages
import com.docsmart.features.pdftools.domain.usecase.WatermarkPdfUseCase
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.kernel.pdf.canvas.PdfCanvas
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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

    @Test
    fun la_marca_de_agua_en_chino_y_coreano_queda_escrita_en_el_pdf() {
        val input = File(context.cacheDir, "wm_in.pdf")
        val doc = PdfDocument(PdfWriter(input))
        PdfCanvas(doc.addNewPage()).beginText().moveText(50.0, 700.0)
            .also { PdfFontChain.create(context).showText(it, "body", 12f) }
            .endText()
        doc.close()
        val messages = WatermarkMessages("vacio", "r", "n", "g", "ok %1\$d", "e %1\$s")

        val result =
            runBlocking {
                WatermarkPdfUseCase(context)(Uri.fromFile(input), "机密文件 한국어", messages = messages)
            }

        val output = (result as PdfToolResult.Success).outputFile
        val text = PdfDocument(PdfReader(output)).use { PdfTextExtractor.getTextFromPage(it.getPage(1)) }
        output.delete()
        input.delete()
        assertTrue(text, text.contains("한국어"))
    }
}
