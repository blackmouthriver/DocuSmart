package com.docsmart.features.imagetools.data

import android.content.Context
import android.net.Uri
import com.docsmart.features.imagetools.domain.OcrScript
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject

/** El modelo del idioma elegido no está disponible (sin Google Play Services o sin poder descargarlo aún). */
class OcrModelUnavailableException(
    cause: Throwable?,
) : Exception(cause)

/** OCR en el dispositivo (ML Kit): el latino es el mismo motor de «Hacer buscable» y de Estudio. */
class ImageTextRecognizer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val processor: ImageProcessor,
    ) {
        /**
         * Reconoce el texto de cada imagen, en orden. [onEach] recibe el número de la imagen y sus bloques de texto
         * (lista vacía = sin texto; nulo = no se pudo leer o reconocer).
         *
         * @throws OcrModelUnavailableException si el modelo de [script] no se pudo instalar.
         */
        suspend fun recognizeAll(
            uris: List<Uri>,
            script: OcrScript = OcrScript.LATIN,
            onEach: (index: Int, blocks: List<String>?) -> Unit,
        ) = withContext(Dispatchers.Default) {
            // El reconocedor nativo queda huérfano si no se cierra (mismo cuidado que OcrPdfUseCase).
            val recognizer = clientFor(script)
            try {
                if (script.needsModuleInstall) ensureModule(recognizer)
                uris.forEachIndexed { index, uri ->
                    ensureActive()
                    onEach(index, recognizeOne(recognizer, uri))
                }
            } finally {
                recognizer.close()
            }
        }

        private fun clientFor(script: OcrScript): TextRecognizer =
            when (script) {
                OcrScript.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                OcrScript.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                OcrScript.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                OcrScript.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                OcrScript.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            }

        /** El modelo viene de Google Play Services: la primera vez se instala aquí y se espera a que termine. */
        private fun ensureModule(recognizer: TextRecognizer) {
            try {
                val installer = ModuleInstall.getClient(context)
                if (Tasks.await(installer.areModulesAvailable(recognizer)).areModulesAvailable()) return
                val request = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
                Tasks.await(installer.installModules(request), INSTALL_TIMEOUT_MINUTES, TimeUnit.MINUTES)
            } catch (e: ExecutionException) {
                throw OcrModelUnavailableException(e.cause ?: e)
            } catch (e: TimeoutException) {
                throw OcrModelUnavailableException(e)
            }
        }

        private suspend fun recognizeOne(
            recognizer: TextRecognizer,
            uri: Uri,
        ): List<String>? {
            val bitmap = processor.decodeForOcr(uri) ?: return null
            return try {
                processWhenModelReady(recognizer, InputImage.fromBitmap(bitmap, 0))
            } catch (e: OcrModelUnavailableException) {
                throw e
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

        /**
         * Google Play Services da por instalado el modelo antes de que quede listo: mientras termina, ML Kit responde
         * «UNAVAILABLE». Se espera y se reintenta en vez de contarlo como una imagen sin texto.
         */
        private suspend fun processWhenModelReady(
            recognizer: TextRecognizer,
            image: InputImage,
        ): List<String> {
            repeat(MODEL_WAIT_ATTEMPTS) {
                try {
                    return Tasks.await(recognizer.process(image)).textBlocks.map { it.text }
                } catch (e: ExecutionException) {
                    val cause = e.cause
                    if (cause !is MlKitException || cause.errorCode != MlKitException.UNAVAILABLE) throw e
                }
                delay(MODEL_WAIT_MS)
            }
            throw OcrModelUnavailableException(null)
        }

        private companion object {
            const val INSTALL_TIMEOUT_MINUTES = 3L
            const val MODEL_WAIT_ATTEMPTS = 60
            const val MODEL_WAIT_MS = 3_000L
        }
    }
