package com.docsmart.core.rating

/** Estado guardado del aviso para calificar la app. */
data class RatingState(
    /** Veces que el usuario terminó con éxito una herramienta. */
    val successfulUses: Int = 0,
    /** `true` si ya calificó, o pidió no volver a ver el aviso. */
    val rated: Boolean = false,
    val timesShown: Int = 0,
    val lastShownAt: Long = 0L,
    val usesAtLastShown: Int = 0,
)

object RatingPromptLogic {
    /** Primer aviso: cuando ya terminó una herramienta dos veces (la primera es para que conozca la app). */
    const val FIRST_PROMPT_USES = 2

    /** Tras un «Más tarde»: esperar tantas herramientas más y tantos días antes de insistir. */
    const val USES_BETWEEN_PROMPTS = 3
    const val DAYS_BETWEEN_PROMPTS = 7

    /** Máximo de veces que se le pide a un mismo usuario. */
    const val MAX_PROMPTS = 3
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun shouldPrompt(
        state: RatingState,
        now: Long,
    ): Boolean {
        val eligible = !state.rated && state.timesShown < MAX_PROMPTS && state.successfulUses >= FIRST_PROMPT_USES
        val enoughTime = now - state.lastShownAt >= DAYS_BETWEEN_PROMPTS * DAY_MS
        val enoughUses = state.successfulUses - state.usesAtLastShown >= USES_BETWEEN_PROMPTS
        return eligible && (state.timesShown == 0 || (enoughTime && enoughUses))
    }
}
