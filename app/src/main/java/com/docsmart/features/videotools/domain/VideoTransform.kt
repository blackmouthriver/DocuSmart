package com.docsmart.features.videotools.domain

private const val QUARTER_TURN = 90f
private const val HALF_TURN = 180

/**
 * Giros y espejos que se pueden aplicar a un video.
 *
 * `counterClockwiseDegrees` sigue la convencion de Media3 (`ScaleAndRotateTransformation`): los grados positivos
 * giran el cuadro en sentido contrario a las agujas del reloj. `scaleX` / `scaleY` en -1 voltean el cuadro.
 */
enum class VideoTransform(
    val counterClockwiseDegrees: Float,
    val scaleX: Float,
    val scaleY: Float,
    /** Sufijo neutro (sin idioma) que se agrega al nombre del archivo de salida. */
    val suffix: String,
) {
    ROTATE_RIGHT(-QUARTER_TURN, 1f, 1f, "rotate-right"),
    ROTATE_LEFT(QUARTER_TURN, 1f, 1f, "rotate-left"),
    ROTATE_180(2 * QUARTER_TURN, 1f, 1f, "rotate-180"),
    FLIP_HORIZONTAL(0f, -1f, 1f, "flip-horizontal"),
    FLIP_VERTICAL(0f, 1f, -1f, "flip-vertical"),
    ;

    /** `true` si el video queda con el ancho y el alto intercambiados. */
    val swapsDimensions: Boolean get() = counterClockwiseDegrees.toInt() % HALF_TURN != 0

    companion object {
        const val DEFAULT_BASE_NAME = "video"
        private const val MAX_BASE_LENGTH = 80

        /** Nombre del MP4 de salida: el del original sin extension, mas el sufijo de la transformacion. */
        fun outputName(
            inputName: String,
            transform: VideoTransform,
        ): String {
            val dot = inputName.lastIndexOf('.')
            val withoutExtension = if (dot >= 0) inputName.substring(0, dot) else inputName
            val base =
                withoutExtension
                    .map { if (it.isLetterOrDigit() || it in "-_ ") it else '_' }
                    .joinToString("")
                    .trim()
                    .take(MAX_BASE_LENGTH)
                    .ifEmpty { DEFAULT_BASE_NAME }
            return "${base}_${transform.suffix}.mp4"
        }
    }
}
