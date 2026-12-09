package com.docsmart.features.converter.domain.usecase

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Texto de un archivo CSV. Reconoce las marcas UTF-8 y UTF-16; sin marca prueba UTF-8 estricto y, si no lo es,
 * usa la codificacion que Excel guarda en el idioma de la app (Windows-1252 en Europa occidental y America,
 * Windows-1251 en ruso, Shift_JIS, EUC-KR y GB18030 en japones, coreano y chino).
 */
internal object CsvDecoder {
    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    private const val UTF16_LE_MARK = 0xFF
    private const val UTF16_BE_MARK = 0xFE

    private val LEGACY_BY_LANGUAGE =
        mapOf("ru" to "windows-1251", "ja" to "Shift_JIS", "ko" to "EUC-KR", "zh" to "GB18030")
    private const val DEFAULT_LEGACY = "windows-1252"

    fun decode(
        bytes: ByteArray,
        language: String,
    ): String {
        val first = bytes.getOrNull(0)?.toInt()?.and(0xFF)
        val second = bytes.getOrNull(1)?.toInt()?.and(0xFF)
        return when {
            bytes.size >= UTF8_BOM.size && bytes.copyOf(UTF8_BOM.size).contentEquals(UTF8_BOM) ->
                String(bytes, UTF8_BOM.size, bytes.size - UTF8_BOM.size, Charsets.UTF_8)
            first == UTF16_LE_MARK && second == UTF16_BE_MARK -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            first == UTF16_BE_MARK && second == UTF16_LE_MARK -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> strictUtf8(bytes) ?: String(bytes, Charset.forName(LEGACY_BY_LANGUAGE[language] ?: DEFAULT_LEGACY))
        }
    }

    private fun strictUtf8(bytes: ByteArray): String? {
        val decoder =
            Charsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
        // En UTF-8 nunca hay mas caracteres que bytes.
        val chars = CharBuffer.allocate(bytes.size)
        val result = decoder.decode(ByteBuffer.wrap(bytes), chars, true)
        if (result.isError) return null
        decoder.flush(chars)
        chars.flip()
        return chars.toString()
    }
}
