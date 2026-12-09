package com.docsmart.features.utilities.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReadabilityTest {
    @Test
    fun `silabas en espanol`() {
        assertEquals(2, ReadabilityTool.syllablesEs("casa"))
        assertEquals(2, ReadabilityTool.syllablesEs("leer"))
        assertEquals(2, ReadabilityTool.syllablesEs("día"))
        assertEquals(2, ReadabilityTool.syllablesEs("agua"))
        assertEquals(2, ReadabilityTool.syllablesEs("ciudad"))
        assertEquals(1, ReadabilityTool.syllablesEs("muy"))
        assertEquals(1, ReadabilityTool.syllablesEs("y"))
        assertEquals(1, ReadabilityTool.syllablesEs("123"))
    }

    @Test
    fun `silabas en ingles`() {
        assertEquals(1, ReadabilityTool.syllablesEn("make"))
        assertEquals(2, ReadabilityTool.syllablesEn("table"))
        assertEquals(1, ReadabilityTool.syllablesEn("the"))
        assertEquals(1, ReadabilityTool.syllablesEn(""))
    }

    @Test
    fun `texto sencillo en espanol sale muy facil`() {
        val result = ReadabilityTool.readability("La casa es azul. ".repeat(6), "es")
        assertNotNull(result)
        // 24 palabras, 6 oraciones, 1,5 silabas por palabra: 206,84 - 90 - 25,5 = 91,3
        assertEquals(91, result!!.score)
        assertEquals(ReadingLevel.VERY_EASY, result.level)
        assertEquals("Fernández Huerta", result.formula)
    }

    @Test
    fun `el puntaje se limita a 100`() {
        val result = ReadabilityTool.readability("The cat sat on the mat. ".repeat(4), "en")
        assertEquals(100, result!!.score)
        assertEquals("Flesch", result.formula)
    }

    @Test
    fun `con pocas palabras o sin formula no hay resultado`() {
        assertNull(ReadabilityTool.readability("Hola mundo.", "es"))
        assertNull(ReadabilityTool.readability("La casa es azul. ".repeat(6), "ja"))
        assertTrue(ReadabilityTool.hasFormula("de"))
        assertFalse(ReadabilityTool.hasFormula("ru"))
    }

    @Test
    fun `los enlaces no cuentan como palabras del texto`() {
        val base = "La casa es azul. ".repeat(5) // 20 palabras
        assertNotNull(ReadabilityTool.readability(base, "es"))
        assertNull(ReadabilityTool.readability("https://a.com/b/c " + "La casa es azul. ".repeat(4) + "Es.", "es"))
    }

    @Test
    fun `niveles por puntaje`() {
        assertEquals(ReadingLevel.VERY_EASY, ReadabilityTool.levelOf(90))
        assertEquals(ReadingLevel.EASY, ReadabilityTool.levelOf(89))
        assertEquals(ReadingLevel.FAIRLY_EASY, ReadabilityTool.levelOf(70))
        assertEquals(ReadingLevel.STANDARD, ReadabilityTool.levelOf(60))
        assertEquals(ReadingLevel.FAIRLY_HARD, ReadabilityTool.levelOf(50))
        assertEquals(ReadingLevel.HARD, ReadabilityTool.levelOf(30))
        assertEquals(ReadingLevel.VERY_HARD, ReadabilityTool.levelOf(29))
    }
}
