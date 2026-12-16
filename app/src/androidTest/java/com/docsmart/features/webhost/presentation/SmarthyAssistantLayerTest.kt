package com.docsmart.features.webhost.presentation

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.docsmart.BuildConfig
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Smarthy en toda la app: el botón flotante y el panel que se abre a pantalla completa. */
class SmarthyAssistantLayerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun conLaWebEmpaquetada() {
        assumeTrue(BuildConfig.WEB_HOST_BUNDLED)
    }

    private fun show(
        route: String?,
        enabled: Boolean = true,
    ) {
        composeRule.setContent {
            MaterialTheme {
                SmarthyAssistantLayer(currentRoute = route, webTool = null, onOpenRoute = {}, enabled = enabled)
            }
        }
    }

    @Test
    fun enInicio_elBotonSeVe() {
        show("home")

        composeRule.onNodeWithTag("smarthy_button").assertIsDisplayed()
    }

    @Test
    fun enElVisor_noHayBoton() {
        show("viewer/abc")

        composeRule.onAllNodes(hasTestTag("smarthy_button")).assertCountEquals(0)
    }

    @Test
    fun conSmarthyDesactivadoEnAjustes_noHayBoton() {
        show("home", enabled = false)

        composeRule.onAllNodes(hasTestTag("smarthy_button")).assertCountEquals(0)
    }

    @Test
    fun alTocarElBoton_abreElPanel_yAtrasLoCierra() {
        show("home")

        composeRule.onNodeWithTag("smarthy_button").performClick()
        composeRule.onNodeWithTag("smarthy_panel").assertIsDisplayed()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithTag("smarthy_button").assertIsDisplayed()
    }
}
