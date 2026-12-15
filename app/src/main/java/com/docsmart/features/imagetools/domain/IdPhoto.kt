package com.docsmart.features.imagetools.domain

import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Medida de la foto en milímetros. */
data class IdSize(
    val widthMm: Double,
    val heightMm: Double,
)

/** Medidas de documento más pedidas. */
enum class IdPreset(
    val size: IdSize,
) {
    P35X45(IdSize(35.0, 45.0)),
    P50X50(IdSize(50.8, 50.8)),
    P30X40(IdSize(30.0, 40.0)),
    P40X50(IdSize(40.0, 50.0)),
    P25X30(IdSize(25.0, 30.0)),
}

/** Una sola foto o una hoja de 10 × 15 cm con todas las copias que quepan. */
enum class IdLayout { SINGLE, SHEET }

/** Lo que se elige en la pantalla; [background] nulo = dejar el fondo original. */
data class IdPhotoOptions(
    val preset: IdPreset = IdPreset.P35X45,
    val custom: Boolean = false,
    val customWidthMm: Int = 35,
    val customHeightMm: Int = 45,
    val background: BackgroundFill? = BackgroundFill.WHITE,
    val layout: IdLayout = IdLayout.SINGLE,
) {
    /** La medida elegida; la escrita a mano se lleva a los límites [IdPhotoMath.MIN_MM]..[IdPhotoMath.MAX_MM]. */
    val size: IdSize
        get() =
            if (custom) {
                IdSize(IdPhotoMath.clampMm(customWidthMm).toDouble(), IdPhotoMath.clampMm(customHeightMm).toDouble())
            } else {
                preset.size
            }
}

/** Recuadro dentro de una imagen, en fracciones (0 a 1) de su ancho y su alto. */
data class CropFraction(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
)

data class SheetCell(
    val xMm: Double,
    val yMm: Double,
)

data class SheetLayout(
    val sheet: IdSize,
    val cols: Int,
    val rows: Int,
    val cells: List<SheetCell>,
)

/** Silueta de la persona: un valor de opacidad (0 a 255) por píxel, fila por fila. */
class SubjectMask(
    private val alpha: IntArray,
    val width: Int,
    val height: Int,
) {
    /** Primer y último píxel visible de la fila [y], o nulo si no hay ninguno. */
    fun span(y: Int): IntRange? {
        var first = -1
        var last = -1
        for (x in 0 until width) {
            if (alpha[y * width + x] > VISIBLE) {
                if (first < 0) first = x
                last = x
            }
        }
        return if (first < 0) null else first..last
    }

    private companion object {
        const val VISIBLE = 127
    }
}

/** Cálculos de «Foto tamaño documento» que no dependen de Android. */
object IdPhotoMath {
    /** Resolución de impresión: a 300 ppp la foto sale de su medida exacta en cualquier impresora. */
    const val DPI = 300
    const val MIN_MM = 10
    const val MAX_MM = 150

    private const val MM_PER_INCH = 25.4

    fun clampMm(value: Int): Int = value.coerceIn(MIN_MM, MAX_MM)

    fun mmToPx(
        mm: Double,
        dpi: Int = DPI,
    ): Int = max(1, (mm / MM_PER_INCH * dpi).roundToInt())

    /** Posición en píxeles de una distancia en mm (puede ser 0). */
    fun mmToOffset(
        mm: Double,
        dpi: Int = DPI,
    ): Int = (mm / MM_PER_INCH * dpi).roundToInt()

    fun pixels(size: IdSize): Pair<Int, Int> = mmToPx(size.widthMm) to mmToPx(size.heightMm)

    /** «35 × 45» o «50,8 × 50,8» (con la coma o el punto del idioma). */
    fun formatMm(
        size: IdSize,
        locale: Locale,
    ): String {
        fun number(value: Double) = String.format(locale, "%.1f", value).trimEnd('0').trimEnd('.', ',')
        return "${number(size.widthMm)} × ${number(size.heightMm)}"
    }
}

