package com.docsmart.features.webhost.domain

/**
 * El selector de fotos de Android (el que WebView abre por defecto con imágenes) solo muestra lo que el
 * sistema indexó como foto: un SVG, un TIFF o un PDF descargado no salen ahí y el usuario no encuentra su
 * archivo. Si la página no acepta fotos o acepta también documentos, se usa el selector de documentos.
 */
object WebFileChooser {
    /** Cómo abrir el selector de archivos que pide una página: el de fotos del sistema o el de documentos. */
    data class Plan(
        val useDocumentPicker: Boolean,
        /** Tipos MIME a ofrecer en el selector de documentos; vacío = cualquier archivo. */
        val mimeTypes: List<String>,
    )

    private val PHOTO_MIMES =
        setOf(
            "image/*",
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/heic",
            "image/heif",
            "image/avif",
            "image/bmp",
        )

    private val MIME_BY_EXTENSION =
        mapOf(
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "webp" to "image/webp",
            "gif" to "image/gif",
            "heic" to "image/heic",
            "heif" to "image/heif",
            "avif" to "image/avif",
            "bmp" to "image/bmp",
            "svg" to "image/svg+xml",
            "tif" to "image/tiff",
            "tiff" to "image/tiff",
            "ico" to "image/x-icon",
            "pdf" to "application/pdf",
            "txt" to "text/plain",
            "csv" to "text/csv",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "zip" to "application/zip",
        )

    /** `acceptTypes` tal como los entrega el WebView: extensiones (`.svg`) y/o tipos MIME. */
    fun plan(acceptTypes: List<String>): Plan {
        val tokens = acceptTypes.flatMap { it.split(',') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val resolved = tokens.map(::mimeOf)
        val known = resolved.filterNotNull().distinct()
        val allKnown = resolved.none { it == null }
        // Selector de fotos solo si todo lo que acepta es imagen y alguna es una foto común: una herramienta
        // de imágenes que además acepta SVG o TIFF sigue mostrando la galería (esos se buscan con «Explorar»).
        val onlyPhotos = allKnown && known.all { it.startsWith("image/") } && known.any { it in PHOTO_MIMES }
        return when {
            tokens.isEmpty() -> Plan(useDocumentPicker = false, mimeTypes = emptyList())
            onlyPhotos -> Plan(useDocumentPicker = false, mimeTypes = known)
            // Con una extensión que no conocemos no se restringe: mejor mostrar todo que esconder el archivo.
            else -> Plan(useDocumentPicker = true, mimeTypes = if (allKnown) known else emptyList())
        }
    }

    private fun mimeOf(token: String): String? =
        if (token.startsWith(".")) MIME_BY_EXTENSION[token.removePrefix(".")] else token.takeIf { '/' in it }
}
