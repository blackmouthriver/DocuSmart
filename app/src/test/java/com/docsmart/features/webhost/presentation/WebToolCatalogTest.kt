package com.docsmart.features.webhost.presentation

import com.docsmart.features.webhost.domain.WebToolRoutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WebToolCatalogTest {
    @Test
    fun `toda herramienta embebida tiene su entrada en el Convertidor o en el menu y no se repite`() {
        val inMenu = WebToolCatalog.ENTRIES.map { it.tool }
        assertEquals(inMenu.size, inMenu.toSet().size, "herramienta repetida en el menu")
        val covered = inMenu.toSet() + WebToolRoutes.CONVERSIONS.values
        assertEquals(WebToolRoutes.SLUGS.keys, covered)
    }
}
