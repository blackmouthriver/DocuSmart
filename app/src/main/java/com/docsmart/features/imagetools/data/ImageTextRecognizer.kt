package com.docsmart.features.imagetools.data

import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ExecutionException
import javax.inject.Inject

/** OCR en el dispositivo (ML Kit, alfabeto latino): el mismo motor de «Hacer buscable» y de Estudio. */
class ImageTextRecognizer
    @Inject
    constructor(
        private val processor: ImageProcessor,
    ) {
        /**
         * Reconoce el texto de cada imagen, en orden. [onEach] recibe el número de la imagen y sus bloques de texto
         * (lista vacía = sin texto; nulo = no se pudo leer o reconocer).
         */
        suspend fun recognizeAll(
            uris: List<Uri>,
            onEach: (index: Int, blocks: List<String>?) -> Unit,
        ) = withContext(Dispatchers.Default) {
            // El reconocedor nativo queda huérfano si no se cierra (mismo cuidado que OcrPdfUseCase).
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                uris.forEachIndexed { index, uri ->
                    ensureActive()
                    onEach(index, recognizeOne(recognizer, uri))
                }
            } finally {
                recognizer.close()
            }
        }

        private suspend fun recognizeOne(
            recognizer: com.google.mlkit.vision.text.TextRecognizer,
            uri: Uri,
        ): List<String>? {
            val bitmap = processor.decodeForOcr(uri) ?: return null
            return try {
                val text = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)))
                text.textBlocks.map { it.text }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ExecutionException) {
                // Solo el tipo: CrashlyticsTree reenvía todo >= WARN y el mensaje puede traer rutas.
                Timber.w("ImageTextRecognizer: ${e.cause?.javaClass?.simpleName ?: e.javaClass.simpleName}")
                null
            } catch (e: IllegalStateException) {
                Timber.w("ImageTextRecognizer: ${e.javaClass.simpleName}")
                null
            } finally {
                bitmap.recycle()
            }
        }
    }
