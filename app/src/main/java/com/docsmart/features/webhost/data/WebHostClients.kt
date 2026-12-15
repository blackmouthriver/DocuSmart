package com.docsmart.features.webhost.data

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import com.docsmart.features.webhost.domain.WebToolRoutes
import timber.log.Timber

/**
 * Cliente del WebView del anfitrión: solo sirve el origen propio (archivos empaquetados). Todo lo demás
 * (anuncios, analítica, CDN, enlaces externos) se bloquea y queda en el registro.
 */
class WebHostViewClient(
    private val assetLoader: WebViewAssetLoader,
    private val injectOnPageStart: List<String>,
    private val onRenderProcessGone: () -> Unit,
) : WebViewClient() {
    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        if (WebToolRoutes.isOwnHost(request.url.host)) return assetLoader.shouldInterceptRequest(request.url)
        Timber.w("$TAG: red bloqueada: ${request.url.host}")
        return WebResourceResponse("text/plain", "utf-8", FORBIDDEN, "Blocked", emptyMap(), null)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest,
    ): Boolean {
        val own = WebToolRoutes.isOwnHost(request.url.host)
        if (!own) Timber.w("$TAG: navegación bloqueada: ${request.url.host}")
        return !own
    }

    // Respaldo para WebView sin soporte de scripts al inicio del documento.
    override fun onPageStarted(
        view: WebView,
        url: String,
        favicon: Bitmap?,
    ) {
        injectOnPageStart.forEach { view.evaluateJavascript(it, null) }
    }

    override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail,
    ): Boolean {
        Timber.e("$TAG: el proceso del WebView terminó (falla: ${detail.didCrash()})")
        onRenderProcessGone()
        return true
    }

    private companion object {
        const val TAG = "WebHost"
        const val FORBIDDEN = 403
    }
}

/** Cliente de Chrome del anfitrión: selector de archivos del sistema y registro de la consola de la página. */
class WebHostChromeClient(
    private val onFileChooser: (ValueCallback<Array<Uri>>, FileChooserParams) -> Boolean,
) : WebChromeClient() {
    override fun onShowFileChooser(
        view: WebView,
        callback: ValueCallback<Array<Uri>>,
        params: FileChooserParams,
    ): Boolean = onFileChooser(callback, params)

    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
        if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
            Timber.w("WebHost: consola: ${message.message()} (${message.sourceId()}:${message.lineNumber()})")
        }
        return true
    }
}
