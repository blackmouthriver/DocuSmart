package com.docsmart.core.ui.components.preview

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.docsmart.core.pdf.PdfPageSource

private const val THUMB_RENDER_WIDTH_PX = 240

private data class ThumbContent(val bitmap: ImageBitmap?, val extension: String)

/**
 * Miniatura de un archivo cualquiera (como las de la web): la primera página de un PDF, la foto misma, o la
 * extensión en una hoja blanca para los demás tipos. El tamaño lo da quien la usa con [modifier].
 */
@Composable
fun FileThumb(
    uri: Uri,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val content by produceState<ThumbContent?>(null, uri) {
        val info = describePreview(context, uri)
        val bitmap =
            when (info.kind) {
                PreviewKind.IMAGE -> decodePreviewImage(context, uri)
                PreviewKind.PDF -> firstPageOf(context, uri)
                else -> null
            }
        value = ThumbContent(bitmap, info.extension)
    }
    Box(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .background(Color.White)
                .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        val current = content
        if (current?.bitmap != null) {
            Image(
                bitmap = current.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (current != null && current.extension.isNotEmpty()) {
            Text(
                text = current.extension.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private suspend fun firstPageOf(
    context: Context,
    uri: Uri,
): ImageBitmap? {
    val source = runCatching { PdfPageSource.open(uri, context) }.getOrNull() ?: return null
    return try {
        source.render(0, THUMB_RENDER_WIDTH_PX)?.bitmap?.asImageBitmap()
    } finally {
        source.close()
    }
}
