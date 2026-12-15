package com.docsmart.core.pdf

import android.annotation.SuppressLint
import android.content.Context
import com.docsmart.R
import com.itextpdf.io.font.PdfEncodings
import com.itextpdf.io.font.constants.StandardFonts
import com.itextpdf.kernel.font.PdfFont
import com.itextpdf.kernel.font.PdfFontFactory
import com.itextpdf.kernel.font.PdfFontFactory.EmbeddingStrategy
import com.itextpdf.kernel.pdf.canvas.PdfCanvas
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.element.Text
import timber.log.Timber
import java.io.File
import java.util.Locale

/**
 * Fuente por defecto de iText (Helvetica/WinAnsi) descarta en silencio todo lo que no
 * sea Latin-1: cirílico, griego, chino, japonés, coreano, parte del polaco y símbolos.
 * Esta cadena elige, carácter por carácter, la primera fuente que sí tiene el glifo:
 * Inter (incluida en la app: latino, cirílico, griego), las fuentes CJK y de símbolos
 * del sistema Android (sin aumentar el peso de la app) y, al final, Helvetica.
 *
 * Las fuentes del sistema se cargan solo cuando una anterior no cubre el carácter, y
 * un carácter que ninguna cubre se escribe como "?" en vez de desaparecer.
 * Una instancia sirve para UN solo documento (un PdfFont pertenece a su PdfDocument).
 */
