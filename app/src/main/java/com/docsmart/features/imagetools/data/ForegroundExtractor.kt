package com.docsmart.features.imagetools.data

import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.docsmart.R
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject

/** Por qué no se pudo quitar el fondo; [reason] es el texto que ve el usuario. */
sealed class BackgroundFailure(
    @StringRes val reason: Int,
    cause: Throwable?,
) : Exception(cause)

/** El modelo de segmentación no está disponible (sin Google Play Services o sin haberlo descargado aún). */
class ForegroundUnavailableException(
    cause: Throwable?,
) : BackgroundFailure(R.string.img_err_bg_unavailable, cause)

/** No se encontró ninguna persona u objeto claro en la imagen. */
class NoSubjectException : BackgroundFailure(R.string.img_err_bg_no_subject, null)

/** Recorta el sujeto de una imagen: devuelve un bitmap del mismo tamaño con el fondo transparente. */
interface ForegroundExtractor {
    suspend fun extract(source: Bitmap): Bitmap
}

/** Segmentación de sujetos de ML Kit: el modelo lo entrega Google Play Services y corre en el dispositivo. */
class MlKitForegroundExtractor
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ForegroundExtractor {
        override suspend fun extract(source: Bitmap): Bitmap =
            withContext(Dispatchers.Default) {
                val options = SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
                val segmenter = SubjectSegmentation.getClient(options)
                try {
                    ensureModule(context, segmenter)
                    val result = Tasks.await(segmenter.process(InputImage.fromBitmap(source, 0)))
                    result.foregroundBitmap ?: throw NoSubjectException()
                } catch (e: ExecutionException) {
                    throw ForegroundUnavailableException(e.cause ?: e)
                } catch (e: TimeoutException) {
                    throw ForegroundUnavailableException(e)
                } finally {
                    segmenter.close()
                }
            }

        /** El modelo viene de Google Play Services: la primera vez se instala aquí y se espera a que termine. */
        private fun ensureModule(
            context: Context,
            segmenter: SubjectSegmenter,
        ) {
            val installer = ModuleInstall.getClient(context)
            if (Tasks.await(installer.areModulesAvailable(segmenter)).areModulesAvailable()) return
            val request = ModuleInstallRequest.newBuilder().addApi(segmenter).build()
            Tasks.await(installer.installModules(request), INSTALL_TIMEOUT_MINUTES, TimeUnit.MINUTES)
        }

        private companion object {
            const val INSTALL_TIMEOUT_MINUTES = 3L
        }
    }

@Module
@InstallIn(SingletonComponent::class)
abstract class ImageToolsModule {
    @Binds
    abstract fun bindForegroundExtractor(impl: MlKitForegroundExtractor): ForegroundExtractor
}
