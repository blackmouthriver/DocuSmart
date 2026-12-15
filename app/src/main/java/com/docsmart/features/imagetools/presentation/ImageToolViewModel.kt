package com.docsmart.features.imagetools.presentation

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.docsmart.R
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.features.imagetools.data.ImageOperation
import com.docsmart.features.imagetools.data.ImageProcessor
import com.docsmart.features.imagetools.data.ProcessResult
import com.docsmart.features.imagetools.domain.AdjustOptions
import com.docsmart.features.imagetools.domain.BackgroundFill
import com.docsmart.features.imagetools.domain.IdPhotoOptions
import com.docsmart.features.imagetools.domain.ImageFormat
import com.docsmart.features.imagetools.domain.ImageMath
import com.docsmart.features.imagetools.domain.Orientation
import com.docsmart.features.imagetools.domain.ResizeOptions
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
import javax.inject.Inject

/** Las herramientas de imagen; cada una abre la misma pantalla con sus propias opciones. */
enum class ImageTool { COMPRESS, RESIZE, ROTATE, ADJUST, REMOVE_BG, ID_PHOTO }

/** Resultado de una imagen de la tanda: [errorRes] distinto de nulo = no se pudo. */
data class ImageResultRow(
    val name: String,
    val sizeBefore: Long,
    val sizeAfter: Long,
    val errorRes: Int? = null,
)

data class ImageToolUiState(
    val files: List<PickedFile> = emptyList(),
    val truncated: Boolean = false,
    val preview: ImageBitmap? = null,
    val originalSize: Pair<Int, Int>? = null,
    val quality: Int = DEFAULT_QUALITY,
    val format: ImageFormat? = null,
    val resize: ResizeOptions = ResizeOptions(),
    val orientation: Orientation = Orientation(),
    val adjust: AdjustOptions = AdjustOptions(),
    val background: BackgroundFill = BackgroundFill.TRANSPARENT,
    val idPhoto: IdPhotoOptions = IdPhotoOptions(),
    val working: Boolean = false,
    val done: Int = 0,
    val results: List<ImageResultRow> = emptyList(),
) {
    companion object {
        const val DEFAULT_QUALITY = 75
    }
}

@HiltViewModel
class ImageToolViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val processor: ImageProcessor,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ImageToolUiState())
        val state: StateFlow<ImageToolUiState> = _state.asStateFlow()
        private var job: Job? = null

        fun onImagesPicked(uris: List<Uri>) {
            if (uris.isEmpty()) return
            val files = uris.take(MAX_FILES).map { queryPickedFile(context, it) }
            _state.update {
                it.copy(files = files, truncated = uris.size > MAX_FILES, results = emptyList(), preview = null)
            }
            viewModelScope.launch {
                val preview = processor.preview(files.first().uri)
                _state.update {
                    it.copy(preview = preview?.first?.asImageBitmap(), originalSize = preview?.second)
                }
            }
        }

        fun setQuality(value: Int) {
            val quality = value.coerceIn(ImageMath.MIN_QUALITY, ImageMath.MAX_QUALITY)
            _state.update { it.copy(quality = quality) }
        }

        fun setFormat(format: ImageFormat?) = _state.update { it.copy(format = format) }

        fun setResize(options: ResizeOptions) = _state.update { it.copy(resize = options) }

        fun setAdjust(options: AdjustOptions) = _state.update { it.copy(adjust = options) }

        fun setBackground(fill: BackgroundFill) = _state.update { it.copy(background = fill) }

        fun setIdPhoto(options: IdPhotoOptions) = _state.update { it.copy(idPhoto = options) }

        fun turn(change: (Orientation) -> Orientation) = _state.update { it.copy(orientation = change(it.orientation)) }

        fun resetAdjust() = _state.update { it.copy(adjust = AdjustOptions()) }

        fun clear() {
            job?.cancel()
            _state.value = ImageToolUiState()
        }

        fun cancel() {
            job?.cancel()
        }

        /** Procesa todas las imágenes una a una y guarda cada resultado en Descargas. */
        fun run(tool: ImageTool) {
            val current = _state.value
            if (current.working || current.files.isEmpty()) return
            val operation = operationFor(tool, current)
            _state.update { it.copy(working = true, done = 0, results = emptyList()) }
            job =
                viewModelScope.launch {
                    try {
                        current.files.forEach { file ->
                            val row = processOne(file, operation)
                            _state.update { it.copy(done = it.done + 1, results = it.results + row) }
                        }
                    } finally {
                        _state.update { it.copy(working = false) }
                    }
                }
        }

        private fun operationFor(
            tool: ImageTool,
            s: ImageToolUiState,
        ): ImageOperation =
            when (tool) {
                ImageTool.COMPRESS -> ImageOperation.Compress(s.quality, s.format)
                ImageTool.RESIZE -> ImageOperation.Resize(s.resize, s.format)
                ImageTool.ROTATE -> ImageOperation.Rotate(s.orientation, s.format)
                ImageTool.ADJUST -> ImageOperation.Adjust(s.adjust, s.format)
                // Lo transparente solo se puede guardar en PNG; con un fondo de color vale cualquier formato.
                ImageTool.REMOVE_BG ->
                    ImageOperation.RemoveBackground(
                        s.background,
                        if (s.background.isTransparent) ImageFormat.PNG else s.format,
                    )
                ImageTool.ID_PHOTO ->
                    ImageOperation.IdPhoto(s.idPhoto.size, s.idPhoto.background, s.idPhoto.layout)
            }

        private suspend fun processOne(
            file: PickedFile,
            operation: ImageOperation,
        ): ImageResultRow =
            when (val result = processor.process(file.uri, file.name, operation)) {
                is ProcessResult.Failure -> ImageResultRow(file.name, file.size, 0, result.reason)
                is ProcessResult.Success -> {
                    try {
                        val saved = DownloadsSaver.saveFile(context, result.file, result.format.mime, result.name)
                        val error = if (saved) null else R.string.util_save_failed
                        ImageResultRow(result.name, file.size, result.file.length(), error)
                    } finally {
                        result.file.delete()
                    }
                }
            }

        companion object {
            /** Tope por tanda: cada imagen se procesa una a una, pero la lista de resultados y el tiempo crecen. */
            const val MAX_FILES = 50
        }
    }
