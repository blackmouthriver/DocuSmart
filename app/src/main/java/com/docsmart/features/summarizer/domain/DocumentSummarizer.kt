package com.docsmart.features.summarizer.domain

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln

/** Largo del resumen: fraccion de las oraciones y minimo y maximo de oraciones. */
enum class SummaryLength(val fraction: Double, val min: Int, val max: Int) {
    SHORT(fraction = 0.06, min = 3, max = 7),
    MEDIUM(fraction = 0.12, min = 5, max = 15),
    LONG(fraction = 0.22, min = 8, max = 30),
}

/** `indices`: posicion de cada oracion elegida entre todas; `keywords`: terminos mas representativos. */
data class SummaryResult(
    val sentences: List<String>,
    val total: Int,
    val language: String,
    val indices: List<Int>,
    val keywords: List<String>,
)

/**
 * Resumen automatico 100 % en el telefono (paridad con `summarize.ts` de la web): extractivo, no generativo.
 * Elige las oraciones del propio documento cuyas palabras significativas son mas frecuentes (variante de Luhn),
 * suma la centralidad tipo TextRank (las que mas se parecen al resto), da un poco de peso a las primeras y salta
 * las casi repetidas. Las devuelve en su orden original. Detecta el idioma y descarta las palabras vacias de los
 * idiomas de la app; en chino y japones, que no separan palabras con espacios, cuenta pares de caracteres.
 */
object DocumentSummarizer {
    private const val MIN_WORD_LENGTH = 3
    private const val MIN_WORD_LENGTH_KO = 2
    private const val MAX_TEXTRANK = 1500
    private const val NEAR_DUPLICATE = 0.7
    private const val KEYWORD_COUNT = 8
    private const val TEXTRANK_ITERATIONS = 30
    private const val DAMPING = 0.85
    private const val W_LUHN = 0.55
    private const val W_RANK = 0.35
    private const val W_LUHN_ONLY = 0.9
    private const val W_LEAD = 0.1
    private const val LEAD_FRACTION = 0.1
    private const val FLOOR_RATIO = 0.5

    private val WORDS = Regex("\\p{L}+")
    private val CJK_RUN = Regex("[\\p{IsHan}\u3040-\u30ff]+")

    /** Palabras que cuentan para puntuar una oracion. */
    fun significantTerms(
        sentence: String,
        language: String,
    ): List<String> {
        val lower = sentence.lowercase()
        if (isCjk(language)) {
            return CJK_RUN.findAll(lower).flatMap { run -> run.value.windowed(2, 1).asSequence() }.toList()
        }
        val stop = SummaryStopwords.forLanguage(language).ifEmpty { SummaryStopwords.forLanguage("en") }
        val minLength = if (language == "ko") MIN_WORD_LENGTH_KO else MIN_WORD_LENGTH
        return WORDS.findAll(lower).map { it.value }.filter { it.length >= minLength && it !in stop }.toList()
    }

    /** Palabras clave: los terminos significativos mas frecuentes que aparecen en varias oraciones. */
    fun keywords(
        tokenized: List<List<String>>,
        count: Int = KEYWORD_COUNT,
    ): List<String> {
        val frequency = HashMap<String, Int>()
        val spread = HashMap<String, Int>()
        for (terms in tokenized) {
            for (t in terms) frequency[t] = (frequency[t] ?: 0) + 1
            for (t in terms.toSet()) spread[t] = (spread[t] ?: 0) + 1
        }

        fun weight(term: String) = frequency.getValue(term) * ln(1.0 + spread.getValue(term))
        return frequency.keys
            .filter { (spread[it] ?: 0) >= 2 }
            .sortedWith(compareByDescending<String> { weight(it) }.thenBy { it })
            .take(count)
    }

