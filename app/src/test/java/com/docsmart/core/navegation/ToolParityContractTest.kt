package com.docsmart.core.navegation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Contrato de paridad web <-> app (F1 del plan de paridad).
 *
 * `parity/web-tool-parity.json` es una COPIA de `src/shared/files/toolParity.json` del repo
 * `docusmart-web`, que declara por cada herramienta de la web si la app la tiene. Al cambiar el
 * archivo de la web hay que volver a copiarlo aquí (y regenerar `WebToolLinks`, ver su cabecera).
 *
 * Esta prueba falla si la app enlaza una herramienta que la copia no marca como `si`, o si la copia
 * marca `si` una herramienta que la app no enlaza: así la paridad no se desalinea en silencio.
 *
 * La web describe la app PUBLICADA, así que hay una excepción declarada a mano:
 * [PENDING_IN_WEB] (ya en el código, aún sin publicar).
 */
class ToolParityContractTest {
    private companion object {
        /** Enlazadas en esta versión; en la web deben pasar a `si` cuando se publique. */
        val PENDING_IN_WEB =
            setOf(
                "heic-a-jpg",
                "imagen-a-gif",
                "png-a-ico",
                "pdf-a-excel",
                "csv-a-excel",
                "excel-a-csv",
                "calcular-hash",
                "generador-de-contrasenas",
                "contador-de-palabras",
                "renombrar-archivos",
                "comprimir-imagen",
                "redimensionar-imagen",
                "rotar-imagen",
                "ajustar-imagen",
                "quitar-fondo",
                "foto-tamano-documento",
                "comprimir-archivos",
                "descomprimir-archivos",
                "comprimir-video",
                "convertir-video",
                "recortar-audio-video",
                "unir-videos",
                "video-a-gif",
                "video-a-mp3",
                "audio-a-texto",
                "imagen-a-texto",
                "resumir-pdf",
                "girar-video",
                "reparar-pdf",
                "quitar-metadatos",
                "pdf-a-pdfa",
                "cuenta-de-cobro",
                "hoja-de-vida",
                "pdf-a-powerpoint",
                "tiff-a-jpg",
                "svg-a-png",
                "recortar-imagen",
                "marca-de-agua-imagen",
                "comparar-textos",
                "imagen-a-avif",
            )
    }

    private val parity: Map<String, String> = loadParity()

    private fun loadParity(): Map<String, String> {
        val text =
            checkNotNull(javaClass.classLoader?.getResourceAsStream("parity/web-tool-parity.json")) {
                "falta parity/web-tool-parity.json en los recursos de prueba"
            }.bufferedReader().use { it.readText() }
        val tools = text.substringAfter("\"herramientas\"")
        return Regex(""""([a-z0-9-]+)"\s*:\s*\{\s*"app"\s*:\s*"([a-z-]+)"""")
            .findAll(tools)
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun `la copia del contrato tiene herramientas y solo estados conocidos`() {
        assertTrue(parity.size >= 40, "se esperaban al menos 40 herramientas, hay ${parity.size}")
        val known = setOf("si", "planeada", "evaluar", "solo-web")
        assertEquals(emptyMap<String, String>(), parity.filterValues { it !in known })
    }

    @Test
    fun `toda herramienta que la app enlaza esta declarada como si o espera a la web`() {
        val linked = WebToolLinks.ROUTES.keys
        val notDeclared = linked.filter { parity[it] != "si" && it !in PENDING_IN_WEB }
        assertEquals(emptyList<String>(), notDeclared, "la app enlaza herramientas que el contrato no marca como si")
    }

    @Test
    fun `la lista de pendientes en la web no guarda entradas viejas`() {
        // Cuando la web marque `si` una de estas (al publicar la app), hay que sacarla de la lista.
        assertEquals(emptyList<String>(), PENDING_IN_WEB.filter { parity[it] == "si" })
        assertEquals(emptyList<String>(), PENDING_IN_WEB.filter { it !in parity || it !in WebToolLinks.ROUTES })
    }

    @Test
    fun `toda herramienta declarada como si esta enlazada en la app`() {
        val declared = parity.filterValues { it == "si" }.keys
        val missing = declared.filter { it !in WebToolLinks.ROUTES }
        assertEquals(emptyList<String>(), missing, "el contrato marca como si herramientas que la app no enlaza")
    }
}
