package com.docsmart.features.imagetools.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import com.docsmart.R
import com.docsmart.features.converter.domain.usecase.applyExifOrientation
import com.docsmart.features.converter.domain.usecase.readExifOrientation
import com.docsmart.features.imagetools.domain.AdjustOptions
import com.docsmart.features.imagetools.domain.BackgroundFill
import com.docsmart.features.imagetools.domain.BackgroundMath
import com.docsmart.features.imagetools.domain.ImageFormat
import com.docsmart.features.imagetools.domain.ImageMath
import com.docsmart.features.imagetools.domain.Orientation
import com.docsmart.features.imagetools.domain.ResizeOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max

/** Lo que se le hace a cada imagen. [format] nulo = conservar el formato del original. */
sealed interface ImageOperation {
    val format: ImageFormat?
    val suffix: String

    data class Compress(
        val quality: Int,
        override val format: ImageFormat?,
    ) : ImageOperation {
        override val suffix get() = "compressed"
    }

    data class Resize(
        val options: ResizeOptions,
        override val format: ImageFormat?,
    ) : ImageOperation {
        override val suffix get() = "resized"
    }

    data class Rotate(
        val orientation: Orientation,
        override val format: ImageFormat?,
    ) : ImageOperation {
        override val suffix get() = "rotated"
    }

    data class Adjust(
        val options: AdjustOptions,
        override val format: ImageFormat?,
    ) : ImageOperation {
        override val suffix get() = "adjusted"
    }

    data class RemoveBackground(
        val fill: BackgroundFill,
        override val format: ImageFormat?,
    ) : ImageOperation {
        override val suffix get() = "nobg"
    }
}

sealed interface ProcessResult {
    /** [file] vive en la caché: quien la recibe la guarda y la borra. */
    data class Success(
        val file: File,
        val name: String,
        val format: ImageFormat,
        val width: Int,
        val height: Int,
    ) : ProcessResult

    data class Failure(
        @StringRes val reason: Int,
    ) : ProcessResult
}

