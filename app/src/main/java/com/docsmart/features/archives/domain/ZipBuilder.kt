package com.docsmart.features.archives.domain

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Un archivo por meter en el ZIP: su nombre y como abrirlo. */
class ZipSource(
    val name: String,
    val open: () -> InputStream?,
)

/** Nivel de compresion del ZIP. */
enum class ZipLevel(val deflater: Int) {
    FAST(Deflater.BEST_SPEED),
    NORMAL(Deflater.DEFAULT_COMPRESSION),
    MAX(Deflater.BEST_COMPRESSION),
}

/** Crea un ZIP (sin contraseña) con los archivos dados; los nombres repetidos pasan a "a (2).txt". */
object ZipBuilder {
    /** Cantidad de archivos escritos. */
    fun write(
        out: OutputStream,
        sources: List<ZipSource>,
        level: ZipLevel = ZipLevel.NORMAL,
    ): Int {
        val names = ArchivePaths.uniqueNames(sources.map { ArchivePaths.safe(it.name) })
        ZipOutputStream(out).use { zip ->
            zip.setLevel(level.deflater)
            sources.zip(names).forEach { (source, name) ->
                zip.putNextEntry(ZipEntry(name))
                val input = source.open() ?: throw IOException("sin flujo")
                input.use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return sources.size
    }
}
