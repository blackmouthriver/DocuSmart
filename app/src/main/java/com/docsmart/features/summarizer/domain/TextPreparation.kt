package com.docsmart.features.summarizer.domain

import kotlin.math.ceil

internal fun isCjk(language: String) = language == "zh" || language == "ja"

/** Idioma de un texto: por la escritura (chino, japones, coreano, ruso) o, si es latino, por sus palabras vacias. */
object LanguageDetector {
    private const val LANGUAGE_SAMPLE = 4000
    private const val SCRIPT_THRESHOLD = 0.3
    private const val KANA_THRESHOLD = 0.05
    private val LATIN_LANGUAGES = listOf("es", "en", "pt", "fr", "it", "de", "ca", "eu")
    private val WORDS = Regex("\\p{L}+")

    /** Idioma del texto: por la escritura (chino, japones, coreano, ruso) o, si es latino, por sus palabras vacias. */
    fun detect(text: String): String {
        val sample = text.take(LANGUAGE_SAMPLE)
        val letters = maxOf(1, sample.count { it.isLetter() })

        fun share(test: (Char) -> Boolean) = sample.count(test).toDouble() / letters

        fun script(block: Character.UnicodeScript): Boolean {
            val inScript = share { Character.UnicodeScript.of(it.code) == block }
            return inScript > SCRIPT_THRESHOLD
        }

        return when {
            share { it in '\u3040'..'\u30ff' } > KANA_THRESHOLD -> "ja"
            script(Character.UnicodeScript.HAN) -> "zh"
            script(Character.UnicodeScript.HANGUL) -> "ko"
            script(Character.UnicodeScript.CYRILLIC) -> "ru"
            else -> detectLatin(sample)
        }
    }

    private fun detectLatin(sample: String): String {
        val tokens = WORDS.findAll(sample.lowercase()).map { it.value }.toList()
        var best = "en"
        var bestHits = 0
        for (language in LATIN_LANGUAGES) {
            val stop = SummaryStopwords.forLanguage(language)
            val hits = tokens.count { it in stop }
            if (hits > bestHits) {
                best = language
                bestHits = hits
            }
        }
        return best
    }
}

/** Prepara el texto de un documento (une palabras cortadas, quita encabezados repetidos) y lo corta en oraciones. */
object TextPreparation {
    private const val MIN_SENTENCE_LENGTH = 15
    private const val MIN_SENTENCE_LENGTH_CJK = 6

    /** Separador de parrafo de Unicode: marca un corte de oracion seguro entre lineas. */
    internal const val HARD_BREAK = '\u2029'

    private val WHITESPACE = Regex("\\s+")
    private val LINE_BREAK = Regex("\r?\n")
    private val HYPHEN_BREAK = Regex("(\\p{L})[-\u2010\u00ad][ \\t]*\\r?\\n[ \\t]*(?=\\p{Ll})")
    private val BULLET =
        Regex(
            "^\\s*(?:[-•▪◦·*–—➢►✓✔]|" +
                "\\d{1,3}[.)]|[a-z][)])\\s+",
        )
    private val ENDS_SENTENCE = Regex("[.!?\u2026:;\u3002\uff01\uff1f][\"'\u00bb\u201d)]*$")
    private val SENTENCE_SPLIT =
        Regex("(?<=[.!?\u2026])\\s+(?=[\"'\u00ab\u201c\u00bf\u00a1(\\p{Lu}\\d])|(?<=[\u3002\uff01\uff1f])")
    private val ABBREVIATION =
        Regex(
            "(?:^|\\s)(?:sr|sra|srta|dr|dra|lic|ing|prof|arq|av|art|n\u00fam|nro|p\u00e1g|p\u00e1gs|cap|vol|" +
                "ej|aprox|tel|c\u00eda|ltda|mr|mrs|ms|st|vs|fig|inc|jr|e\\.g|i\\.e|p\\. ej|z\\.b|bzw|usw|ggf|ca|" +
                "mme|mlle)\\.$",
            RegexOption.IGNORE_CASE,
        )
    private val INITIAL = Regex("(?:^|\\s)\\p{Lu}\\.$")
    private val PAGE_NUMBER =
        Regex(
            "^[-\u2013\u2014\\s]*(?:(?:p[\u00e1a]g(?:ina)?|page|seite|pagina|p\\.)\\s*)?\\d{1,4}" +
                "(?:\\s*(?:de|of|von|di|/)\\s*\\d{1,4})?[-\u2013\u2014\\s]*$",
            RegexOption.IGNORE_CASE,
        )
    private val DIGITS = Regex("\\d+")
    private const val EDGE_LINES = 3
    private const val SHORT_LINE = 50

