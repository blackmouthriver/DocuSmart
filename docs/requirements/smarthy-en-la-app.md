# Smarthy en la app (opción B)

**Fecha:** 2026-12-16 (actualizado 2026-12-17) · **Rama:** `claude/app-paridad` · **Decisión del propietario:** botón flotante en toda la app que abre el asistente de la web, sin conexión.

## Qué ve la persona

- Un botón redondo con la mascota de Smarthy, abajo a la derecha (encima de la barra inferior). Se puede **arrastrar** para que no tape nada; la posición se mantiene al cambiar de pantalla.
- **Está animado:** entra con un pequeño rebote, flota sobre una sombra suave, saluda al aparecer y guiña un ojo cada 6–11 s. A los 3,5 s de verse sale la burbuja «¿Necesitas ayuda? Soy Smarthy, pregúntame.» (se va sola a los 8 s; tocarla abre el panel, la X la cierra). Si la persona apagó las animaciones del sistema, Smarthy se ve quieto y sin parpadeos.
- Al tocarlo se abre el panel del asistente a pantalla completa (el mismo de la web: preguntas sugeridas, respuestas de la base de DocuSmart, «¿Te sirvió?»). Se cierra con la X o con «Atrás».
- Si Smarthy propone una herramienta («Abrir Comprimir PDF»), **se abre la pantalla de la app** (nativa o embebida), no la web.
- «Enviar mi pregunta» abre el correo del teléfono.
- Dentro de una herramienta embebida de la web (Word a PDF, etc.) el panel conoce la herramienta y sugiere preguntas de ella («¿Queda igual que en Word?»). En el resto de la app abre el panel general.
- **Se puede apagar:** Ajustes → Apariencia → «Asistente Smarthy» (activado por defecto; «Restablecer» lo reactiva). Se guarda en `ThemeManager.smarthyEnabled` y la capa solo se dibuja si está activo.
- No aparece en el arranque, la bienvenida, el Visor, el Escáner, el lector de QR ni la pantalla Premium.

## Cómo funciona (para quien mantenga la app)

| Pieza | Dónde |
|---|---|
| Botón y panel | `features/webhost/presentation/SmarthyAssistant.kt` (`SmarthyAssistantLayer`), colocado en `MainActivity` dentro del `Box` del Scaffold |
| Mascota y burbuja | `SmarthyMascot.kt` (rebote, flotación, saludo y guiño; imágenes del paquete de la web en `SmarthyPose.kt`; `rememberMascotPoses()` devuelve `null` mientras cargan, para no mostrar el ícono de respaldo un instante) y `SmarthyTeaser.kt` (burbuja: `TEASER_DELAY_MS` 3,5 s, `TEASER_VISIBLE_MS` 8 s) |
| Paquete sin conexión | `app/webhost-tools.json`: motor `asistente-smarthy` (carpetas `assistant/` y `smarthy/` del `dist`: base de conocimiento y modelo por idioma, mascota) y mapa `hubs` (página «Todas las herramientas» de cada idioma, que aloja el panel). `syncWebAssets` los copia; ~7,6 MB sin comprimir |
| Página anfitriona | La página «Todas las herramientas» del idioma (`WebToolRoutes.hubPath`): trae el botón flotante de la web y el panel, sin contexto de herramienta. En una herramienta embebida se usa la página de esa herramienta |
| Script de la página | `WebHostScripts.SMARTHY_HOST`: oculta todo salvo el panel, pulsa el botón de la propia página, avisa a la app cuando el panel ya se ve y cuando se cierra |
| Puente | `SmarthyBridge` (`DocuSmartSmarthy.ready()` / `.close()`) |
| Enlaces | `WebHostViewClient(onLeave)` entrega todo enlace del panel a `resolveSmarthyLink`: herramienta → ruta de la app (`routeForWebLink`), `mailto:` → correo, lo demás se ignora |
| Teclado | `consumeWindowInsets(innerPadding)` + `imePadding()`: el panel termina justo encima del teclado |

El WebView solo existe mientras el panel está abierto (se destruye al cerrar), por la memoria. Sin red: todo lo que no sea el origen propio se bloquea y se registra.

## Privacidad

El panel no envía nada: la búsqueda es local (BM25 sobre la base empaquetada) y la IA del navegador (Gemini Nano) no existe en el WebView, así que usa las respuestas fijas. La analítica de la web no sale (red bloqueada). Hay que reflejarlo en la política: «Smarthy responde en el dispositivo; lo que escribes no sale de él».

## Pendiente (fase 2, lo hace la sesión de la web)

1. **Contexto para las herramientas nativas.** Hoy, fuera de las 25 herramientas embebidas, el panel abre sin contexto. Pedido: que la página «Todas las herramientas» (o una entrada propia de «modo app») acepte `?contexto=<slug>` y lo pase como `context` al asistente.
2. **API estable para abrir el panel.** La app pulsa `.assistant-fab` (clase interna). Pedido: `window.__dsAssistant.open({ context })` (o equivalente) para no depender de los nombres de clase.
3. **Textos del modo app.** «Todo ocurre en tu navegador…» debería decir «en tu dispositivo» cuando `isNativePlatform()`.
4. **Estabilidad de rutas.** La app empaqueta `/assistant/<idioma>.json`, `/assistant/model/<idioma>.json`, `/smarthy/*.webp` y la página «Todas las herramientas» de cada idioma: si cambian de nombre, avisar para ajustar `webhost-tools.json`.
5. En `peticion-web-modo-app.md` se pedía ocultar el asistente en las herramientas embebidas: **se mantiene** (la app trae su propio botón) y la app lo oculta con su CSS.

## Pruebas

- Unitarias: `SmarthyLinkTest` (enlaces), `SmarthyAssistantTest` (pantallas sin botón, script), `WebToolRoutesTest` (hubs y `webhost-tools.json`).
- Instrumentadas: `SmarthyAssistantLayerTest` (botón, panel, «Atrás», Visor sin botón).
- En el teléfono (Motorola edge 30 neo, Android 14): botón, panel sin conexión, pregunta «cómo comprimo un PDF» → «Abrir Comprimir PDF» abre la pantalla nativa, teclado sin hueco, contexto en Word a PDF, cierre con la X.
