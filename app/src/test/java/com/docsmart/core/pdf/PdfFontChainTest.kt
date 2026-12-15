package com.docsmart.core.pdf

import android.content.ContentResolver
import android.content.Context
import android.content.res.Resources
import android.net.Uri
import com.docsmart.R
import com.docsmart.core.data.db.NoteEntity
import com.docsmart.core.data.db.NoteWithImages
import com.docsmart.features.pdftools.domain.model.PdfToolResult
import com.docsmart.features.pdftools.domain.usecase.ComparePdfMessages
import com.docsmart.features.pdftools.domain.usecase.ComparePdfUseCase
import com.docsmart.features.pdftools.domain.usecase.EditTextPdfMessages
import com.docsmart.features.pdftools.domain.usecase.EditTextPdfUseCase
import com.docsmart.features.pdftools.domain.usecase.NumberPagesMessages
import com.docsmart.features.pdftools.domain.usecase.NumberPagesUseCase
import com.docsmart.features.pdftools.domain.usecase.PageNumberFormat
import com.docsmart.features.pdftools.domain.usecase.WatermarkMessages
import com.docsmart.features.pdftools.domain.usecase.WatermarkPdfUseCase
import com.docsmart.features.study.domain.StudyNotesExporter
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.kernel.pdf.canvas.PdfCanvas
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import com.itextpdf.layout.Document
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/**
 * Los PDF que genera la app (apuntes de Estudio, informe de Comparar PDF, Numerar páginas y
 * Editar texto) usaban la fuente por defecto de iText y borraban en silencio cirílico, griego,
 * polaco y símbolos. Estos tests escriben con las fuentes reales y leen el texto del PDF.
 * El tramo CJK usa fuentes del sistema Android: se prueba en el teléfono (androidTest).
 */
class PdfFontChainTest {
    private lateinit var dir: File
    private lateinit var context: Context
    private lateinit var resolver: ContentResolver

    @BeforeEach
    fun setUp() {
        dir = Files.createTempDirectory("docsmart_fontchain_").toFile()
        resolver = mockk()
        val resources = mockk<Resources>()
        every { resources.openRawResource(R.font.inter) } answers { File(INTER_PATH).inputStream() }
        context = mockk()
        every { context.cacheDir } returns dir
        every { context.filesDir } returns dir
        every { context.resources } returns resources
        every { context.contentResolver } returns resolver
    }

    @AfterEach
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun pdfText(file: File): String =
        PdfDocument(PdfReader(file)).use { pdf ->
            (1..pdf.numberOfPages).joinToString("\n") { PdfTextExtractor.getTextFromPage(pdf.getPage(it)) }
        }

    private fun pdfWith(line: String): ByteArray {
        val out = ByteArrayOutputStream()
        val doc = PdfDocument(PdfWriter(out))
        val fonts = PdfFontChain.create(context)
        val canvas = PdfCanvas(doc.addNewPage()).beginText().moveText(50.0, 700.0)
        fonts.showText(canvas, line, 12f)
        canvas.endText()
        doc.close()
        return out.toByteArray()
    }

    private fun uriWith(bytes: ByteArray): Uri {
        val uri = mockk<Uri>()
        every { resolver.openInputStream(uri) } answers { ByteArrayInputStream(bytes) }
        return uri
    }

    @Test
    fun `Inter cubre cirilico, griego, polaco, acentos y simbolos comunes`() {
        val fonts = PdfFontChain.create(context, emptyList())

        assertTrue(fonts.supports("Привет мир Γειά σου Łódź żółć canción ñandú € ≤ →"))
    }

    @Test
    fun `un caracter sin glifo se escribe como interrogacion en vez de desaparecer`() {
        val fonts = PdfFontChain.create(context, emptyList())

        assertFalse(fonts.supports("日本語"))
        assertEquals("a???b", fonts.runs("a日本語b").joinToString("") { it.text })
    }

    @Test
    fun `el texto de un parrafo se conserva en el PDF`() {
        val file = File(dir, "p.pdf")
        val fonts = PdfFontChain.create(context, emptyList())
        Document(PdfDocument(PdfWriter(file))).use { document ->
            document.add(fonts.paragraph("Ruso: Привет\nGriego: Αθήνα σου").setBold())
        }

        val text = pdfText(file)
        assertTrue(text.contains("Привет"), text)
        assertTrue(text.contains("Αθήνα σου"), text)
    }

