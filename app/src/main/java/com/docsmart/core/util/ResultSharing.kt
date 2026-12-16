package com.docsmart.core.util

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Copia en la caché del resultado que una herramienta acaba de guardar en Descargas, con su nombre real, para que
 * después se pueda compartir o guardar en Drive, Dropbox u otra carpeta. Se borra al limpiar o al salir de la pantalla.
 */
object ShareableCopies {
    fun newDir(context: Context): File {
        val dir = File(context.cacheDir, "shared_results/${System.nanoTime()}")
        dir.mkdirs()
        return dir
    }

    /** Devuelve la copia (nombre saneado) o null si no se pidió copia o falló. */
    fun copyInto(
        dir: File?,
        source: File,
        name: String,
    ): File? {
        if (dir == null) return null
        val target = File(dir, sanitizeOutputFileName(name))
        return runCatching { source.copyTo(target, overwrite = true) }.getOrNull()
    }

    fun discard(file: File?) {
        file?.delete()
        file?.parentFile?.delete()
    }
}

/** Un archivo ya generado por una herramienta, listo para compartirse o copiarse a otro lugar. */
data class ResultItem(
    val uri: Uri,
    val name: String,
    val mime: String,
) {
    companion object {
        /** Un archivo propio de la app (carpeta de caché o de trabajo), expuesto con el FileProvider. */
        fun fromFile(
            context: Context,
            file: File,
            name: String = file.name,
        ): ResultItem =
            ResultItem(
                uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
                name = name,
                mime = DownloadsSaver.mimeTypeForExtension(file.extension),
            )

        /** Como [fromFile], pero devuelve null (sin romper la pantalla) si el archivo no es compartible. */
        fun fromFileOrNull(
            context: Context,
            file: File,
            name: String = file.name,
        ): ResultItem? =
            try {
                fromFile(context, file, name)
            } catch (e: IllegalArgumentException) {
                Timber.w("ResultItem: archivo fuera de las rutas del FileProvider (${e.javaClass.simpleName})")
                null
            }
    }
}

/** Tipo MIME común de varios archivos: el exacto si coinciden, el comodín del tipo si comparten tipo, o el total. */
fun commonMime(mimes: List<String>): String {
    val distinct = mimes.distinct()
    return when {
        distinct.size == 1 -> distinct.first()
        distinct.map { it.substringBefore('/') }.distinct().size == 1 -> distinct.first().substringBefore('/') + "/*"
        else -> "*/*"
    }
}

/** Tipo MIME común de una lista de resultados (para el selector de guardado). */
fun commonMimeOf(items: List<ResultItem>): String = commonMime(items.map { it.mime })

/** Abre la hoja de compartir del sistema (ahí salen Drive, Dropbox, WhatsApp, correo... los que estén instalados). */
fun shareResultItems(
    context: Context,
    items: List<ResultItem>,
    chooserTitle: String,
) {
    if (items.isEmpty()) return
    val intent =
        if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mime
                putExtra(Intent.EXTRA_STREAM, items.first().uri)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = commonMime(items.map { it.mime })
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
            }
        }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val chooser = Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
        .onFailure { Timber.e("ResultSharing: no se pudo abrir la hoja de compartir (${it.javaClass.simpleName})") }
}

/** Copia un archivo a la ubicación elegida en el selector del sistema (Drive, Dropbox, una carpeta...). */
@Suppress("TooGenericExceptionCaught")
suspend fun copyResultTo(
    resolver: ContentResolver,
    source: Uri,
    destination: Uri,
): Boolean =
    withContext(Dispatchers.IO) {
        try {
            val input = resolver.openInputStream(source) ?: return@withContext false
            val output = resolver.openOutputStream(destination, "w") ?: return@withContext false.also { input.close() }
            input.use { i -> output.use { o -> i.copyTo(o) } }
            true
        } catch (e: Exception) {
            Timber.e("ResultSharing: no se pudo copiar el archivo (${e.javaClass.simpleName})")
            false
        }
    }

/** Copia varios archivos dentro de la carpeta elegida; devuelve cuántos se copiaron. */
@Suppress("TooGenericExceptionCaught")
suspend fun copyResultsToFolder(
    resolver: ContentResolver,
    items: List<ResultItem>,
    tree: Uri,
): Int =
    withContext(Dispatchers.IO) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        items.count { item ->
            try {
                val target = DocumentsContract.createDocument(resolver, parent, item.mime, item.name)
                target != null && copyResultTo(resolver, item.uri, target)
            } catch (e: Exception) {
                Timber.e("ResultSharing: no se pudo crear el archivo en la carpeta (${e.javaClass.simpleName})")
                false
            }
        }
    }
