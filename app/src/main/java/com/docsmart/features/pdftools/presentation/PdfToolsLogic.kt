package com.docsmart.features.pdftools.presentation

// Lógica pura de PdfToolsScreen (sin Compose ni Android), extraída para poder
// testearla en JVM.
// /

/**
 * Herramienta pedida por un acceso directo (argumento de navegación, nombre del
 * enum [PdfTool]). Devuelve null si el nombre es nulo, no existe o es
 * [PdfTool.NONE] (no es una herramienta real que se pueda abrir).
 */
internal fun parseInitialPdfTool(name: String?): PdfTool? {
    if (name == null) return null
    val tool = runCatching { PdfTool.valueOf(name) }.getOrNull()
    return if (tool == PdfTool.NONE) null else tool
}

/** El contador "usos hoy" solo se muestra a usuarios free que ya usaron la herramienta. */
internal fun shouldShowUsageCounter(
    isPremium: Boolean,
    useCount: Int,
): Boolean = !isPremium && useCount > 0

/** El contador se pinta como error al llegar (o pasar) el límite diario. */
internal fun isUsageLimitReached(
    useCount: Int,
    useLimit: Int,
): Boolean = useCount >= useLimit

/** Tamaño en KB (truncado) que se muestra en la tarjeta de resultado. */
internal fun fileSizeKb(sizeBytes: Long): Long = sizeBytes / 1024

/** Herramientas cuyo resultado no se sigue trabajando en otra (varios archivos, una comparación). */
private val NO_NEXT_STEP = setOf(PdfTool.SPLIT, PdfTool.COMPARE, PdfTool.EXTRACT_IMAGES)

/** Lo que más se hace después de cada herramienta (unir → comprimir → firmar), como en la web. */
private val NEXT_FLOWS =
    mapOf(
        PdfTool.MERGE to listOf(PdfTool.COMPRESS, PdfTool.SIGN, PdfTool.NUMBER_PAGES),
        PdfTool.COMPRESS to listOf(PdfTool.SIGN, PdfTool.MERGE, PdfTool.NUMBER_PAGES),
        PdfTool.SIGN to listOf(PdfTool.COMPRESS, PdfTool.MERGE, PdfTool.NUMBER_PAGES),
        PdfTool.OCR to listOf(PdfTool.COMPRESS, PdfTool.SIGN, PdfTool.MERGE),
        PdfTool.ROTATE to listOf(PdfTool.COMPRESS, PdfTool.NUMBER_PAGES, PdfTool.SIGN),
        PdfTool.REORDER_PAGES to listOf(PdfTool.COMPRESS, PdfTool.NUMBER_PAGES, PdfTool.SIGN),
        PdfTool.NUMBER_PAGES to listOf(PdfTool.COMPRESS, PdfTool.SIGN, PdfTool.MERGE),
        PdfTool.EDIT_TEXT to listOf(PdfTool.SIGN, PdfTool.COMPRESS, PdfTool.MERGE),
        PdfTool.FILL_FORM to listOf(PdfTool.SIGN, PdfTool.COMPRESS, PdfTool.MERGE),
    )

private val NEXT_DEFAULT =
    listOf(
        PdfTool.COMPRESS,
        PdfTool.SIGN,
        PdfTool.MERGE,
        PdfTool.OCR,
        PdfTool.NUMBER_PAGES,
        PdfTool.WATERMARK,
        PdfTool.ROTATE,
    )

/**
 * Hasta [limit] herramientas para seguir con el resultado de [current] («¿Y ahora?»), sin repetir la misma.
 * Vacío si el resultado no continúa en otra herramienta.
 */
internal fun suggestNextPdfTools(
    current: PdfTool,
    limit: Int = 3,
): List<PdfTool> =
    if (current == PdfTool.NONE || current in NO_NEXT_STEP) {
        emptyList()
    } else {
        ((NEXT_FLOWS[current] ?: emptyList()) + NEXT_DEFAULT).filter { it != current }.distinct().take(limit)
    }
