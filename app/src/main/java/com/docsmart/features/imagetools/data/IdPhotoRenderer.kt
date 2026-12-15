package com.docsmart.features.imagetools.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.docsmart.features.imagetools.domain.CropFraction
import com.docsmart.features.imagetools.domain.IdLayout
import com.docsmart.features.imagetools.domain.IdPhotoFraming
import com.docsmart.features.imagetools.domain.IdPhotoMath
import com.docsmart.features.imagetools.domain.IdPhotoSheet
import com.docsmart.features.imagetools.domain.IdSize
import com.docsmart.features.imagetools.domain.SubjectMask
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Arma la foto tamaño documento: encuadra la cabeza con la silueta del sujeto, cambia el fondo si se pidió, deja la
 * foto a 300 ppp y, si se eligió, la repite en una hoja de 10 × 15 cm.
 */
class IdPhotoRenderer
    @Inject
    constructor(
        private val cutter: SubjectCutter,
    ) {
        suspend fun render(
            source: Bitmap,
            operation: ImageOperation.IdPhoto,
        ): Bitmap {
            val (width, height) = IdPhotoMath.pixels(operation.size)
            val cutout = cutoutOrNull(source, required = operation.fill != null)
            try {
                val frame = frameOf(cutout, source, width.toDouble() / height)
                // Con un fondo nuevo se recorta de la silueta (ya sin fondo); si no, de la foto original.
                val base = if (operation.fill != null) cutout ?: source else source
                val photo = drawPhoto(base, frame, width, height, operation.fill?.argb ?: Color.WHITE)
                return if (operation.layout == IdLayout.SHEET) sheetOf(photo, operation.size) else photo
            } finally {
                cutout?.recycle()
            }
        }

        /**
         * La silueta del sujeto. Si el fondo no se va a cambiar, que falle el modelo no impide la foto (se
         * encuadra sin la silueta); si se va a cambiar, el error llega al usuario.
         */
        private suspend fun cutoutOrNull(
            source: Bitmap,
            required: Boolean,
        ): Bitmap? =
            try {
                cutter.cut(source)
            } catch (e: BackgroundFailure) {
                if (required) throw e
                null
            }

        private fun frameOf(
            cutout: Bitmap?,
            source: Bitmap,
            aspect: Double,
        ): CropFraction =
            cutout?.let { IdPhotoFraming.frameFromMask(maskOf(it), aspect) }
                ?: IdPhotoFraming.portraitCrop(source.width, source.height, aspect)

        private fun maskOf(cutout: Bitmap): SubjectMask {
            val scale = max(1.0, max(cutout.width, cutout.height).toDouble() / MASK_SIDE)
            val w = max(1, (cutout.width / scale).roundToInt())
            val h = max(1, (cutout.height / scale).roundToInt())
            val same = w == cutout.width && h == cutout.height
            val small = if (same) cutout else Bitmap.createScaledBitmap(cutout, w, h, true)
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            if (small !== cutout) small.recycle()
            return SubjectMask(IntArray(pixels.size) { pixels[it] ushr ALPHA_SHIFT }, w, h)
        }

        private fun drawPhoto(
            base: Bitmap,
            frame: CropFraction,
            width: Int,
            height: Int,
            background: Int,
        ): Bitmap {
            val left = (frame.x * base.width).roundToInt().coerceIn(0, base.width - 1)
            val top = (frame.y * base.height).roundToInt().coerceIn(0, base.height - 1)
            val cropW = (frame.w * base.width).roundToInt().coerceIn(1, base.width - left)
            val cropH = (frame.h * base.height).roundToInt().coerceIn(1, base.height - top)
            val piece = Bitmap.createBitmap(base, left, top, cropW, cropH)
            val scaled = downscale(piece, width, height)
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            Canvas(out).apply {
                drawColor(background)
                drawBitmap(scaled, null, Rect(0, 0, width, height), paint)
            }
            if (scaled !== piece) scaled.recycle()
            if (piece !== base) piece.recycle()
            return out
        }

        /** Reduce a la mitad mientras sobre el doble de lo pedido: un salto grande de una vez deja dientes. */
        private fun downscale(
            source: Bitmap,
            width: Int,
            height: Int,
        ): Bitmap {
            var current = source
            while (current.width >= width * 2 && current.height >= height * 2) {
                val next = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
                if (current !== source) current.recycle()
                current = next
            }
            return current
        }

        /** Hoja con todas las copias que quepan y una línea suave para recortar; si no cabe ninguna, la foto sola. */
        private fun sheetOf(
            photo: Bitmap,
            size: IdSize,
        ): Bitmap {
            val layout = IdPhotoSheet.sheetLayout(size)
            if (layout.cells.isEmpty()) return photo
            val out =
                Bitmap.createBitmap(
                    IdPhotoMath.mmToPx(layout.sheet.widthMm),
                    IdPhotoMath.mmToPx(layout.sheet.heightMm),
                    Bitmap.Config.ARGB_8888,
                )
            val line =
                Paint().apply {
                    style = Paint.Style.STROKE
                    color = CUT_LINE
                    strokeWidth = 1f
                }
            Canvas(out).apply {
                drawColor(Color.WHITE)
                layout.cells.forEach { cell ->
                    val x = IdPhotoMath.mmToOffset(cell.xMm).toFloat()
                    val y = IdPhotoMath.mmToOffset(cell.yMm).toFloat()
                    drawBitmap(photo, x, y, null)
                    drawRect(x - HALF, y - HALF, x + photo.width + HALF, y + photo.height + HALF, line)
                }
            }
            photo.recycle()
            return out
        }

        private companion object {
            /** Lado mayor de la silueta con la que se busca la cabeza: basta y es rápida. */
            const val MASK_SIDE = 256
            const val ALPHA_SHIFT = 24
            const val CUT_LINE = 0xFFC8C8C8.toInt()
            const val HALF = 0.5f
        }
    }
