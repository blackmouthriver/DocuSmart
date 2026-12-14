package com.docsmart.features.archives.domain

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile

/** Topes para no llenar el telefono con una "bomba" de compresion: bytes ya descomprimidos y numero de archivos. */
class ArchiveLimits(
    val maxBytes: Long = DEFAULT_MAX_BYTES,
    val maxFiles: Int = DEFAULT_MAX_FILES,
) {
    companion object {
        const val DEFAULT_MAX_BYTES = 1L shl 30
        const val DEFAULT_MAX_FILES = 20_000
    }
}

/** Formato no admitido o archivo dañado. */
class ArchiveFormatException(
    message: String,
) : IOException(message)

/** ZIP con contraseña: `java.util.zip` no sabe abrirlo. */
class ArchiveProtectedException : IOException("ZIP con contraseña")

/** El sistema rechazo el ZIP porque alguna ruta intenta salir de la carpeta de destino ("..", "/"). */
class ArchiveUnsafePathException : IOException("ZIP con rutas peligrosas")

/** El contenido supera los topes de [ArchiveLimits]. */
class ArchiveTooBigException(
    val limits: ArchiveLimits,
) : IOException("El contenido es demasiado grande")

/** No se pudo escribir en el destino (lo lanza quien implementa [ArchiveSink]). */
class ArchiveWriteException(
    message: String,
) : IOException(message)

/** Donde se escribe lo extraido. `path` ya es seguro (ver [ArchivePaths.safe]). */
interface ArchiveSink {
    fun directory(path: String)

    fun file(
        path: String,
        data: InputStream,
    )
}

enum class ArchiveKind {
    ZIP,
    TAR,
    GZIP,
    ;

    companion object {
        const val HEAD_SIZE = TarInputStream.BLOCK
        private const val GZIP_ID1 = 0x1f
        private const val GZIP_ID2 = 0x8b
        private val USTAR = "ustar".toByteArray(Charsets.US_ASCII)

        private fun at(
            head: ByteArray,
            index: Int,
        ): Int = if (index < head.size) head[index].toInt() and 0xFF else -1

        /** ¿Lleva la marca "ustar" de un TAR en su primer bloque? */
        fun looksLikeTar(head: ByteArray): Boolean =
            head.size >= TarInputStream.MAGIC_OFFSET + USTAR.size &&
                USTAR.indices.all { head[TarInputStream.MAGIC_OFFSET + it] == USTAR[it] }

        /** Formato segun los primeros bytes; un TAR muy antiguo (sin "ustar") se reconoce por el nombre. */
        fun detect(
            head: ByteArray,
            name: String,
        ): ArchiveKind? =
            when {
                at(head, 0) == 'P'.code && at(head, 1) == 'K'.code -> ZIP
                at(head, 0) == GZIP_ID1 && at(head, 1) == GZIP_ID2 -> GZIP
                looksLikeTar(head) -> TAR
                name.lowercase().endsWith(".tar") && head.size >= HEAD_SIZE -> TAR
                else -> null
            }
    }
}

/**
 * Extrae ZIP, TAR, TAR.GZ/TGZ y GZ de un archivo ya copiado al cache (paridad con la parte nativa de «Descomprimir» de
 * la web; 7Z y RAR quedan para la web). Cada ruta se vuelve segura, no se sale de la carpeta de destino y hay topes de
 * tamaño y de cantidad. Un ZIP con nombres en la codificacion antigua de MS-DOS (CP850) tambien se lee bien.
 */
object ArchiveReader {
    private val GZIP_TAR_NAME = listOf(".tar.gz", ".tgz")

    /** Cantidad de archivos extraidos. */
    @Suppress("SwallowedException")
    fun extract(
        file: File,
        fileName: String,
        sink: ArchiveSink,
        limits: ArchiveLimits = ArchiveLimits(),
    ): Int {
        val meter = Meter(limits)
        try {
            when (ArchiveKind.detect(readHead(file), fileName)) {
                ArchiveKind.ZIP -> extractZip(file, sink, meter)
                ArchiveKind.TAR -> FileInputStream(file).buffered().use { extractTar(it, sink, meter) }
                ArchiveKind.GZIP -> extractGzip(file, fileName, sink, meter)
                null -> throw ArchiveFormatException("Formato no admitido")
            }
        } catch (e: ZipException) {
            throw if (e.message.orEmpty().contains("encrypt", ignoreCase = true)) {
                ArchiveProtectedException()
            } else {
                ArchiveFormatException("Archivo dañado")
            }
        }
        return meter.files
    }

    private fun readHead(file: File): ByteArray = FileInputStream(file).use { readHead(it) }

    private fun readHead(input: InputStream): ByteArray {
        val head = ByteArray(ArchiveKind.HEAD_SIZE)
        var read = 0
        while (read < head.size) {
            val n = input.read(head, read, head.size - read)
            if (n < 0) break
            read += n
        }
        return head.copyOf(read)
    }

