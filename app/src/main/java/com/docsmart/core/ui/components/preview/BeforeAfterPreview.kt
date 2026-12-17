package com.docsmart.core.ui.components.preview

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.core.pdf.PdfPageSource

private const val PDF_RENDER_WIDTH_PX = 640
private val STAGE_MIN_HEIGHT = 170.dp
private val STAGE_MAX_IMAGE_HEIGHT = 320.dp

/**
 * El archivo del usuario («Antes») y, cuando la herramienta termina, el resultado («Después») lado a lado,
 * como en la web. Mientras no hay resultado ([after] nulo) el lado derecho dice dónde va a aparecer. Un solo
 * control de páginas mueve los dos documentos a la vez.
 */
@Composable
fun BeforeAfterPreview(
    before: Uri?,
    after: Uri?,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.bap_title),
    // Cuando la herramienta parte de varios archivos (Unir, Imágenes a PDF) se muestran como miniaturas.
    beforeMany: List<Uri> = emptyList(),
    // false: sin resultado en forma de archivo (texto de un OCR o de un resumen), solo se muestra el «Antes».
    showPlaceholder: Boolean = true,
    // Cuando la herramienta entrega varios archivos (páginas separadas, imágenes extraídas, varias fotos).
    afterMany: List<Uri> = emptyList(),
    // PDF con contraseña: no se puede dibujar sin la clave, así que se muestra un candado en su lugar.
    beforeLocked: Boolean = false,
    afterLocked: Boolean = false,
) {
    var page by remember(before, after) { mutableIntStateOf(1) }
    var pagesBefore by remember(before) { mutableIntStateOf(0) }
    var pagesAfter by remember(after) { mutableIntStateOf(0) }
    val navPages = maxOf(pagesBefore, pagesAfter)
    Column(
        modifier = modifier.fillMaxWidth().testTag("before_after_preview"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            PageNav(page = page.coerceIn(1, maxOf(navPages, 1)), pages = navPages, onChange = { page = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (beforeMany.size > 1) {
                FileTilesPane(
                    label = stringResource(R.string.bap_before),
                    uris = beforeMany,
                    modifier = Modifier.weight(1f).testTag("bap_before"),
                )
            } else if (before != null) {
                PreviewPane(
                    label = stringResource(R.string.bap_before),
                    uri = before,
                    locked = beforeLocked,
                    page = page,
                    onPages = { pagesBefore = it },
                    modifier = Modifier.weight(1f).testTag("bap_before"),
                )
            }
            if (afterMany.size > 1) {
                FileTilesPane(
                    label = stringResource(R.string.bap_after),
                    uris = afterMany,
                    modifier = Modifier.weight(1f).testTag("bap_after"),
                )
            } else if (after != null) {
                PreviewPane(
                    label = stringResource(R.string.bap_after),
                    uri = after,
                    locked = afterLocked,
                    page = page,
                    onPages = { pagesAfter = it },
                    modifier = Modifier.weight(1f).testTag("bap_after"),
                )
            } else if (showPlaceholder) {
                PlaceholderPane(modifier = Modifier.weight(1f).testTag("bap_placeholder"))
            }
        }
    }
}

/** «‹ Página 2 de 5 ›»; no se dibuja con una sola página. */
@Composable
private fun PageNav(
    page: Int,
    pages: Int,
    onChange: (Int) -> Unit,
) {
    if (pages < 2) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onChange(page - 1) },
            enabled = page > 1,
            modifier = Modifier.size(36.dp).testTag("bap_prev"),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.bap_prev_page),
            )
        }
        Text(
            text = stringResource(R.string.bap_page_of, page, pages),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(
            onClick = { onChange(page + 1) },
            enabled = page < pages,
            modifier = Modifier.size(36.dp).testTag("bap_next"),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.bap_next_page),
            )
        }
    }
}

