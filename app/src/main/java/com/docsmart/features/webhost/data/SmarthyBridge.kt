package com.docsmart.features.webhost.data

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

/**
 * Puente entre el panel de Smarthy (que corre dentro de un WebView) y la app: la página avisa cuando el panel ya
 * se ve y cuando la persona lo cierra. Los avisos llegan en un hilo del WebView; se pasan al hilo principal.
 */
class SmarthyBridge(
    private val onReady: () -> Unit,
    private val onClose: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun ready() {
        main.post(onReady)
    }

    @JavascriptInterface
    fun close() {
        main.post(onClose)
    }
}
