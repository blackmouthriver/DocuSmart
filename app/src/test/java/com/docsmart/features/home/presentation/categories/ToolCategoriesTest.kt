package com.docsmart.features.home.presentation.categories

import com.docsmart.features.converter.presentation.visibleConversionTypes
import com.docsmart.features.webhost.presentation.WebToolCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ToolCategoriesTest {
    private val withWeb = ToolCategories.all(true, visibleConversionTypes(true))
    private val withoutWeb = ToolCategories.all(false, visibleConversionTypes(false))

    @Test
    fun `las categorias son las 12 de la web y en su mismo orden`() {
        assertEquals(
            listOf(
                "organizar",
                "editar",
                "documentos",
                "seguridad",
                "optimizar",
                "convertir",
                "imagen",
                "multimedia",
                "escanear",
                "archivos",
                "qr",
                "texto",
            ),
            withWeb.map { it.id.key },
        )
    }

    @Test
    fun `ninguna categoria esta vacia ni repite un boton`() {
        (withWeb + withoutWeb).forEach { category ->
            assertTrue(category.tools.isNotEmpty(), category.id.key)
            assertEquals(category.tools.size, category.tools.map { it.key }.toSet().size, category.id.key)
        }
    }

    @Test
    fun `cada boton lleva a una ruta y tiene nombre`() {
        withWeb.flatMap { it.tools }.forEach { tool ->
            assertTrue(tool.route.isNotBlank(), tool.key)
            assertTrue(tool.titleRes != null || tool.conversion != null, tool.key)
        }
    }

    @Test
    fun `no se pierde ninguna herramienta de la web embebida`() {
        val routes = withWeb.flatMap { it.tools }.map { it.route }.toSet()
        WebToolCatalog.ENTRIES.forEach { entry ->
            assertTrue("webtool/${entry.tool}" in routes, "falta ${entry.tool}")
        }
    }

    @Test
    fun `sin la web empaquetada no se ofrecen herramientas embebidas`() {
        val routes = withoutWeb.flatMap { it.tools }.map { it.route }
        assertFalse(routes.any { it.startsWith("webtool/") })
    }

    @Test
    fun `las herramientas de PDF van a su pantalla con la herramienta elegida`() {
        val organize = withWeb.first { it.id == ToolCategoryId.ORGANIZE }
        assertEquals("pdf_tools?initialTool=MERGE", organize.tools.first().route)
    }

    @Test
    fun `una categoria se encuentra por su clave y una desconocida no`() {
        assertEquals(ToolCategoryId.QR, ToolCategoryId.fromKey("qr"))
        assertNull(ToolCategoryId.fromKey("no-existe"))
        assertNull(ToolCategoryId.fromKey(null))
    }

    @Test
    fun `las conversiones de imagen salen en Convertir y tambien en Imagen`() {
        val convert = withWeb.first { it.id == ToolCategoryId.CONVERT }.tools.map { it.key }
        val image = withWeb.first { it.id == ToolCategoryId.IMAGE }.tools.map { it.key }
        assertTrue("convert/IMAGE_TO_JPG" in convert && "convert/IMAGE_TO_JPG" in image)
    }
}
