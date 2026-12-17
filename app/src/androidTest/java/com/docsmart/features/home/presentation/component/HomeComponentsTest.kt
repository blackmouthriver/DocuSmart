package com.docsmart.features.home.presentation.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.platform.app.InstrumentationRegistry
import com.docsmart.R
import com.docsmart.core.ui.test.forceLocale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Ronda 18: cuadrícula de accesos rápidos de Home (Estudio y Protección; las herramientas
 * van por categorías), la lista de categorías y el placeholder de anuncio. Los callbacks se invocan por
 * semántica (OnClick) para no depender de que el nodo esté en pantalla.
 */
class HomeComponentsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    private fun string(resId: Int): String =
        forceLocale(InstrumentationRegistry.getInstrumentation().targetContext, "es-ES").getString(resId)

    private fun setGrid() {
        composeRule.setContent {
            val baseContext = LocalContext.current
            val localized = remember(baseContext) { forceLocale(baseContext, "es-ES") }
            CompositionLocalProvider(LocalContext provides localized, LocalResources provides localized.resources) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        QuickAccessGrid(
                            onSafeBoxClick = { calls += "safe" },
                            onStudyModeClick = { calls += "reading" },
                            onStudyMenuClick = { calls += "study" },
                            onNotesClick = { calls += "notes" },
                            onPomodoroClick = { calls += "pomodoro" },
                            onAgendaClick = { calls += "agenda" },
                            onTrashClick = { calls += "trash" },
                        )
                    }
                }
            }
        }
    }

    private fun invoke(text: String) {
        composeRule.onNodeWithText(text).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    @Test
    fun cadaAccesoRapido_invocaSuPropioCallback() {
        setGrid()

        composeRule.onNodeWithText(string(R.string.home_quick_access)).assertIsDisplayed()
        listOf(
            R.string.security_secure_folder,
            R.string.study_title,
            R.string.study_tab_reading,
            R.string.study_tab_notes,
            R.string.study_tab_pomodoro,
            R.string.home_agenda,
            R.string.library_trash,
        ).forEach { labelRes ->
            composeRule.onNodeWithText(string(labelRes)).performScrollTo()
            invoke(string(labelRes))
        }

        assertEquals(
            listOf(
                "safe",
                "study",
                "reading",
                "notes",
                "pomodoro",
                "agenda",
                "trash",
            ),
            calls,
        )
    }

    @Test
    fun categoriasDeInicio_sonDoceBotonesYAbreElQueSeToca() {
        val opened = mutableListOf<String>()
        composeRule.setContent {
            val baseContext = LocalContext.current
            val localized = remember(baseContext) { forceLocale(baseContext, "es-ES") }
            CompositionLocalProvider(LocalContext provides localized, LocalResources provides localized.resources) {
                MaterialTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ToolCategoryList(onOpenCategory = { opened += it })
                    }
                }
            }
        }

        listOf(
            R.string.home_cat_organize,
            R.string.home_cat_edit,
            R.string.home_cat_documents,
            R.string.home_cat_security,
            R.string.home_cat_optimize,
            R.string.home_cat_convert,
            R.string.home_cat_image,
            R.string.home_cat_media,
            R.string.home_cat_scan,
            R.string.home_cat_archives,
            R.string.home_cat_qr,
            R.string.home_cat_text,
        ).forEach { composeRule.onNodeWithText(string(it)).performScrollTo().assertIsDisplayed() }
        invoke(string(R.string.home_cat_image))

        assertEquals(listOf("imagen"), opened)
    }

    @Test
    fun placeholderDeAnuncio_muestraElEspacioPublicitario() {
        // Texto hardcodeado en AdBanner (placeholder sin uso real hoy).
        composeRule.setContent { MaterialTheme { AdBanner() } }

        composeRule.onNodeWithText("Espacio publicitario").assertIsDisplayed()
    }
}
