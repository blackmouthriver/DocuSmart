package com.docsmart.features.webhost.data

import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import com.docsmart.core.util.sanitizeOutputFileName
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Archivo que la web pide guardar o compartir; [done] avisa del resultado a la página. */
class WebShareRequest(
    val file: File,
    val displayName: String,
    val done: (ok: Boolean, message: String) -> Unit,
)

/**
 * Puente mínimo entre la página y la app (se expone como `DocuSmartHost`, solo al origen propio):
 * la web escribe el archivo por trozos en la caché de la app y pide compartirlo. La página nunca
 * recibe rutas reales, solo un identificador, y solo se puede compartir un archivo que este puente creó.
 */
class WebHostBridge(
    context: Context,
    private val onShare: (WebShareRequest) -> Unit,
) {
    private class Entry(
        val file: File,
        val displayName: String,
    )

    private val dir = File(context.cacheDir, DIR_NAME).apply { deleteRecursively() }
    private val entries = ConcurrentHashMap<String, Entry>()
    private val counter = AtomicLong()

    /** Lo conecta la pantalla: ejecuta `__dsHostDone(id, ok, message)` en la página. */
    @Volatile
    var pageNotifier: ((callbackId: String, ok: Boolean, message: String) -> Unit)? = null

    @JavascriptInterface
    fun beginFile(name: String): String {
        val id = counter.incrementAndGet().toString()
        val displayName = sanitizeOutputFileName(name)
        dir.mkdirs()
        val file = File(dir, "$id-$displayName").apply { writeBytes(ByteArray(0)) }
        entries[id] = Entry(file, displayName)
        return TOKEN_PREFIX + id
    }

    @JavascriptInterface
    fun appendChunk(
        token: String,
        base64: String,
    ) {
        val entry = entryFor(token) ?: return
        FileOutputStream(entry.file, true).use { it.write(Base64.decode(base64, Base64.DEFAULT)) }
    }

    @JavascriptInterface
    fun endFile(token: String): String = if (entryFor(token) != null) token else ""

    @JavascriptInterface
    fun share(
        callbackId: String,
        token: String,
    ) {
        val entry = entryFor(token)
        if (entry == null) {
            pageNotifier?.invoke(callbackId, false, "unknown file")
            return
        }
        val request =
            WebShareRequest(entry.file, entry.displayName) { ok, message ->
                pageNotifier?.invoke(callbackId, ok, message)
            }
        onShare(request)
    }

    fun cleanUp() {
        pageNotifier = null
        dir.deleteRecursively()
        entries.clear()
    }

    private fun entryFor(token: String): Entry? {
        if (!token.startsWith(TOKEN_PREFIX)) return null
        return entries[token.removePrefix(TOKEN_PREFIX)]
    }

    private companion object {
        const val DIR_NAME = "webhost"
        const val TOKEN_PREFIX = "dsfile:"
    }
}
