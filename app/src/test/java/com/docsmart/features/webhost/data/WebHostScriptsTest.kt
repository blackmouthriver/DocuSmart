package com.docsmart.features.webhost.data

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** El contrato que la web busca (src/shared/platform/native) y las piezas del puente. */
class WebHostScriptsTest {
    private val shim = WebHostScripts.CAPACITOR_SHIM

    @Test
    fun `imita el objeto Capacitor que la web reconoce como app`() {
        assertTrue(shim.contains("isNativePlatform: function () { return true; }"))
        assertTrue(shim.contains("getPlatform: function () { return 'android'; }"))
        assertTrue(shim.contains("Plugins: { Filesystem: Filesystem, Share: Share }"))
    }

    @Test
    fun `usa los metodos del puente nativo`() {
        listOf("beginFile", "appendChunk", "endFile", "host.share(").forEach { assertTrue(shim.contains(it), it) }
        assertTrue(shim.contains(WebHostScripts.BRIDGE_NAME))
        assertTrue(shim.contains(WebHostScripts.DONE_CALLBACK))
    }

    @Test
    fun `los trozos de base64 miden un multiplo de 4 para decodificarse por separado`() {
        val size = Regex("""i \+= (\d+)""").find(shim)!!.groupValues[1].toInt()
        assertTrue(size % 4 == 0)
    }

    @Test
    fun `el estilo provisional deja solo la herramienta`() {
        val css = WebHostScripts.HIDE_PAGE_CHROME
        assertTrue(css.contains("main > section:not(.tp-tool)"))
        assertTrue(css.contains("header.tp-nav"))
        val inner =
            listOf(
                ".share-app",
                ".next-steps",
                ".save-options > button:nth-child(n+3)",
                "button:has(+ input[webkitdirectory])",
            )
        inner.forEach { assertTrue(css.contains(it), it) }
    }

    @Test
    fun `la apariencia de la app se guarda donde la web la lee`() {
        val js = WebHostScripts.appearance(dark = true, accent = "TEAL", font = "large", animatedBackground = false)

        assertTrue(js.contains("localStorage.setItem('ds-appearance'"))
        listOf(""""theme":"dark"""", """"accent":"teal"""", """"font":"large"""", """"animatedBg":false""")
            .forEach { assertTrue(js.contains(it), it) }
    }

    @Test
    fun `el tema claro de la app es claro aunque el telefono este en oscuro`() {
        assertTrue(WebHostScripts.appearance(false, "BLUE", "normal", true).contains(""""theme":"light""""))
    }
}
