package com.docsmart.features.webhost.data

import android.webkit.WebResourceResponse
import timber.log.Timber
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Los modelos de IA pesados (Whisper, separación de voces) no viajan en la app: la web los baja la primera vez
 * desde Cloudflare Pages y los guarda en el almacenamiento del WebView. Dentro de la app la página los pide a su
 * propio origen (`/models/...`) y este objeto los trae del servidor de modelos, sin guardarlos aparte (los
 * conserva la propia página). Solo se piden las rutas de la lista blanca, siempre a ese único servidor.
 */
object WebModelRemote {
    const val ORIGIN = "https://docusmart-modelos.pages.dev"

    private val ALLOWED = Regex("^models/(whisper-base|diarization)/[A-Za-z0-9._-]+$")

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    /** Dirección remota de una ruta de la página, o nulo si no es un modelo permitido. */
    fun urlFor(path: String): String? {
        val clean = path.substringBefore('?').substringBefore('#').trimStart('/')
        return if (ALLOWED.matches(clean)) "$ORIGIN/$clean" else null
    }

    /** Respuesta con el archivo en streaming, o nulo si [path] no es un modelo permitido. */
    fun open(path: String): WebResourceResponse? {
        val url = urlFor(path) ?: return null
        return try {
            val connection = (URL(url).openConnection() as HttpURLConnection)
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            // Sin redirecciones: el archivo solo puede venir del servidor de modelos.
            connection.instanceFollowRedirects = false
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                WebResourceResponse(
                    WebAssetResolver.mimeOf(path.substringBefore('?')),
                    null,
                    200,
                    "OK",
                    mapOf("Cache-Control" to "no-cache"),
                    connection.inputStream,
                )
            } else {
                connection.disconnect()
                failure(connection.responseCode, "Bad Gateway")
            }
        } catch (e: IOException) {
            // Solo el tipo: sin red es lo esperado y el mensaje puede traer la dirección.
            Timber.w("WebModelRemote: ${e.javaClass.simpleName}")
            failure(GATEWAY_TIMEOUT, "Gateway Timeout")
        }
    }

    private fun failure(
        code: Int,
        reason: String,
    ) = WebResourceResponse("text/plain", "utf-8", code.coerceIn(MIN_ERROR, MAX_ERROR), reason, emptyMap(), null)

    private const val GATEWAY_TIMEOUT = 504
    private const val MIN_ERROR = 400
    private const val MAX_ERROR = 599
}