/** Encuadre de la cabeza dentro de la foto. */
object IdPhotoFraming {
    /** Parte de la foto que ocupa la cabeza (de la coronilla a la barbilla), como piden los pasaportes. */
    private const val HEAD_RATIO = 0.72

    /** Espacio sobre la cabeza, en fracción del alto de la foto. */
    private const val TOP_MARGIN = 0.09

    /** De la coronilla a la barbilla hay, más o menos, 1,3 veces el ancho de la cabeza. */
    private const val HEAD_HEIGHT_PER_WIDTH = 1.3
    private const val MIN_ROW_FRACTION = 0.02
    private const val SHOULDER_JUMP = 1.5
    private const val SHOULDER_AFTER = 0.8
    private const val HEAD_SCAN = 1.6
    private const val PORTRAIT_BIAS = 0.3

    /**
     * Recuadro más grande con esa proporción (ancho / alto), centrado a lo ancho y algo por encima del
     * centro: en un retrato la cara suele estar en la parte de arriba.
     */
    fun portraitCrop(
        imageWidth: Int,
        imageHeight: Int,
        aspect: Double,
    ): CropFraction {
        val imageAspect = imageWidth.toDouble() / imageHeight
        return if (aspect >= imageAspect) {
            val h = imageAspect / aspect
            CropFraction(0.0, (1 - h) * PORTRAIT_BIAS, 1.0, h)
        } else {
            val w = aspect / imageAspect
            CropFraction((1 - w) / 2, 0.0, w, 1.0)
        }
    }

    private class Head(
        val width: Int,
        val centerX: Double,
    )

    /**
     * Encuadre con la cabeza a la medida: busca la coronilla (primera fila con persona), el ancho de la cabeza
     * (antes de que la silueta se ensanche en los hombros) y su centro, y arma el recuadro con la proporción
     * [aspect]. Nulo si no hay persona.
     */
    fun frameFromMask(
        mask: SubjectMask,
        aspect: Double,
    ): CropFraction? {
        val top = firstRow(mask)
        val head = top?.let { headOf(mask, it) }
        return if (top == null || head == null) null else frameFor(mask, top, head, aspect)
    }

    private fun firstRow(mask: SubjectMask): Int? {
        val minWidth = max(2.0, mask.width * MIN_ROW_FRACTION)
        return (0 until mask.height).firstOrNull { y ->
            mask.span(y)?.let { (it.last - it.first + 1) >= minWidth } == true
        }
    }

    private fun headOf(
        mask: SubjectMask,
        top: Int,
    ): Head? {
        var headWidth = 0
        var sumCenter = 0.0
        var rows = 0
        var y = top
        var scanning = true
        while (scanning && y < mask.height) {
            val span = mask.span(y)
            val width = span?.let { it.last - it.first + 1 } ?: 0
            val below = y - top
            val shoulders = headWidth > 0 && below > headWidth * SHOULDER_AFTER && width > headWidth * SHOULDER_JUMP
            if (span == null || shoulders) {
                scanning = false
            } else {
                headWidth = max(headWidth, width)
                sumCenter += (span.first + span.last) / 2.0
                rows++
                scanning = below <= headWidth * HEAD_SCAN
                y++
            }
        }
        return if (rows == 0 || headWidth < 2) null else Head(headWidth, sumCenter / rows)
    }

    private fun frameFor(
        mask: SubjectMask,
        top: Int,
        head: Head,
        aspect: Double,
    ): CropFraction {
        val w = mask.width.toDouble()
        val h = mask.height.toDouble()
        var frameH = head.width * HEAD_HEIGHT_PER_WIDTH / HEAD_RATIO
        var frameW = frameH * aspect
        // Si no cabe en la foto, se achica todo (la cabeza queda algo más grande, pero entera).
        val shrink = minOf(1.0, w / frameW, h / frameH)
        frameH *= shrink
        frameW *= shrink
        val x = min(max(0.0, head.centerX - frameW / 2), w - frameW)
        val y = min(max(0.0, top - TOP_MARGIN * frameH), h - frameH)
        return CropFraction(x / w, y / h, frameW / w, frameH / h)
    }
}

