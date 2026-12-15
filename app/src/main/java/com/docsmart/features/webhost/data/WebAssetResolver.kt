package com.docsmart.features.webhost.data

/**
 * Decide qué archivo empaquetado (`assets/web/...`) responde a una ruta de la web y con qué tipo MIME.
 * Lógica pura, sin Android, para poder probarla: [WebAssetHandler] solo abre el archivo y arma la respuesta.
 */
object WebAssetResolver {
    /** Carpeta de `assets/` donde la tarea `syncWebAssets` deja el build de la web. */
    const val ROOT = "web"

    /** Extensión con la que se empaquetan los `.gz` (Android descomprime y renombra los `.gz` de assets). */
    private const val PACKED_GZIP = ".gzdata"

    class Resolved(
        /** Ruta dentro de assets, p. ej. `web/word-a-pdf.html`. */
        val assetPath: String,
        val mimeType: String,
        val charset: String?,
    )

    /** Rutas candidatas, en orden, para una ruta de la URL: `/x` sirve `x.html` o `x/index.html` (cleanUrls). */
    fun candidates(path: String): List<String> {
        val clean = path.substringBefore('?').substringBefore('#').trimStart('/')
        if (clean.split('/').any { it == ".." }) return emptyList()
        return when {
            clean.isEmpty() -> listOf("index.html")
            clean.endsWith("/") -> listOf("${clean}index.html")
            clean.substringAfterLast('/').contains('.') -> listOf(packedName(clean))
            else -> listOf("$clean.html", "$clean/index.html")
        }
    }

    fun resolve(
        path: String,
        exists: (String) -> Boolean,
    ): Resolved? =
        candidates(path).firstOrNull { exists("$ROOT/$it") }?.let { found ->
            val mime = mimeOf(found)
            Resolved("$ROOT/$found", mime, if (isText(mime)) "utf-8" else null)
        }

    private fun packedName(clean: String): String {
        val isGzip = clean.endsWith(".gz")
        return if (isGzip) clean.removeSuffix(".gz") + PACKED_GZIP else clean
    }

    private fun isText(mime: String) = mime.startsWith("text/") || mime.contains("json") || mime.contains("javascript")

    private val MIME_TYPES =
        mapOf(
            "html" to "text/html",
            "js" to "text/javascript",
            "mjs" to "text/javascript",
            "css" to "text/css",
            "json" to "application/json",
            "webmanifest" to "application/json",
            "map" to "application/json",
            "wasm" to "application/wasm",
            "svg" to "image/svg+xml",
            "png" to "image/png",
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "webp" to "image/webp",
            "woff2" to "font/woff2",
            "woff" to "font/woff",
            "ttf" to "font/ttf",
            "otf" to "font/otf",
            "txt" to "text/plain",
            "xml" to "application/xml",
        )

    fun mimeOf(name: String): String {
        val extension = name.substringAfterLast('.', "").lowercase()
        return MIME_TYPES[extension] ?: "application/octet-stream"
    }
}
