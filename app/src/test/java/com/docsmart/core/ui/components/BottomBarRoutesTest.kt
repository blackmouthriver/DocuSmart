package com.docsmart.core.ui.components

import com.docsmart.core.navegation.NavRoutes
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BottomBarRoutesTest {
    @Test
    fun `las pestanas principales llevan la barra`() {
        listOf(NavRoutes.Home, NavRoutes.Library, NavRoutes.Converter, NavRoutes.PdfTools, NavRoutes.Settings)
            .forEach { assertTrue(showsBottomBar(it.route), it.route) }
    }

    @Test
    fun `las categorias y todas las herramientas a las que llevan tambien`() {
        listOf(
            NavRoutes.ToolCategory,
            NavRoutes.Utilities,
            NavRoutes.UtilityHash,
            NavRoutes.UtilityPassword,
            NavRoutes.UtilityCounter,
            NavRoutes.UtilityRename,
            NavRoutes.ImageCompress,
            NavRoutes.ImageResize,
            NavRoutes.ImageRotate,
            NavRoutes.ImageAdjust,
            NavRoutes.ImageRemoveBg,
            NavRoutes.ImageIdPhoto,
            NavRoutes.ImageToText,
            NavRoutes.Summarize,
            NavRoutes.Archives,
            NavRoutes.RotateVideo,
            NavRoutes.WebTool,
            NavRoutes.PdfPassword,
            NavRoutes.Security,
            NavRoutes.QrCreator,
            NavRoutes.QrHistory,
            NavRoutes.Trash,
        ).forEach { assertTrue(showsBottomBar(it.route), it.route) }
    }

    @Test
    fun `no se muestra en arranque, camara, visor ni Premium`() {
        assertFalse(showsBottomBar(null))
        listOf(
            NavRoutes.SplashMouthBlack,
            NavRoutes.SplashDocuSmart,
            NavRoutes.Onboarding,
            NavRoutes.Scanner,
            NavRoutes.QrReader,
            NavRoutes.Premium,
            NavRoutes.SecureFolder,
        ).forEach { assertFalse(showsBottomBar(it.route), it.route) }
        assertFalse(showsBottomBar("viewer/abc"))
    }
}
