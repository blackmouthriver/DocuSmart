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
}
