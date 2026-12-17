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

/** Herramientas de un solo PDF con parámetros simples, que también se aplican a varios PDF a la vez (lote). */
private val BATCH_TOOLS = setOf(PdfTool.COMPRESS, PdfTool.ROTATE, PdfTool.NUMBER_PAGES, PdfTool.WATERMARK)

internal fun isBatchTool(tool: PdfTool): Boolean = tool in BATCH_TOOLS

private const val FREE_BATCH_LIMIT = 3
private const val PREMIUM_BATCH_LIMIT = 20

/** Cuántos PDF caben en un lote: pocos gratis, más con Premium. */
internal fun batchLimit(isPremium: Boolean): Int = if (isPremium) PREMIUM_BATCH_LIMIT else FREE_BATCH_LIMIT

/** Nombre de salida del archivo [index] (desde 0) de un lote, distinto en cada uno para que no se pisen. */
internal fun batchOutputName(
    base: String?,
    tool: PdfTool,
    index: Int,
): String = "${base ?: "lote_${tool.name.lowercase()}"}_${index + 1}"

/** Tipo con el que se comparten varios archivos a la vez: el común si todos son del mismo tipo, o cualquiera. */
internal fun sharedMimeType(extensions: List<String>): String =
    when {
        extensions.isNotEmpty() && extensions.all { it.equals("pdf", ignoreCase = true) } -> "application/pdf"
        extensions.isNotEmpty() && extensions.all { it.lowercase() in IMAGE_EXTENSIONS } -> "image/*"
        else -> "*/*"
    }

private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

// Herramientas que ya dibujan las páginas del PDF para trabajar sobre ellas (girar, recortar, tachar, firmar,
// reordenar): ahí no se repite la vista previa del archivo elegido.
private val TOOLS_WITH_OWN_PAGE_VIEW =
    setOf(PdfTool.ROTATE, PdfTool.CROP, PdfTool.REDACT, PdfTool.SIGN, PdfTool.REORDER_PAGES)

// Las que trabajan con varios archivos a la vez: no tienen un único «antes».
private val TOOLS_WITHOUT_SINGLE_SOURCE = setOf(PdfTool.NONE, PdfTool.MERGE, PdfTool.COMPARE)

private val TOOLS_WITHOUT_SOURCE_PREVIEW = TOOLS_WITH_OWN_PAGE_VIEW + TOOLS_WITHOUT_SINGLE_SOURCE

/** Si al elegir el PDF de [tool] se le muestra su vista previa (la web la muestra en todas). */
internal fun needsSourcePreview(tool: PdfTool): Boolean = tool !in TOOLS_WITHOUT_SOURCE_PREVIEW

/** El PDF de «antes» de un resultado de [tool]: el único elegido, o ninguno si la herramienta junta varios. */
internal fun singleSourceFor(
    tool: PdfTool,
    selected: List<android.net.Uri>,
): android.net.Uri? = if (tool in TOOLS_WITHOUT_SINGLE_SOURCE) null else selected.firstOrNull()

/**
 * Los PDF que Unir junta y los dos que Comparar contrasta ([compared]), para mostrarlos como miniaturas junto al
 * resultado; vacío en las demás.
 */
internal fun sourcesToCombine(
    tool: PdfTool,
    selected: List<android.net.Uri>,
    compared: List<android.net.Uri> = emptyList(),
): List<android.net.Uri> =
    when (tool) {
        PdfTool.MERGE -> selected
        PdfTool.COMPARE -> compared
        else -> emptyList()
    }
