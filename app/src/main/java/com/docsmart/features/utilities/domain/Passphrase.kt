package com.docsmart.features.utilities.domain

import java.security.SecureRandom
import kotlin.math.log2
import kotlin.math.roundToInt

data class PassphraseOptions(
    val words: Int = Passphrase.DEFAULT_WORDS,
    val separator: String = "-",
    val capitalize: Boolean = true,
    /** Una cifra pegada a una palabra al azar. */
    val number: Boolean = true,
)

/** Frase de palabras al azar (como Bitwarden y 1Password): más fácil de recordar y de escribir que símbolos. */
object Passphrase {
    const val MIN_WORDS = 3
    const val MAX_WORDS = 12
    const val DEFAULT_WORDS = 6
    val SEPARATORS = listOf("-", ".", "_", " ", ",")

    private const val DIGIT_COUNT = 10
    private val secureRandom = SecureRandom()

    fun clampWords(words: Int): Int = words.coerceIn(MIN_WORDS, MAX_WORDS)

    /** `nextInt(bound)` devuelve un entero uniforme en `[0, bound)`; se inyecta para poder probarlo. */
    fun generate(
        options: PassphraseOptions,
        list: List<String>,
        nextInt: (Int) -> Int = secureRandom::nextInt,
    ): String {
        if (list.isEmpty()) return ""
        val words = MutableList(clampWords(options.words)) { list[nextInt(list.size)] }
        if (options.capitalize) {
            words.indices.forEach { words[it] = words[it].replaceFirstChar { c -> c.uppercaseChar() } }
        }
        if (options.number) {
            val at = nextInt(words.size)
            words[at] = words[at] + nextInt(DIGIT_COUNT)
        }
        return words.joinToString(options.separator)
    }

    /** Entropía: palabras por log2(tamaño de la lista), más la cifra y su posición. */
    fun entropyBits(
        options: PassphraseOptions,
        listSize: Int,
    ): Int {
        if (listSize <= 0) return 0
        val n = clampWords(options.words)
        val extra = if (options.number) log2(DIGIT_COUNT.toDouble()) + log2(n.toDouble()) else 0.0
        return (n * log2(listSize.toDouble()) + extra).roundToInt()
    }
}
