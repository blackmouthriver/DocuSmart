package com.docsmart.features.converter.domain.usecase

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class CsvTableTest {
    @Test
    fun `detecta coma punto y coma tabulacion y barra`() {
        assertEquals(',', CsvTable.detectDelimiter("a,b,c\n1,2,3"))
        assertEquals(';', CsvTable.detectDelimiter("a;b;c\n1;2;3"))
        assertEquals('\t', CsvTable.detectDelimiter("a\tb\tc\n1\t2\t3"))
        assertEquals('|', CsvTable.detectDelimiter("a|b|c\n1|2|3"))
    }

    @Test
    fun `una coma decimal no confunde al punto y coma`() {
        assertEquals(';', CsvTable.detectDelimiter("nombre;precio\nCafe;1,50\nTe;2,25"))
    }

    @Test
    fun `los separadores dentro de comillas no cuentan`() {
        assertEquals(';', CsvTable.detectDelimiter("\"a,b,c\";x\n\"d,e,f\";y"))
    }

    @Test
    fun `sin separador claro usa coma`() {
        assertEquals(',', CsvTable.detectDelimiter("solo texto"))
        assertEquals(',', CsvTable.detectDelimiter(""))
    }

    @Test
    fun `lee comillas dobles saltos de linea dentro de un campo y CRLF`() {
        val text = "a,b\r\n\"x, y\",\"dijo \"\"hola\"\"\"\r\n\"linea1\nlinea2\",z\r\n"
        val rows = CsvTable.parse(text)
        assertEquals(listOf(listOf("a", "b"), listOf("x, y", "dijo \"hola\""), listOf("linea1\nlinea2", "z")), rows)
    }

    @Test
    fun `quita la marca BOM y las filas vacias del final`() {
        assertEquals(listOf(listOf("a", "b")), CsvTable.parse("\uFEFFa,b\n\n\n"))
        assertTrue(CsvTable.parse("").isEmpty())
    }

    @Test
    fun `conserva campos vacios y la ultima fila sin salto`() {
        assertEquals(listOf(listOf("a", "", "c"), listOf("", "", "x")), CsvTable.parse("a,,c\n,,x"))
    }

    @Test
    fun `guarda como numero lo que es numero`() {
        assertEquals(1500.0, CsvTable.asNumber("1.500")!!.first)
        assertEquals(1234.56, CsvTable.asNumber("1 234,56")!!.first)
        assertEquals(NumFormat.PERCENT, CsvTable.asNumber("45%")!!.second)
        assertEquals(NumFormat.CURRENCY, CsvTable.asNumber("$ 2.000")!!.second)
        assertEquals(-3.5, CsvTable.asNumber("-3,5")!!.first)
    }

    @Test
    fun `deja como texto lo que se danaria como numero`() {
        assertNull(CsvTable.asNumber("007"), "ceros a la izquierda")
        assertNull(CsvTable.asNumber("0012345"), "cedula")
        assertNull(CsvTable.asNumber("+57 300 123 4567"))
        assertNull(CsvTable.asNumber("300 123 4567"), "telefono")
        assertNull(CsvTable.asNumber("1234567890123456"), "mas de 15 cifras")
        assertNull(CsvTable.asNumber(""))
        assertNull(CsvTable.asNumber("abc"))
        assertNotNull(CsvTable.asNumber("0"))
        assertNotNull(CsvTable.asNumber("0,5"))
    }

    @Test
    fun `la primera fila es encabezado en negrita si no tiene numeros`() {
        val sheet = CsvTable.toSheet(CsvTable.parse("Nombre,Edad\nAna,30\nLuis,41"), "Hoja")
        assertTrue(sheet.rows[0].all { it.bold })
        assertEquals("Nombre", sheet.rows[0][0].text)
        assertEquals(30.0, sheet.rows[1][1].number)
        assertEquals("Ana", sheet.rows[1][0].text)
        assertFalse(sheet.rows[1][0].bold)
    }

    @Test
    fun `sin encabezado no hay negrita y la primera fila se convierte`() {
        val sheet = CsvTable.toSheet(CsvTable.parse("1,2\n3,4"), "Hoja")
        assertFalse(sheet.rows[0][0].bold)
        assertEquals(1.0, sheet.rows[0][0].number)
    }

    @Test
    fun `un archivo de una sola fila no se toma como encabezado`() {
        val sheet = CsvTable.toSheet(CsvTable.parse("Nombre,Edad"), "Hoja")
        assertFalse(sheet.rows[0][0].bold)
    }

    @Test
    fun `nombre de hoja valido`() {
        assertEquals("a b", CsvTable.toSheet(listOf(listOf("x")), "a/b").name)
        assertEquals(31, CsvTable.toSheet(listOf(listOf("x")), "x".repeat(50)).name.length)
        assertEquals("Sheet1", CsvTable.toSheet(listOf(listOf("x")), "///").name.trim().ifEmpty { "Sheet1" })
    }

    @Test
    fun `decodifica UTF-8 con y sin marca y UTF-16`() {
        val utf8 = "caf\u00e9 \u00f1".toByteArray(Charsets.UTF_8)
        assertEquals("caf\u00e9 \u00f1", CsvDecoder.decode(utf8, "es"))
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + utf8
        assertEquals("caf\u00e9 \u00f1", CsvDecoder.decode(withBom, "es"))
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "ab".toByteArray(Charsets.UTF_16LE)
        assertEquals("ab", CsvDecoder.decode(utf16, "es"))
    }

    @Test
    fun `un CSV guardado por Excel en Windows-1252 se lee bien`() {
        val bytes = "a\u00f1o;caf\u00e9".toByteArray(charset("windows-1252"))
        assertEquals("a\u00f1o;caf\u00e9", CsvDecoder.decode(bytes, "es"))
    }

    @Test
    fun `usa la codificacion del idioma cuando no es UTF-8`() {
        val ru = "\u041f\u0440\u0438\u0432\u0435\u0442".toByteArray(charset("windows-1251"))
        assertEquals("\u041f\u0440\u0438\u0432\u0435\u0442", CsvDecoder.decode(ru, "ru"))
        val ja = "\u65e5\u672c\u8a9e".toByteArray(charset("Shift_JIS"))
        assertEquals("\u65e5\u672c\u8a9e", CsvDecoder.decode(ja, "ja"))
    }

    @Test
    fun `el xlsx resultante tiene los datos y el encabezado`() {
        val sheet = CsvTable.toSheet(CsvTable.parse("Producto;Precio\nCafe;1.500\nTe;2.250,50"), "Hoja")
        val out = ByteArrayOutputStream()
        XlsxWriter.write(listOf(sheet), out)
        val entries = HashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entries[it.name] = zip.readBytes().toString(Charsets.UTF_8) }
        }
        val xml = entries["xl/worksheets/sheet1.xml"]!!
        assertTrue(xml.contains("Producto"))
        assertTrue(xml.contains("Cafe"))
        assertTrue(xml.contains("1500"), "1.500 se guarda como 1500")
        assertTrue(xml.contains("2250.5"), "2.250,50 se guarda como 2250.5")
        assertTrue(entries.containsKey("xl/workbook.xml"))
    }
}
