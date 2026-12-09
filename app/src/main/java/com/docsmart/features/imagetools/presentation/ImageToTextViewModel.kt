package com.docsmart.features.imagetools.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.docsmart.R
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.features.imagetools.data.ImageTextRecognizer
import com.docsmart.features.imagetools.domain.OcrText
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

data class ImageToTextUiState(
    val total: Int = 0,
    val done: Int = 0,
    val working: Boolean = false,
    val truncated: Boolean = false,
    /** Bloques de texto de cada imagen leída; las que no se pudieron leer no aparecen. */
    val pages: List<List<String>> = emptyList(),
    val unreadable: Int = 0,
    val joinLines: Boolean = true,
    /** Mensaje de una sola vez (guardado o error) para mostrar como aviso. */
    val messageRes: Int? = null,
) {
    val text: String get() = OcrText.render(pages, joinLines)
    val finishedWithoutText: Boolean get() = !working && total > 0 && text.isEmpty()
}

@HiltViewModel
class ImageToTextViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val recognizer: ImageTextRecognizer,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ImageToTextUiState())
        val state: StateFlow<ImageToTextUiState> = _state.asStateFlow()
        private var job: Job? = null

        /** Reconoce el texto en cuanto se eligen las imágenes. */
        fun onImagesPicked(uris: List<Uri>) {
            if (uris.isEmpty()) return
            job?.cancel()
            val picked = uris.take(MAX_FILES)
            val truncated = uris.size > MAX_FILES
            _state.update {
                ImageToTextUiState(total = picked.size, working = true, truncated = truncated, joinLines = it.joinLines)
            }
            job =
                viewModelScope.launch {
                    try {
                        recognizer.recognizeAll(picked) { _, blocks ->
                            _state.update {
                                it.copy(
                                    done = it.done + 1,
                                    pages = if (blocks == null) it.pages else it.pages + listOf(blocks),
                                    unreadable = it.unreadable + if (blocks.isNullOrEmpty()) 1 else 0,
                                )
                            }
                        }
                    } finally {
                        _state.update { it.copy(working = false) }
                    }
                }
        }

        fun setJoinLines(value: Boolean) = _state.update { it.copy(joinLines = value) }

        fun consumeMessage() = _state.update { it.copy(messageRes = null) }

        fun cancel() {
            job?.cancel()
        }

        fun clear() {
            job?.cancel()
            _state.update { ImageToTextUiState(joinLines = it.joinLines) }
        }

        /** Guarda el texto reconocido como `.txt` en Descargas. */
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
                val file = File(context.cacheDir, "ocr_${System.currentTimeMillis()}.txt")
                try {
                    file.writeText(text)
                    DownloadsSaver.saveFile(context, file, "text/plain", TXT_NAME)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("ImageToTextViewModel: ${e.javaClass.simpleName} al guardar el texto")
                    false
                } finally {
                    file.delete()
                }
            }

        private companion object {
            const val MAX_FILES = 20
            const val TXT_NAME = "texto-reconocido.txt"
        }
    }
