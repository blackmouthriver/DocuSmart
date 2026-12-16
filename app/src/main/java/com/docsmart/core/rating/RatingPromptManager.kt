package com.docsmart.core.rating

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decide cuándo pedirle al usuario que califique y comente la app en Google Play. Solo cuenta herramientas que
 * terminaron bien y guarda en el teléfono si ya calificó; no se envía nada a ningún servidor.
 */
@Singleton
class RatingPromptManager
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        private fun load() =
            RatingState(
                successfulUses = prefs.getInt(KEY_USES, 0),
                rated = prefs.getBoolean(KEY_RATED, false),
                timesShown = prefs.getInt(KEY_SHOWN, 0),
                lastShownAt = prefs.getLong(KEY_LAST_SHOWN, 0L),
                usesAtLastShown = prefs.getInt(KEY_USES_AT_SHOWN, 0),
            )

        /** Cuenta una herramienta terminada y dice si toca mostrar el aviso ahora (y lo deja anotado como mostrado). */
        @Synchronized
        fun onToolSuccess(now: Long = System.currentTimeMillis()): Boolean {
            val counted = load().copy(successfulUses = load().successfulUses + 1)
            val show = RatingPromptLogic.shouldPrompt(counted, now)
            prefs.edit().putInt(KEY_USES, counted.successfulUses).apply()
            if (show) {
                prefs
                    .edit()
                    .putInt(KEY_SHOWN, counted.timesShown + 1)
                    .putLong(KEY_LAST_SHOWN, now)
                    .putInt(KEY_USES_AT_SHOWN, counted.successfulUses)
                    .apply()
            }
            return show
        }

        /** Calificó o pidió no volver a ver el aviso. */
        fun markRated() = prefs.edit().putBoolean(KEY_RATED, true).apply()

        private companion object {
            const val PREFS_NAME = "rating_prompt"
            const val KEY_USES = "successful_uses"
            const val KEY_RATED = "rated"
            const val KEY_SHOWN = "times_shown"
            const val KEY_LAST_SHOWN = "last_shown_at"
            const val KEY_USES_AT_SHOWN = "uses_at_last_shown"
        }
    }