    private class Meter(
        val limits: ArchiveLimits,
    ) {
        var files = 0
        var bytes = 0L

        fun addFile() {
            files++
            if (files > limits.maxFiles) throw ArchiveTooBigException(limits)
        }

        fun addBytes(count: Long) {
            bytes += count
            if (bytes > limits.maxBytes) throw ArchiveTooBigException(limits)
        }
    }

    private class MeteredInputStream(
        private val inner: InputStream,
        private val meter: Meter,
    ) : InputStream() {
        override fun read(): Int {
            val value = inner.read()
            if (value >= 0) meter.addBytes(1)
            return value
        }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            val n = inner.read(buffer, offset, length)
            if (n > 0) meter.addBytes(n.toLong())
            return n
        }
    }

    private fun handle(
        path: String,
        isDirectory: Boolean,
        data: InputStream?,
        sink: ArchiveSink,
        meter: Meter,
    ) {
        if (isDirectory) {
            // "./" o "/" son la raiz del comprimido: no son una carpeta.
            ArchivePaths.safeOrNull(path)?.let(sink::directory)
        } else if (data != null) {
            meter.addFile()
            sink.file(ArchivePaths.safe(path), MeteredInputStream(data, meter))
        }
    }

    private fun extractZip(
        file: File,
        sink: ArchiveSink,
        meter: Meter,
    ) {
        ZipOpener.open(file).use { zip ->
            for (entry in zip.entries()) extractZipEntry(zip, entry, sink, meter)
        }
    }

    private fun extractZipEntry(
        zip: ZipFile,
        entry: ZipEntry,
        sink: ArchiveSink,
        meter: Meter,
    ) {
        if (entry.isDirectory) {
            handle(entry.name, true, null, sink, meter)
        } else {
            zip.getInputStream(entry).use { handle(entry.name, false, it, sink, meter) }
        }
    }

    private fun extractTar(
        input: InputStream,
        sink: ArchiveSink,
        meter: Meter,
    ) {
        val tar = TarInputStream(input)
        var entry = tar.nextEntry()
        while (entry != null) {
            handle(entry.path, entry.isDirectory, if (entry.isDirectory) null else tar, sink, meter)
            entry = tar.nextEntry()
        }
    }

    private fun extractGzip(
        file: File,
        fileName: String,
        sink: ArchiveSink,
        meter: Meter,
    ) {
        val nameSaysTar = GZIP_TAR_NAME.any { fileName.lowercase().endsWith(it) }
        val head = GZIPInputStream(FileInputStream(file)).use { readHead(it) }
        if (nameSaysTar || ArchiveKind.looksLikeTar(head)) {
            GZIPInputStream(FileInputStream(file).buffered()).buffered().use { extractTar(it, sink, meter) }
        } else {
            val inner = fileName.substringAfterLast('/').removeSuffix(".gz").removeSuffix(".GZ")
            GZIPInputStream(FileInputStream(file).buffered()).use { handle(inner, false, it, sink, meter) }
        }
    }
}

/** Abre un ZIP con nombres UTF-8 o, si no lo son, en la codificacion antigua de MS-DOS (CP850). */
internal object ZipOpener {
    @Suppress("SwallowedException")
    fun open(file: File): ZipFile =
        try {
            ZipFile(file, Charsets.UTF_8)
        } catch (e: IllegalArgumentException) {
            // Nombres que no son UTF-8: se prueba con la codificacion de MS-DOS.
            openLegacy(file, e)
        } catch (e: ZipException) {
            rejectUnsafePath(e)
            val message = e.message.orEmpty().lowercase()
            when {
                "flag" in message || "encrypt" in message -> throw ArchiveProtectedException()
                "entry name" in message || "malformed" in message -> openLegacy(file, e)
                else -> throw ArchiveFormatException("ZIP dañado")
            }
        }

    @Suppress("SwallowedException")
    private fun openLegacy(
        file: File,
        cause: Exception,
    ): ZipFile =
        try {
            ZipFile(file, legacyCharset())
        } catch (e: ZipException) {
            rejectUnsafePath(e)
            throw ArchiveFormatException("ZIP dañado: ${cause.javaClass.simpleName}")
        } catch (e: IllegalArgumentException) {
            throw ArchiveFormatException("ZIP dañado: ${e.javaClass.simpleName}")
        }

    /**
     * Desde Android 14 `ZipFile` rechaza el ZIP entero ("Invalid zip entry path") si alguna entrada tiene ".." o
     * empieza por "/". Se respeta esa proteccion del sistema y se avisa con un mensaje propio.
     */
    fun rejectUnsafePath(error: ZipException) {
        if (error.message.orEmpty().contains("zip entry path", ignoreCase = true)) {
            throw ArchiveUnsafePathException()
        }
    }

    private fun legacyCharset(): Charset {
        val supported = Charset.isSupported(LEGACY_CHARSET)
        return if (supported) Charset.forName(LEGACY_CHARSET) else Charsets.ISO_8859_1
    }

    private const val LEGACY_CHARSET = "IBM850"
}