/** Hoja de impresión con copias de la foto. */
object IdPhotoSheet {
    /** Hoja de papel fotográfico «10 × 15» (4 × 6 pulgadas), en mm. */
    val PRINT_SHEET = IdSize(101.6, 152.4)

    /** Cuántas copias caben y dónde van, centradas, con separación para recortar. */
    fun sheetLayout(
        photo: IdSize,
        sheet: IdSize = PRINT_SHEET,
        gap: Double = 2.0,
        margin: Double = 3.0,
    ): SheetLayout {
        val short = min(sheet.widthMm, sheet.heightMm)
        val long = max(sheet.widthMm, sheet.heightMm)
        val portrait = fit(photo, IdSize(short, long), gap, margin)
        val landscape = fit(photo, IdSize(long, short), gap, margin)
        return if (landscape.cells.size > portrait.cells.size) landscape else portrait
    }

    private fun fit(
        photo: IdSize,
        sheet: IdSize,
        gap: Double,
        margin: Double,
    ): SheetLayout {
        val cols = max(0, floor((sheet.widthMm - 2 * margin + gap) / (photo.widthMm + gap)).toInt())
        val rows = max(0, floor((sheet.heightMm - 2 * margin + gap) / (photo.heightMm + gap)).toInt())
        val x0 = (sheet.widthMm - cols * photo.widthMm - max(0, cols - 1) * gap) / 2
        val y0 = (sheet.heightMm - rows * photo.heightMm - max(0, rows - 1) * gap) / 2
        val cells =
            (0 until rows).flatMap { r ->
                (0 until cols).map { c -> SheetCell(x0 + c * (photo.widthMm + gap), y0 + r * (photo.heightMm + gap)) }
            }
        return SheetLayout(sheet, cols, rows, cells)
    }
}

/** Resolución (puntos por pulgada) dentro de un JPG. */
object JpegDpi {
    private const val JFIF_LENGTH = 18
    private const val JPEG_BYTE = 0xFF
    private const val SOI = 0xD8
    private const val APP0 = 0xE0
    private const val MAX_DPI = 65535

    /**
     * Marca el JPG con su resolución (JFIF, en puntos por pulgada) para que al imprimirlo salga de su tamaño
     * real. El codificador de Android lo deja sin unidades; si no trae cabecera JFIF, se agrega.
     */
    fun withDpi(
        jpeg: ByteArray,
        dpi: Int = IdPhotoMath.DPI,
    ): ByteArray {
        require(jpeg.size >= 4 && jpeg.u(0) == JPEG_BYTE && jpeg.u(1) == SOI) { "No es un JPG" }
        val d = dpi.coerceIn(1, MAX_DPI)
        val hi = (d shr 8).toByte()
        val lo = (d and JPEG_BYTE).toByte()
        val hasJfif = jpeg.size >= JFIF_LENGTH && jpeg.u(2) == JPEG_BYTE && jpeg.u(3) == APP0 && jpeg.isJfifAt6()
        if (hasJfif) {
            val out = jpeg.copyOf()
            out[13] = 1 // unidades: puntos por pulgada
            out[14] = hi
            out[15] = lo
            out[16] = hi
            out[17] = lo
            return out
        }
        val app0 =
            byteArrayOf(
                0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01, 0x01, 0x01,
                hi, lo, hi, lo, 0x00, 0x00,
            )
        return jpeg.copyOfRange(0, 2) + app0 + jpeg.copyOfRange(2, jpeg.size)
    }

    private fun ByteArray.u(index: Int): Int = this[index].toInt() and JPEG_BYTE

    private fun ByteArray.isJfifAt6(): Boolean = String(this, 6, 5, Charsets.ISO_8859_1) == "JFIF\u0000"
}
