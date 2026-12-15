package com.docsmart.features.imagetools.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BackgroundFillTest {
    @Test
    fun `solo transparente no tiene color`() {
        assertNull(BackgroundFill.TRANSPARENT.argb)
        assertTrue(BackgroundFill.TRANSPARENT.isTransparent)
        BackgroundFill.entries.filter { it != BackgroundFill.TRANSPARENT }.forEach {
            assertFalse(it.isTransparent, it.name)
            // Los fondos de color son opacos: alfa 0xFF.
            assertEquals(0xFF, (it.argb!! ushr 24) and 0xFF, it.name)
        }
    }

    @Test
    fun `una imagen sin pixeles visibles no tiene sujeto`() {
        assertFalse(BackgroundMath.hasSubject(IntArray(0)))
        assertFalse(BackgroundMath.hasSubject(IntArray(1000) { 0 }))
        // Menos del 2 % visible: ruido, no un sujeto.
        assertFalse(BackgroundMath.hasSubject(IntArray(1000) { if (it < 10) 255 else 0 }))
    }

    @Test
    fun `una silueta con suficientes pixeles visibles si cuenta`() {
        assertTrue(BackgroundMath.hasSubject(IntArray(1000) { if (it < 300) 255 else 0 }))
        // Los semitransparentes muy tenues no cuentan.
        assertFalse(BackgroundMath.hasSubject(IntArray(1000) { 10 }))
    }

    @Test
    fun `se reduce al lado maximo sin agrandar nunca`() {
        assertEquals(1000 to 800, BackgroundMath.targetSize(1000, 800))
        assertEquals(2048 to 1024, BackgroundMath.targetSize(4096, 2048))
        assertEquals(1 to 2048, BackgroundMath.targetSize(1, 100_000))
    }
}
