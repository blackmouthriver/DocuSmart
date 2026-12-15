package com.docsmart.features.imagetools.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class OcrTextTest {
    @Test
    fun `une las lineas de un parrafo con un espacio`() {
        assertEquals("Hola mundo cruel", OcrText.paragraph("Hola\nmundo\n  cruel ", joinLines = true))
    }

    @Test
    fun `sin unir respeta los saltos de linea y quita lineas vacias`() {
        assertEquals("Hola\nmundo", OcrText.paragraph("Hola\n\n  mundo  \n", joinLines = false))
    }

    @Test
    fun `vuelve a pegar la palabra cortada con guion`() {
        assertEquals("la información útil", OcrText.paragraph("la informa-\nción útil", joinLines = true))
    }

    @Test
    fun `un guion seguido de mayuscula se conserva sin espacio`() {
        assertEquals("Ana-María llegó", OcrText.paragraph("Ana-\nMaría llegó", joinLines = true))
    }

    @Test
    fun `un guion suelto o de lista no pega lineas`() {
        assertEquals("- uno - dos", OcrText.paragraph("-\nuno\n- dos", joinLines = true))
        assertEquals("a - b", OcrText.paragraph("a -\nb", joinLines = true))
    }

    @Test
    fun `une las imagenes con una linea en blanco y omite las vacias`() {
        val pages = listOf(listOf("Uno\ndos", "Tres"), emptyList(), listOf("  "), listOf("Cuatro"))
        assertEquals("Uno dos\n\nTres\n\nCuatro", OcrText.render(pages, joinLines = true))
        assertEquals("", OcrText.render(listOf(emptyList()), joinLines = true))
    }

    @Test
    fun `en chino y japones las lineas de un parrafo se unen sin espacio`() {
        assertEquals("你好世界", OcrText.paragraph("你好\n世界", joinLines = true, spacedWords = false))
        assertEquals("日本語のテキスト", OcrText.paragraph("日本語の\nテキスト", joinLines = true, spacedWords = false))
    }

    @Test
    fun `render usa el espaciado del idioma elegido`() {
        val pages = listOf(listOf("你好\n世界"))
        assertEquals("你好世界", OcrText.render(pages, joinLines = true, spacedWords = false))
        assertEquals("你好 世界", OcrText.render(pages, joinLines = true))
    }

    @Test
    fun `solo chino y japones escriben sin espacios y el latino no instala modelo`() {
        val noSpaces = OcrScript.entries.filterNot { it.spacedWords }
        assertEquals(listOf(OcrScript.CHINESE, OcrScript.JAPANESE), noSpaces)
        assertEquals(false, OcrScript.LATIN.needsModuleInstall)
        assertEquals(OcrScript.entries.size - 1, OcrScript.entries.count { it.needsModuleInstall })
    }
}
