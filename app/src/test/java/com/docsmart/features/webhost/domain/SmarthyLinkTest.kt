package com.docsmart.features.webhost.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SmarthyLinkTest {
    @Test
    fun `un enlace de herramienta de la web abre la herramienta de la app`() {
        assertEquals(
            SmarthyLink.OpenRoute("pdf_tools?initialTool=COMPRESS"),
            resolveSmarthyLink("https", "docusmart.online", "/comprimir-pdf", "https://docusmart.online/comprimir-pdf"),
        )
    }

    @Test
    fun `una herramienta embebida abre su pantalla de la web empaquetada`() {
        assertEquals(
            SmarthyLink.OpenRoute("webtool/word-a-pdf"),
            resolveSmarthyLink("https", "docusmart.online", "/word-a-pdf", "https://docusmart.online/word-a-pdf"),
        )
    }

    @Test
    fun `un enlace relativo al origen propio y en otro idioma tambien se reconoce`() {
        assertEquals(
            SmarthyLink.OpenRoute("pdf_tools?initialTool=COMPRESS"),
            resolveSmarthyLink("https", WebToolRoutes.HOST, "/en/compress-pdf", "https://x/en/compress-pdf"),
        )
    }

    @Test
    fun `escribir al soporte abre el correo`() {
        val uri = "mailto:soporte@example.com?subject=Hola"
        assertEquals(SmarthyLink.Email(uri), resolveSmarthyLink("mailto", null, null, uri))
    }

    @Test
    fun `paginas de la web y otros sitios no se abren`() {
        assertEquals(
            SmarthyLink.Ignore,
            resolveSmarthyLink("https", "docusmart.online", "/privacidad", "https://docusmart.online/privacidad"),
        )
        assertEquals(
            SmarthyLink.Ignore,
            resolveSmarthyLink("https", "example.com", "/comprimir-pdf", "https://example.com/comprimir-pdf"),
        )
        assertEquals(
            SmarthyLink.Ignore,
            resolveSmarthyLink("https", WebToolRoutes.HOST, "/app/", "https://${WebToolRoutes.HOST}/app/#/home"),
        )
    }
}
