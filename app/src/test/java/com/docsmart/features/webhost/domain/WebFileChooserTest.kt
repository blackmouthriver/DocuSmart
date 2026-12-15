package com.docsmart.features.webhost.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebFileChooserTest {
    @Test
    fun `sin tipos declarados se deja el selector por defecto`() {
        assertFalse(WebFileChooser.plan(emptyList()).useDocumentPicker)
        assertFalse(WebFileChooser.plan(listOf("", " ")).useDocumentPicker)
    }

    @Test
    fun `solo fotos comunes usan el selector de fotos`() {
        assertFalse(WebFileChooser.plan(listOf("image/*")).useDocumentPicker)
        assertFalse(WebFileChooser.plan(listOf(".jpg", ".png", "image/webp")).useDocumentPicker)
        assertFalse(WebFileChooser.plan(listOf(".avif,.heic")).useDocumentPicker)
    }

    @Test
    fun `una herramienta de imagenes que tambien acepta svg y tiff conserva la galeria`() {
        val crop = listOf("image/jpeg", "image/png", ".heic", "image/svg+xml", ".svg", "image/tiff", ".tif")
        assertFalse(WebFileChooser.plan(crop).useDocumentPicker)
    }

    @Test
    fun `un svg o un tiff piden el selector de documentos con su tipo`() {
        val svg = WebFileChooser.plan(listOf(".svg", "image/svg+xml"))
        assertTrue(svg.useDocumentPicker)
        assertEquals(listOf("image/svg+xml"), svg.mimeTypes)
        val tiff = WebFileChooser.plan(listOf(".tif", ".tiff", "image/tiff"))
        assertTrue(tiff.useDocumentPicker)
        assertEquals(listOf("image/tiff"), tiff.mimeTypes)
    }

    @Test
    fun `una mezcla de fotos y documentos va al selector de documentos con todos los tipos`() {
        val plan = WebFileChooser.plan(listOf("image/jpeg", ".pdf"))
        assertTrue(plan.useDocumentPicker)
        assertEquals(listOf("image/jpeg", "application/pdf"), plan.mimeTypes)
    }

    @Test
    fun `una extension desconocida no restringe el selector de documentos`() {
        val plan = WebFileChooser.plan(listOf(".pdf", ".xyz"))
        assertTrue(plan.useDocumentPicker)
        assertEquals(emptyList<String>(), plan.mimeTypes)
    }
}
