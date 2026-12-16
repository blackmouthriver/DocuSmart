package com.docsmart.features.archives.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.docsmart.R
import com.docsmart.core.util.ShareableCopies
import com.docsmart.core.util.sanitizeOutputFileName
import com.docsmart.features.archives.data.ArchiveService
import com.docsmart.features.archives.data.ExtractResult
import com.docsmart.features.archives.domain.ZipLevel
import com.docsmart.features.utilities.presentation.PickedFile
import com.docsmart.features.utilities.presentation.queryPickedFile
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

enum class ArchiveMode { COMPRESS, EXTRACT }

data class ArchiveUiState(
    val mode: ArchiveMode = ArchiveMode.COMPRESS,
    /** Archivos que se van a meter en el ZIP. */
    val files: List<PickedFile> = emptyList(),
    val truncated: Boolean = false,
    val zipName: String = DEFAULT_ZIP_NAME,
    val level: ZipLevel = ZipLevel.NORMAL,
    /** Comprimido elegido para extraer; espera a que se elija la carpeta de destino. */
    val archive: PickedFile? = null,
    val working: Boolean = false,
    /** Archivos extraidos hasta ahora. */
    val extracted: Int = 0,
    val result: ExtractResult? = null,
    /** Mensaje de una sola vez (guardado o error) para mostrar como aviso. */
    val messageRes: Int? = null,
    /** Copia del ZIP creado, para compartirla o guardarla en Drive, Dropbox u otra carpeta. */
    val shareFile: File? = null,
) {
    companion object {
        const val DEFAULT_ZIP_NAME = "archivos"
    }
}

@HiltViewModel
class ArchiveViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val service: ArchiveService,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ArchiveUiState())
        val state: StateFlow<ArchiveUiState> = _state.asStateFlow()
        private var job: Job? = null

        fun setMode(mode: ArchiveMode) {
            if (!_state.value.working) _state.update { it.copy(mode = mode) }
        }

        fun onFilesPicked(uris: List<Uri>) {
            if (uris.isEmpty()) return
            val picked = uris.take(MAX_FILES).map { queryPickedFile(context, it) }
            _state.update { it.copy(files = picked, truncated = uris.size > MAX_FILES) }
        }

        fun setZipName(name: String) = _state.update { it.copy(zipName = name.take(MAX_NAME)) }

        fun setLevel(level: ZipLevel) = _state.update { it.copy(level = level) }

        fun consumeMessage() = _state.update { it.copy(messageRes = null) }

        fun clear() {
            job?.cancel()
            ShareableCopies.discard(_state.value.shareFile)
            _state.update { ArchiveUiState(mode = it.mode, level = it.level) }
        }

        override fun onCleared() {
            ShareableCopies.discard(_state.value.shareFile)
        }

        fun cancel() {
            job?.cancel()
            _state.update { it.copy(working = false) }
        }

        /** Crea el ZIP en Descargas; los originales no se tocan. */
        fun createZip() {
            val current = _state.value
            if (current.working || current.files.isEmpty()) return
            ShareableCopies.discard(current.shareFile)
            _state.update { it.copy(working = true, shareFile = null) }
            val name = zipFileName(current.zipName)
            val keepDir = ShareableCopies.newDir(context)
            job =
                viewModelScope.launch {
                    val saved =
                        try {
                            service.createZip(current.files.map { it.name to it.uri }, name, current.level, keepDir)
                        } finally {
                            _state.update { it.copy(working = false) }
                        }
                    val message = if (saved) R.string.util_saved_downloads else R.string.util_save_failed
                    val kept = keepDir.listFiles()?.firstOrNull()
                    if (kept == null) keepDir.delete()
                    _state.update { it.copy(messageRes = message, shareFile = kept) }
                }
        }

        fun onArchivePicked(uri: Uri?) {
            if (uri == null) return
            _state.update { it.copy(archive = queryPickedFile(context, uri), result = null, extracted = 0) }
        }

        /** Extrae el comprimido elegido en una subcarpeta nueva de la carpeta `tree`. */
        fun extractTo(tree: Uri?) {
            val current = _state.value
            val archive = current.archive
            if (tree == null || archive == null || current.working) return
            _state.update { it.copy(working = true, extracted = 0, result = null) }
            job =
                viewModelScope.launch {
                    val result =
                        try {
                            service.extract(archive.uri, archive.name, tree) { count ->
                                _state.update { it.copy(extracted = count) }
                            }
                        } finally {
                            _state.update { it.copy(working = false) }
                        }
                    _state.update {
                        it.copy(result = result, archive = if (result is ExtractResult.Done) null else it.archive)
                    }
                }
        }

        private companion object {
            const val MAX_FILES = 200
            const val MAX_NAME = 80

            fun zipFileName(input: String): String {
                val base = sanitizeOutputFileName(input).removeSuffix(".zip").removeSuffix(".ZIP").trim()
                return base.ifEmpty { ArchiveUiState.DEFAULT_ZIP_NAME } + ".zip"
            }
        }
    }
