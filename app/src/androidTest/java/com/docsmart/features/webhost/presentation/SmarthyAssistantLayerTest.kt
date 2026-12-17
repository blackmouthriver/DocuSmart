package com.docsmart.features.webhost.presentation

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.features.webhost.domain.SmarthyAttention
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
        attention: SmarthyAttention = SmarthyAttention().apply { markTeased() },
    ) {
        composeRule.setContent {
            MaterialTheme {
                SmarthyAssistantLayer(currentRoute = route, webTool = null, onOpenRoute = {}, enabled = enabled, attention = attention)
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

    private fun hayBurbuja() = composeRule.onAllNodes(hasTestTag("smarthy_teaser")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun laBurbujaDePresentacion_apareceSola_yTocarlaAbreElPanel() {
        show("home", attention = SmarthyAttention())

        composeRule.waitUntil(timeoutMillis = 10_000) { hayBurbuja() }
        composeRule.onNodeWithTag("smarthy_teaser").assertIsDisplayed()
        composeRule.onNodeWithTag("smarthy_teaser").performClick()

        composeRule.onNodeWithTag("smarthy_panel").assertIsDisplayed()
    }

    @Test
    fun laBurbuja_seCierraConLaEquis_yElBotonSigueAhi() {
        show("home", attention = SmarthyAttention())
        composeRule.waitUntil(timeoutMillis = 10_000) { hayBurbuja() }

        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.smarthy_teaser_close)).performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) { !hayBurbuja() }
        composeRule.onNodeWithTag("smarthy_button").assertIsDisplayed()
    }
}
