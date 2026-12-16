package com.docsmart.features.webhost.presentation

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.core.ads.AdConstants
import com.docsmart.core.ads.ScreenAdBanner
import com.docsmart.core.rating.ToolSuccessRatingPrompt
import com.docsmart.core.ui.components.DocuSmartTopBanner
import com.docsmart.core.ui.theme.FontScale
import com.docsmart.core.ui.theme.ThemeManager
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.core.util.ResultItem
import com.docsmart.core.util.copyResultTo
import com.docsmart.features.webhost.data.WebAssetHandler
import com.docsmart.features.webhost.data.WebHostBridge
import com.docsmart.features.webhost.data.WebHostChromeClient
import com.docsmart.features.webhost.data.WebHostScripts
import com.docsmart.features.webhost.data.WebHostViewClient
import com.docsmart.features.webhost.data.WebShareRequest
import com.docsmart.features.webhost.domain.WebFileChooser
import com.docsmart.features.webhost.domain.WebToolRoutes
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Herramienta de la web (Word a PDF, PDF a Word...) corriendo dentro de la app: el build de la web va
 * empaquetado, se sirve desde un origen propio sin red y el selector de archivos y el guardado los hace la app.
 * Ver `docs/requirements/spike-anfitrion-web.md` y `revision-politicas-hibrido.md` (condiciones de la sección 3).
 */
@Composable
fun WebToolScreen(
    tool: String,
    title: String,
    onBack: () -> Unit,
    onHome: (() -> Unit)? = null,
) {
    val path = remember(tool) { WebToolRoutes.pathFor(tool, Locale.getDefault().language) }
    // MainActivity ya reserva el espacio de la barra de estado (sin `statusBarsPadding()` aquí, la separación
    // de arriba salía doble). Mismo orden y márgenes que `UtilityScaffold`: anuncio (oculto para Premium) y banner.
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenAdBanner(
            adUnitId = AdConstants.BANNER_TOOLS_ID,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
        )
        DocuSmartTopBanner(
            screenTitle = title,
            screenSubtitle = stringResource(R.string.webhost_subtitle),
            onBack = onBack,
            onHome = onHome,
            compact = true,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
        )
        if (path == null || !BuildConfig.WEB_HOST_BUNDLED) {
            Text(
                text = stringResource(R.string.webhost_unavailable),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            WebToolContent(path = path, onBack = onBack)
        }
    }
}

@Composable
private fun WebToolContent(
    path: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var shareRequest by remember { mutableStateOf<WebShareRequest?>(null) }
    var ratingCount by remember { mutableStateOf(0) }
    var crashed by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pendingChooser by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    // La web usa el tema, el acento y la letra de la app, no los del teléfono.
    val appearance = rememberAppearanceScript()
    val chooserLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = pickedUris(result.resultCode, result.data)
            pendingChooser?.onReceiveValue(uris)
            pendingChooser = null
        }
    val bridge = remember { WebHostBridge(context) { request -> shareRequest = request } }
    DisposableEffect(bridge) {
        bridge.pageNotifier = { id, ok, message ->
            val call = "window.${WebHostScripts.DONE_CALLBACK}('$id', $ok, ${jsString(message)})"
            webView?.post { webView?.evaluateJavascript(call, null) }
        }
        onDispose {
            bridge.cleanUp()
            pendingChooser?.onReceiveValue(null)
            webView?.let { view ->
                (view.parent as? android.view.ViewGroup)?.removeView(view)
                view.destroy()
            }
            webView = null
        }
    }
    BackHandler { if (webView?.canGoBack() == true) webView?.goBack() else onBack() }

    if (crashed) {
        Text(
            text = stringResource(R.string.webhost_crashed),
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    } else {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                createWebView(
                    context = ctx,
                    bridge = bridge,
                    appearanceScript = appearance,
                    onFileChooser = { callback, params ->
                        pendingChooser?.onReceiveValue(null)
                        pendingChooser = callback
                        chooserLauncher.launch(chooserIntent(params))
                        true
                    },
                    onRenderGone = { crashed = true },
                ).also {
                    webView = it
                    it.loadUrl("https://${WebToolRoutes.HOST}$path")
                }
            },
        )
    }
    // Cada archivo que la herramienta entrega (guardado o compartido) cuenta como un uso terminado.
    if (ratingCount > 0) ToolSuccessRatingPrompt(key = ratingCount)
    shareRequest?.let { request ->
        ShareChoiceDialog(
            request = request,
            onFinished = { ok ->
                shareRequest = null
                if (ok) ratingCount++
            },
        )
    }
}

/**
 * Archivos que devolvió el selector. `FileChooserParams.parseResult` devolvía null con el selector de fotos de
 * Android 14 aunque el resultado traía la imagen en `clipData`, así que la herramienta no recibía el archivo.
 */
internal fun pickedUris(
    resultCode: Int,
    data: Intent?,
): Array<Uri>? {
    if (resultCode != android.app.Activity.RESULT_OK || data == null) return null
    val clip = data.clipData
    val fromClip = if (clip == null) emptyList() else (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    val all = fromClip.ifEmpty { listOfNotNull(data.data) }
    return all.takeIf { it.isNotEmpty() }?.toTypedArray()
}

/** Selector de fotos para fotos comunes; selector de documentos si la página acepta SVG, TIFF, PDF, etc. */
private fun chooserIntent(params: WebChromeClient.FileChooserParams): Intent {
    val plan = WebFileChooser.plan(params.acceptTypes.toList())
    if (!plan.useDocumentPicker) return params.createIntent()
    return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "*/*"
        if (plan.mimeTypes.isNotEmpty()) putExtra(Intent.EXTRA_MIME_TYPES, plan.mimeTypes.toTypedArray())
        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)
    }
}

