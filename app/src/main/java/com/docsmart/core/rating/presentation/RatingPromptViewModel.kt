package com.docsmart.core.rating.presentation

import androidx.lifecycle.ViewModel
import com.docsmart.core.rating.RatingPromptManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Da acceso al [RatingPromptManager] a las pantallas de herramientas, que no tienen un ViewModel común. */
@HiltViewModel
class RatingPromptViewModel
    @Inject
    constructor(
        val manager: RatingPromptManager,
    ) : ViewModel()
