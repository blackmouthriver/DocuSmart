package com.docsmart.features.pdftools.presentation

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PdfToolsLogicTest {
    @Test
    fun `solo las herramientas de un PDF con parametros simples admiten lote`() {
        PdfTool.entries.filter { isBatchTool(it) } shouldBe
            listOf(PdfTool.COMPRESS, PdfTool.ROTATE, PdfTool.NUMBER_PAGES, PdfTool.WATERMARK)
        batchLimit(isPremium = false) shouldBe 3
        batchLimit(isPremium = true) shouldBe 20
    }

    @Test
    fun `varios archivos se comparten con el tipo comun o con cualquiera`() {
        sharedMimeType(listOf("pdf", "PDF")) shouldBe "application/pdf"
        sharedMimeType(listOf("png", "jpg")) shouldBe "image/*"
        sharedMimeType(listOf("pdf", "png")) shouldBe "*/*"
        sharedMimeType(emptyList()) shouldBe "*/*"
    }

    @Test
    fun `cada archivo del lote sale con un nombre distinto`() {
        batchOutputName(null, PdfTool.COMPRESS, 0) shouldBe "lote_compress_1"
        batchOutputName(null, PdfTool.COMPRESS, 1) shouldBe "lote_compress_2"
        batchOutputName("Facturas", PdfTool.ROTATE, 2) shouldBe "Facturas_3"
    }

    @Test
    fun `suggestNextPdfTools sigue el flujo de unir a comprimir y firmar`() {
        suggestNextPdfTools(PdfTool.MERGE) shouldBe listOf(PdfTool.COMPRESS, PdfTool.SIGN, PdfTool.NUMBER_PAGES)
        suggestNextPdfTools(PdfTool.COMPRESS) shouldBe listOf(PdfTool.SIGN, PdfTool.MERGE, PdfTool.NUMBER_PAGES)
    }

    @Test
    fun `suggestNextPdfTools nunca repite la herramienta que acaba de usarse y completa con las de uso comun`() {
        PdfTool.entries.forEach { tool ->
            val next = suggestNextPdfTools(tool)
            next.contains(tool) shouldBe false
            next.distinct() shouldBe next
        }
        suggestNextPdfTools(PdfTool.WATERMARK) shouldBe listOf(PdfTool.COMPRESS, PdfTool.SIGN, PdfTool.MERGE)
        suggestNextPdfTools(PdfTool.ROTATE, limit = 5).size shouldBe 5
    }

    @Test
    fun `suggestNextPdfTools no sugiere nada si el resultado no continua en otra herramienta`() {
        suggestNextPdfTools(PdfTool.SPLIT) shouldBe emptyList()
        suggestNextPdfTools(PdfTool.COMPARE) shouldBe emptyList()
        suggestNextPdfTools(PdfTool.EXTRACT_IMAGES) shouldBe emptyList()
        suggestNextPdfTools(PdfTool.NONE) shouldBe emptyList()
    }

    @Test
    fun `parseInitialPdfTool resuelve un nombre valido del enum`() {
        parseInitialPdfTool("OCR") shouldBe PdfTool.OCR
        parseInitialPdfTool("SIGN") shouldBe PdfTool.SIGN
    }

    @Test
    fun `parseInitialPdfTool devuelve null para nulo o nombres desconocidos`() {
        parseInitialPdfTool(null) shouldBe null
        parseInitialPdfTool("") shouldBe null
        parseInitialPdfTool("ocr") shouldBe null
        parseInitialPdfTool("INEXISTENTE") shouldBe null
    }

    @Test
    fun `parseInitialPdfTool rechaza NONE porque no es una herramienta real`() {
        parseInitialPdfTool("NONE") shouldBe null
    }

    @Test
    fun `shouldShowUsageCounter solo aplica a usuarios free con al menos un uso`() {
        shouldShowUsageCounter(isPremium = false, useCount = 1) shouldBe true
        shouldShowUsageCounter(isPremium = false, useCount = 0) shouldBe false
        shouldShowUsageCounter(isPremium = true, useCount = 5) shouldBe false
    }

    @Test
    fun `isUsageLimitReached se activa al llegar al limite`() {
        isUsageLimitReached(2, 3) shouldBe false
        isUsageLimitReached(3, 3) shouldBe true
        isUsageLimitReached(4, 3) shouldBe true
    }

    @Test
    fun `fileSizeKb trunca los bytes a KB`() {
        fileSizeKb(0L) shouldBe 0L
        fileSizeKb(1023L) shouldBe 0L
        fileSizeKb(1024L) shouldBe 1L
        fileSizeKb(5 * 1024L + 500L) shouldBe 5L
    }
}
