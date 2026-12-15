package com.docsmart.features.webhost.data

import android.content.res.AssetManager
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.IOException

/** Sirve el build de la web empaquetado en `assets/web` como si fuera el sitio, con las mismas cabeceras. */
class WebAssetHandler(
    private val assets: AssetManager,
) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val resolved = WebAssetResolver.resolve(path) { exists(it) }
        val stream =
            resolved?.let {
                try {
                    assets.open(it.assetPath)
                } catch (_: IOException) {
                    null
                }
            }
        return if (resolved != null && stream != null) {
            WebResourceResponse(resolved.mimeType, resolved.charset, 200, "OK", HEADERS, stream)
        } else {
            // Los modelos de IA no se empaquetan: se traen del servidor de modelos (ver WebModelRemote).
            WebModelRemote.open(path)
                ?: WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), null)
        }
    }

    private fun exists(assetPath: String): Boolean =
        try {
            assets.open(assetPath).close()
            true
        } catch (_: IOException) {
            false
        }

    private companion object {
        // Las que da Firebase Hosting a la web: la herramienta se comporta igual dentro de la app.
        val HEADERS =
            mapOf(
                "Cross-Origin-Opener-Policy" to "same-origin",
                "Cross-Origin-Resource-Policy" to "same-origin",
                "Cache-Control" to "no-cache",
            )
    }
}
