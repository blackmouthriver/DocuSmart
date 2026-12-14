package com.docsmart.features.archives.domain

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Path
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipOutputStream

private const val OCTAL_SIZE_DIGITS = 11
private const val OCTAL_SUM_DIGITS = 6

class ArchiveReaderTest {
    @TempDir
    lateinit var dir: Path

    private class MemorySink : ArchiveSink {
        val files = LinkedHashMap<String, ByteArray>()
        val directories = mutableListOf<String>()

        override fun directory(path: String) {
            directories.add(path)
        }

        override fun file(
            path: String,
            data: InputStream,
        ) {
            files[path] = data.readBytes()
        }
    }

    private fun file(
        name: String,
        bytes: ByteArray,
    ): File = File(dir.toFile(), name).also { it.writeBytes(bytes) }

    private fun zipBytes(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun tarEntry(
        name: String,
        content: ByteArray = ByteArray(0),
        type: Char = '0',
        prefix: String = "",
    ): ByteArray {
        val header = ByteArray(TarInputStream.BLOCK)
        name.toByteArray().copyInto(header, 0)
        "0000644".toByteArray().copyInto(header, 100)
        Integer.toOctalString(content.size).padStart(OCTAL_SIZE_DIGITS, '0').toByteArray().copyInto(header, 124)
        header[156] = type.code.toByte()
        "ustar".toByteArray().copyInto(header, TarInputStream.MAGIC_OFFSET)
        prefix.toByteArray().copyInto(header, 345)
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        val sum = header.sumOf { it.toInt() and 0xFF }
        Integer.toOctalString(sum).padStart(OCTAL_SUM_DIGITS, '0').toByteArray().copyInto(header, 148)
        header[154] = 0
        val padding = ByteArray((TarInputStream.BLOCK - content.size % TarInputStream.BLOCK) % TarInputStream.BLOCK)
        return header + content + padding
    }

    private fun tarBytes(vararg entries: ByteArray): ByteArray =
        entries.fold(ByteArray(0)) { acc, e -> acc + e } + ByteArray(TarInputStream.BLOCK * 2)

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    @Test
    fun `rutas seguras sin salirse de la carpeta`() {
        assertEquals("etc/passwd", ArchivePaths.safe("../../etc/passwd"))
        assertEquals("abs/a.txt", ArchivePaths.safe("/abs/a.txt"))
        assertEquals("a/b/c.txt", ArchivePaths.safe("a\\b\\c.txt"))
        assertEquals("a_b_.txt", ArchivePaths.safe("a:b*.txt"))
        assertEquals("archivo", ArchivePaths.safe(".."))
        assertNull(ArchivePaths.safeOrNull("./"))
        assertNull(ArchivePaths.safeOrNull("/"))
    }

    @Test
    fun `nombres repetidos se distinguen`() {
        assertEquals(
            listOf("a.txt", "A (2).txt", "b", "a (3).txt"),
            ArchivePaths.uniqueNames(listOf("a.txt", "A.txt", "b", "a.txt")),
        )
    }

    @Test
    fun `la carpeta de destino lleva el nombre del comprimido`() {
        assertEquals("fotos", ArchivePaths.folderNameFor("fotos.tar.gz"))
        assertEquals("mi.archivo", ArchivePaths.folderNameFor("mi.archivo.zip"))
        assertEquals("datos", ArchivePaths.folderNameFor("datos.TGZ"))
        assertEquals("notas", ArchivePaths.folderNameFor("notas"))
    }

    @Test
    fun `crea un zip con nombres unicos y se lee de vuelta`() {
        val out = ByteArrayOutputStream()
        val sources =
            listOf("a.txt" to "uno", "a.txt" to "dos", "sub/b.txt" to "tres").map { (name, text) ->
                ZipSource(name) { ByteArrayInputStream(text.toByteArray()) }
            }
        assertEquals(3, ZipBuilder.write(out, sources, ZipLevel.MAX))
        val sink = MemorySink()
        val count = ArchiveReader.extract(file("x.zip", out.toByteArray()), "x.zip", sink)
        assertEquals(3, count)
        assertEquals("uno", String(sink.files.getValue("a.txt")))
        assertEquals("dos", String(sink.files.getValue("a (2).txt")))
        assertEquals("tres", String(sink.files.getValue("sub/b.txt")))
    }

    @Test
    fun `un zip con ruta fuera de la carpeta se deja dentro`() {
        val sink = MemorySink()
        ArchiveReader.extract(file("evil.zip", zipBytes("../../evil.txt" to "x")), "evil.zip", sink)
        assertEquals(listOf("evil.txt"), sink.files.keys.toList())
    }

    @Test
    fun `lee un tar con carpetas prefijo y raiz`() {
        val tar =
            tarBytes(
                tarEntry("./", type = '5'),
                tarEntry("docs/", type = '5'),
                tarEntry("a.txt", "hola".toByteArray()),
                tarEntry("b.txt", "mundo".toByteArray(), prefix = "docs"),
            )
        val sink = MemorySink()
        val count = ArchiveReader.extract(file("t.tar", tar), "t.tar", sink)
        assertEquals(2, count)
        assertEquals(listOf("docs"), sink.directories)
        assertEquals("hola", String(sink.files.getValue("a.txt")))
        assertEquals("mundo", String(sink.files.getValue("docs/b.txt")))
    }

    @Test
    fun `lee nombres largos de GNU y de pax`() {
        val long = "carpeta/" + "x".repeat(60) + "/" + "y".repeat(60) + ".txt"
        val pax = "30 path=pax/nombre-largo.txt\n".toByteArray()
        val tar =
            tarBytes(
                tarEntry("././@LongLink", (long + "\u0000").toByteArray(), type = 'L'),
                tarEntry("recortado", "uno".toByteArray()),
                tarEntry("PaxHeader", pax, type = 'x'),
                tarEntry("otro", "dos".toByteArray()),
            )
        val sink = MemorySink()
        ArchiveReader.extract(file("l.tar", tar), "l.tar", sink)
        assertEquals("uno", String(sink.files.getValue(long)))
        assertEquals("dos", String(sink.files.getValue("pax/nombre-largo.txt")))
    }

    @Test
    fun `un tar gz y un tgz se abren`() {
        val tar = tarBytes(tarEntry("a.txt", "hola".toByteArray()))
        listOf("c.tar.gz", "c.tgz").forEach { name ->
            val sink = MemorySink()
            ArchiveReader.extract(file(name, gzip(tar)), name, sink)
            assertEquals("hola", String(sink.files.getValue("a.txt")))
        }
    }

    @Test
    fun `un gz suelto da su archivo sin la extension`() {
        val sink = MemorySink()
        ArchiveReader.extract(file("nota.txt.gz", gzip("contenido".toByteArray())), "nota.txt.gz", sink)
        assertEquals("contenido", String(sink.files.getValue("nota.txt")))
    }

    @Test
    fun `respeta los topes de tamaño y de cantidad`() {
        val zip = file("big.zip", zipBytes("a.txt" to "x".repeat(100), "b.txt" to "y"))
        assertThrows(ArchiveTooBigException::class.java) {
            ArchiveReader.extract(zip, "big.zip", MemorySink(), ArchiveLimits(maxBytes = 10))
        }
        assertThrows(ArchiveTooBigException::class.java) {
            ArchiveReader.extract(zip, "big.zip", MemorySink(), ArchiveLimits(maxFiles = 1))
        }
    }

    @Test
    fun `un archivo que no es un comprimido se rechaza`() {
        assertThrows(ArchiveFormatException::class.java) {
            ArchiveReader.extract(file("raro.zip", "esto no es un zip".toByteArray()), "raro.zip", MemorySink())
        }
    }

    @Test
    fun `un tar con la suma de control mala es un error`() {
        val tar = tarBytes(tarEntry("a.txt", "hola".toByteArray()))
        tar[0] = 'Z'.code.toByte()
        assertThrows(IOException::class.java) { ArchiveReader.extract(file("m.tar", tar), "m.tar", MemorySink()) }
    }

    @Test
    fun `el tamaño en base 256 de un tar grande se lee`() {
        val tar = tarEntry("a.txt", "hola".toByteArray())
        val header = tar.copyOf(TarInputStream.BLOCK)
        header[124] = 0x80.toByte()
        for (i in 125 until 135) header[i] = 0
        header[135] = 4
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        val checksum = Integer.toOctalString(header.sumOf { it.toInt() and 0xFF }).padStart(OCTAL_SUM_DIGITS, '0')
        checksum.toByteArray().copyInto(header, 148)
        header[154] = 0
        val reader = TarInputStream(ByteArrayInputStream(header + tar.copyOfRange(TarInputStream.BLOCK, tar.size)))
        val entry = reader.nextEntry()!!
        assertEquals(4L, entry.size)
        assertTrue(entry.path == "a.txt" && !entry.isDirectory)
        assertArrayEquals("hola".toByteArray(), reader.readBytes())
    }

    @Test
    fun `el rechazo de Android 14 por rutas peligrosas tiene su propio error`() {
        assertThrows(ArchiveUnsafePathException::class.java) {
            ZipOpener.rejectUnsafePath(ZipException("Invalid zip entry path: ../fuera.txt"))
        }
        ZipOpener.rejectUnsafePath(ZipException("invalid END header"))
    }
}