@Composable
private fun PlaceholderPane(modifier: Modifier = Modifier) {
    PaneFrame(label = stringResource(R.string.bap_after), meta = null, modifier = modifier) {
        Text(
            text = stringResource(R.string.bap_placeholder),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Un lado: rótulo, «N páginas · peso» y el documento (la página [page], recortada al total si hace falta). */
@Composable
private fun PreviewPane(
    label: String,
    uri: Uri,
    locked: Boolean,
    page: Int,
    onPages: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val info by produceState<PreviewInfo?>(null, uri) { value = describePreview(context, uri) }
    val current = info
    var pages by remember(uri) { mutableIntStateOf(0) }
    val size = current?.sizeBytes?.takeIf { it >= 0 }?.let { Formatter.formatShortFileSize(context, it) }
    val kindLabel =
        when (current?.kind) {
            PreviewKind.PDF -> if (pages > 0 && !locked) pagesLabel(pages) else null
            PreviewKind.IMAGE -> stringResource(R.string.bap_image)
            PreviewKind.VIDEO -> current.extension.uppercase().ifEmpty { null }
            PreviewKind.TEXT -> stringResource(R.string.bap_text)
            PreviewKind.OTHER -> current?.extension?.uppercase()?.ifEmpty { null }
            null -> null
        }
    val meta = listOfNotNull(kindLabel, size).joinToString(" · ").ifEmpty { null }
    PaneFrame(label = label, meta = meta, modifier = modifier) {
        when {
            locked -> {
                LaunchedEffect(uri) { onPages(1) }
                LockedPage()
            }
            else ->
                PaneContent(
                    current = current,
                    uri = uri,
                    page = page,
                    onPages = {
                        pages = it
                        onPages(it)
                    },
                )
        }
    }
}

@Composable
private fun PaneContent(
    current: PreviewInfo?,
    uri: Uri,
    page: Int,
    onPages: (Int) -> Unit,
) {
    when (current?.kind) {
        null -> LoadingSpinner()
        PreviewKind.PDF -> PdfPage(uri = uri, page = page, onPages = onPages)
        PreviewKind.IMAGE -> ImagePage(uri = uri, onPages = onPages, decode = ::decodePreviewImage)
        PreviewKind.VIDEO -> ImagePage(uri = uri, onPages = onPages, decode = ::decodeVideoFrame)
        PreviewKind.TEXT -> TextPage(uri = uri, onPages = onPages)
        PreviewKind.OTHER -> {
            LaunchedEffect(uri) { onPages(1) }
            GenericPage(extension = current.extension, name = current.name)
        }
    }
}

@Composable
private fun LockedPage() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
        )
        Text(
            text = stringResource(R.string.bap_locked),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun pagesLabel(pages: Int): String =
    if (pages == 1) stringResource(R.string.bap_page_one) else stringResource(R.string.bap_pages, pages)

@Composable
internal fun PaneFrame(
    label: String,
    meta: String?,
    modifier: Modifier = Modifier,
    stage: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (meta != null) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = STAGE_MIN_HEIGHT)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) { stage() }
    }
}

@Composable
private fun PdfPage(
    uri: Uri,
    page: Int,
    onPages: (Int) -> Unit,
) {
    val context = LocalContext.current
    val source by produceState<Result<PdfPageSource>?>(null, uri) {
        val opened = runCatching { PdfPageSource.open(uri, context) }
        value = opened
        awaitDispose { opened.getOrNull()?.close() }
    }
    val opened = source?.getOrNull()
    LaunchedEffect(opened) { opened?.let { onPages(it.pageCount) } }
    val index = opened?.let { (page - 1).coerceIn(0, it.pageCount - 1) } ?: 0
    val bitmap by produceState<ImageBitmap?>(null, opened, index) {
        value = opened?.render(index, PDF_RENDER_WIDTH_PX)?.bitmap?.asImageBitmap()
    }
    when {
        source == null -> LoadingSpinner()
        opened == null -> NoPreviewText()
        else -> bitmap?.let { PageImage(it) } ?: LoadingSpinner()
    }
}

@Composable
private fun ImagePage(
    uri: Uri,
    onPages: (Int) -> Unit,
    decode: suspend (android.content.Context, Uri) -> ImageBitmap?,
) {
    val context = LocalContext.current
    LaunchedEffect(uri) { onPages(1) }
    var failed by remember(uri) { mutableIntStateOf(0) }
    val bitmap by produceState<ImageBitmap?>(null, uri) {
        value = decode(context, uri)
        if (value == null) failed = 1
    }
    val shown = bitmap
    when {
        shown != null -> PageImage(shown)
        failed == 1 -> NoPreviewText()
        else -> LoadingSpinner()
    }
}

@Composable
private fun TextPage(
    uri: Uri,
    onPages: (Int) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(uri) { onPages(1) }
    var loaded by remember(uri) { mutableIntStateOf(0) }
    val snippet by produceState<TextSnippet?>(null, uri) {
        value = readTextSnippet(context, uri)
        loaded = 1
    }
    val text = snippet
    when {
        text != null ->
            Text(
                text = text.text + if (text.truncated || text.lineCount > text.text.lines().size) "\n…" else "",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
        loaded == 1 -> NoPreviewText()
        else -> LoadingSpinner()
    }
}

@Composable
private fun GenericPage(
    extension: String,
    name: String?,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = extension.uppercase().ifEmpty { "?" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (name != null) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PageImage(bitmap: ImageBitmap) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = STAGE_MAX_IMAGE_HEIGHT)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(androidx.compose.ui.graphics.Color.White),
    )
}

@Composable
private fun LoadingSpinner() {
    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
}

@Composable
private fun NoPreviewText() {
    Text(
        text = stringResource(R.string.bap_no_preview),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
