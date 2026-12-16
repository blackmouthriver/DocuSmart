package com.docsmart.features.videotools.data

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.core.util.ShareableCopies
import com.docsmart.features.videotools.domain.VideoTransform
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/** Lo que paso al girar un video. */
sealed interface VideoResult {
    data class Done(
        val fileName: String,
    ) : VideoResult

    /** El video no se pudo leer o recodificar (formato o codec que el telefono no maneja). */
    data object Failed : VideoResult

    /** El video quedo listo pero no se pudo guardar en Descargas. */
    data object SaveFailed : VideoResult
}

/**
 * Gira o voltea un video con Media3 Transformer y lo guarda como MP4 en Descargas. El audio se conserva; el original
 * no se toca. Transformer pide un hilo con Looper, por eso todo corre en el hilo principal (el trabajo pesado lo hace
 * el codificador de hardware, no este hilo).
 */
@OptIn(UnstableApi::class)
class VideoTransformService
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /** `onProgress` recibe un porcentaje de 0 a 100. */
        suspend fun transform(
            input: Uri,
            transform: VideoTransform,
            outputName: String,
            keepCopyIn: File? = null,
            onProgress: (Int) -> Unit,
        ): VideoResult =
            withContext(Dispatchers.Main) {
                val output = File(context.cacheDir, "video_${System.currentTimeMillis()}.mp4")
                try {
                    if (!export(input, transform, output, onProgress)) return@withContext VideoResult.Failed
                    val saved = DownloadsSaver.saveFile(context, output, MIME_MP4, outputName)
                    if (saved) ShareableCopies.copyInto(keepCopyIn, output, outputName)
                    if (saved) VideoResult.Done(outputName) else VideoResult.SaveFailed
                } finally {
                    output.delete()
                }
            }

        /** `true` si Transformer termino bien; si la corrutina se cancela, cancela tambien la exportacion. */
        private suspend fun export(
            input: Uri,
            transform: VideoTransform,
            output: File,
            onProgress: (Int) -> Unit,
        ): Boolean =
            coroutineScope {
                val outcome = CompletableDeferred<Boolean>()
                val listener =
                    object : Transformer.Listener {
                        override fun onCompleted(
                            composition: Composition,
                            exportResult: ExportResult,
                        ) {
                            outcome.complete(true)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            Timber.w("VideoTransformService: error ${exportException.errorCodeName}")
                            outcome.complete(false)
                        }
                    }
                val transformer = Transformer.Builder(context).addListener(listener).build()
                val rotation =
                    ScaleAndRotateTransformation
                        .Builder()
                        .setRotationDegrees(transform.counterClockwiseDegrees)
                        .setScale(transform.scaleX, transform.scaleY)
                        .build()
                val item =
                    EditedMediaItem
                        .Builder(MediaItem.fromUri(input))
                        .setEffects(Effects(emptyList(), listOf(rotation)))
                        .build()
                transformer.start(item, output.absolutePath)
                val poller =
                    launch {
                        val holder = ProgressHolder()
                        while (isActive) {
                            if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress(holder.progress)
                            }
                            delay(POLL_MS)
                        }
                    }
                try {
                    outcome.await()
                } finally {
                    poller.cancel()
                    if (!outcome.isCompleted) transformer.cancel()
                }
            }

        private companion object {
            const val MIME_MP4 = "video/mp4"
            const val POLL_MS = 250L
        }
    }
