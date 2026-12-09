package com.docsmart.features.utilities.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PassphraseTest {
    private val list = listOf("alfa", "beta", "gamma")

    @Test
    fun `junta las palabras con el separador y pone la primera letra en mayuscula`() {
        val options = PassphraseOptions(words = 3, separator = ".", capitalize = true, number = false)
        var step = 0
        val phrase = Passphrase.generate(options, list, nextInt = { step++ % 3 })
        assertEquals("Alfa.Beta.Gamma", phrase)
    }

    @Test
    fun `sin mayusculas ni cifra deja las palabras tal cual`() {
        val options = PassphraseOptions(words = 3, separator = "-", capitalize = false, number = false)
        assertEquals("alfa-alfa-alfa", Passphrase.generate(options, list, nextInt = { 0 }))
    }

    @Test
    fun `la cifra se pega a una sola palabra`() {
        val options = PassphraseOptions(words = 3, separator = "-", capitalize = false, number = true)
        // Las 3 palabras salen con 0; luego la posición (1) y la cifra (7).
        val values = ArrayDeque(listOf(0, 0, 0, 1, 7))
        val phrase = Passphrase.generate(options, list, nextInt = { values.removeFirst() })
        assertEquals("alfa-alfa7-alfa", phrase)
    }

    @Test
    fun `la cantidad de palabras se limita entre 3 y 12`() {
        assertEquals(3, Passphrase.clampWords(0))
        assertEquals(12, Passphrase.clampWords(99))
        val many = PassphraseOptions(words = 50, separator = " ", capitalize = false, number = false)
        assertEquals(12, Passphrase.generate(many, list, nextInt = { 0 }).split(" ").size)
    }

    @Test
    fun `una lista vacia no genera nada`() {
        assertEquals("", Passphrase.generate(PassphraseOptions(), emptyList()))
        assertEquals(0, Passphrase.entropyBits(PassphraseOptions(), 0))
    }

    @Test
    fun `entropia suma palabras cifra y posicion`() {
        val plain = PassphraseOptions(words = 4, number = false)
        assertEquals(40, Passphrase.entropyBits(plain, 1024))
        // 40 + log2(10) + log2(4) = 45,3
        assertEquals(45, Passphrase.entropyBits(plain.copy(number = true), 1024))
    }

    @Test
    fun `las listas son validas y sin repetidos`() {
        listOf(PassphraseWords.SPANISH, PassphraseWords.ENGLISH).forEach { words ->
            assertTrue(words.size > 1000)
            assertEquals(words.size, words.toSet().size)
            val valid = Regex("[a-z]{3,9}")
            assertTrue(words.all { it.matches(valid) }, words.firstOrNull { !it.matches(valid) })
        }
    }

    @Test
    fun `espanol para es ca y eu e ingles para el resto`() {
        listOf("es", "ca", "eu").forEach { assertTrue(PassphraseWords.forLanguage(it) === PassphraseWords.SPANISH) }
        listOf("en", "fr", "ja").forEach { assertTrue(PassphraseWords.forLanguage(it) === PassphraseWords.ENGLISH) }
    }

    @Test
    fun `con la lista real la frase tiene el largo pedido`() {
        val options = PassphraseOptions(words = 6, separator = "-", capitalize = true, number = false)
        val phrase = Passphrase.generate(options, PassphraseWords.SPANISH)
        assertEquals(6, phrase.split("-").size)
        assertTrue(phrase.split("-").all { it.first().isUpperCase() })
    }
}
