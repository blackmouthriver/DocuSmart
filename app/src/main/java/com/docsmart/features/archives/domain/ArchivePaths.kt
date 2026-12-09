package com.docsmart.features.archives.domain

/**
 * Nombres de archivo dentro de un comprimido (paridad con `safeEntryPath` de la web): nunca salen de la carpeta
 * de destino ("..", rutas absolutas) y no llevan caracteres que los sistemas de archivos no aceptan.
 */
object ArchivePaths {
    private const val MAX_SEGMENT = 120
    private const val FALLBACK = "archivo"
    private val FORBIDDEN = Regex("[\\u0000-\\u001f:*?\"<>|]")

    /** Ruta segura con "/" como separador, o null si no queda nada ("./", "/", ".."). */
    fun safeOrNull(path: String): String? =
        path
            .replace('\\', '/')
            .split('/')
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .map { FORBIDDEN.replace(it, "_").take(MAX_SEGMENT) }
            .joinToString("/")
            .ifEmpty { null }

    /** Ruta segura con "/" como separador; si no queda nada, "archivo". */
    fun safe(path: String): String = safeOrNull(path) ?: FALLBACK

    /** Nombre y extension (con el punto); un archivo oculto (".gitignore") no tiene extension. */
    private fun split(name: String): Pair<String, String> {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.lastIndex) name to "" else name.substring(0, dot) to name.substring(dot)
    }

    /** Nombres sin repetir (sin distinguir mayusculas): el segundo "a.txt" pasa a "a (2).txt". */
    fun uniqueNames(names: List<String>): List<String> {
        val taken = HashSet<String>()
        return names.map { name ->
            val (base, ext) = split(name)
            var candidate = name
            var n = 2
            while (!taken.add(candidate.lowercase())) candidate = "$base (${n++})$ext"
            candidate
        }
    }

    /** Nombre de la carpeta de destino: el del comprimido sin sus extensiones (".tar.gz", ".zip"...). */
    fun folderNameFor(archiveName: String): String {
        var base = archiveName.substringAfterLast('/')
        for (ext in KNOWN_EXTENSIONS) {
            if (base.lowercase().endsWith(ext) && base.length > ext.length) {
                base = base.dropLast(ext.length)
                break
            }
        }
        val clean = safe(base).replace('/', '_')
        return clean.trim().trim('.').ifEmpty { FALLBACK }
    }

    private val KNOWN_EXTENSIONS = listOf(".tar.gz", ".tgz", ".tar", ".zip", ".gz")
}
