package com.docsmart.features.summarizer.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.docsmart.features.study.domain.extractTextByOcr
import com.itextpdf.kernel.exceptions.BadPasswordException
import com.itextpdf.kernel.exceptions.PdfException
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfReader
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/** Lo que se pudo leer de un documento: el texto de cada pagina, o por que no se pudo. */
sealed interface DocumentText {
    /** `scanned`: el PDF no tenia texto y se reconocio con OCR. */
    data class Pages(
        val name: String,
        val pages: List<String>,
        val scanned: Boolean,
    ) : DocumentText

    data object Unreadable : DocumentText

    data object Protected : DocumentText

    data object Empty : DocumentText
}

/**
 * Texto de un PDF (pagina por pagina, para poder quitar encabezados y pies repetidos) o de un archivo de texto.
 * Un PDF escaneado no tiene capa de texto: se reconoce con ML Kit en el telefono (el mismo motor del modo Estudio).
 */
class DocumentTextReader
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /** `onProgress(hechas, total, ocr)` se llama despues de cada pagina. */
        suspend fun read(
            uri: Uri,
            onProgress: (done: Int, total: Int, ocr: Boolean) -> Unit,
        ): DocumentText =
            withContext(Dispatchers.IO) {
                val name = displayName(uri)
                val isText = context.contentResolver.getType(uri)?.startsWith("text/") == true
                try {
                    if (isText) readPlainText(uri, name) else readPdf(uri, name, onProgress)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: BadPasswordException) {
                    Timber.w("DocumentTextReader: ${e.javaClass.simpleName}")
                    DocumentText.Protected
                } catch (e: PdfException) {
                    Timber.w("DocumentTextReader: ${e.javaClass.simpleName}")
                    DocumentText.Unreadable
                } catch (e: IOException) {
                    Timber.w("DocumentTextReader: ${e.javaClass.simpleName}")
                    DocumentText.Unreadable
                } catch (e: SecurityException) {
                    Timber.w("DocumentTextReader: ${e.javaClass.simpleName}")
                    DocumentText.Unreadable
                } catch (e: OutOfMemoryError) {
                    Timber.w("DocumentTextReader: sin memoria (${e.javaClass.simpleName})")
                    DocumentText.Unreadable
                }
            }

        private fun readPlainText(
            uri: Uri,
            name: String,
        ): DocumentText {
            val bytes = readLimited(uri) ?: return DocumentText.Unreadable
            val text = String(bytes, Charsets.UTF_8)
            return if (text.isBlank()) DocumentText.Empty else DocumentText.Pages(name, listOf(text), scanned = false)
        }

        private suspend fun readPdf(
            uri: Uri,
            name: String,
            onProgress: (done: Int, total: Int, ocr: Boolean) -> Unit,
        ): DocumentText {
            val cacheFile = File.createTempFile("summary_temp", ".pdf", context.cacheDir)
            try {
                val copied =
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        cacheFile.outputStream().use { output -> input.copyTo(output) }
                        true
                    } ?: false
                return if (copied) readPdfFile(cacheFile, name, onProgress) else DocumentText.Unreadable
            } finally {
                cacheFile.delete()
            }
        }

        private suspend fun readPdfFile(
            file: File,
            name: String,
            onProgress: (done: Int, total: Int, ocr: Boolean) -> Unit,
        ): DocumentText {
            val pages = ArrayList<String>()
            var total = 0
            PdfDocument(PdfReader(file)).use { pdf ->
                total = pdf.numberOfPages
                for (i in 1..total) {
                    coroutineContext.ensureActive()
                    pages.add(PdfTextExtractor.getTextFromPage(pdf.getPage(i)))
                    onProgress(i, total, false)
                }
            }
            if (pages.any { it.isNotBlank() }) return DocumentText.Pages(name, pages, scanned = false)
            // Sin texto real: un PDF escaneado. Se reconoce pagina por pagina.
            val (paragraphs, boundaries) =
                extractTextByOcr(file) { _, done -> onProgress(done.size, total, true) }
            val scannedPages = pagesFromParagraphs(paragraphs, boundaries)
            return if (scannedPages.any { it.isNotBlank() }) {
                DocumentText.Pages(name, scannedPages, scanned = true)
            } else {
                DocumentText.Empty
            }
        }

        private fun readLimited(uri: Uri): ByteArray? =
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(BUFFER_SIZE)
                while (out.size() <= MAX_TEXT_BYTES) {
                    val read = input.read(buffer, 0, minOf(buffer.size, MAX_TEXT_BYTES + 1 - out.size()))
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray().copyOf(minOf(out.size(), MAX_TEXT_BYTES))
            }

        private fun displayName(uri: Uri): String =
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                .orEmpty()

        internal companion object {
            private const val BUFFER_SIZE = 64 * 1024
            private const val MAX_TEXT_BYTES = 8 * 1024 * 1024

            /** Texto de cada pagina a partir de los parrafos del OCR y los limites (parrafos acumulados por pagina). */
            fun pagesFromParagraphs(
                paragraphs: List<String>,
                boundaries: List<Int>,
            ): List<String> {
                var start = 0
                return boundaries.map { end ->
                    val page = paragraphs.subList(start.coerceAtMost(end), end).joinToString("\n")
                    start = end
                    page
                }
            }
        }
    }
