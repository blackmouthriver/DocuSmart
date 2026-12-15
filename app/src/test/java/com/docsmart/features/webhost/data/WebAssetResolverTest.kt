package com.docsmart.features.webhost.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WebAssetResolverTest {
    private val present =
        setOf("web/word-a-pdf.html", "web/en/word-to-pdf.html", "web/assets/app-1.js", "web/x/index.html")

    private fun resolve(path: String) = WebAssetResolver.resolve(path) { it in present }

    @Test
    fun `una ruta sin extension sirve su pagina html o su index`() {
        assertEquals("web/word-a-pdf.html", resolve("/word-a-pdf")?.assetPath)
        assertEquals("web/en/word-to-pdf.html", resolve("/en/word-to-pdf?x=1")?.assetPath)
        assertEquals("web/x/index.html", resolve("/x/")?.assetPath)
    }

    @Test
    fun `un archivo con extension se sirve tal cual con su tipo`() {
        val js = resolve("/assets/app-1.js")
        assertEquals("web/assets/app-1.js", js?.assetPath)
        assertEquals("text/javascript", js?.mimeType)
        assertEquals("utf-8", js?.charset)
    }

    @Test
    fun `wasm y fuentes llevan su tipo y sin charset`() {
        assertEquals("application/wasm", WebAssetResolver.mimeOf("a/b.wasm"))
        assertEquals("font/ttf", WebAssetResolver.mimeOf("Carlito-Regular.ttf"))
        assertEquals("application/octet-stream", WebAssetResolver.mimeOf("spa.traineddata"))
    }

    @Test
    fun `un gz se busca con la extension con la que se empaqueta`() {
        assertEquals(listOf("pdfjs/cmaps/x.bcmap.gzdata"), WebAssetResolver.candidates("/pdfjs/cmaps/x.bcmap.gz"))
    }

    @Test
    fun `lo que no existe da null y no se sale de la carpeta`() {
        assertNull(resolve("/no-existe"))
        assertEquals(emptyList<String>(), WebAssetResolver.candidates("/../secreto.txt"))
        assertNull(resolve("/assets/../../secreto"))
    }
}
