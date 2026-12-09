package com.docsmart.features.utilities.domain

import java.util.Locale
import kotlin.math.roundToInt

enum class ReadingLevel { VERY_EASY, EASY, FAIRLY_EASY, STANDARD, FAIRLY_HARD, HARD, VERY_HARD }

/** [score]: 0 = muy difícil, 100 = muy fácil. [formula] es el nombre de la fórmula usada para el idioma. */
data class Readability(
    val score: Int,
    val level: ReadingLevel,
    val formula: String,
)

/** Nivel de lectura por idioma (paridad con `readability` de `text/core/stats.ts` de la web). */
object ReadabilityTool {
    /** Con menos palabras el puntaje no dice mucho. */
    const val MIN_WORDS = 20

    private const val MAX_SCORE = 100.0
    private const val MIN_SYLLABLES = 1
    private val STRONG = "aeoáéíóúàèìòùâêîôû".toSet()
    private val VOWELS = "aeiouáéíóúüàèìòùâêîôûëïöäy".toSet()
    private val ENGLISH_ENDING = Regex("(?:[^laeiouy]es|[^laeiouy]ed|[^laeiouy]e)$")
    private val ENGLISH_VOWELS = Regex("[aeiouy]+")
    private val GROUP_VOWELS = Regex("[aeiouyäöüáéíóúàèìòù]+")
    private val NON_LETTER = Regex("[^\\p{L}]")
    private val NON_ASCII_LETTER = Regex("[^a-z]")

    private class Formula(
        val name: String,
        val syllables: (String) -> Int,
        /** `asl`: palabras por oración; `asw`: sílabas por palabra. */
        val score: (asl: Double, asw: Double) -> Double,
    )

    private val FORMULAS: Map<String, Formula> =
        run {
            val huerta = Formula("Fernández Huerta", ::syllablesEs) { asl, asw -> 206.84 - 60 * asw - 102 / asl }
            mapOf(
                "es" to huerta,
                "ca" to huerta,
                "en" to Formula("Flesch", ::syllablesEn) { asl, asw -> 206.835 - 1.015 * asl - 84.6 * asw },
                "pt" to Formula("Flesch (Martins)", ::syllablesEs) { asl, asw -> 248.835 - 1.015 * asl - 84.6 * asw },
                "fr" to Formula("Kandel-Moles", ::syllablesGroups) { asl, asw -> 207 - 1.015 * asl - 73.6 * asw },
                "it" to Formula("Flesch-Vacca", ::syllablesEs) { asl, asw -> 217 - 1.3 * asl - 60 * asw },
                "de" to Formula("Amstad", ::syllablesGroups) { asl, asw -> 180 - asl - 58.5 * asw },
            )
        }

    fun hasFormula(language: String): Boolean = language in FORMULAS

    /**
     * Sílabas de una palabra en español (y aproximadas en las demás lenguas romances): cada grupo de vocales es una
     * sílaba, salvo dos vocales fuertes seguidas (hiato: "le-er"). La "y" cuenta como vocal solo al final de la
     * palabra y si no hay otra vocal antes ("y", "muy" = 1).
     */
    fun syllablesEs(word: String): Int {
        val w = word.lowercase().replace(NON_LETTER, "")
        var count = 0
        var prev = ' '
        for ((i, c) in w.withIndex()) {
            val vowel = if (c != 'y') c in VOWELS else i == w.lastIndex && prev !in VOWELS
            if (!vowel) {
                prev = c
                continue
            }
            val prevVowel = prev != ' ' && prev != 'y' && prev in VOWELS
            if (!prevVowel || (c in STRONG && prev in STRONG)) count++
            prev = c
        }
        return maxOf(MIN_SYLLABLES, count)
    }

    /** Sílabas en inglés (heurística habitual): grupos de vocales, sin la "e" muda final. */
    fun syllablesEn(word: String): Int {
        var w = word.lowercase().replace(NON_ASCII_LETTER, "")
        if (w.isEmpty()) return MIN_SYLLABLES
        if (w.length > 3) {
            w = ENGLISH_ENDING.replace(w) { it.value.substring(0, 1) }.removePrefix("y")
        }
        return maxOf(MIN_SYLLABLES, ENGLISH_VOWELS.findAll(w).count())
    }

    /** Germánicas (alemán) y francés: grupos de vocales. */
    fun syllablesGroups(word: String): Int = maxOf(MIN_SYLLABLES, GROUP_VOWELS.findAll(word.lowercase()).count())

    fun levelOf(score: Int): ReadingLevel =
        when {
            score >= 90 -> ReadingLevel.VERY_EASY
            score >= 80 -> ReadingLevel.EASY
            score >= 70 -> ReadingLevel.FAIRLY_EASY
            score >= 60 -> ReadingLevel.STANDARD
            score >= 50 -> ReadingLevel.FAIRLY_HARD
            score >= 30 -> ReadingLevel.HARD
            else -> ReadingLevel.VERY_HARD
        }

    /** Nivel de lectura del texto, o nulo si el idioma no tiene fórmula o el texto es muy corto. */
    fun readability(
        text: String,
        language: String,
    ): Readability? {
        val formula = FORMULAS[language]
        val locale = Locale.forLanguageTag(language)
        val words =
            TextCounter.wordsOf(LinkDetector.replace(text, " "), locale).filter { w -> w.any { it.isLetter() } }
        if (formula == null || words.size < MIN_WORDS) return null
        val sentences = maxOf(1, TextCounter.sentenceCount(text, locale))
        val syllables = words.sumOf { formula.syllables(it) }
        val raw = formula.score(words.size.toDouble() / sentences, syllables.toDouble() / words.size)
        val score = raw.coerceIn(0.0, MAX_SCORE).roundToInt()
        return Readability(score, levelOf(score), formula.name)
    }
}
