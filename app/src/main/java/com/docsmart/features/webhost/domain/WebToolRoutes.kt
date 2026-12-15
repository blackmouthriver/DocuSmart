package com.docsmart.features.webhost.domain

import com.docsmart.features.converter.domain.model.ConversionType

/**
 * Herramientas de la web que la app corre embebidas (features/webhost) y cómo llegar a su página
 * empaquetada. La fuente de las rutas es `app/webhost-tools.json` (la usa también la tarea `syncWebAssets`
 * para saber qué copiar del build de la web); `WebToolRoutesTest` comprueba que ambas coincidan.
 */
object WebToolRoutes {
    /** Origen propio con el que se sirven los archivos empaquetados (nunca sale a internet). */
    const val HOST = "appassets.androidplatform.net"

    private const val SPANISH = "es"
    private const val FALLBACK_LANGUAGE = "en"

    /** Herramienta -> (idioma -> nombre de la página). El español no lleva prefijo: `/word-a-pdf`. */
    internal val SLUGS: Map<String, Map<String, String>> =
        mapOf(
            "word-a-pdf" to
                mapOf(
                    "en" to "word-to-pdf",
                    "pt" to "word-para-pdf",
                    "fr" to "word-en-pdf",
                    "it" to "word-in-pdf",
                    "de" to "word-in-pdf",
                    "ca" to "word-a-pdf",
                    "eu" to "wordetik-pdfra",
                    "ru" to "word-to-pdf",
                    "ja" to "word-to-pdf",
                    "ko" to "word-to-pdf",
                    "zh" to "word-to-pdf",
                ),
            "excel-a-pdf" to
                mapOf(
                    "en" to "excel-to-pdf",
                    "pt" to "excel-para-pdf",
                    "fr" to "excel-en-pdf",
                    "it" to "excel-in-pdf",
                    "de" to "excel-in-pdf",
                    "ca" to "excel-a-pdf",
                    "eu" to "exceletik-pdfra",
                    "ru" to "excel-to-pdf",
                    "ja" to "excel-to-pdf",
                    "ko" to "excel-to-pdf",
                    "zh" to "excel-to-pdf",
                ),
            "powerpoint-a-pdf" to
                mapOf(
                    "en" to "powerpoint-to-pdf",
                    "pt" to "powerpoint-para-pdf",
                    "fr" to "powerpoint-en-pdf",
                    "it" to "powerpoint-in-pdf",
                    "de" to "powerpoint-in-pdf",
                    "ca" to "powerpoint-a-pdf",
                    "eu" to "powerpoint-pdfra",
                    "ru" to "powerpoint-to-pdf",
                    "ja" to "powerpoint-to-pdf",
                    "ko" to "powerpoint-to-pdf",
                    "zh" to "powerpoint-to-pdf",
                ),
            "pdf-a-word" to
                mapOf(
                    "en" to "pdf-to-word",
                    "pt" to "pdf-para-word",
                    "fr" to "pdf-en-word",
                    "it" to "pdf-in-word",
                    "de" to "pdf-in-word",
                    "ca" to "pdf-a-word",
                    "eu" to "pdftik-wordera",
                    "ru" to "pdf-to-word",
                    "ja" to "pdf-to-word",
                    "ko" to "pdf-to-word",
                    "zh" to "pdf-to-word",
                ),
        )

    /** Conversiones del Convertidor que se hacen con la herramienta de la web en vez de la nativa. */
    val CONVERSIONS: Map<ConversionType, String> =
        mapOf(
            ConversionType.WORD_TO_PDF to "word-a-pdf",
            ConversionType.EXCEL_TO_PDF to "excel-a-pdf",
            ConversionType.PPT_TO_PDF to "powerpoint-a-pdf",
            ConversionType.PDF_TO_WORD to "pdf-a-word",
        )

    fun isWebTool(tool: String): Boolean = tool in SLUGS

    /** Título de la pantalla de la herramienta, p. ej. "Word → PDF". */
    fun titleFor(tool: String): String =
        CONVERSIONS.entries.firstOrNull { it.value == tool }?.key?.let { "${it.fromFormat} → ${it.toFormat}" } ?: tool

    fun toolFor(type: ConversionType): String? = CONVERSIONS[type]

    /**
     * Ruta de la página de la herramienta para un idioma (`es`, `en`, `pt`...). Un idioma que la web no
     * tiene cae al inglés. null si la herramienta no existe.
     */
    fun pathFor(
        tool: String,
        language: String,
    ): String? {
        val slugs = SLUGS[tool]
        val lang = if (slugs != null && language in slugs) language else FALLBACK_LANGUAGE
        return when {
            slugs == null -> null
            language == SPANISH -> "/$tool"
            else -> "/$lang/${slugs.getValue(lang)}"
        }
    }

    /** Solo se carga el origen propio: cualquier otro host (anuncios, analítica, CDN) se bloquea. */
    fun isOwnHost(host: String?): Boolean = host == HOST
}
