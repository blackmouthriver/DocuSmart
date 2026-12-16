package com.docsmart.core.ads.presentation

import androidx.lifecycle.ViewModel
import com.docsmart.core.ads.AdManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Solo expone el AdManager a pantallas que no tienen ViewModel propio (utilidades y herramientas web). */
@HiltViewModel
class ScreenAdBannerViewModel
    @Inject
    constructor(
        val adManager: AdManager,
    ) : ViewModel()
