package com.docsmart.features.webhost.data

/**
 * JavaScript que la app inyecta antes de que cargue la página de la web (solo en el origen propio).
 *
 * La web ya sabe que corre dentro de una app cuando existe `window.Capacitor` (src/shared/platform/native):
 * entonces apaga AdSense, la analítica, el service worker y el botón de instalar, y guarda los archivos con
 * los complementos `Filesystem.writeFile` y `Share.share`. Aquí se imita ese contrato con el puente nativo
 * `DocuSmartHost` (WebHostBridge), sin tocar la web.
 */
object WebHostScripts {
    /** Nombre con el que el puente nativo queda expuesto a la página. */
    const val BRIDGE_NAME = "DocuSmartHost"

    private const val SMARTHY_TICK_MS = 150
    private const val SMARTHY_MAX_TICKS = 200

    /** Función global con la que la app avisa del resultado de `Share.share` (ver WebHostBridge). */
    const val DONE_CALLBACK = "__dsHostDone"

    // Trozos de 3 MB de base64 (múltiplo de 4): un archivo grande no viaja de golpe por el puente.
    private const val CHUNK_CHARS = 3 * 1024 * 1024

    val CAPACITOR_SHIM =
        """
        (function () {
          if (window.Capacitor) return;
          var host = window.$BRIDGE_NAME;
          var pending = {};
          var nextId = 1;
          window.$DONE_CALLBACK = function (id, ok, message) {
            var p = pending[id];
            if (!p) return;
            delete pending[id];
            if (ok) p.resolve({}); else p.reject(new Error(message || 'cancelled'));
          };
          var Filesystem = {
            writeFile: function (o) {
              return new Promise(function (resolve, reject) {
                try {
                  var id = host.beginFile(String(o.path));
                  var data = String(o.data);
                  for (var i = 0; i < data.length; i += $CHUNK_CHARS) host.appendChunk(id, data.substr(i, $CHUNK_CHARS));
                  resolve({ uri: host.endFile(id) });
                } catch (e) { reject(e); }
              });
            }
          };
          var Share = {
            share: function (o) {
              return new Promise(function (resolve, reject) {
                var id = String(nextId++);
                pending[id] = { resolve: resolve, reject: reject };
                host.share(id, String((o.files || [])[0] || ''));
              });
            }
          };
          window.Capacitor = {
            isNativePlatform: function () { return true; },
            getPlatform: function () { return 'android'; },
            Plugins: { Filesystem: Filesystem, Share: Share }
          };
        })();
        """.trimIndent()

    /**
     * Apariencia de la app para la web: tema, color de acento, tamaño de letra y fondo animado. La web los lee de
     * `localStorage["ds-appearance"]` (src/app/appearance.ts), así que la herramienta se ve igual que la app y no
     * como el teléfono (con la app en claro y el teléfono en oscuro, la web salía oscura dentro de una app clara).
     */
    fun appearance(
        dark: Boolean,
        accent: String,
        font: String,
        animatedBackground: Boolean,
    ): String {
        val theme = if (dark) "dark" else "light"
        val json =
            """{"theme":"$theme","accent":"${accent.lowercase()}","font":"$font",""" +
                """"animatedBg":$animatedBackground,"sidebar":"dark"}"""
        return "try { localStorage.setItem('$APPEARANCE_KEY', '$json'); } catch (e) {}"
    }

    const val APPEARANCE_KEY = "ds-appearance"

    /**
     * PROVISIONAL hasta que la web tenga un «modo app»: las páginas de herramienta traen cabecera con
     * «Descargar app», portada, textos de SEO, pie, banner de consentimiento y el chat de ayuda flotante,
     * que no hacen falta dentro de la app y tapan botones. Se oculta todo menos la herramienta (`.tp-tool`),
     * y dentro de ella lo que sale de la app o de este origen: compartir la app en redes y calificarla
     * (`.share-app`), enlaces a otras herramientas web no empaquetadas (`.next-steps`) y guardar en Google
     * Drive o Dropbox (los botones 3.º y 4.º de `.save-options`, que necesitan red) y «Agregar una carpeta»
     * (el WebView no tiene selector de carpetas: abriría el de archivos).
     * Depende de los nombres de clase de la web: si cambian, solo se vería más de la cuenta.
     */

    val HIDE_PAGE_CHROME =
        """
        (function () {
          var css = 'header.tp-nav, .skip-link, .tp-hero, main > section:not(.tp-tool), footer, .site-foot,' +
            ' .ds-consent, [class*="assistant"], [class*="smarthy"], [class*="launcher"],' +
            ' .share-app, .next-steps, .save-options > button:nth-child(n+3),' +
            ' button:has(+ input[webkitdirectory]) { display: none !important; }' +
            ' .tp-tool { margin-top: 0 !important; padding-top: 12px !important; }' +
            ' body.tool-page { padding-top: 0 !important; }';
          var style = document.createElement('style');
          style.textContent = css;
          (document.head || document.documentElement).appendChild(style);
        })();
        """.trimIndent()

    /** Nombre con el que el puente de Smarthy (cerrar y avisar que el panel está listo) queda expuesto a la página. */
    const val SMARTHY_BRIDGE_NAME = "DocuSmartSmarthy"

    /**
     * Deja visible solo el panel de Smarthy de la página de herramientas que lo aloja: oculta el resto, abre el
     * panel (pulsando el botón de la propia página), avisa a la app cuando ya se ve y cuando la persona lo cierra.
     */
    val SMARTHY_HOST =
        """
        (function () {
          var css = 'html, body { background: transparent !important; }' +
            ' body > *:not(.assistant-root):not(script):not(style) { display: none !important; }' +
            ' .assistant-fab, .assistant-teaser, .ds-consent { display: none !important; }' +
            ' body:has(.ds-consent) .assistant-root { display: block !important; }';
          var style = document.createElement('style');
          style.textContent = css;
          (document.head || document.documentElement).appendChild(style);
          var bridge = window.$SMARTHY_BRIDGE_NAME;
          var clicked = false, seen = false, finished = false, ticks = 0;
          var timer = setInterval(function () {
            if (finished || !bridge) { clearInterval(timer); return; }
            var panel = document.querySelector('.assistant-panel');
            if (panel) {
              if (!seen) { seen = true; bridge.ready(); }
              return;
            }
            if (seen) { finished = true; clearInterval(timer); bridge.close(); return; }
            var fab = document.querySelector('.assistant-fab');
            if (fab && !clicked) { clicked = true; fab.click(); }
            if (++ticks > $SMARTHY_MAX_TICKS) { finished = true; clearInterval(timer); bridge.close(); }
          }, $SMARTHY_TICK_MS);
        })();
        """.trimIndent()
}