    /**
     * Prepara el texto por lineas antes de cortarlo en oraciones: une las palabras cortadas con guion al final de
     * la linea, cada vineta o linea de lista es su propia oracion y un titulo suelto sin punto tambien se cierra.
     */
    internal fun prepareLines(text: String): String {
        val lines = HYPHEN_BREAK.replace(text, "\$1").split(LINE_BREAK)
        return lines
            .mapIndexed { index, line ->
                val t = line.trim()
                if (t.isEmpty()) {
                    ""
                } else {
                    val bullet = BULLET.containsMatchIn(t)
                    val next = lines.getOrNull(index + 1)?.trim().orEmpty()
                    val closes = bullet || next.isEmpty() || BULLET.containsMatchIn(next)
                    val body = if (bullet) BULLET.replaceFirst(t, "") else t
                    if (closes) (if (ENDS_SENTENCE.containsMatchIn(body)) body else "$body.") + HARD_BREAK else body
                }
            }.joinToString("\n")
    }

    /** Une las paginas de un PDF sin lo que se repite en cada una: encabezados, pies y numeros de pagina. */
    fun joinPages(pages: List<String>): String {
        val split = pages.map { it.split(LINE_BREAK) }
        val counts = HashMap<String, Int>()
        for (lines in split) {
            for (key in edgeIndices(lines).map { pageKey(lines[it]) }.toSet()) counts[key] = (counts[key] ?: 0) + 1
        }
        val threshold = maxOf(2, ceil(pages.size / 2.0).toInt())
        return split.joinToString("\n\n") { lines ->
            val edge = edgeIndices(lines)
            lines
                .filterIndexed { i, l ->
                    i !in edge ||
                        (!PAGE_NUMBER.matches(l) && (pages.size < 2 || (counts[pageKey(l)] ?: 0) < threshold))
                }.joinToString("\n")
        }
    }

    /** Las lineas cortas se comparan sin sus numeros ("Pagina 3" = "Pagina 4"); las largas, enteras. */
    private fun pageKey(line: String): String {
        val k = line.trim().lowercase().replace(WHITESPACE, " ")
        return if (k.length <= SHORT_LINE) k.replace(DIGITS, "#") else k
    }

    /** En una pagina corta solo cuentan la primera y la ultima linea (el cuerpo no es "borde"). */
    private fun edgeIndices(lines: List<String>): Set<Int> {
        val filled = lines.indices.filter { lines[it].isNotBlank() }
        val n = maxOf(1, minOf(EDGE_LINES, filled.size / 4))
        return (filled.take(n) + filled.takeLast(n)).toSet()
    }

    /** Oraciones del texto: corta tras . ! ? (seguido de mayuscula, cifra o comilla) y tras signos CJK. */
    fun splitSentences(
        text: String,
        language: String = "es",
    ): List<String> {
        val min = if (isCjk(language)) MIN_SENTENCE_LENGTH_CJK else MIN_SENTENCE_LENGTH
        val parts =
            prepareLines(text)
                .split(HARD_BREAK)
                .flatMap { chunk -> SENTENCE_SPLIT.split(chunk.replace(WHITESPACE, " ")) }
        // Una abreviatura o una inicial ("J. Garcia") no termina la oracion: se une con lo que sigue.
        val joined = ArrayList<String>()
        for (part in parts) {
            val last = joined.lastOrNull()
            if (last != null && (ABBREVIATION.containsMatchIn(last) || INITIAL.containsMatchIn(last))) {
                joined[joined.lastIndex] = "$last $part"
            } else {
                joined.add(part)
            }
        }
        return joined.map { it.trim() }.filter { it.length >= min }
    }
}
