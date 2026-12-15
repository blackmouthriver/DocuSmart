package com.docsmart.features.imagetools.data

import android.graphics.Bitmap
import android.graphics.Canvas
import com.docsmart.features.imagetools.domain.BackgroundFill
import com.docsmart.features.imagetools.domain.BackgroundMath
import javax.inject.Inject

/** Recorta el sujeto de una foto con [ForegroundExtractor] (reduciendo antes a [BackgroundMath.MAX_SIDE]). */
class SubjectCutter
    @Inject
    constructor(
        private val foreground: ForegroundExtractor,
    ) {
        /** Sujeto sobre fondo transparente, o [NoSubjectException] si no quedó nada. [source] no se toca. */
        suspend fun cut(source: Bitmap): Bitmap {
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
            return cutout
        }

        /** El sujeto sobre [fill]; con fondo transparente queda tal cual. */
        suspend fun removeBackground(
            source: Bitmap,
            fill: BackgroundFill,
        ): Bitmap {
            val cutout = cut(source)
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

        private companion object {
            /** Lado de la miniatura con la que se comprueba si el recorte dejó algo. */
            const val PROBE_SIDE = 32
            const val ALPHA_SHIFT = 24
        }
    }