/** Procesa imágenes en el dispositivo con `Bitmap` y `Canvas`; el resultado no conserva el EXIF (ubicación, cámara). */
class ImageProcessor
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val foreground: ForegroundExtractor,
    ) {
        suspend fun process(
            uri: Uri,
            originalName: String,
            operation: ImageOperation,
        ): ProcessResult =
            withContext(Dispatchers.IO) {
                var source: Bitmap? = null
                var result: Bitmap? = null
                try {
                    val unreadable = ProcessResult.Failure(R.string.img_err_read)
                    val original = readSize(uri) ?: return@withContext unreadable
                    source = decode(uri, MAX_DECODE_SIDE) ?: return@withContext unreadable
                    val format = operation.format ?: ImageFormat.fromName(originalName, source.hasAlpha())
                    result =
                        if (operation is ImageOperation.RemoveBackground) {
                            removeBackground(source, operation.fill)
                        } else {
                            apply(source, operation, original)
                                ?: return@withContext ProcessResult.Failure(R.string.img_err_too_big)
                        }
                    val name = ImageMath.outputName(originalName, operation.suffix, format)
                    val file = File(outputDir(), "${System.nanoTime()}.${format.extension}")
                    val quality = (operation as? ImageOperation.Compress)?.quality ?: OUTPUT_QUALITY
                    if (!encode(result, format, quality, file)) {
                        file.delete()
                        return@withContext ProcessResult.Failure(R.string.img_err_write)
                    }
                    ProcessResult.Success(file, name, format, result.width, result.height)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName}")
                    ProcessResult.Failure(R.string.img_err_read)
                } catch (e: SecurityException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName}")
                    ProcessResult.Failure(R.string.img_err_read)
                } catch (e: BackgroundFailure) {
                    // Solo los tipos: el mensaje de Google Play Services no aporta nada y va a Crashlytics.
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} (${e.cause?.javaClass?.simpleName})")
                    ProcessResult.Failure(e.reason)
                } catch (e: OutOfMemoryError) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName}")
                    ProcessResult.Failure(R.string.img_err_too_big)
                } finally {
                    if (result !== source) result?.recycle()
                    source?.recycle()
                }
            }

        /** Miniatura derecha (con la orientación EXIF aplicada) y medidas reales del original. */
        suspend fun preview(uri: Uri): Pair<Bitmap, Pair<Int, Int>>? =
            withContext(Dispatchers.IO) {
                try {
                    val size = readSize(uri) ?: return@withContext null
                    val thumb = decode(uri, THUMB_SIDE) ?: return@withContext null
                    thumb to size
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} en la vista previa")
                    null
                } catch (e: SecurityException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} en la vista previa")
                    null
                } catch (e: OutOfMemoryError) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} en la vista previa")
                    null
                }
            }

        /** Imagen enderezada y reducida (lado mayor [OCR_SIDE]) lista para reconocer texto; nulo si no se pudo leer. */
        suspend fun decodeForOcr(uri: Uri): Bitmap? =
            withContext(Dispatchers.IO) {
                try {
                    decode(uri, OCR_SIDE)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} al preparar el OCR")
                    null
                } catch (e: SecurityException) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} al preparar el OCR")
                    null
                } catch (e: OutOfMemoryError) {
                    Timber.w("ImageProcessor: ${e.javaClass.simpleName} al preparar el OCR")
                    null
                }
            }

        private fun outputDir(): File = File(context.cacheDir, "imagetools").apply { mkdirs() }

        /** Medidas del original ya enderezado (con EXIF de 90/270 grados, ancho y alto se cambian). */
        private fun readSize(uri: Uri): Pair<Int, Int>? {
            val bounds = readBounds(uri) ?: return null
            val swap = readExifOrientation(context, uri) in ROTATED_EXIF
            return if (swap) bounds.second to bounds.first else bounds
        }

        private fun readBounds(uri: Uri): Pair<Int, Int>? {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            return if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
        }

        /** Decodifica reduciendo (potencias de 2) hasta que el lado mayor no pase de [maxSide]; ya enderezada. */
        private fun decode(
            uri: Uri,
            maxSide: Int,
        ): Bitmap? {
            val (w, h) = readBounds(uri) ?: return null
            var sample = 1
            while (max(w, h) / sample > maxSide) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded =
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            return decoded?.let { applyExifOrientation(it, readExifOrientation(context, uri)) }
        }

        private fun apply(
            source: Bitmap,
            operation: ImageOperation,
            original: Pair<Int, Int>,
        ): Bitmap? =
            when (operation) {
                is ImageOperation.Compress -> source
                is ImageOperation.Resize -> resize(source, operation.options, original)
                is ImageOperation.Rotate -> rotate(source, operation.orientation)
                is ImageOperation.Adjust -> adjust(source, operation.options)
                is ImageOperation.RemoveBackground -> source
            }

        /** Recorta el sujeto (reduciendo antes a [BackgroundMath.MAX_SIDE]) y lo pone sobre [fill]. */
        private suspend fun removeBackground(
            source: Bitmap,
            fill: BackgroundFill,
        ): Bitmap {
            val (w, h) = BackgroundMath.targetSize(source.width, source.height)
            val unchanged = w == source.width && h == source.height
            val input = if (unchanged) source else Bitmap.createScaledBitmap(source, w, h, true)
            val cutout =
                try {
                    foreground.extract(input)
                } finally {
                    if (input !== source) input.recycle()
                }
            if (!hasSubject(cutout)) {
                cutout.recycle()
                throw NoSubjectException()
            }
            val color = fill.argb ?: return cutout
            val out = Bitmap.createBitmap(cutout.width, cutout.height, Bitmap.Config.ARGB_8888)
            Canvas(out).apply {
                drawColor(color)
                drawBitmap(cutout, 0f, 0f, null)
            }
            cutout.recycle()
            return out
        }

        private fun hasSubject(cutout: Bitmap): Boolean {
            val probe = Bitmap.createScaledBitmap(cutout, PROBE_SIDE, PROBE_SIDE, true)
            val pixels = IntArray(PROBE_SIDE * PROBE_SIDE)
            probe.getPixels(pixels, 0, PROBE_SIDE, 0, 0, PROBE_SIDE, PROBE_SIDE)
            if (probe !== cutout) probe.recycle()
            return BackgroundMath.hasSubject(IntArray(pixels.size) { pixels[it] ushr ALPHA_SHIFT })
        }

        private fun resize(
            source: Bitmap,
            options: ResizeOptions,
            original: Pair<Int, Int>,
        ): Bitmap? {
            // El destino se calcula sobre el tamaño real del original, no sobre el decodificado (reducido).
            val (w, h) = ImageMath.resizedSize(original.first, original.second, options)
            return when {
                ImageMath.exceedsPixelLimit(w, h) -> null
                w == source.width && h == source.height -> source
                else -> Bitmap.createScaledBitmap(source, w, h, true)
            }
        }

        private fun rotate(
            source: Bitmap,
            orientation: Orientation,
        ): Bitmap {
            if (orientation.isIdentity) return source
            val matrix = Matrix()
            if (orientation.flipped) matrix.postScale(-1f, 1f)
            matrix.postRotate(orientation.rotationDegrees)
            return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }

        private fun adjust(
            source: Bitmap,
            options: AdjustOptions,
        ): Bitmap {
            if (options.isIdentity) return source
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val filter = ColorMatrixColorFilter(ColorMatrix(ImageMath.colorMatrix(options)))
            val paint = Paint().apply { colorFilter = filter }
            Canvas(out).drawBitmap(source, 0f, 0f, paint)
            return out
        }

        private fun encode(
            bitmap: Bitmap,
            format: ImageFormat,
            quality: Int,
            file: File,
        ): Boolean {
            // JPEG no tiene transparencia: lo transparente quedaría negro, así que se compone sobre blanco.
            val flat = if (format == ImageFormat.JPEG && bitmap.hasAlpha()) flattenOnWhite(bitmap) else bitmap
            try {
                return file.outputStream().use { out -> flat.compress(compressFormat(format), quality, out) }
            } finally {
                if (flat !== bitmap) flat.recycle()
            }
        }

        private fun flattenOnWhite(source: Bitmap): Bitmap {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            canvas.drawBitmap(source, 0f, 0f, null)
            return out
        }

        @Suppress("DEPRECATION")
        private fun compressFormat(format: ImageFormat): Bitmap.CompressFormat =
            when (format) {
                ImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageFormat.WEBP ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        Bitmap.CompressFormat.WEBP
                    }
            }

        private companion object {
            /** Lado mayor al decodificar: 4096 px son ~64 MB como ARGB_8888. */
            const val MAX_DECODE_SIDE = 4096
            const val THUMB_SIDE = 768

            /** Suficiente para leer texto pequeño sin gastar más de ~36 MB por imagen. */
            const val OCR_SIDE = 3072
            const val OUTPUT_QUALITY = 92

            /** Lado de la miniatura con la que se comprueba si el recorte dejó algo. */
            const val PROBE_SIDE = 32
            const val ALPHA_SHIFT = 24

            // Orientaciones EXIF que giran 90 o 270 grados (ancho y alto se intercambian).
            val ROTATED_EXIF = setOf(5, 6, 7, 8)
        }
    }
