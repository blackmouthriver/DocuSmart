package com.docsmart.core.ui.components.preview

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Tipo de archivo que sabe mostrar la vista previa. */
internal enum class PreviewKind { PDF, IMAGE, VIDEO, TEXT, OTHER }

/** Lo básico de un archivo para rotularlo: nombre, peso y qué tipo es. */
internal data class PreviewInfo(
    val kind: PreviewKind,
    val name: String?,
    val sizeBytes: Long,
    val extension: String,
)

private const val TEXT_LIMIT_CHARS = 20_000
private const val TEXT_PREVIEW_LINES = 14
private const val IMAGE_MAX_SIDE_PX = 900

private val TEXT_EXTENSIONS = setOf("txt", "md", "csv", "log", "json", "xml", "html", "htm")

/** Nombre, peso y tipo de [uri] (un `content://` o un `file://`); nunca lanza. */
internal suspend fun describePreview(
    context: Context,
    uri: Uri,
): PreviewInfo =
    withContext(Dispatchers.IO) {
        var name: String? = null
        var size = -1L
        if (uri.scheme == "file") {
            uri.path?.let { path ->
                val file = File(path)
                name = file.name
                size = file.length()
            }
        } else {
            runCatching {
                context.contentResolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            name = cursor.getString(0)
                            size = cursor.getLong(1)
                        }
                    }
            }
        }
        val label = name ?: uri.lastPathSegment
        val extension = label?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        val mime =
            runCatching { context.contentResolver.getType(uri) }.getOrNull()
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        PreviewInfo(kindOf(mime, extension), name, size, extension)
    }

/** Función pura (probada en JVM): qué tipo de vista previa le toca a un archivo. */
internal fun kindOf(
    mime: String?,
    extension: String,
): PreviewKind =
    when {
        mime == "application/pdf" || extension == "pdf" -> PreviewKind.PDF
        mime?.startsWith("image/") == true || extension in IMAGE_EXTENSIONS -> PreviewKind.IMAGE
        mime?.startsWith("video/") == true || extension in VIDEO_EXTENSIONS -> PreviewKind.VIDEO
        mime?.startsWith("text/") == true || extension in TEXT_EXTENSIONS -> PreviewKind.TEXT
        else -> PreviewKind.OTHER
    }

private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mov", "mkv", "3gp", "avi")

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif", "ico")

/** La imagen, reducida para que una foto de 12 MP no ocupe memoria de más; `null` si no se puede leer. */
internal suspend fun decodePreviewImage(
    context: Context,
    uri: Uri,
): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, IMAGE_MAX_SIDE_PX)
                }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?.asImageBitmap()
        }.getOrNull()
    }

/** Un cuadro del video (cerca del inicio); `null` si no se puede leer. */
internal suspend fun decodeVideoFrame(
    context: Context,
    uri: Uri,
): ImageBitmap? =
    withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frame =
            runCatching {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(FRAME_AT_US, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.asImageBitmap()
            }.getOrNull()
        runCatching { retriever.release() }
        frame
    }

private const val FRAME_AT_US = 500_000L

/** Potencia de 2 que acerca el lado mayor a [maxSide] px sin quedar por debajo de él (función pura). */
internal fun sampleSizeFor(
    width: Int,
    height: Int,
    maxSide: Int,
): Int {
    var sample = 1
    var longest = maxOf(width, height)
    while (longest > maxSide * 2) {
        sample *= 2
        longest /= 2
    }
    return sample
}

/** Las primeras líneas de un texto y cuántas líneas tiene (solo se leen los primeros 20 000 caracteres). */
internal data class TextSnippet(
    val text: String,
    val lineCount: Int,
    val truncated: Boolean,
)

internal suspend fun readTextSnippet(
    context: Context,
    uri: Uri,
): TextSnippet? =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = CharArray(TEXT_LIMIT_CHARS + 1)
                val read = input.reader().use { it.read(buffer) }.coerceAtLeast(0)
                val truncated = read > TEXT_LIMIT_CHARS
                val raw = String(buffer, 0, minOf(read, TEXT_LIMIT_CHARS))
                val lines = raw.lines()
                TextSnippet(lines.take(TEXT_PREVIEW_LINES).joinToString("\n"), lines.size, truncated)
            }
        }.getOrNull()
    }
