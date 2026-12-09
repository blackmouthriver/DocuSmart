package com.docsmart.features.summarizer.domain

import com.docsmart.features.summarizer.data.DocumentTextReader
import com.docsmart.features.summarizer.presentation.SummaryFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DocumentSummarizerTest {
    private val spanish =
        """
        La energía solar es una fuente de energía renovable que aprovecha la luz del sol.
        Los paneles solares convierten la luz del sol en electricidad para los hogares.
        Esta energía solar no produce emisiones durante su funcionamiento diario.
        El costo de los paneles solares ha bajado mucho durante la última década.
        Muchas familias instalan paneles solares para ahorrar en la factura de electricidad.
        La energía eólica también es una fuente renovable muy importante en el mundo.
        Los molinos de viento transforman la fuerza del aire en energía eléctrica.
        Algunos países producen más energía solar que energía de carbón cada año.
        El almacenamiento en baterías permite usar la energía solar durante la noche.
        La ciudad organizó un festival de cine con películas de diferentes países.
        El festival atrajo a miles de visitantes durante el fin de semana pasado.
        Las baterías modernas guardan la electricidad de los paneles solares sin perder mucho.
        """.trimIndent()

    @Test
    fun `detecta el idioma por la escritura y por las palabras vacias`() {
        val english = "The cat and the dog went to the park with their friends."
        val french = "Le chat et le chien sont dans la maison avec les enfants."
        assertEquals("es", LanguageDetector.detect(spanish))
        assertEquals("en", LanguageDetector.detect(english))
        assertEquals("ru", LanguageDetector.detect("Это очень длинное предложение на русском языке."))
        assertEquals("ko", LanguageDetector.detect("이것은 한국어로 쓴 아주 긴 문장입니다."))
        assertEquals("ja", LanguageDetector.detect("これは日本語で書かれたとても長い文章です。"))
        assertEquals("zh", LanguageDetector.detect("这是一个用中文写的非常长的句子。"))
        assertEquals("fr", LanguageDetector.detect(french))
    }

    @Test
    fun `una abreviatura o una inicial no corta la oracion`() {
        val abbreviated = "El Sr. Pérez llegó tarde a la reunión. Luego se fue a casa temprano."
        val sentences = TextPreparation.splitSentences(abbreviated)
        assertEquals(2, sentences.size)
        assertTrue(sentences[0].startsWith("El Sr. Pérez"))
        val withInitial = "Hablé con J. García sobre el proyecto nuevo. Todo salió bien al final."
        val initial = TextPreparation.splitSentences(withInitial)
        assertEquals(2, initial.size)
    }

    @Test
    fun `cada vineta es una oracion y se pegan las palabras cortadas`() {
        val text =
            "Lista de tareas pendientes\n- comprar leche fresca hoy\n- llamar al medico del barrio\n\n" +
                "La infor-\nmación llegó completa ayer."
        val sentences = TextPreparation.splitSentences(text)
        assertTrue(sentences.contains("comprar leche fresca hoy."), sentences.toString())
        assertTrue(sentences.contains("llamar al medico del barrio."))
        assertTrue(sentences.any { it.contains("información llegó") })
    }

    @Test
    fun `quita encabezados pies y numeros de pagina repetidos`() {
        val pages =
            (1..4).map { n ->
                "Informe anual 2026\nContenido real de la página número $n con bastante texto.\n" +
                    "Segunda línea útil $n.\nPágina $n de 4"
            }
        val joined = TextPreparation.joinPages(pages)
        assertFalse(joined.contains("Informe anual"), joined)
        assertFalse(joined.contains("Página 3 de 4"))
        assertTrue(joined.contains("Contenido real de la página número 3"))
    }

    @Test
    fun `un documento de una sola pagina no pierde su primera ni ultima linea`() {
        val joined = TextPreparation.joinPages(listOf("Título del documento\nCuerpo del texto aquí.\nCierre final."))
        assertTrue(joined.contains("Título del documento"))
        assertTrue(joined.contains("Cierre final."))
    }

    @Test
    fun `un documento corto se devuelve completo`() {
        val short = "Esta es la primera oración del texto. Esta es la segunda oración del texto. Y una tercera más."
        val result = DocumentSummarizer.summarize(short)
        assertEquals(3, result.total)
        assertEquals(3, result.sentences.size)
    }

    @Test
    fun `resume en el orden original con el largo pedido`() {
        val medium = DocumentSummarizer.summarize(spanish, SummaryLength.MEDIUM)
        assertEquals(12, medium.total)
        assertEquals(5, medium.sentences.size)
        assertEquals(medium.indices.sorted(), medium.indices)
        assertEquals(medium.indices.size, medium.indices.toSet().size)
        val short = DocumentSummarizer.summarize(spanish, SummaryLength.SHORT)
        assertEquals(3, short.sentences.size)
        val long = DocumentSummarizer.summarize(spanish, SummaryLength.LONG)
        assertEquals(8, long.sentences.size)
    }

    @Test
    fun `lo elegido habla del tema principal y no del festival`() {
        val result = DocumentSummarizer.summarize(spanish, SummaryLength.SHORT)
        assertTrue(result.sentences.all { !it.contains("festival") }, result.sentences.toString())
        assertTrue("solar" in result.keywords || "paneles" in result.keywords, result.keywords.toString())
    }

    @Test
    fun `las oraciones casi iguales no se repiten`() {
        val repeated = (1..20).joinToString(" ") { "Los gatos duermen mucho durante el día soleado número $it." }
        val other = (1..10).joinToString(" ") { "Cada perro necesita paseos diarios para mantenerse sano y feliz $it." }
        val result = DocumentSummarizer.summarize("$repeated $other", SummaryLength.SHORT)
        assertEquals(3, result.sentences.size)
    }

    @Test
    fun `sin texto no hay oraciones`() {
        val result = DocumentSummarizer.summarize("   ")
        assertEquals(0, result.total)
        assertTrue(result.sentences.isEmpty())
    }

    @Test
    fun `chino y japones cuentan pares de caracteres`() {
        assertEquals(listOf("太阳", "阳能"), DocumentSummarizer.significantTerms("太阳能", "zh"))
        assertTrue(TextPreparation.splitSentences("这是第一个句子。这是第二个句子。", "zh").size == 2)
    }

    @Test
    fun `parecido entre oraciones`() {
        assertEquals(1.0, DocumentSummarizer.similarity(setOf("a", "b"), setOf("a", "b")))
        assertEquals(0.0, DocumentSummarizer.similarity(setOf("a"), setOf("b")))
        assertEquals(0.5, DocumentSummarizer.similarity(setOf("a", "b"), setOf("b", "c", "a", "d")))
    }

    @Test
    fun `formato en vinetas o parrafos`() {
        assertEquals("\u2022 uno\n\u2022 dos", SummaryFormat.render(listOf("uno", "dos"), bullets = true))
        assertEquals("uno\n\ndos", SummaryFormat.render(listOf("uno", "dos"), bullets = false))
    }

    @Test
    fun `el OCR reparte los parrafos por pagina`() {
        val pages = DocumentTextReader.pagesFromParagraphs(listOf("a", "b", "c", "d"), listOf(2, 2, 4))
        assertEquals(listOf("a\nb", "", "c\nd"), pages)
    }
}
