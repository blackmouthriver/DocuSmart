# Petición a la web: «modo app» para el anfitrión embebido

**Fecha:** 2026-12-15 · **De:** sesión de la app (`docsmart`, rama `claude/app-paridad`) · **Para:** sesión de la web (`docusmart-web`)

La app ya muestra dentro de un WebView las herramientas Word a PDF, Excel a PDF, PowerPoint a PDF y PDF a Word, sirviendo el `dist` de la web desde sus assets (origen `https://appassets.androidplatform.net`, sin red). Funciona de punta a punta en un teléfono real. Hoy la app oculta con CSS inyectado lo que sobra de la página; es frágil (depende de nombres de clase) y se rompe si cambian. Pedimos que la web lo resuelva ella misma.

## Lo que la app hace hoy (se puede dejar de hacer cuando la web lo cubra)

La app inyecta antes de cargar la página:

1. Un objeto `window.Capacitor` con `isNativePlatform() === true`, `getPlatform() === 'android'` y `Plugins.Filesystem.writeFile` / `Plugins.Share.share`, que es el contrato que ya detecta `src/shared/platform/native/platform.ts`. **No cambiar ese contrato sin avisar**: la app depende de él.
2. Un CSS que oculta: `header.tp-nav`, `.skip-link`, `.tp-hero`, `main > section:not(.tp-tool)`, `footer`, `.site-foot`, `.ds-consent`, cualquier clase con `assistant`, `smarthy` o `launcher`, y dentro de la herramienta `.share-app`, `.next-steps` y los botones 3.º y 4.º de `.save-options` (Google Drive y Dropbox).

## Qué pedimos

Que, cuando la página detecta el anfitrión nativo (`isNativePlatform()`), **la propia web se renderice en «modo app»**:

- Sin cabecera con enlaces ni «Descargar app», sin portada, sin textos de SEO, sin pie, sin banner de consentimiento ni anuncios y sin el asistente flotante: solo `#tool`.
- Sin «Compartir la app» ni «Califica la app en Google Play» (`.share-app`).
- Sin «¿Y ahora?» (`.next-steps`) mientras la app no empaquete las demás herramientas: sus enlaces apuntarían a páginas que no están en el paquete. Alternativa: que la web lea una lista de herramientas disponibles que la app le pase y solo muestre esas.
- Sin los botones de Google Drive y Dropbox (necesitan red y sus propios SDK).
- Sin «Agregar una carpeta» (`input[webkitdirectory]`) en Comprimir archivos: el WebView de Android no tiene selector de carpetas y abre el de archivos. Hoy la app lo oculta con `button:has(+ input[webkitdirectory])`.
- Ningún `fetch`, `<script>` ni imagen a otro origen: la app **bloquea** todo lo que no sea `appassets.androidplatform.net` y lo registra. Hoy, en las 4 herramientas, no hay ninguna petición externa.
- Los textos «Descargar app», «Probar sin conexión» y similares no tienen sentido dentro de la app.
- Las herramientas de audio y video dicen «Todo se hace en tu navegador»: dentro de la app debería decir «en tu dispositivo».

## Qué no cambia

- Las páginas siguen funcionando igual en el navegador.
- El nombre de los archivos y las rutas `/<herramienta>` y `/<idioma>/<slug>` (los lee `app/webhost-tools.json`).

## Cómo lo probamos

Compilamos la app con tu `dist` ya construido (`../docusmart-web/dist`, sin tocar el repo de la web) y repetimos las 4 conversiones en el teléfono. Cuando exista el modo app, la app quita el CSS provisional (`WebHostScripts.HIDE_PAGE_CHROME`).

## Actualización 2026-12-16: Smarthy dentro de la app

La app ya trae a Smarthy en toda la app (botón flotante propio). Detalle y pedidos nuevos para la web en `smarthy-en-la-app.md` (contexto por `?contexto=<slug>`, API estable para abrir el panel, textos «en tu dispositivo»). Lo de arriba sigue igual: dentro de cada herramienta embebida la página no debe mostrar su propio asistente flotante.
