package com.docsmart.core.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import android.graphics.Color as AndroidColor

private const val THUMB_TARGET_WIDTH_PX = 240

/** Vista previa de la primera página de un PDF; nada mientras carga o si el PDF no se puede dibujar. */
@Composable
fun PdfFirstPageThumb(
    uri: Uri,
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 58.dp,
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) { bitmap = renderFirstPage(context, uri) }
    val shape = MaterialTheme.shapes.extraSmall
    val frame = modifier.size(width, height).clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    bitmap?.let { Image(bitmap = it, contentDescription = null, modifier = frame, contentScale = ContentScale.Crop) }
}

/** Nombre real del archivo elegido (el último segmento de un content:// es solo un identificador). */
fun displayNameOf(
    context: Context,
    uri: Uri,
): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

@Suppress("TooGenericExceptionCaught")
private suspend fun renderFirstPage(
    context: Context,
    uri: Uri,
): ImageBitmap? =
    withContext(Dispatchers.IO) {
        var copy: File? = null
        try {
            val descriptor =
                runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                    ?: run {
                        // El proveedor no da un descriptor con acceso aleatorio: se copia a la caché.
                        copy = File.createTempFile("thumb_", ".pdf", context.cacheDir)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            copy!!.outputStream().use { input.copyTo(it) }
                        }
                        ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
            descriptor.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (renderer.pageCount == 0) return@withContext null
                    renderer.openPage(0).use { page ->
                        val scale = THUMB_TARGET_WIDTH_PX.toFloat() / page.width
                        val heightPx = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(THUMB_TARGET_WIDTH_PX, heightPx, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp.asImageBitmap()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // PDF con contraseña, dañado o que PdfRenderer no abre: sin vista previa, la herramienta sigue igual.
            Timber.w("PdfFirstPageThumb: sin vista previa (${e.javaClass.simpleName})")
            null
        } finally {
            copy?.delete()
        }
    }
