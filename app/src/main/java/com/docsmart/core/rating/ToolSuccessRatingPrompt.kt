package com.docsmart.core.rating

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.docsmart.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import timber.log.Timber

private const val SHOW_DELAY_MS = 1200L

/** Punto de entrada de Hilt: da el gestor desde la aplicación, sin exigir un ViewModel ni una actividad de Hilt. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface RatingPromptEntryPoint {
    fun ratingPromptManager(): RatingPromptManager
}

/**
 * Se compone cuando una herramienta acaba de terminar bien. Cuenta ese uso y, si toca, pide con un aviso que
 * el usuario califique y comente la app en Google Play. Se le pide a todos por igual; nunca se condiciona
 * ni se premia la calificación.
 */
@Composable
fun ToolSuccessRatingPrompt(key: Any? = Unit) {
    val context = LocalContext.current
    val manager =
        remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, RatingPromptEntryPoint::class.java)
                .ratingPromptManager()
        }
    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (manager.onToolSuccess()) {
            delay(SHOW_DELAY_MS)
            visible = true
        }
    }
    if (!visible) return
    AlertDialog(
        onDismissRequest = { visible = false },
        title = { Text(stringResource(R.string.rating_prompt_title)) },
        text = {
            Column {
                Text(stringResource(R.string.rating_prompt_message))
                TextButton(
                    onClick = {
                        manager.markRated()
                        visible = false
                    },
                ) { Text(stringResource(R.string.rating_prompt_done)) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    manager.markRated()
                    visible = false
                    openPlayStoreListing(context)
                },
            ) { Text(stringResource(R.string.rating_prompt_rate)) }
        },
        dismissButton = {
            TextButton(onClick = { visible = false }) { Text(stringResource(R.string.rating_prompt_later)) }
        },
    )
}

/** Abre la ficha de DocuSmart en Google Play (o en el navegador si no hay Play Store). */
fun openPlayStoreListing(context: Context) {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
    try {
        context.startActivity(market)
    } catch (e: ActivityNotFoundException) {
        Timber.w("RatingPrompt: sin Play Store (${e.javaClass.simpleName})")
        val webUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
        val web = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
        try {
            context.startActivity(web)
        } catch (e2: ActivityNotFoundException) {
            Timber.w("RatingPrompt: sin navegador (${e2.javaClass.simpleName})")
            Toast.makeText(context, context.getString(R.string.qr_action_no_app), Toast.LENGTH_SHORT).show()
        }
    }
}
