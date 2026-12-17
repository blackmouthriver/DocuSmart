package com.docsmart.features.summarizer.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.docsmart.R
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.features.summarizer.data.DocumentText
import com.docsmart.features.summarizer.data.DocumentTextReader
import com.docsmart.features.summarizer.domain.DocumentSummarizer
import com.docsmart.features.summarizer.domain.SummaryLength
import com.docsmart.features.summarizer.domain.SummaryResult
import com.docsmart.features.summarizer.domain.TextPreparation
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject

data class SummaryUiState(
    /** El documento elegido, para mostrarlo como «Antes». */
    val source: Uri? = null,
    val fileName: String = "",
    val working: Boolean = false,
    val ocr: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val scanned: Boolean = false,
    val length: SummaryLength = SummaryLength.MEDIUM,
    val bullets: Boolean = true,
    val summary: SummaryResult? = null,
    /** Error del ultimo documento (no se pudo leer, protegido, sin texto). */
    val errorRes: Int? = null,
    /** Mensaje de una sola vez (guardado) para mostrar como aviso. */
    val messageRes: Int? = null,
) {
    /** El resumen como texto: viñetas o parrafos. */
    val text: String
        get() = summary?.let { SummaryFormat.render(it.sentences, bullets) }.orEmpty()
}

object SummaryFormat {
    fun render(
        sentences: List<String>,
        bullets: Boolean,
    ): String = if (bullets) sentences.joinToString("\n") { "\u2022 $it" } else sentences.joinToString("\n\n")
}

@HiltViewModel
class SummaryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val reader: DocumentTextReader,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SummaryUiState())
        val state: StateFlow<SummaryUiState> = _state.asStateFlow()
        private var job: Job? = null

        /** Texto del documento sin encabezados ni pies repetidos; se vuelve a resumir al cambiar el largo. */
        private var sourceText: String? = null

        fun onDocumentPicked(uri: Uri?) {
            if (uri == null) return
            job?.cancel()
            sourceText = null
            _state.update {
                SummaryUiState(source = uri, working = true, length = it.length, bullets = it.bullets)
            }
            job =
                viewModelScope.launch {
                    val result =
                        reader.read(uri) { done, total, ocr ->
                            _state.update { it.copy(done = done, total = total, ocr = ocr) }
                        }
                    finishReading(result)
                }
        }

        private suspend fun finishReading(result: DocumentText) {
            when (result) {
                is DocumentText.Pages -> {
                    val text = withContext(Dispatchers.Default) { TextPreparation.joinPages(result.pages) }
                    sourceText = text
                    val summary = summarize(text, _state.value.length)
                    _state.update {
                        if (summary.total == 0) {
                            it.copy(working = false, errorRes = R.string.sum_error_no_text)
                        } else {
                            it.copy(
                                working = false,
                                fileName = result.name,
                                scanned = result.scanned,
                                summary = summary,
                            )
                        }
                    }
                }
                DocumentText.Unreadable -> fail(R.string.sum_error_read)
                DocumentText.Protected -> fail(R.string.sum_error_protected)
                DocumentText.Empty -> fail(R.string.sum_error_no_text)
            }
        }

        private fun fail(messageRes: Int) = _state.update { it.copy(working = false, errorRes = messageRes) }

        private suspend fun summarize(
            text: String,
            length: SummaryLength,
        ): SummaryResult = withContext(Dispatchers.Default) { DocumentSummarizer.summarize(text, length) }

        fun setLength(length: SummaryLength) {
            val text = sourceText ?: return
            _state.update { it.copy(length = length) }
            job?.cancel()
            job =
                viewModelScope.launch {
                    val summary = summarize(text, length)
                    _state.update { it.copy(summary = summary) }
                }
        }

        fun setBullets(value: Boolean) = _state.update { it.copy(bullets = value) }

        fun consumeMessage() = _state.update { it.copy(messageRes = null) }

        fun cancel() {
            job?.cancel()
            _state.update { it.copy(working = false) }
        }

        fun clear() {
            job?.cancel()
            sourceText = null
            _state.update { SummaryUiState(length = it.length, bullets = it.bullets) }
        }

        /** Guarda el resumen como `.txt` en Descargas. */
        fun saveTxt() {
            val text = _state.value.text
            if (text.isEmpty()) return
            viewModelScope.launch {
                val saved = writeTxt(text)
                val message = if (saved) R.string.util_saved_downloads else R.string.util_save_failed
                _state.update { it.copy(messageRes = message) }
            }
        }

        private suspend fun writeTxt(text: String): Boolean =
            withContext(Dispatchers.IO) {
                val file = File(context.cacheDir, "summary_${System.currentTimeMillis()}.txt")
                try {
                    file.writeText(text)
                    DownloadsSaver.saveFile(context, file, "text/plain", TXT_NAME)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("SummaryViewModel: ${e.javaClass.simpleName} al guardar el resumen")
                    false
                } finally {
                    file.delete()
                }
            }

        private companion object {
            const val TXT_NAME = "resumen.txt"
        }
    }
