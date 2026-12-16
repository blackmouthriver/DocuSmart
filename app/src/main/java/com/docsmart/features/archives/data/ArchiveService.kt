package com.docsmart.features.archives.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.core.util.ShareableCopies
import com.docsmart.features.archives.domain.ArchiveFormatException
import com.docsmart.features.archives.domain.ArchivePaths
import com.docsmart.features.archives.domain.ArchiveProtectedException
import com.docsmart.features.archives.domain.ArchiveReader
import com.docsmart.features.archives.domain.ArchiveSink
import com.docsmart.features.archives.domain.ArchiveTooBigException
import com.docsmart.features.archives.domain.ArchiveUnsafePathException
import com.docsmart.features.archives.domain.ArchiveWriteException
import com.docsmart.features.archives.domain.ZipBuilder
import com.docsmart.features.archives.domain.ZipLevel
import com.docsmart.features.archives.domain.ZipSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/** Lo que paso al extraer un comprimido. */
sealed interface ExtractResult {
    data class Done(
        val files: Int,
        val folder: String,
    ) : ExtractResult

    data object Unreadable : ExtractResult

    data object Unsupported : ExtractResult

    data object Protected : ExtractResult

    /** El ZIP trae rutas que intentan salir de la carpeta: no se extrae. */
    data object UnsafePath : ExtractResult

    data class TooBig(
        val maxMegabytes: Long,
        val maxFiles: Int,
    ) : ExtractResult

    data object WriteFailed : ExtractResult
}

/**
 * Crea ZIP y extrae ZIP, TAR, TGZ y GZ. Los ZIP nuevos van a Descargas; lo extraido va a una subcarpeta (con el nombre
 * del comprimido) de la carpeta que elige el usuario, para no llenar Descargas de archivos sueltos.
 */
class ArchiveService
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /** Copia los archivos a un ZIP en Descargas. */
        suspend fun createZip(
            sources: List<Pair<String, Uri>>,
            zipName: String,
            level: ZipLevel,
            keepCopyIn: File? = null,
        ): Boolean =
            withContext(Dispatchers.IO) {
                val zip = File(context.cacheDir, "zip_${System.currentTimeMillis()}.zip")
                try {
                    val resolver = context.contentResolver
                    val zipSources = sources.map { (name, uri) -> ZipSource(name) { resolver.openInputStream(uri) } }
                    zip.outputStream().buffered().use { ZipBuilder.write(it, zipSources, level) }
                    val saved = DownloadsSaver.saveFile(context, zip, "application/zip", zipName)
                    if (saved) ShareableCopies.copyInto(keepCopyIn, zip, zipName)
                    saved
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    Timber.w("ArchiveService: ${e.javaClass.simpleName} al crear el ZIP")
                    false
                } catch (e: SecurityException) {
                    Timber.w("ArchiveService: ${e.javaClass.simpleName} al crear el ZIP")
                    false
                } finally {
                    zip.delete()
                }
            }

        /** Extrae `archive` en una subcarpeta nueva de `tree`; `onProgress` recibe los archivos escritos. */
        @Suppress("SwallowedException")
        suspend fun extract(
            archive: Uri,
            archiveName: String,
            tree: Uri,
            onProgress: (Int) -> Unit,
        ): ExtractResult =
            withContext(Dispatchers.IO) {
                val cache = File.createTempFile("archive_", ".tmp", context.cacheDir)
                var folder: DocumentFile? = null
                var done = false
                try {
                    val copied = copyToCache(archive, cache)
                    val root = DocumentFile.fromTreeUri(context, tree)
                    folder = root?.let { createUniqueFolder(it, ArchivePaths.folderNameFor(archiveName)) }
                    when {
                        !copied -> ExtractResult.Unreadable
                        folder == null -> ExtractResult.WriteFailed
                        else -> {
                            val sink = TreeSink(context, folder, coroutineContext[Job], onProgress)
                            val count = ArchiveReader.extract(cache, archiveName, sink)
                            done = true
                            ExtractResult.Done(count, folder.name.orEmpty())
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ArchiveProtectedException) {
                    ExtractResult.Protected
                } catch (e: ArchiveUnsafePathException) {
                    ExtractResult.UnsafePath
                } catch (e: ArchiveTooBigException) {
                    ExtractResult.TooBig(e.limits.maxBytes / BYTES_PER_MB, e.limits.maxFiles)
                } catch (e: ArchiveFormatException) {
                    ExtractResult.Unsupported
                } catch (e: ArchiveWriteException) {
                    ExtractResult.WriteFailed
                } catch (e: IOException) {
                    Timber.w("ArchiveService: ${e.javaClass.simpleName} al extraer")
                    ExtractResult.Unreadable
                } catch (e: SecurityException) {
                    Timber.w("ArchiveService: ${e.javaClass.simpleName} al extraer")
                    ExtractResult.WriteFailed
                } finally {
                    cache.delete()
                    // Una extraccion que no termino no deja una carpeta a medias.
                    if (!done) folder?.delete()
                }
            }

        private fun copyToCache(
            uri: Uri,
            target: File,
        ): Boolean =
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
                true
            } ?: false

        private fun createUniqueFolder(
            parent: DocumentFile,
            name: String,
        ): DocumentFile? {
            var candidate = name
            var n = 2
            while (parent.findFile(candidate) != null) candidate = "$name (${n++})"
            return parent.createDirectory(candidate)
        }

        private companion object {
            const val BYTES_PER_MB = 1024L * 1024L
        }
    }

/** Escribe lo extraido como documentos de una carpeta elegida con el selector del sistema. */
private class TreeSink(
    private val context: Context,
    private val root: DocumentFile,
    private val job: Job?,
    private val onProgress: (Int) -> Unit,
) : ArchiveSink {
    private val folders = HashMap<String, DocumentFile>()
    private var written = 0

    override fun directory(path: String) {
        ensureFolder(path)
    }

    override fun file(
        path: String,
        data: InputStream,
    ) {
        job?.ensureActive()
        val parent = ensureFolder(path.substringBeforeLast('/', ""))
        val name = path.substringAfterLast('/')
        val extension = name.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
        val document = parent.createFile(mime, name) ?: throw ArchiveWriteException("sin documento")
        val output = context.contentResolver.openOutputStream(document.uri) ?: throw ArchiveWriteException("sin flujo")
        output.use { copy(data, it) }
        written++
        onProgress(written)
    }

    @Suppress("SwallowedException")
    private fun copy(
        input: InputStream,
        output: java.io.OutputStream,
    ) {
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            try {
                output.write(buffer, 0, read)
            } catch (e: IOException) {
                throw ArchiveWriteException("no se pudo escribir: ${e.javaClass.simpleName}")
            }
        }
    }

    private fun ensureFolder(path: String): DocumentFile {
        if (path.isEmpty()) return root
        return folders.getOrPut(path) {
            val parent = ensureFolder(path.substringBeforeLast('/', ""))
            val name = path.substringAfterLast('/')
            parent.findFile(name)?.takeIf { it.isDirectory }
                ?: parent.createDirectory(name)
                ?: throw ArchiveWriteException("sin carpeta")
        }
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
