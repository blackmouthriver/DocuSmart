package com.docsmart.core.ui.test

import androidx.test.platform.app.InstrumentationRegistry
import io.mockk.clearAllMocks
import org.junit.runner.Description
import org.junit.runner.notification.RunListener

/**
 * Libera el registro de llamadas de MockK al terminar cada prueba.
 *
 * Hallazgo de la ronda 20 (volcado de heap): en Android, MockK deja los mocks
 * retenidos toda la vida del proceso y cada llamada guarda una Invocation con su
 * stack trace (108 mil en 89 pruebas de pdftools). Con ~560 pruebas en un solo
 * proceso el heap se llenaba (OutOfMemoryError) y el proceso moría antes de que
 * JaCoCo escribiera la cobertura. Se registra vía `testInstrumentationRunnerArguments`
 * (clave `listener`) en app/build.gradle.kts.
 *
 * También reinicia el contador del aviso para calificar la app: como vive en
 * SharedPreferences, sin esto el aviso aparecería a mitad de una prueba de pantalla
 * (a partir del 2.º éxito acumulado) y taparía los controles.
 */
class ClearMocksListener : RunListener() {
    private fun resetRatingPrompt() {
        runCatching {
            InstrumentationRegistry
                .getInstrumentation()
                .targetContext
                .getSharedPreferences("rating_prompt", android.content.Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
    }

    override fun testFinished(description: Description?) {
        runCatching { clearAllMocks(answers = false) }
        resetRatingPrompt()
    }
}
