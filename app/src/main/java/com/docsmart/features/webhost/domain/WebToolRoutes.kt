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
    internal val SLUGS: Map<String, Map<String, String>> = WEB_TOOL_SLUGS

    /** Conversiones del Convertidor que se hacen con la herramienta de la web en vez de la nativa. */
    val CONVERSIONS: Map<ConversionType, String> =
        mapOf(
            ConversionType.WORD_TO_PDF to "word-a-pdf",
            ConversionType.EXCEL_TO_PDF to "excel-a-pdf",
            ConversionType.PPT_TO_PDF to "powerpoint-a-pdf",
            ConversionType.PDF_TO_WORD to "pdf-a-word",
        )

    fun isWebTool(tool: String): Boolean = tool in SLUGS

    /** Título de una conversión del Convertidor, p. ej. "Word → PDF"; null si la herramienta no es una. */
    fun conversionTitleFor(tool: String): String? =
        CONVERSIONS.entries.firstOrNull { it.value == tool }?.key?.let { "${it.fromFormat} → ${it.toFormat}" }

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

    /**
     * Página "Todas las herramientas" de cada idioma (nombre sin prefijo de idioma). Aloja el panel de Smarthy
     * cuando la persona lo abre fuera de una herramienta de la web. Mismo origen que la tabla de `webhost-tools.json`.
     */
    internal val HUB_SLUGS: Map<String, String> =
        mapOf(
            "es" to "herramientas",
            "en" to "tools",
            "pt" to "ferramentas",
            "fr" to "outils",
            "it" to "strumenti",
            "de" to "werkzeuge",
            "ca" to "eines",
            "eu" to "tresnak",
            "ru" to "instrumenty",
            "ja" to "tools",
            "ko" to "tools",
            "zh" to "tools",
        )

    /** Ruta de la página "Todas las herramientas" para un idioma; un idioma que la web no tiene cae al inglés. */
    fun hubPath(language: String): String =
        if (language == SPANISH) {
            "/${HUB_SLUGS.getValue(SPANISH)}"
        } else {
            val lang = if (language in HUB_SLUGS) language else FALLBACK_LANGUAGE
            "/$lang/${HUB_SLUGS.getValue(lang)}"
        }

    /** Solo se carga el origen propio: cualquier otro host (anuncios, analítica, CDN) se bloquea. */
    fun isOwnHost(host: String?): Boolean = host == HOST
}
