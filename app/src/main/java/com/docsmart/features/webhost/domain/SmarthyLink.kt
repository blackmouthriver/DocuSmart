package com.docsmart.features.webhost.domain

import com.docsmart.core.navegation.routeForWebLink

/** A dónde lleva un enlace que el panel de Smarthy intentó abrir. */
internal sealed interface SmarthyLink {
    /** Una herramienta que la app tiene: se abre en la app. */
    data class OpenRoute(
        val route: String,
    ) : SmarthyLink

    /** Escribir al soporte (el panel ofrece «Enviar mi pregunta»). */
    data class Email(
        val uri: String,
    ) : SmarthyLink

    /** Cualquier otra cosa (páginas de la web, otros sitios): no se abre. */
    data object Ignore : SmarthyLink
}

/**
 * Traduce un enlace del panel de Smarthy. El panel propone herramientas con enlaces de la web
 * (`https://docusmart.online/comprimir-pdf`) o relativos al origen propio; en la app esos enlaces llevan
 * a la herramienta nativa o embebida, no a internet.
 */
internal fun resolveSmarthyLink(
    scheme: String?,
    host: String?,
    path: String?,
    uri: String,
): SmarthyLink =
    when {
        scheme == "mailto" -> SmarthyLink.Email(uri)
        host == WebToolRoutes.HOST || host?.lowercase() == "docusmart.online" ->
            routeForWebLink("https", "docusmart.online", path)?.let(SmarthyLink::OpenRoute) ?: SmarthyLink.Ignore
        else -> SmarthyLink.Ignore
    }
