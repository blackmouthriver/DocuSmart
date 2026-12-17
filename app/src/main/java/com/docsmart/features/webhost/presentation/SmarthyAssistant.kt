package com.docsmart.features.webhost.presentation

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.core.navegation.NavRoutes
import com.docsmart.features.webhost.data.SmarthyBridge
import com.docsmart.features.webhost.data.WebAssetHandler
import com.docsmart.features.webhost.data.WebHostChromeClient
import com.docsmart.features.webhost.data.WebHostScripts
import com.docsmart.features.webhost.data.WebHostViewClient
import com.docsmart.features.webhost.domain.SmarthyAttention
import com.docsmart.features.webhost.domain.SmarthyLink
import com.docsmart.features.webhost.domain.WebToolRoutes
import com.docsmart.features.webhost.domain.resolveSmarthyLink
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BUTTON_SIZE = 72.dp
private val BUTTON_MARGIN = 12.dp
private val FALLBACK_SIZE = 56.dp
private val TEASER_GAP = 4.dp
private val TEASER_MAX_WIDTH = 280.dp
private val TEASER_MIN_SIDE_SPACE = 180.dp

/** Pantallas donde el botón estorba (cámaras, lectura, arranque) o no tiene sentido. */
internal fun isSmarthyHiddenRoute(route: String?): Boolean =
    route == null ||
        route == NavRoutes.SplashMouthBlack.route ||
        route == NavRoutes.SplashDocuSmart.route ||
        route == NavRoutes.Onboarding.route ||
        route == NavRoutes.Scanner.route ||
        route == NavRoutes.QrReader.route ||
        route == NavRoutes.Premium.route ||
        route.startsWith("viewer/")

/**
 * Smarthy, el asistente de DocuSmart, en toda la app: un botón flotante (se puede arrastrar para que no tape nada)
 * que abre el panel de la web, ya empaquetado y sin conexión, a pantalla completa. Dentro de una herramienta de la
 * web el panel sabe cuál es; en el resto de la app abre el panel general. Los enlaces que propone el asistente se
 * abren como pantallas de la app. Se puede apagar desde Ajustes (`enabled`).
 */
@Composable
fun SmarthyAssistantLayer(
    currentRoute: String?,
    webTool: String?,
    onOpenRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    attention: SmarthyAttention = SmarthyAttention.Shared,
) {
    if (!enabled || !BuildConfig.WEB_HOST_BUNDLED || isSmarthyHiddenRoute(currentRoute)) return
    var open by rememberSaveable { mutableStateOf(false) }
    val language = LocalConfiguration.current.locales[0].language
    val path =
        remember(webTool, language) {
            webTool?.let { WebToolRoutes.pathFor(it, language) } ?: WebToolRoutes.hubPath(language)
        }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        if (open) {
            SmarthyPanel(
                path = path,
                onClose = { open = false },
                onOpenRoute = { route ->
                    open = false
                    onOpenRoute(route)
                },
            )
        } else {
            SmarthyFloating(
                areaWidthPx = constraints.maxWidth,
                areaHeightPx = constraints.maxHeight,
                attention = attention,
                onOpen = {
                    attention.markOpened()
                    open = true
                },
            )
        }
    }
}

/** El botón (Smarthy flotando, se arrastra) y, una vez por sesión, su burbuja de presentación al lado. */
@Composable
private fun SmarthyFloating(
    areaWidthPx: Int,
    areaHeightPx: Int,
    attention: SmarthyAttention,
    onOpen: () -> Unit,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { BUTTON_SIZE.toPx() }
    val marginPx = with(density) { BUTTON_MARGIN.toPx() }
    // El botón nace abajo a la derecha; arrastrándolo se desplaza hacia arriba y a la izquierda (valores <= 0).
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    val minX = -(areaWidthPx - sizePx - 2 * marginPx).coerceAtLeast(0f)
    val minY = -(areaHeightPx - sizePx - 2 * marginPx).coerceAtLeast(0f)
    val x = offsetX.coerceIn(minX, 0f)
    val y = offsetY.coerceIn(minY, 0f)
    var teaserVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!attention.shouldTease()) return@LaunchedEffect
        delay(TEASER_DELAY_MS)
        attention.markTeased()
        teaserVisible = true
        delay(TEASER_VISIBLE_MS)
        teaserVisible = false
    }
    Box(modifier = Modifier.fillMaxSize()) {
        SmarthyTeaserSlot(
            visible = teaserVisible,
            buttonLeftPx = areaWidthPx - marginPx - sizePx + x,
            areaWidthPx = areaWidthPx,
            offsetY = y,
            onOpen = onOpen,
            onDismiss = { teaserVisible = false },
        )
        SmarthyButton(
            onClick = onOpen,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = BUTTON_MARGIN, bottom = BUTTON_MARGIN)
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .pointerInput(minX, minY) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            offsetX = (offsetX.coerceIn(minX, 0f) + drag.x).coerceIn(minX, 0f)
                            offsetY = (offsetY.coerceIn(minY, 0f) + drag.y).coerceIn(minY, 0f)
                        }
                    },
        )
    }
}

