package com.docsmart.core.ui.components.preview

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DocPreviewLoaderTest {
    @Test
    fun `el tipo sale del mime o, si falta, de la extension`() {
        assertEquals(PreviewKind.PDF, kindOf("application/pdf", ""))
        assertEquals(PreviewKind.PDF, kindOf(null, "pdf"))
        assertEquals(PreviewKind.IMAGE, kindOf("image/png", ""))
        assertEquals(PreviewKind.IMAGE, kindOf(null, "webp"))
        assertEquals(PreviewKind.VIDEO, kindOf("video/mp4", ""))
        assertEquals(PreviewKind.VIDEO, kindOf(null, "webm"))
        assertEquals(PreviewKind.TEXT, kindOf("text/plain", ""))
        assertEquals(PreviewKind.TEXT, kindOf(null, "md"))
        assertEquals(PreviewKind.OTHER, kindOf("application/zip", "zip"))
        assertEquals(PreviewKind.OTHER, kindOf(null, ""))
    }

    @Test
    fun `una foto grande se reduce a potencias de dos sin pasarse`() {
        assertEquals(1, sampleSizeFor(800, 600, 900))
        assertEquals(1, sampleSizeFor(1_800, 1_000, 900))
        assertEquals(2, sampleSizeFor(1_801, 1_000, 900))
        assertEquals(4, sampleSizeFor(4_000, 3_000, 900))
        assertEquals(8, sampleSizeFor(7_680, 4_320, 900))
    }
}
