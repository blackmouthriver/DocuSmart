package com.docsmart.features.pdftools.presentation

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PdfPreviewRulesTest {
    @Test
    fun `las herramientas con su propia vista de paginas no repiten la previa`() {
        listOf(PdfTool.ROTATE, PdfTool.CROP, PdfTool.REDACT, PdfTool.SIGN, PdfTool.REORDER_PAGES)
            .forEach { assertFalse(needsSourcePreview(it), it.name) }
    }

    @Test
    fun `el resto muestra el PDF elegido y las de varios archivos no tienen un solo antes`() {
        listOf(
            PdfTool.SPLIT,
            PdfTool.COMPRESS,
            PdfTool.NUMBER_PAGES,
            PdfTool.WATERMARK,
            PdfTool.EDIT_TEXT,
            PdfTool.FILL_FORM,
            PdfTool.OCR,
            PdfTool.EXTRACT_IMAGES,
        ).forEach { assertTrue(needsSourcePreview(it), it.name) }
        assertFalse(needsSourcePreview(PdfTool.MERGE))
        assertFalse(needsSourcePreview(PdfTool.COMPARE))
        assertFalse(needsSourcePreview(PdfTool.NONE))
        assertNull(singleSourceFor(PdfTool.MERGE, emptyList()))
    }
}
