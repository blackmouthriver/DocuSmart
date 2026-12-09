package com.docsmart.features.imagetools.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Formato de salida de las herramientas de imagen. */
enum class ImageFormat(
    val extension: String,
    val mime: String,
    val lossy: Boolean,
) {
    JPEG("jpg", "image/jpeg", true),
    PNG("png", "image/png", false),
    WEBP("webp", "image/webp", true),
    ;

    companion object {
        /** Formato que conserva el archivo original; lo desconocido sale como JPEG (PNG si tiene transparencia). */
        fun fromName(
            fileName: String,
            hasAlpha: Boolean,
        ): ImageFormat =
            when (fileName.substringAfterLast('.', "").lowercase()) {
                "png" -> PNG
                "webp" -> WEBP
                "jpg", "jpeg" -> JPEG
                else -> if (hasAlpha) PNG else JPEG
            }
    }
}

enum class ResizeMode { PERCENT, MAX_SIDE, EXACT }

data class ResizeOptions(
    val mode: ResizeMode = ResizeMode.PERCENT,
    val percent: Int = 50,
    val maxSide: Int = 1280,
    val width: Int = 1024,
    val height: Int = 768,
    val keepRatio: Boolean = true,
)

/** Ajustes de color: cada valor va de -100 a 100 (0 = sin cambio). */
data class AdjustOptions(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val grayscale: Boolean = false,
) {
    val isIdentity: Boolean get() = brightness == 0 && contrast == 0 && saturation == 0 && !grayscale
}

object ImageMath {
    const val MIN_SIDE = 1
    const val MAX_SIDE = 16_000
    const val MIN_PERCENT = 1
    const val MAX_PERCENT = 400
    const val MIN_QUALITY = 10
    const val MAX_QUALITY = 100
    const val ADJUST_RANGE = 100

    /** Tope de píxeles del resultado (~100 MB como ARGB_8888): por encima, un teléfono modesto se queda sin memoria. */
    const val MAX_PIXELS = 25_000_000L

    private const val GRAY_R = 0.213f
    private const val GRAY_G = 0.715f
    private const val GRAY_B = 0.072f
    private const val FULL_SCALE = 255f
    private const val HALF_SCALE = 128f
    private const val PERCENT_BASE = 100f
    private const val MATRIX_SIZE = 20

    /** Tamaño final (ancho, alto) tras aplicar [options] a una imagen de [width] x [height]. */
    fun resizedSize(
        width: Int,
        height: Int,
        options: ResizeOptions,
    ): Pair<Int, Int> {
        require(width > 0 && height > 0) { "tamaño inválido" }
        val (w, h) =
            when (options.mode) {
                ResizeMode.PERCENT -> scaled(width, height, options.percent / PERCENT_BASE)
                ResizeMode.MAX_SIDE -> scaled(width, height, options.maxSide.toFloat() / max(width, height))
                ResizeMode.EXACT -> exactSize(width, height, options)
            }
        return clampSide(w) to clampSide(h)
    }

    private fun scaled(
        width: Int,
        height: Int,
        factor: Float,
    ): Pair<Int, Int> = (width * factor).roundToInt() to (height * factor).roundToInt()

    private fun exactSize(
        width: Int,
        height: Int,
        options: ResizeOptions,
    ): Pair<Int, Int> =
        if (options.keepRatio) {
            // Cabe dentro del recuadro pedido sin deformarse.
            scaled(width, height, min(options.width.toFloat() / width, options.height.toFloat() / height))
        } else {
            options.width to options.height
        }

    fun exceedsPixelLimit(
        width: Int,
        height: Int,
    ): Boolean = width.toLong() * height > MAX_PIXELS

    private fun clampSide(value: Int): Int = value.coerceIn(MIN_SIDE, MAX_SIDE)

    /** Nombre de salida: `foto.png` + `resized` + JPEG -> `foto-resized.jpg`. */
    fun outputName(
        original: String,
        suffix: String,
        format: ImageFormat,
    ): String {
        val base = original.substringBeforeLast('.', original).trim().ifEmpty { "image" }
        return "$base-$suffix.${format.extension}"
    }

    /** Matriz 4x5 (formato de `android.graphics.ColorMatrix`) para [options]. */
    fun colorMatrix(options: AdjustOptions): FloatArray {
        val saturation = if (options.grayscale) 0f else (ADJUST_RANGE + options.saturation) / PERCENT_BASE
        val contrast = (ADJUST_RANGE + options.contrast) / PERCENT_BASE
        val brightness = options.brightness / PERCENT_BASE * FULL_SCALE
        // Primero saturación, después contraste alrededor del gris medio y por último brillo.
        val sat = saturationMatrix(saturation)
        val con = contrastBrightnessMatrix(contrast, brightness)
        return multiply(con, sat)
    }

    private fun saturationMatrix(s: Float): FloatArray {
        val inv = 1f - s
        val r = GRAY_R * inv
        val g = GRAY_G * inv
        val b = GRAY_B * inv
        return floatArrayOf(
            r + s, g, b, 0f, 0f,
            r, g + s, b, 0f, 0f,
            r, g, b + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    private fun contrastBrightnessMatrix(
        contrast: Float,
        brightness: Float,
    ): FloatArray {
        val shift = HALF_SCALE * (1f - contrast) + brightness
        return floatArrayOf(
            contrast, 0f, 0f, 0f, shift,
            0f, contrast, 0f, 0f, shift,
            0f, 0f, contrast, 0f, shift,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Aplica primero [second] y después [first] (como `ColorMatrix.postConcat`, al revés de lo escrito). */
    internal fun multiply(
        first: FloatArray,
        second: FloatArray,
    ): FloatArray {
        val out = FloatArray(MATRIX_SIZE)
        for (row in 0 until 4) {
            for (col in 0 until 5) {
                var sum = 0f
                for (k in 0 until 4) sum += first[row * 5 + k] * second[k * 5 + col]
                if (col == 4) sum += first[row * 5 + 4]
                out[row * 5 + col] = sum
            }
        }
        return out
    }
}

/**
 * Giro y espejo acumulados: primero el espejo horizontal (si [flipped]) y después [quarterTurns] giros
 * de 90 grados a la derecha.
 */
data class Orientation(
    val quarterTurns: Int = 0,
    val flipped: Boolean = false,
) {
    val rotationDegrees: Float get() = quarterTurns * QUARTER
    val swapsAxes: Boolean get() = quarterTurns % 2 != 0
    val isIdentity: Boolean get() = quarterTurns == 0 && !flipped

    fun rotateRight() = copy(quarterTurns = (quarterTurns + 1) % TURNS)

    fun rotateLeft() = copy(quarterTurns = (quarterTurns + TURNS - 1) % TURNS)

    fun flipHorizontal() = Orientation((TURNS - quarterTurns) % TURNS, !flipped)

    // Espejo vertical = espejo horizontal + media vuelta.
    fun flipVertical(): Orientation {
        val horizontal = flipHorizontal()
        return horizontal.copy(quarterTurns = (horizontal.quarterTurns + 2) % TURNS)
    }

    private companion object {
        const val TURNS = 4
        const val QUARTER = 90f
    }
}
