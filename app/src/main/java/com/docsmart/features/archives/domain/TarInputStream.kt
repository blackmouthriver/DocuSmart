package com.docsmart.features.archives.domain

import java.io.IOException
import java.io.InputStream

data class TarEntry(
    val path: String,
    val size: Long,
    val isDirectory: Boolean,
)

/**
 * Lector de TAR (formatos ustar, GNU y pax) sobre un flujo ya descomprimido. Se usa como un `ZipInputStream`:
 * `nextEntry()` coloca el flujo al inicio de los datos del siguiente archivo y `read` los entrega hasta su final.
 * Los enlaces y demas tipos especiales se saltan. Un encabezado con suma de control incorrecta es un archivo
 * dañado o que no es un TAR.
 */
class TarInputStream(
    private val input: InputStream,
) : InputStream() {
    private var remaining = 0L
    private var padding = 0L
    private var pendingName: String? = null
    private var pendingSize: Long? = null

    /** Siguiente archivo o carpeta, o null al llegar al final. */
    fun nextEntry(): TarEntry? {
        skipCurrent()
        var entry: TarEntry? = null
        var finished = false
        while (!finished && entry == null) {
            val header = ByteArray(BLOCK)
            if (!readBlock(header) || header.all { it == ZERO }) {
                finished = true
            } else {
                entry = interpret(header)
            }
        }
        return entry
    }

    private fun interpret(header: ByteArray): TarEntry? {
        verifyChecksum(header)
        val type = header[TYPE_OFFSET].toInt().toChar()
        val headerSize = parseSize(header)
        val size = pendingSize ?: headerSize
        val name = pendingName ?: fullName(header)
        return when (type) {
            'L' -> {
                pendingName = readData(headerSize).trimEnd(NUL)
                null
            }
            'x' -> {
                applyPax(readData(headerSize))
                null
            }
            'g' -> {
                skipBytes(headerSize + paddingFor(headerSize))
                null
            }
            '5' -> finishEntry(TarEntry(name, 0, isDirectory = true), 0)
            '0', NUL -> finishEntry(TarEntry(name, size, isDirectory = false), size)
            else -> {
                // Enlaces y archivos especiales: se saltan con sus datos.
                skipBytes(size + paddingFor(size))
                clearPending()
                null
            }
        }
    }

    private fun finishEntry(
        entry: TarEntry,
        size: Long,
    ): TarEntry {
        remaining = size
        padding = paddingFor(size)
        clearPending()
        return entry
    }

    private fun clearPending() {
        pendingName = null
        pendingSize = null
    }

    private fun applyPax(text: String) {
        // Cada registro es "<largo> <clave>=<valor>\n".
        for (line in text.split('\n')) {
            val record = line.substringAfter(' ', "")
            val key = record.substringBefore('=', "")
            val value = record.substringAfter('=', "")
            if (key == "path") pendingName = value
            if (key == "size") pendingSize = value.toLongOrNull()
        }
    }

    private fun readData(size: Long): String {
        if (size > MAX_META) throw IOException("TAR: encabezado extendido demasiado grande")
        val data = ByteArray(size.toInt())
        if (!readBlock(data)) throw IOException("TAR: archivo cortado")
        skipBytes(paddingFor(size))
        return String(data, Charsets.UTF_8)
    }

    private fun fullName(header: ByteArray): String {
        val name = cString(header, NAME_OFFSET, NAME_LENGTH)
        val isUstar = String(header, MAGIC_OFFSET, MAGIC_LENGTH, Charsets.US_ASCII) == "ustar"
        val prefix = if (isUstar) cString(header, PREFIX_OFFSET, PREFIX_LENGTH) else ""
        return if (prefix.isEmpty()) name else "$prefix/$name"
    }

    private fun cString(
        data: ByteArray,
        offset: Int,
        length: Int,
    ): String {
        var end = offset
        while (end < offset + length && data[end] != ZERO) end++
        return String(data, offset, end - offset, Charsets.UTF_8)
    }

    private fun parseSize(header: ByteArray): Long {
        val first = header[SIZE_OFFSET].toInt() and BYTE_MASK
        if (first and BASE256_FLAG != 0) {
            // Tamaños de mas de 8 GB: numero binario en lugar de octal.
            var value = (first and BASE256_FLAG.inv()).toLong()
            for (i in 1 until SIZE_LENGTH) {
                val next = header[SIZE_OFFSET + i].toLong() and BYTE_MASK.toLong()
                value = (value shl BITS_PER_BYTE) or next
            }
            return value
        }
        return parseOctal(header, SIZE_OFFSET, SIZE_LENGTH)
    }

    private fun parseOctal(
        data: ByteArray,
        offset: Int,
        length: Int,
    ): Long {
        val text = String(data, offset, length, Charsets.US_ASCII).trim { it == ' ' || it == NUL }
        return if (text.isEmpty()) 0 else text.toLongOrNull(OCTAL) ?: throw IOException("TAR: encabezado dañado")
    }

    private fun verifyChecksum(header: ByteArray) {
        var sum = 0L
        for (i in header.indices) {
            val inChecksum = i in CHECKSUM_OFFSET until CHECKSUM_OFFSET + CHECKSUM_LENGTH
            sum += if (inChecksum) SPACE.toLong() else (header[i].toLong() and BYTE_MASK.toLong())
        }
        val stored = parseOctal(header, CHECKSUM_OFFSET, CHECKSUM_LENGTH)
        if (sum != stored) throw IOException("TAR: suma de control incorrecta")
    }

    private fun paddingFor(size: Long): Long = (BLOCK - size % BLOCK) % BLOCK

    private fun readBlock(target: ByteArray): Boolean {
        var read = 0
        while (read < target.size) {
            val n = input.read(target, read, target.size - read)
            if (n < 0) {
                if (read == 0) return false
                throw IOException("TAR: archivo cortado")
            }
            read += n
        }
        return true
    }

    private fun skipBytes(count: Long) {
        var left = count
        val sink = ByteArray(SKIP_BUFFER)
        while (left > 0) {
            val n = input.read(sink, 0, minOf(left, sink.size.toLong()).toInt())
            if (n < 0) throw IOException("TAR: archivo cortado")
            left -= n
        }
    }

    private fun skipCurrent() {
        skipBytes(remaining + padding)
        remaining = 0
        padding = 0
    }

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and BYTE_MASK
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (remaining <= 0) return -1
        val n = input.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (n < 0) throw IOException("TAR: archivo cortado")
        remaining -= n
        return n
    }

    override fun close() = input.close()

    companion object {
        const val BLOCK = 512
        private const val NAME_OFFSET = 0
        private const val NAME_LENGTH = 100
        private const val SIZE_OFFSET = 124
        private const val SIZE_LENGTH = 12
        private const val CHECKSUM_OFFSET = 148
        private const val CHECKSUM_LENGTH = 8
        private const val TYPE_OFFSET = 156
        const val MAGIC_OFFSET = 257
        private const val MAGIC_LENGTH = 5
        private const val PREFIX_OFFSET = 345
        private const val PREFIX_LENGTH = 155
        private const val MAX_META = 1L shl 20
        private const val SKIP_BUFFER = 8192
        private const val OCTAL = 8
        private const val BYTE_MASK = 0xFF
        private const val BASE256_FLAG = 0x80
        private const val BITS_PER_BYTE = 8
        private const val ZERO: Byte = 0
        private const val NUL = '\u0000'
        private const val SPACE = ' '.code
    }
}
