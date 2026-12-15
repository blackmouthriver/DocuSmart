package com.docsmart.features.converter.presentation

import com.docsmart.features.converter.domain.model.ConversionType
import com.docsmart.features.converter.domain.model.HIDDEN_FROM_UI
import com.docsmart.features.webhost.domain.WebToolRoutes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VisibleConversionTypesTest {
    @Test
    fun `sin la web empaquetada siguen ocultas todas las conversiones ocultas`() {
        val visible = visibleConversionTypes(webHostBundled = false)
        assertTrue(visible.none { it in HIDDEN_FROM_UI })
    }

    @Test
    fun `con la web empaquetada se muestran las que la web hace bien y no las demas`() {
        val visible = visibleConversionTypes(webHostBundled = true)
        WebToolRoutes.CONVERSIONS.keys.forEach { assertTrue(it in visible, it.name) }
        assertFalse(ConversionType.WORD_TO_HTML in visible)
        assertFalse(ConversionType.EXCEL_TO_HTML in visible)
    }

    @Test
    fun `un acceso rapido no abre una conversion oculta`() {
        assertNull(resolveInitialType("WORD_TO_HTML", null))
        assertNull(resolveInitialType("WORD_TO_PDF", null))
        assertEquals(ConversionType.WORD_TO_TXT, resolveInitialType("WORD_TO_TXT", null))
    }
}
