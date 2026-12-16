package com.docsmart.features.webhost.domain

import com.docsmart.features.converter.domain.model.ConversionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class WebToolRoutesTest {
    @Test
    fun `el español no lleva prefijo y los demas idiomas usan su nombre de pagina`() {
        assertEquals("/word-a-pdf", WebToolRoutes.pathFor("word-a-pdf", "es"))
        assertEquals("/en/word-to-pdf", WebToolRoutes.pathFor("word-a-pdf", "en"))
        assertEquals("/pt/pdf-para-word", WebToolRoutes.pathFor("pdf-a-word", "pt"))
        assertEquals("/eu/wordetik-pdfra", WebToolRoutes.pathFor("word-a-pdf", "eu"))
    }

    @Test
    fun `un idioma que la web no tiene cae al ingles y una herramienta desconocida da null`() {
        assertEquals("/en/word-to-pdf", WebToolRoutes.pathFor("word-a-pdf", "xx"))
        assertNull(WebToolRoutes.pathFor("no-existe", "es"))
    }

    @Test
    fun `la pagina de todas las herramientas sigue la misma regla de idioma`() {
        assertEquals("/herramientas", WebToolRoutes.hubPath("es"))
        assertEquals("/en/tools", WebToolRoutes.hubPath("en"))
        assertEquals("/eu/tresnak", WebToolRoutes.hubPath("eu"))
        assertEquals("/en/tools", WebToolRoutes.hubPath("xx"))
    }

    @Test
    fun `webhost-tools json lista las mismas paginas de herramientas que el codigo`() {
        val hubs = File("webhost-tools.json").readText().substringAfter("\"hubs\"").substringBefore("\"tools\": {")
        val fromJson =
            Regex(""""([a-z]{2})"\s*:\s*"([a-z0-9-]+)"""")
                .findAll(hubs)
                .associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(WebToolRoutes.HUB_SLUGS, fromJson)
    }

    @Test
    fun `las cuatro conversiones ocultas que la web hace bien tienen herramienta`() {
        assertEquals(
            setOf(
                ConversionType.WORD_TO_PDF,
                ConversionType.EXCEL_TO_PDF,
                ConversionType.PPT_TO_PDF,
                ConversionType.PDF_TO_WORD,
            ),
            WebToolRoutes.CONVERSIONS.keys,
        )
        WebToolRoutes.CONVERSIONS.values.forEach { assertTrue(WebToolRoutes.isWebTool(it), it) }
    }

    @Test
    fun `el titulo de una conversion sale de sus formatos y las demas no tienen`() {
        assertEquals("Word → PDF", WebToolRoutes.conversionTitleFor("word-a-pdf"))
        assertNull(WebToolRoutes.conversionTitleFor("reparar-pdf"))
    }

    @Test
    fun `solo el origen propio se considera propio`() {
        assertTrue(WebToolRoutes.isOwnHost("appassets.androidplatform.net"))
        assertFalse(WebToolRoutes.isOwnHost("docusmart.online"))
        assertFalse(WebToolRoutes.isOwnHost("pagead2.googlesyndication.com"))
        assertFalse(WebToolRoutes.isOwnHost(null))
    }

    // app/webhost-tools.json es la fuente de la tarea syncWebAssets (qué páginas copiar del dist): si no
    // coincide con las rutas del código, la app abriría una página que no se empaquetó.
    @Test
    fun `webhost-tools json coincide con las rutas del codigo`() {
        val text = File("webhost-tools.json").readText()
        val tools = text.substringAfter("\"tools\": {")
        val fromJson =
            Regex(""""([a-z0-9-]+)"\s*:\s*\{([^}]*)\}""")
                .findAll(tools)
                .associate { m ->
                    m.groupValues[1] to
                        Regex(""""([a-z]{2})"\s*:\s*"([a-z0-9-]+)"""")
                            .findAll(m.groupValues[2])
                            .associate { it.groupValues[1] to it.groupValues[2] }
                }
        assertEquals(WebToolRoutes.SLUGS.keys, fromJson.keys)
        WebToolRoutes.SLUGS.forEach { (tool, slugs) ->
            assertEquals(slugs + ("es" to tool), fromJson.getValue(tool), tool)
        }
    }
}
