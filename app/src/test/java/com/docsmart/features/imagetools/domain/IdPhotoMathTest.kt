package com.docsmart.features.imagetools.domain

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

class IdPhotoMathTest {
    @Test
    fun `35 x 45 mm a 300 ppp son 413 x 531 pixeles`() {
        assertEquals(413 to 531, IdPhotoMath.pixels(IdPreset.P35X45.size))
        assertEquals(600 to 600, IdPhotoMath.pixels(IdSize(50.8, 50.8)))
    }

    @Test
    fun `la medida escrita a mano se lleva a los limites`() {
        val options = IdPhotoOptions(custom = true, customWidthMm = 2, customHeightMm = 999)
        assertEquals(IdSize(10.0, 150.0), options.size)
        assertEquals(IdPreset.P40X50.size, IdPhotoOptions(preset = IdPreset.P40X50).size)
    }

    @Test
    fun `la medida se escribe con el separador del idioma`() {
        assertEquals("35 × 45", IdPhotoMath.formatMm(IdSize(35.0, 45.0), Locale.US))
        assertEquals("50,8 × 50,8", IdPhotoMath.formatMm(IdSize(50.8, 50.8), Locale("es", "CO")))
    }

    @Test
    fun `sin silueta el recuadro es el mas grande con esa proporcion`() {
        val wide = IdPhotoFraming.portraitCrop(4000, 3000, 35.0 / 45)
        assertEquals(0.0, wide.y, 1e-9)
        assertEquals(1.0, wide.h, 1e-9)
        assertEquals(35.0 / 45 * 3000 / 4000, wide.w, 1e-9)
        val tall = IdPhotoFraming.portraitCrop(1000, 3000, 35.0 / 45)
        assertEquals(1.0, tall.w, 1e-9)
        // En vertical sube un poco: la cara suele estar arriba, no en el centro.
        assertEquals((1 - tall.h) * 0.3, tall.y, 1e-9)
    }

    /** Cabeza de 40 px de ancho que empieza en la fila 20, y hombros de 100 px desde la fila 70. */
    private fun personMask(): SubjectMask {
        val w = 200
        val h = 300
        val alpha = IntArray(w * h)
        for (y in 20 until h) {
            val half = if (y < 70) 20 else 50
            for (x in (100 - half) until (100 + half)) alpha[y * w + x] = 255
        }
        return SubjectMask(alpha, w, h)
    }

    @Test
    fun `el encuadre centra la cabeza y deja espacio arriba`() {
        val frame = IdPhotoFraming.frameFromMask(personMask(), 35.0 / 45)
        assertNotNull(frame)
        frame!!
        // Mantiene la proporcion pedida (en pixeles de la silueta: 200 x 300).
        assertEquals(35.0 / 45, (frame.w * 200) / (frame.h * 300), 1e-6)
        // La cabeza queda centrada de lado a lado.
        assertEquals(100.0, (frame.x + frame.w / 2) * 200, 1.0)
        // La coronilla (fila 20) queda por debajo del borde de arriba, y el recuadro no se sale de la imagen.
        assertTrue(frame.y * 300 < 20)
        assertTrue(frame.x >= 0.0 && frame.y >= 0.0)
        assertTrue(frame.x + frame.w <= 1.0 + 1e-9 && frame.y + frame.h <= 1.0 + 1e-9)
    }

    @Test
    fun `sin persona no hay encuadre`() {
        assertNull(IdPhotoFraming.frameFromMask(SubjectMask(IntArray(100 * 100), 100, 100), 0.8))
    }

    @Test
    fun `la hoja de 10 x 15 elige la orientacion con mas copias`() {
        val layout = IdPhotoSheet.sheetLayout(IdPreset.P35X45.size)
        assertEquals(8, layout.cells.size)
        assertEquals(4, layout.cols)
        assertEquals(2, layout.rows)
        // La hoja queda apaisada y todas las copias caben dentro de ella.
        assertTrue(layout.sheet.widthMm > layout.sheet.heightMm)
        layout.cells.forEach {
            assertTrue(it.xMm >= 0 && it.xMm + 35 <= layout.sheet.widthMm + 1e-9)
            assertTrue(it.yMm >= 0 && it.yMm + 45 <= layout.sheet.heightMm + 1e-9)
        }
    }

    @Test
    fun `una foto mas grande que la hoja no deja copias`() {
        assertTrue(IdPhotoSheet.sheetLayout(IdSize(150.0, 150.0)).cells.isEmpty())
    }

    @Test
    fun `el JPG con cabecera JFIF cambia su resolucion a 300 ppp`() {
        val jfif =
            byteArrayOf(
                0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 16, 0x4A, 0x46, 0x49, 0x46,
                0, 1, 1, 0, 0, 1, 0, 1, 0, 0, 9, 9,
            )
        val out = JpegDpi.withDpi(jfif)
        assertEquals(jfif.size, out.size)
        assertEquals(1, out[13].toInt())
        assertEquals(300, ((out[14].toInt() and 0xFF) shl 8) or (out[15].toInt() and 0xFF))
        assertEquals(300, ((out[16].toInt() and 0xFF) shl 8) or (out[17].toInt() and 0xFF))
        // El resto no se toca.
        assertArrayEquals(jfif.copyOfRange(18, jfif.size), out.copyOfRange(18, out.size))
    }

    @Test
    fun `el JPG sin JFIF recibe la cabecera con la resolucion`() {
        val bare = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDB.toByte(), 0, 4, 1, 2)
        val out = JpegDpi.withDpi(bare)
        assertEquals(bare.size + 18, out.size)
        assertEquals(0xE0, out[3].toInt() and 0xFF)
        assertEquals(1, out[13].toInt())
        assertEquals(300, ((out[14].toInt() and 0xFF) shl 8) or (out[15].toInt() and 0xFF))
        assertArrayEquals(bare.copyOfRange(2, bare.size), out.copyOfRange(20, out.size))
    }

    @Test
    fun `algo que no es JPG se rechaza`() {
        assertThrows(IllegalArgumentException::class.java) { JpegDpi.withDpi(byteArrayOf(1, 2, 3, 4, 5)) }
    }
}
