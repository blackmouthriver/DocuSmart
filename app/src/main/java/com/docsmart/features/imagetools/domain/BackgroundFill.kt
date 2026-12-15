package com.docsmart.features.imagetools.domain

/** Fondo con el que queda la imagen al quitar el original; [argb] nulo = transparente (solo PNG o WebP). */
enum class BackgroundFill(
    val argb: Int?,
) {
    TRANSPARENT(null),
    WHITE(0xFFFFFFFF.toInt()),
    LIGHT_BLUE(0xFFD6E6F5.toInt()),
    LIGHT_GRAY(0xFFE6E6E6.toInt()),
    ;

    val isTransparent: Boolean get() = argb == null
}

/** Cálculos del quitafondos que no dependen de Android. */
object BackgroundMath {
    /** Lado mayor con el que se procesa: el modelo trabaja a menor resolución y así no se agota la memoria. */
    const val MAX_SIDE = 2048

    /** Fracción mínima de píxeles visibles para dar por buena la silueta (2 %). */
    private const val MIN_VISIBLE_FRACTION = 0.02

    /** Opacidad (0 a 255) a partir de la cual un píxel cuenta como parte del sujeto. */
    private const val VISIBLE_ALPHA = 32

    fun hasSubject(alphas: IntArray): Boolean {
        if (alphas.isEmpty()) return false
        val visible = alphas.count { it >= VISIBLE_ALPHA }
        return visible.toDouble() / alphas.size >= MIN_VISIBLE_FRACTION
    }

    /** Medidas reducidas para que el lado mayor no pase de [MAX_SIDE], sin agrandar nunca. */
    fun targetSize(
        width: Int,
        height: Int,
    ): Pair<Int, Int> {
        val longest = maxOf(width, height)
        if (longest <= MAX_SIDE) return width to height
        val scale = MAX_SIDE.toDouble() / longest
        return maxOf(1, (width * scale).toInt()) to maxOf(1, (height * scale).toInt())
    }
}