class PdfFontChain internal constructor(
    loaders: List<() -> PdfFont?>,
) {
    class Run(
        val text: String,
        val font: PdfFont,
    )

    private class Slot(private val load: () -> PdfFont?) {
        private var tried = false
        private var font: PdfFont? = null

        fun get(): PdfFont? {
            if (!tried) {
                tried = true
                font = load()
            }
            return font
        }
    }

    private val slots = loaders.map { Slot(it) }

    private fun fontFor(codePoint: Int): PdfFont? =
        slots.firstNotNullOfOrNull { slot ->
            slot.get()?.takeIf {
                it.containsGlyph(
                    codePoint,
                )
            }
        }

    private fun isNeutral(codePoint: Int) = Character.isWhitespace(codePoint) || Character.isISOControl(codePoint)

    /** Indica si todos los caracteres visibles del texto tienen glifo en alguna fuente. */
    fun supports(text: String): Boolean = text.codePoints().toArray().all { isNeutral(it) || fontFor(it) != null }

    fun runs(text: String): List<Run> {
        val fallback = fontFor('?'.code) ?: return emptyList()
        val runs = mutableListOf<Run>()
        var currentFont: PdfFont? = null
        val current = StringBuilder()

        fun flush() {
            val font = currentFont
            if (font != null && current.isNotEmpty()) runs.add(Run(current.toString(), font))
            current.setLength(0)
        }
        text.codePoints().toArray().forEach { codePoint ->
            val font = if (isNeutral(codePoint)) currentFont ?: fallback else fontFor(codePoint)
            val chosen = font ?: fallback
            if (chosen !== currentFont) {
                flush()
                currentFont = chosen
            }
            current.appendCodePoint(if (font == null) '?'.code else codePoint)
        }
        flush()
        return runs
    }

    fun width(
        text: String,
        fontSize: Float,
    ): Float = runs(text).sumOf { it.font.getWidth(it.text, fontSize).toDouble() }.toFloat()

    /** Párrafo con cada tramo en su fuente; el tamaño, negrita y color los pone quien llama. */
    fun paragraph(text: String): Paragraph {
        val paragraph = Paragraph()
        runs(text).forEach { paragraph.add(Text(it.text).setFont(it.font)) }
        return paragraph
    }

    /** Escribe el texto dentro de un bloque BT/ET ya abierto, cambiando de fuente por tramo. */
    fun showText(
        canvas: PdfCanvas,
        text: String,
        fontSize: Float,
    ) {
        runs(text).forEach { run ->
            canvas.setFontAndSize(run.font, fontSize).showText(run.text)
        }
    }

    internal class SystemFont(
        val path: String,
        val ttcIndex: Int = -1,
    )

    companion object {
        private const val TAG = "PdfFontChain"
        private const val SYSTEM_FONTS_DIR = "/system/fonts/"

        // Índices del Noto Sans CJK del sistema: 0 japonés, 1 coreano, 2 chino simplificado,
        // 3 chino tradicional, 4 Hong Kong. Importa porque el mismo ideograma se dibuja distinto.
        private const val CJK_JAPANESE = 0
        private const val CJK_KOREAN = 1
        private const val CJK_SIMPLIFIED = 2
        private const val CJK_TRADITIONAL = 3

        fun create(
            context: Context,
            locale: Locale = Locale.getDefault(),
        ): PdfFontChain = create(context, defaultSystemFonts(locale))

        internal fun create(
            context: Context,
            systemFonts: List<SystemFont>,
        ): PdfFontChain {
            val loaders = mutableListOf<() -> PdfFont?>()
            loaders.add { loadBundledInter(context) }
            loaders.add { PdfFontFactory.createFont(StandardFonts.HELVETICA) }
            systemFonts.forEach { spec -> loaders.add { loadSystemFont(spec) } }
            return PdfFontChain(loaders)
        }

        internal fun defaultSystemFonts(locale: Locale): List<SystemFont> {
            val cjkIndex =
                when (locale.language) {
                    "ko" -> CJK_KOREAN
                    "zh" -> if (locale.country in setOf("TW", "HK", "MO")) CJK_TRADITIONAL else CJK_SIMPLIFIED
                    else -> CJK_JAPANESE
                }
            return listOf(
                SystemFont("${SYSTEM_FONTS_DIR}NotoSansCJK-Regular.ttc", cjkIndex),
                SystemFont("${SYSTEM_FONTS_DIR}DroidSansFallbackFull.ttf"),
                SystemFont("${SYSTEM_FONTS_DIR}DroidSansFallback.ttf"),
                SystemFont("${SYSTEM_FONTS_DIR}NotoSansSymbols-Regular-Subsetted.ttf"),
                SystemFont("${SYSTEM_FONTS_DIR}NotoSansSymbols-Regular-Subsetted2.ttf"),
                SystemFont("${SYSTEM_FONTS_DIR}NotoSansSymbols2-Regular.ttf"),
                SystemFont("${SYSTEM_FONTS_DIR}NotoSansMath-Regular.ttf"),
            )
        }

        // res/font/inter.ttf se lee como bytes con openRawResource (funciona con cualquier archivo de res/):
        // lint espera un recurso raw, pero así iText recibe el TTF sin pasar por Typeface.
        @SuppressLint("ResourceType")
        @Suppress("TooGenericExceptionCaught")
        private fun loadBundledInter(context: Context): PdfFont? =
            try {
                val bytes = context.resources.openRawResource(R.font.inter).use { it.readBytes() }
                PdfFontFactory.createFont(bytes, PdfEncodings.IDENTITY_H, EmbeddingStrategy.FORCE_EMBEDDED)
            } catch (e: Exception) {
                Timber.w("$TAG: no se pudo cargar Inter: ${e.javaClass.simpleName}")
                null
            }

        @Suppress("TooGenericExceptionCaught")
        private fun loadSystemFont(spec: SystemFont): PdfFont? =
            try {
                if (!File(spec.path).isFile) {
                    null
                } else if (spec.ttcIndex >= 0) {
                    PdfFontFactory.createTtcFont(
                        spec.path,
                        spec.ttcIndex,
                        PdfEncodings.IDENTITY_H,
                        EmbeddingStrategy.FORCE_EMBEDDED,
                        true,
                    )
                } else {
                    PdfFontFactory.createFont(spec.path, PdfEncodings.IDENTITY_H, EmbeddingStrategy.FORCE_EMBEDDED)
                }
            } catch (e: Exception) {
                Timber.w("$TAG: no se pudo cargar ${File(spec.path).name}: ${e.javaClass.simpleName}")
                null
            }
    }
}