/** La burbuja va a la izquierda del botón; si el botón está pegado a la izquierda, pasa a su derecha. */
@Composable
private fun BoxScope.SmarthyTeaserSlot(
    visible: Boolean,
    buttonLeftPx: Float,
    areaWidthPx: Int,
    offsetY: Float,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { BUTTON_SIZE.toPx() }
    val marginPx = with(density) { BUTTON_MARGIN.toPx() }
    val gapPx = with(density) { TEASER_GAP.toPx() }
    val onLeft = buttonLeftPx >= with(density) { TEASER_MIN_SIDE_SPACE.toPx() }
    val availablePx =
        if (onLeft) {
            buttonLeftPx - gapPx - marginPx
        } else {
            areaWidthPx - (buttonLeftPx + sizePx + gapPx) - marginPx
        }
    val buttonRestLeftPx = areaWidthPx - marginPx - sizePx
    val maxWidth = minOf(TEASER_MAX_WIDTH, with(density) { availablePx.toDp() })
    val placement =
        if (onLeft) {
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = BUTTON_MARGIN + BUTTON_SIZE + TEASER_GAP)
                .offset { IntOffset((buttonLeftPx - buttonRestLeftPx).roundToInt(), offsetY.roundToInt()) }
        } else {
            Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset((buttonLeftPx + sizePx + gapPx).roundToInt(), offsetY.roundToInt()) }
        }
    AnimatedVisibility(
        visible = visible,
        modifier = placement.padding(bottom = BUTTON_MARGIN + 8.dp),
        enter = fadeIn() + scaleIn(initialScale = 0.85f, transformOrigin = TransformOrigin(if (onLeft) 1f else 0f, 1f)),
        exit = fadeOut() + scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(if (onLeft) 1f else 0f, 1f)),
    ) {
        SmarthyTeaser(
            text = stringResource(R.string.smarthy_teaser),
            closeLabel = stringResource(R.string.smarthy_teaser_close),
            pointsRight = onLeft,
            onOpen = onOpen,
            onDismiss = onDismiss,
            modifier = Modifier.widthIn(max = maxWidth),
        )
    }
}

/** Smarthy sin círculo: flota, saluda y guiña (ver `SmarthyMascot`); si no hay imágenes, un ícono de respaldo. */
@Composable
private fun SmarthyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val poses = rememberMascotPoses()
    val animate = rememberAnimationsEnabled()
    val label = stringResource(R.string.smarthy_open)
    Box(
        modifier =
            modifier
                .size(BUTTON_SIZE)
                .testTag("smarthy_button")
                .semantics { contentDescription = label }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (poses == null) return@Box
        if (poses.isNotEmpty()) {
            SmarthyMascot(poses = poses, animate = animate, modifier = Modifier.fillMaxSize())
        } else {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 6.dp,
                modifier = Modifier.size(FALLBACK_SIZE),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun SmarthyPanel(
    path: String,
    onClose: () -> Unit,
    onOpenRoute: (String) -> Unit,
) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val appearance = rememberAppearanceScript()
    BackHandler(onBack = onClose)
    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
            webView = null
        }
    }
    Surface(
        modifier = Modifier.fillMaxSize().imePadding().testTag("smarthy_panel"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    createSmarthyWebView(
                        context = ctx,
                        appearanceScript = appearance,
                        bridge = SmarthyBridge(onReady = { ready = true }, onClose = onClose),
                        onLink = { uri -> openSmarthyLink(context, uri, onOpenRoute, onClose) },
                    ).also {
                        webView = it
                        it.loadUrl("https://${WebToolRoutes.HOST}$path")
                    }
                },
            )
            if (!ready) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }
}

/** Lo que Smarthy propone abrir: una herramienta (se abre en la app) o escribir al soporte; nada más sale del panel. */
private fun openSmarthyLink(
    context: android.content.Context,
    uri: Uri,
    onOpenRoute: (String) -> Unit,
    onClose: () -> Unit,
) {
    when (val link = resolveSmarthyLink(uri.scheme, uri.host, uri.path, uri.toString())) {
        is SmarthyLink.OpenRoute -> onOpenRoute(link.route)
        is SmarthyLink.Email -> {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(link.uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                onClose()
            }
        }
        SmarthyLink.Ignore -> Unit
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
private fun createSmarthyWebView(
    context: android.content.Context,
    appearanceScript: String,
    bridge: SmarthyBridge,
    onLink: (Uri) -> Unit,
): WebView {
    val assetLoader =
        WebViewAssetLoader
            .Builder()
            .setDomain(WebToolRoutes.HOST)
            .setHttpAllowed(false)
            .addPathHandler("/", WebAssetHandler(context.assets))
            .build()
    val scripts = listOf(appearanceScript, WebHostScripts.CAPACITOR_SHIM, WebHostScripts.SMARTHY_HOST)
    return WebView(context).apply {
        layoutParams =
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.TRANSPARENT)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(false)
        }
        addJavascriptInterface(bridge, WebHostScripts.SMARTHY_BRIDGE_NAME)
        val atDocumentStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        if (atDocumentStart) {
            val origins = setOf("https://${WebToolRoutes.HOST}")
            scripts.forEach { WebViewCompat.addDocumentStartJavaScript(this, it, origins) }
        }
        webViewClient =
            WebHostViewClient(
                assetLoader = assetLoader,
                injectOnPageStart = if (atDocumentStart) emptyList() else scripts,
                onRenderProcessGone = {},
                onLeave = onLink,
            )
        webChromeClient =
            WebHostChromeClient { callback, _ ->
                callback.onReceiveValue(null)
                true
            }
    }
}
