package com.docsmart.features.videotools.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.docsmart.R
import com.docsmart.core.util.ShareableCopies
import com.docsmart.features.utilities.presentation.PickedFile
import com.docsmart.features.utilities.presentation.queryPickedFile
import com.docsmart.features.videotools.data.VideoResult
import com.docsmart.features.videotools.data.VideoTransformService
import com.docsmart.features.videotools.domain.VideoTransform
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

data class VideoRotateUiState(
    val video: PickedFile? = null,
    val transform: VideoTransform = VideoTransform.ROTATE_RIGHT,
    val working: Boolean = false,
    /** Avance de 0 a 100 mientras se procesa. */
    val progress: Int = 0,
    /** Mensaje de una sola vez (guardado o error) para mostrar como aviso. */
    val messageRes: Int? = null,
    /** Copia del video guardado, para compartirla o guardarla en Drive, Dropbox u otra carpeta. */
    val shareFile: File? = null,
)

@HiltViewModel
class VideoRotateViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val service: VideoTransformService,
    ) : ViewModel() {
        private val _state = MutableStateFlow(VideoRotateUiState())
        val state: StateFlow<VideoRotateUiState> = _state.asStateFlow()
        private var job: Job? = null

        fun onVideoPicked(uri: Uri?) {
            if (uri == null || _state.value.working) return
            _state.update { it.copy(video = queryPickedFile(context, uri), progress = 0) }
        }

        fun setTransform(transform: VideoTransform) {
            if (!_state.value.working) _state.update { it.copy(transform = transform) }
        }

        fun consumeMessage() = _state.update { it.copy(messageRes = null) }

        fun clear() {
            job?.cancel()
            ShareableCopies.discard(_state.value.shareFile)
            _state.update { VideoRotateUiState(transform = it.transform) }
        }

        override fun onCleared() {
            ShareableCopies.discard(_state.value.shareFile)
        }

        fun cancel() {
            job?.cancel()
            _state.update { it.copy(working = false, progress = 0) }
        }

        /** Gira el video y lo guarda como MP4 en Descargas; el original no se toca. */
        fun apply() {
            val current = _state.value
            val video = current.video
            if (current.working || video == null) return
            ShareableCopies.discard(current.shareFile)
            _state.update { it.copy(working = true, progress = 0, shareFile = null) }
            val name = VideoTransform.outputName(video.name, current.transform)
            val keepDir = ShareableCopies.newDir(context)
            job =
                viewModelScope.launch {
                    val result =
                        try {
                            service.transform(video.uri, current.transform, name, keepDir) { percent ->
                                _state.update { it.copy(progress = percent) }
                            }
                        } finally {
                            _state.update { it.copy(working = false) }
                        }
                    val message =
                        when (result) {
                            is VideoResult.Done -> R.string.util_saved_downloads
                            VideoResult.SaveFailed -> R.string.util_save_failed
                            VideoResult.Failed -> R.string.vid_error
                        }
                    val kept = keepDir.listFiles()?.firstOrNull()
                    if (kept == null) keepDir.delete()
                    _state.update { it.copy(messageRes = message, shareFile = kept) }
                }
        }
    }