    /** Parecido entre dos oraciones (Jaccard de sus palabras significativas): 1 = mismas palabras. */
    fun similarity(
        a: Set<String>,
        b: Set<String>,
    ): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        val shared = a.count { it in b }
        return shared.toDouble() / (a.size + b.size - shared)
    }

    /** Centralidad de cada oracion (TextRank): cuanto se parece al resto, propagado como en PageRank. */
    fun centrality(sets: List<Set<String>>): DoubleArray {
        val n = sets.size
        val weights = Array(n) { HashMap<Int, Double>() }
        val totals = DoubleArray(n)
        for (i in 0 until n) {
            if (sets[i].isEmpty()) continue
            for (j in i + 1 until n) {
                val w = if (sets[j].isEmpty()) 0.0 else similarity(sets[i], sets[j])
                if (w > 0) {
                    weights[i][j] = w
                    weights[j][i] = w
                    totals[i] += w
                    totals[j] += w
                }
            }
        }
        var rank = DoubleArray(n) { 1.0 }
        repeat(TEXTRANK_ITERATIONS) {
            val next = DoubleArray(n) { 1 - DAMPING }
            for (i in 0 until n) {
                for ((j, w) in weights[i]) if (totals[j] > 0) next[i] += DAMPING * w * rank[j] / totals[j]
            }
            rank = next
        }
        return rank
    }

    /**
     * Resumen del texto: por defecto entre 5 y 15 oraciones (12 % del total), en su orden original. Si el documento
     * ya es corto, lo devuelve completo: no tiene sentido resumir 3 oraciones.
     */
    fun summarize(
        text: String,
        length: SummaryLength = SummaryLength.MEDIUM,
        language: String? = null,
    ): SummaryResult {
        val lang = language ?: LanguageDetector.detect(text)
        val sentences = TextPreparation.splitSentences(text, lang)
        val upper = minOf(length.max, sentences.size)
        val lower = minOf(length.min, upper)
        val target = minOf(upper, maxOf(lower, floor(sentences.size * length.fraction).toInt()))
        val tokenized = sentences.map { significantTerms(it, lang) }
        val keywords = keywords(tokenized)
        if (sentences.isEmpty() || sentences.size <= target) {
            return SummaryResult(sentences, sentences.size, lang, sentences.indices.toList(), keywords)
        }
        val sets = tokenized.map { it.toSet() }
        val scores = scoreSentences(tokenized, sets)
        val chosen = pick(scores, sets, target).sorted()
        return SummaryResult(chosen.map { sentences[it] }, sentences.size, lang, chosen, keywords)
    }

    /** Puntaje: frecuencia (Luhn) + centralidad (TextRank) + un poco de peso a las primeras oraciones. */
    private fun scoreSentences(
        tokenized: List<List<String>>,
        sets: List<Set<String>>,
    ): DoubleArray {
        val frequency = HashMap<String, Int>()
        for (terms in tokenized) for (t in terms) frequency[t] = (frequency[t] ?: 0) + 1
        val luhn =
            DoubleArray(tokenized.size) { i ->
                val terms = tokenized[i]
                if (terms.isEmpty()) 0.0 else terms.sumOf { (frequency[it] ?: 0).toDouble() } / terms.size
            }
        val ranks = if (tokenized.size <= MAX_TEXTRANK) centrality(sets) else null
        val maxLuhn = (luhn.maxOrNull() ?: 0.0).takeIf { it > 0 } ?: 1.0
        val maxRank = ranks?.maxOrNull()?.takeIf { it > 0 } ?: 1.0
        val lead = maxOf(1, ceil(tokenized.size * LEAD_FRACTION).toInt())
        return DoubleArray(tokenized.size) { i ->
            val frequencyPart = luhn[i] / maxLuhn
            val base =
                if (ranks == null) {
                    W_LUHN_ONLY * frequencyPart
                } else {
                    W_LUHN * frequencyPart + W_RANK * (ranks[i] / maxRank)
                }
            val leadBonus = if (i < lead) W_LEAD * (1 - i.toDouble() / lead) else 0.0
            base + leadBonus
        }
    }

    /** Las mejores `target` oraciones, saltando las casi iguales a otra ya elegida. */
    private fun pick(
        scores: DoubleArray,
        sets: List<Set<String>>,
        target: Int,
    ): List<Int> {
        val ranked = scores.indices.sortedWith(compareByDescending<Int> { scores[it] }.thenBy { it })
        val chosen = ArrayList<Int>()
        // Solo entre las oraciones bien puntuadas: saltar repetidas nunca debe colar algo fuera de tema.
        val floor = scores[ranked.first()] * FLOOR_RATIO
        for (i in ranked) {
            if (chosen.size >= target || scores[i] < floor) break
            if (chosen.none { similarity(sets[i], sets[it]) >= NEAR_DUPLICATE }) chosen.add(i)
        }
        // Si quitar casi duplicados dejo muy pocas oraciones, se completa con las siguientes.
        for (i in ranked) {
            if (chosen.size >= target) break
            if (i !in chosen) chosen.add(i)
        }
        return chosen
    }
}
