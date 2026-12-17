package com.docsmart.core.ui.components.preview

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.docsmart.core.ui.test.forceLocale
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

/**
 * La vista previa «Antes / Después» (como la de la web) con archivos reales generados en la caché: un PDF de
 * dos páginas y un PNG. No usa Hilt ni red.
 */
class BeforeAfterPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val cache: File get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    private fun pdf(pages: Int): File {
        val file = File(cache, "bap_test_${pages}p.pdf")
        val doc = PdfDocument()
        repeat(pages) { index ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(300, 400, index + 1).create())
            page.canvas.drawColor(Color.WHITE)
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun png(): File {
        val file = File(cache, "bap_test.png")
        val bitmap = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun setContentEs(content: @Composable () -> Unit) {
        composeRule.setContent {
            val base = LocalContext.current
            val localized = remember(base) { forceLocale(base, "es-ES") }
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalResources provides localized.resources,
            ) { MaterialTheme { content() } }
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun sinResultado_muestraElAntesYElLugarDelDespues() {
        val source = pdf(2)
        setContentEs { BeforeAfterPreview(before = Uri.fromFile(source), after = null) }

        waitForText("2 páginas")
        composeRule.onNodeWithText("Antes").assertIsDisplayed()
        composeRule.onNodeWithTag("bap_placeholder").assertIsDisplayed()
        composeRule.onNodeWithText("Aquí verás el resultado").assertIsDisplayed()
    }

    @Test
    fun conResultado_muestraLosDosLadosYUnSoloControlDePaginas() {
        val source = pdf(2)
        setContentEs { BeforeAfterPreview(before = Uri.fromFile(source), after = Uri.fromFile(source)) }

        waitForText("Página 1 de 2")
        composeRule.onNodeWithTag("bap_before").assertIsDisplayed()
        composeRule.onNodeWithTag("bap_after").assertIsDisplayed()
        composeRule.onNodeWithTag("bap_prev").assertIsNotEnabled()

        composeRule.onNodeWithTag("bap_next").performClick()
        waitForText("Página 2 de 2")
        composeRule.onNodeWithTag("bap_next").assertIsNotEnabled()
    }

    @Test
    fun unaImagen_seRotulaComoImagenConSuPeso() {
        val source = png()
        setContentEs { BeforeAfterPreview(before = Uri.fromFile(source), after = Uri.fromFile(source)) }

        waitForText("Imagen")
        composeRule.onNodeWithTag("bap_before").assertIsDisplayed()
        composeRule.onNodeWithTag("bap_after").assertIsDisplayed()
    }

    @Test
    fun variosArchivos_seMuestranComoMiniaturasConElTotal() {
        val first = pdf(1)
        val second = pdf(2)
        setContentEs {
            BeforeAfterPreview(
                before = null,
                beforeMany = listOf(Uri.fromFile(first), Uri.fromFile(second)),
                after = null,
            )
        }

        waitForText("2 archivos")
        composeRule.onNodeWithTag("bap_before").assertIsDisplayed()
    }

    @Test
    fun sinPlaceholder_soloSeVeElAntes() {
        val source = png()
        setContentEs { BeforeAfterPreview(before = Uri.fromFile(source), after = null, showPlaceholder = false) }

        waitForText("Imagen")
        composeRule.onAllNodesWithText("Aquí verás el resultado").assertCountEquals(0)
    }
}