private const val DARK_LUMINANCE = 0.5f

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WebAppearanceEntryPoint {
    fun themeManager(): ThemeManager
}

/** Script que deja la apariencia de la app (tema, acento, letra y fondo animado) lista para la web. */
@Composable
internal fun rememberAppearanceScript(): String {
    val context = LocalContext.current
    val themeManager =
        remember {
            EntryPointAccessors
                .fromApplication(context.applicationContext, WebAppearanceEntryPoint::class.java)
                .themeManager()
        }
    val accent by themeManager.accentColor.collectAsState()
    val font by themeManager.fontScale.collectAsState()
    val animated by themeManager.animatedBackgroundEnabled.collectAsState()
    val dark = MaterialTheme.colorScheme.background.luminance() < DARK_LUMINANCE
    val fontId = WEB_FONT_IDS[font] ?: "normal"
    return remember(dark, accent, fontId, animated) {
        WebHostScripts.appearance(dark = dark, accent = accent.name, font = fontId, animatedBackground = animated)
    }
}

private val WEB_FONT_IDS =
    mapOf(
        FontScale.NORMAL to "normal",
        FontScale.LARGE to "large",
        FontScale.EXTRA_LARGE to "xlarge",
    )

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
private fun createWebView(
    context: android.content.Context,
    bridge: WebHostBridge,
    appearanceScript: String,
    onFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
    onRenderGone: () -> Unit,
): WebView {
    WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
    val assetLoader =
        WebViewAssetLoader
            .Builder()
            .setDomain(WebToolRoutes.HOST)
            .setHttpAllowed(false)
            .addPathHandler("/", WebAssetHandler(context.assets))
            .build()
    val scripts = listOf(appearanceScript, WebHostScripts.CAPACITOR_SHIM, WebHostScripts.HIDE_PAGE_CHROME)
    return WebView(context).apply {
        // Sin esto el WebView se mide como "wrap_content" dentro de AndroidView y las unidades vh/dvh valen 0:
        // el editor de PDF (max-height: 68vh) dibujaba la página con tamaño cero.
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = true
            setSupportMultipleWindows(false)
        }
        addJavascriptInterface(bridge, WebHostScripts.BRIDGE_NAME)
        val atDocumentStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        if (atDocumentStart) {
            val origins = setOf("https://${WebToolRoutes.HOST}")
            scripts.forEach { WebViewCompat.addDocumentStartJavaScript(this, it, origins) }
        }
        webViewClient = WebHostViewClient(assetLoader, if (atDocumentStart) emptyList() else scripts, onRenderGone)
        webChromeClient = WebHostChromeClient(onFileChooser)
    }
}

/** Qué hacer con el archivo que la web acaba de generar: guardarlo en Descargas o compartirlo. */
@Composable
private fun ShareChoiceDialog(
    request: WebShareRequest,
    onFinished: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.converter_saved_to_downloads)
    val cloudSavedMessage = stringResource(R.string.result_saved_to_location)
    val cloudErrorMessage = stringResource(R.string.result_save_to_location_error)

    fun finish(
        ok: Boolean,
        message: String,
    ) {
        request.done(ok, message)
        onFinished(ok)
    }
    // Guardar en Drive, Dropbox u otra carpeta: el selector del sistema ofrece esas ubicaciones.
    val cloudMime = DownloadsSaver.mimeTypeForExtension(request.file.extension)
    val cloudLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(cloudMime)) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val source = ResultItem.fromFile(context, request.file, request.displayName).uri
                    val ok = copyResultTo(context.contentResolver, source, uri)
                    val message = if (ok) cloudSavedMessage else cloudErrorMessage
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    finish(ok, if (ok) "" else "save failed")
                }
            }
        }
    AlertDialog(
        onDismissRequest = { finish(false, "cancelled") },
        title = { Text(request.displayName) },
        text = {
            Column {
                Text(stringResource(R.string.webhost_save_title))
                TextButton(
                    onClick = {
                        scope.launch {
                            val mime = DownloadsSaver.mimeTypeForExtension(request.file.extension)
                            val saved = DownloadsSaver.saveFile(context, request.file, mime, request.displayName)
                            if (saved) Toast.makeText(context, savedMessage, Toast.LENGTH_SHORT).show()
                            finish(saved, if (saved) "" else "save failed")
                        }
                    },
                ) { Text(stringResource(R.string.converter_save)) }
                TextButton(onClick = { shareFile(context, request.file) }) {
                    Text(stringResource(R.string.converter_share))
                }
                TextButton(onClick = { cloudLauncher.launch(request.displayName) }) {
                    Text(stringResource(R.string.result_save_to_location))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = { finish(false, "cancelled") }) { Text(stringResource(R.string.general_cancel)) }
        },
    )
}

private fun shareFile(
    context: android.content.Context,
    file: File,
) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = DownloadsSaver.mimeTypeForExtension(file.extension)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Texto como literal de JavaScript entre comillas simples (el mensaje viene de la app, no de la página). */
private fun jsString(text: String): String {
    val escaped = text.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
    return "'$escaped'"
}
