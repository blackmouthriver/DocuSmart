package com.docsmart.features.webhost.domain

/**
 * Cuándo Smarthy llama la atención. Misma regla que la web: la burbuja de presentación sale una vez por visita
 * (aquí, una vez por sesión de la app) y no vuelve a salir si la persona ya abrió el asistente.
 */
class SmarthyAttention {
    private var teased = false
    private var opened = false

    /** Si toca mostrar la burbuja de presentación. */
    fun shouldTease(): Boolean = !teased && !opened

    fun markTeased() {
        teased = true
    }

    fun markOpened() {
        opened = true
    }

    companion object {
        /** Estado compartido por toda la sesión de la app. */
        val Shared = SmarthyAttention()
    }
}
