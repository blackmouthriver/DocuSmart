package com.docsmart.core.ads

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.docsmart.core.ads.presentation.ScreenAdBannerViewModel

/**
 * Banner de anuncios de la parte superior de una pantalla (oculto para Premium), con la misma separación
 * que el resto de pantallas. Para las pantallas nuevas (utilidades y herramientas de la web embebidas),
 * que no tienen un ViewModel propio donde tomar el `AdManager`.
 */
@Composable
fun ScreenAdBanner(
    adUnitId: String,
    modifier: Modifier = Modifier,
    viewModel: ScreenAdBannerViewModel = hiltViewModel(),
) {
    val isPremium by viewModel.adManager.isPremium.collectAsStateWithLifecycle()
    if (isPremium) return
    Column(modifier = modifier) {
        DocuSmartBannerAd(adUnitId = adUnitId, adManager = viewModel.adManager)
        Spacer(Modifier.height(8.dp))
    }
}