    @Test
    fun `los apuntes de Estudio en PDF conservan cirilico, griego y polaco`() {
        val note =
            NoteEntity(
                id = "1",
                title = "Ruso: Привет мир",
                text = "Griego: Αθήνα σου\nPolaco: Łódź żółć",
                createdAt = 1_000L,
            )

        val text = pdfText(StudyNotesExporter.exportAsPdfFile(context, listOf(NoteWithImages(note, emptyList()))))

        assertTrue(text.contains("Привет мир"), text)
        assertTrue(text.contains("Αθήνα σου"), text)
        assertTrue(text.contains("Łódź żółć"), text)
    }

    @Test
    fun `el informe de Comparar PDF en ruso conserva titulo y lineas`() =
        runTest {
            val uriA = uriWith(pdfWith("Линия только в первом"))
            val uriB = uriWith(pdfWith("Другая строка"))
            val messages =
                ComparePdfMessages(
                    readErrorA = "a",
                    readErrorB = "b",
                    generateError = "g",
                    identical = "identicos",
                    differencesFound = "Различий: %1\$d из %2\$d",
                    genericError = "error %1\$s",
                    reportTitle = "Отчёт о сравнении",
                    reportPageHeader = "Страница %1\$d",
                    reportPageOnlyInA = "A",
                    reportPageOnlyInB = "B",
                    reportOnlyInALine = "Только в A: %1\$s",
                    reportOnlyInBLine = "Только в B: %1\$s",
                )

            val result = ComparePdfUseCase(context)(uriA, uriB, messages = messages)

            val text = pdfText((result as PdfToolResult.Success).outputFile)
            assertTrue(text.contains("Отчёт о сравнении"), text)
            assertTrue(text.contains("Страница 1"), text)
            assertTrue(text.contains("Только в A: Линия только в первом"), text)
            assertTrue(text.contains("Только в B: Другая строка"), text)
        }

    @Test
    fun `Numerar paginas escribe la plantilla en ruso completa`() =
        runTest {
            val uri = uriWith(pdfWith("body"))
            val messages = NumberPagesMessages("r", "n", "g", "ok %1\$d", "e %1\$s", "Страница %1\$d из %2\$d")

            val result = NumberPagesUseCase(context)(uri, PageNumberFormat.PAGE_OF_TOTAL, messages = messages)

            val text = pdfText((result as PdfToolResult.Success).outputFile)
            assertTrue(text.contains("Страница 1 из 1"), text)
        }

    @Test
    fun `Editar texto escribe el reemplazo en cirilico`() =
        runTest {
            val uri = uriWith(pdfWith("Firmado por Nombre hoy"))
            val messages = EditTextPdfMessages("v", "r", "n", "m", "g", "reemplazos %1\$d", "e %1\$s")

            val result = EditTextPdfUseCase(context)(uri, "Nombre", "Иван Łukasz", messages = messages)

            val text = pdfText((result as PdfToolResult.Success).outputFile)
            assertTrue(text.contains("Иван Łukasz"), text)
            assertFalse(text.contains("Nombre"), text)
        }

    private val watermarkMessages = WatermarkMessages("vacio", "r", "n", "g", "ok %1\$d", "e %1\$s")

    @Test
    fun `la marca de agua en cirilico y griego se escribe completa`() =
        runTest {
            val uri = uriWith(pdfWith("body"))

            val result = WatermarkPdfUseCase(context)(uri, "КОНФИДЕНЦИАЛЬНО Αθήνα", messages = watermarkMessages)

            val text = pdfText((result as PdfToolResult.Success).outputFile)
            assertTrue(text.contains("КОНФИДЕНЦИАЛЬНО Αθήνα"), text)
        }

    @Test
    fun `la marca de agua con emoji sigue rechazandose con un aviso claro`() =
        runTest {
            every { context.getString(R.string.pdf_watermark_unsupported_chars_error) } returns "no soportado"
            val uri = uriWith(pdfWith("body"))

            val result = WatermarkPdfUseCase(context)(uri, "Hola 😀", messages = watermarkMessages)

            assertEquals("no soportado", (result as PdfToolResult.Error).message)
        }

    private companion object {
        const val INTER_PATH = "src/main/res/font/inter.ttf"
    }
}
