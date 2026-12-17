package com.docsmart.features.scanner.presentation

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.docsmart.R
import com.docsmart.core.ads.AdConstants
import com.docsmart.core.ads.DocuSmartBannerAd
import com.docsmart.core.analytics.DocuSmartAnalytics
import com.docsmart.core.ui.components.DocuSmartTopBanner
import com.docsmart.core.ui.components.displayNameOf
import com.docsmart.core.ui.theme.SuccessGreen
import com.docsmart.core.ui.theme.accentBorder
import com.docsmart.core.ui.theme.accentShadow
import com.docsmart.core.util.DownloadsSaver
import com.docsmart.features.scanner.domain.QrContactContent
import com.docsmart.features.scanner.domain.QrCrypto
import com.docsmart.features.scanner.domain.QrEventContent
import com.docsmart.features.scanner.domain.QrHistoryEntry
import com.docsmart.features.scanner.domain.QrHistorySource
import com.docsmart.features.scanner.domain.QrHistoryStorage
import com.docsmart.features.scanner.domain.QrWifiContent
import com.docsmart.features.scanner.domain.QrWifiSecurity
import com.docsmart.features.scanner.domain.encodeQrMatrix
import com.docsmart.features.scanner.domain.hasSufficientContrast
import com.docsmart.features.scanner.domain.qrPixelScale
import com.docsmart.features.scanner.domain.renderQrPixels
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.util.concurrent.Executors

// QrContentType y detectQrContentType viven en QrContentType.kt (mismo paquete).

// ImageProxy.image requiere @ExperimentalGetImage. El checker de lint de AGP 8.7.0 no
// reconoce esa anotación como marcador de opt-in válido (bug conocido: @OptIn no la silencia),
// así que se aísla aquí y se suprime puntualmente en vez de desactivar la regla en todo el proyecto.
@OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Suppress("UnsafeOptInUsageError")
private fun ImageProxy.toMediaImageOrNull() = image

private fun isCameraPermissionGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

// ── Pantalla: Leer QR con cámara ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrReaderScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    // HU-44: acceso al Historial de QR desde el banner.
    onHistoryClick: () -> Unit = {},
    viewModel: QrViewModel = hiltViewModel(),
    // Costuras de prueba (ronda 20): permiten mostrar el resultado de un QR ya leído (o el
    // diálogo de QR protegido) y fijar el permiso de cámara sin usar cámara ni ML Kit.
    // En producción se quedan en sus valores por defecto.
    initialResult: String? = null,
    initialProtectedContent: String? = null,
    cameraPermissionChecker: (Context) -> Boolean = ::isCameraPermissionGranted,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPremium by viewModel.adManager.isPremium.collectAsStateWithLifecycle()

    var hasCameraPermission by remember { mutableStateOf(cameraPermissionChecker(context)) }

    // Hallazgo real de la auditoría (Media): `hasCameraPermission` solo se
    // calculaba una vez al componer la pantalla -- si el usuario revocaba el
    // permiso de Cámara desde Ajustes del sistema (o Android lo revocaba
    // solo por inactividad) mientras estaba en esta pantalla y volvía, la UI
    // seguía mostrando la rama de "vista de cámara" (que fallaba en
    // silencio con SecurityException) en vez de la de "sin permiso". Se
    // vuelve a consultar el permiso real cada vez que la pantalla vuelve a
    // primer plano.
    DisposableEffect(lifecycleOwner) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    hasCameraPermission = cameraPermissionChecker(context)
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Hallazgo real de la revisión general 2026-09-16 (#8): si el usuario
    // deniega el permiso marcando "no volver a preguntar", shouldShowRequestPermissionRationale()
    // pasa a devolver false (mismo valor que ANTES de pedirlo la primera
    // vez) -- sin distinguir ambos casos, el botón seguía diciendo
    // "Permitir acceso" y relanzaba un diálogo que el sistema ya no
    // muestra, un callejón sin salida real. Se distingue guardando si ya
    // se pidió una vez.
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var permissionPermanentlyDenied by rememberSaveable { mutableStateOf(false) }
    val activity = context as? android.app.Activity

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            hasCameraPermission = granted
            if (!granted && permissionRequestedOnce && activity != null) {
                permissionPermanentlyDenied =
                    !androidx.core.app.ActivityCompat
                        .shouldShowRequestPermissionRationale(activity, android.Manifest.permission.CAMERA)
            }
            permissionRequestedOnce = true
        }

    LaunchedEffect(Unit) {
        // Hallazgo real de la auditoría (Media/Alta): `permissionRequestedOnce`
        // debe quedar en true de forma SÍNCRONA antes de lanzar el pedido de
        // permiso -- si el callback de `permissionLauncher` resuelve
        // `granted=false` antes de que se procese la recomposición que pone
        // `permissionRequestedOnce = true` (ver más abajo), la condición de
        // "denegado permanentemente" no llegaba a evaluar
        // shouldShowRequestPermissionRationale() en el primer intento de una
        // sesión nueva del proceso con el permiso ya denegado para siempre.
        if (!hasCameraPermission) {
            permissionRequestedOnce = true
            permissionLauncher.launch(android.Manifest.permission.CAMERA)
        }
    }

    // Hallazgo real de la auditoría (Media): sin rememberSaveable, rotar la
    // pantalla con un QR ya escaneado perdía el resultado completo y volvía
    // a mostrar la vista de cámara -- mismo criterio ya usado arriba para
    // `permissionRequestedOnce`/`permissionPermanentlyDenied`.
    var qrResult by rememberSaveable { mutableStateOf(initialResult) }
    var qrType by rememberSaveable {
        mutableStateOf(initialResult?.let { detectQrContentType(it) } ?: QrContentType.TEXT)
    }
    var isScanning by remember { mutableStateOf(true) }
    var copiedMsg by remember { mutableStateOf(false) }
    var imageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    // Hallazgo real de la revisión general 2026-09-16 (#2): antes se
    // disparaba una petición HTTP automática apenas se detectaba un QR de
    // Imagen, sin que el usuario lo pidiera -- expone su IP y el momento
    // exacto del escaneo a quien controle esa URL, contradice "100% local".
    // Ahora la carga solo arranca si el usuario toca "Cargar imagen".
    var imageLoading by remember { mutableStateOf(false) }

    // ── QR protegido (HU-SEC-09/10) ───────────────────
    var pendingProtectedContent by remember { mutableStateOf(initialProtectedContent) }
    // Revisión adversarial de seguridad (ronda 11): una contraseña en texto
    // plano no debe sobrevivir en el Bundle de onSaveInstanceState (puede
    // persistir tras restaurar el proceso, y en algunos fabricantes llega a
    // tocar disco) -- se acepta perderla en rotación, a diferencia del
    // resto del formulario.
    var qrPassword by remember { mutableStateOf("") }
    var qrPasswordVisible by remember { mutableStateOf(false) }
    var qrPasswordError by remember { mutableStateOf<String?>(null) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    // Lazy: el detector de ML Kit solo se crea si de verdad se muestra la cámara.
    val scannerLazy = remember { lazy { BarcodeScanning.getClient() } }
    val scope = rememberCoroutineScope()

    // Bug real encontrado 2026-09-14 (repaso general): ni el executor de
    // CameraX ni el detector de ML Kit se cerraban nunca -- CameraX
    // desvincula la cámara al salir de la pantalla (bindToLifecycle) pero
    // no es dueño de este executor creado a mano, y BarcodeScanner
    // mantiene recursos nativos abiertos hasta close(). Cada visita al
    // lector de QR (entrar y salir es una acción trivial de repetir)
    // dejaba un hilo vivo permanentemente filtrado.
    DisposableEffect(Unit) {
        onDispose {
            // Bug real encontrado 2026-09-14 (repaso general): shutdown() solo
            // deja de aceptar tareas nuevas, no espera a que termine la que ya
            // está en curso en el hilo del executor -- sin awaitTermination,
            // scanner.close() podía ejecutarse mientras un análisis en vuelo
            // todavía llamaba a scanner.process(image), una carrera con el
            // recurso nativo que se está cerrando.
            executor.shutdown()
            try {
                executor.awaitTermination(500, java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            if (scannerLazy.isInitialized()) scannerLazy.value.close()
        }
    }
    val wrongQrPasswordMessage = stringResource(R.string.pdf_pw_wrong_password)

    fun resumeScanning() {
        pendingProtectedContent = null
        qrPassword = ""
        qrPasswordError = null
        isScanning = true
    }

    fun tryUnlockQr() {
        val protectedContent = pendingProtectedContent ?: return
        val decrypted = QrCrypto.decrypt(protectedContent, qrPassword)
        if (decrypted != null) {
            qrResult = decrypted
            qrType = detectQrContentType(decrypted)
            pendingProtectedContent = null
            qrPassword = ""
            qrPasswordError = null
        } else {
            qrPasswordError = wrongQrPasswordMessage
        }
    }

    Scaffold(
        // Se excluye el inset inferior de systemBars (bug real "línea
        // blanca": este Scaffold lo reservaba por duplicado sobre el que ya
        // reserva MainActivity para DocuSmartBottomBar -- ver StudyScreen.kt
        // para el detalle completo).
        contentWindowInsets =
            WindowInsets.systemBars.only(WindowInsetsSides.Horizontal),
        // fondo animado global (backlog UX 2026-09-06)
        containerColor = Color.Transparent,
    ) { innerPadding ->
        // ── Diálogo: QR protegido con contraseña ──────────────────────────────
        pendingProtectedContent?.let {
            AlertDialog(
                onDismissRequest = { resumeScanning() },
                shape = MaterialTheme.shapes.large,
                icon = { Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text(stringResource(R.string.qr_protected_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.qr_protected_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = qrPassword,
                            onValueChange = {
                                qrPassword = it
                                qrPasswordError = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.qr_password_label)) },
                            visualTransformation =
                                if (qrPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                // Hallazgo real de la auditoría general
                                // 2026-09-17 (séptima ronda, Alta -- A1).
                                IconButton(onClick = { qrPasswordVisible = !qrPasswordVisible }) {
                                    Icon(
                                        if (qrPasswordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription =
                                            stringResource(
                                                if (qrPasswordVisible) R.string.password_hide else R.string.password_show,
                                            ),
                                    )
                                }
                            },
                            isError = qrPasswordError != null,
                            supportingText =
                                qrPasswordError?.let { msg ->
                                    { Text(msg, color = MaterialTheme.colorScheme.error) }
                                },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { tryUnlockQr() }) {
                        Text(stringResource(R.string.qr_unlock))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { resumeScanning() }) {
                        Text(stringResource(R.string.general_cancel))
                    }
                },
            )
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            // Banner azul con degradado de acento (2026-09-08, pedido
            // explícito del usuario) -- reemplaza el TopAppBar plano de
            // antes, mismo componente que ya usan Estudio/Seguridad/Ajustes.
            DocuSmartTopBanner(
                // Fase 2 del plan de diseño: encabezado compacto en pantallas de trabajo.
                compact = true,
                screenTitle = stringResource(R.string.qr_reader_title),
                screenSubtitle = stringResource(R.string.qr_reader_subtitle),
                onBack = onBack,
                onHome = onHome,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            // Backlog #10: igual que en el Creador, el acceso al historial es un botón con texto
            // (antes un icono suelto dentro del banner que no se entendía).
            OutlinedButton(
                onClick = onHistoryClick,
                // border = null: accentBorder ya dibuja el contorno (sin esto se veía doble).
                shape = MaterialTheme.shapes.medium,
                border = null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .accentBorder(MaterialTheme.shapes.medium),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.qr_history_open))
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (qrResult == null) {
                    if (!hasCameraPermission) {
                        // ── Sin permiso ───────────────────────────────────────────
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(64.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                if (permissionPermanentlyDenied) {
                                    stringResource(R.string.qr_camera_permission_denied_permanently)
                                } else {
                                    stringResource(R.string.qr_camera_permission_needed)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    if (permissionPermanentlyDenied) {
                                        val intent =
                                            Intent(
                                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null),
                                            )
                                        context.startActivity(intent)
                                    } else {
                                        permissionLauncher.launch(android.Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier.accentBorder(MaterialTheme.shapes.medium),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Text(
                                    if (permissionPermanentlyDenied) {
                                        stringResource(R.string.qr_open_app_settings)
                                    } else {
                                        stringResource(R.string.qr_allow_camera_access)
                                    },
                                )
                            }
                        }
                    } else {
                        // ── Vista de cámara ───────────────────────────────────────
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                            AndroidView(
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx)
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                    cameraProviderFuture.addListener({
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview =
                                            Preview.Builder().build().also {
                                                it.setSurfaceProvider(previewView.surfaceProvider)
                                            }
                                        val imageAnalysis =
                                            ImageAnalysis.Builder()
                                                .setTargetResolution(Size(1280, 720))
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build()
                                        imageAnalysis.setAnalyzer(executor) { imageProxy ->
                                            if (!isScanning) {
                                                imageProxy.close()
                                                return@setAnalyzer
                                            }
                                            val mediaImage = imageProxy.toMediaImageOrNull()
                                            if (mediaImage != null) {
                                                val image =
                                                    InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees,
                                                    )
                                                scannerLazy.value.process(image)
                                                    .addOnSuccessListener { barcodes ->
                                                        barcodes.firstOrNull()?.rawValue?.let { value ->
                                                            isScanning = false
                                                            // HU-44: se guarda el valor CRUDO leído (con el
                                                            // prefijo `PROTECTED:` intacto si estaba cifrado)
                                                            // -- RNF2, nunca el texto plano de un QR protegido.
                                                            val isProtectedScan = QrCrypto.isProtectedPayload(value)
                                                            val scannedValue = value.trim()
                                                            // Bug real encontrado en la revisión pre-fusión:
                                                            // addOnSuccessListener sin Executor propio corre en
                                                            // el hilo principal (no en el `executor` de
                                                            // CameraX) -- el I/O de SharedPreferences de
                                                            // QrHistoryStorage.save() se saca de ahí con
                                                            // Dispatchers.IO para no sumarle jitter al
                                                            // callback de detección de cada frame escaneado.
                                                            scope.launch(Dispatchers.IO) {
                                                                QrHistoryStorage.save(
                                                                    context,
                                                                    QrHistoryEntry(
                                                                        id = java.util.UUID.randomUUID().toString(),
                                                                        content = value,
                                                                        typeName =
                                                                            if (isProtectedScan) {
                                                                                "PROTECTED"
                                                                            } else {
                                                                                detectQrContentType(value).name
                                                                            },
                                                                        source = QrHistorySource.SCANNED,
                                                                        createdAtMillis = System.currentTimeMillis(),
                                                                    ),
                                                                )
                                                            }
                                                            if (isProtectedScan) {
                                                                pendingProtectedContent =
                                                                    scannedValue.removePrefix(QrCrypto.PREFIX)
                                                            } else {
                                                                qrResult = value
                                                                qrType = detectQrContentType(value)
                                                                DocuSmartAnalytics.logQrScanned(qrType.name)
                                                            }
                                                        }
                                                    }
                                                    .addOnCompleteListener { imageProxy.close() }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                        try {
                                            cameraProvider.unbindAll()
                                            cameraProvider.bindToLifecycle(
                                                lifecycleOwner,
                                                CameraSelector.DEFAULT_BACK_CAMERA,
                                                preview,
                                                imageAnalysis,
                                            )
                                        } catch (e: Exception) {
                                            Timber.e("Error cámara (${e.javaClass.simpleName})")
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    previewView
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Marco
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Box(
                                    modifier =
                                        Modifier.size(240.dp).border(
                                            2.dp,
                                            Color.White.copy(alpha = 0.3f),
                                            RoundedCornerShape(16.dp),
                                        ),
                                )
                                QrCornerDecoration()
                            }
                            // Guía
                            Surface(
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    stringResource(R.string.qr_center_in_frame),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                } else {
                    // ── Resultado según tipo ──────────────────────────────────────
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                // Hallazgo real de la auditoría general 2026-09-17
                                // (octava ronda, Media -- G3): el padding uniforme de
                                // 20dp hacía que el banner de anuncios se viera más
                                // angosto que en el resto de la app (16dp laterales,
                                // ver DocuSmartScreenHeader). Se separa en
                                // horizontal/vertical para unificar el margen lateral
                                // sin tocar el espaciado vertical ya establecido acá.
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // ── AdMob — solo para usuarios free (backlog UX §8),
                        // solo en el resultado detectado, nunca sobre la vista
                        // de cámara en vivo (taparía el área de escaneo) ──────
                        if (!isPremium) {
                            DocuSmartBannerAd(
                                adUnitId = AdConstants.BANNER_QR_ID,
                                adManager = viewModel.adManager,
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Ícono según tipo -- bug real corregido 2026-09-08: URL/
                        // Documento/Email/Texto usaban `DocuBlue`, un azul fijo que
                        // ignoraba el Color de acento elegido en Ajustes (mismo
                        // patrón de bug ya corregido antes en banners y sombras --
                        // ver `AccentGradient.kt`). Imagen/Teléfono se quedan en
                        // verde a propósito, como diferenciación semántica.
                        // Extraído a QrResultDisplay.kt (HU-44): el Historial
                        // reutiliza el mismo mapeo tipo->ícono/color/etiqueta.
                        val (typeIcon, typeColor, typeLabel) = qrContentTypeVisuals(qrType)

                        Box(
                            modifier =
                                Modifier.size(80.dp).background(
                                    typeColor.copy(alpha = 0.12f),
                                    RoundedCornerShape(20.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(typeIcon, null, tint = typeColor, modifier = Modifier.size(44.dp))
                        }

                        Text(
                            stringResource(R.string.qr_detected_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        // ── Imagen inline si es tipo imagen ───────────────────────
                        if (qrType == QrContentType.IMAGE) {
                            val imagePreviewShape = MaterialTheme.shapes.large
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .accentShadow(imagePreviewShape)
                                        .clip(imagePreviewShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .accentBorder(imagePreviewShape),
                            ) {
                                if (imageBitmap != null) {
                                    Image(
                                        bitmap = imageBitmap!!.asImageBitmap(),
                                        contentDescription = stringResource(R.string.qr_image_content_desc),
                                        contentScale = ContentScale.Fit,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 300.dp),
                                    )
                                } else if (imageLoading) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(120.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(32.dp),
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                stringResource(R.string.qr_loading_image),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                } else {
                                    // Hallazgo real #2: sin confirmación explícita acá,
                                    // la sola presencia de este QR en cámara ya disparaba
                                    // la petición HTTP -- ahora requiere este toque.
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                stringResource(R.string.qr_image_privacy_warning),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                            )
                                            Button(
                                                onClick = {
                                                    val url = qrResult
                                                    if (url != null) {
                                                        imageLoading = true
                                                        scope.launch {
                                                            imageBitmap = loadBitmapFromUrl(url)
                                                            imageLoading = false
                                                        }
                                                    }
                                                },
                                                shape = MaterialTheme.shapes.medium,
                                            ) {
                                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(stringResource(R.string.qr_load_image))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ── Card con contenido y acciones ─────────────────────────
                        val resultCardShape = MaterialTheme.shapes.large
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .accentShadow(resultCardShape)
                                    .clip(resultCardShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .accentBorder(resultCardShape),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        typeIcon,
                                        null,
                                        tint = typeColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        typeLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                ) {
                                    Text(
                                        text = qrResult ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(12.dp),
                                        maxLines = 3,
                                    )
                                }

                                if (copiedMsg) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            stringResource(R.string.qr_copied_clipboard),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SuccessGreen,
                                        )
                                    }
                                }

                                // ── Botones según tipo ────────────────────────────
                                // Extraído a QrResultDisplay.kt (HU-44): el
                                // Historial reutiliza los mismos botones para una
                                // entrada leída.
                                QrContentActionButtons(
                                    qrType = qrType,
                                    content = qrResult ?: "",
                                    onCopied = { copiedMsg = true },
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                qrResult = null
                                isScanning = true
                                copiedMsg = false
                                imageBitmap = null
                                imageLoading = false
                            },
                            modifier =
                                Modifier.fillMaxWidth().height(48.dp)
                                    .accentBorder(MaterialTheme.shapes.medium),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.qr_scan_another))
                        }
                    }
                }
            }
        }
    }
}

// ── Esquinas decorativas ──────────────────────────────────────────────────────
@Composable
private fun QrCornerDecoration() {
    val color = MaterialTheme.colorScheme.primary
    val frameSize = 240.dp
    val cornerSize = 28.dp
    val stroke = 4.dp

    Box(modifier = Modifier.size(frameSize)) {
        Box(
            modifier =
                Modifier.width(
                    cornerSize,
                ).height(stroke).align(Alignment.TopStart).background(color, RoundedCornerShape(topStart = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    stroke,
                ).height(cornerSize).align(Alignment.TopStart).background(color, RoundedCornerShape(topStart = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    cornerSize,
                ).height(stroke).align(Alignment.TopEnd).background(color, RoundedCornerShape(topEnd = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    stroke,
                ).height(cornerSize).align(Alignment.TopEnd).background(color, RoundedCornerShape(topEnd = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    cornerSize,
                ).height(stroke).align(Alignment.BottomStart).background(color, RoundedCornerShape(bottomStart = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    stroke,
                ).height(cornerSize).align(Alignment.BottomStart).background(color, RoundedCornerShape(bottomStart = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    cornerSize,
                ).height(stroke).align(Alignment.BottomEnd).background(color, RoundedCornerShape(bottomEnd = 4.dp)),
        )
        Box(
            modifier =
                Modifier.width(
                    stroke,
                ).height(cornerSize).align(Alignment.BottomEnd).background(color, RoundedCornerShape(bottomEnd = 4.dp)),
        )
    }
}

// Chips del selector de tipo (URL/Texto/Email/Tel/Imagen/Doc) -- pedido
// explícito del usuario 2026-09-08: fondo tintado y borde con el Color de
// acento siempre visibles, no solo el contorno neutro por defecto de
// Material3, más marcado cuando el chip está seleccionado.
@Composable
internal fun qrTypeChipColors(): SelectableChipColors =
    FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.primary,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

@Composable
internal fun qrTypeChipBorder(selected: Boolean) =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        selectedBorderColor = MaterialTheme.colorScheme.primary,
        borderWidth = 1.dp,
        selectedBorderWidth = 1.5.dp,
    )

// Hallazgo real de la auditoría (Alta, QrCreatorScreen): Uri no es
// Parcelable-friendly de forma trivial para rememberSaveable -- se persiste
// como String (mismo criterio sugerido para este caso: Saver simple
// toString()/Uri.parse()).
private val QrUriSaver =
    Saver<Uri?, String>(
        save = { it?.toString() ?: "" },
        restore = { if (it.isEmpty()) null else Uri.parse(it) },
    )

// LocalDateTime no es directamente Bundle-Saveable de forma confiable con
// autoSaver() -- se persiste como String ISO-8601 (formato que el propio
// LocalDateTime.toString()/parse() ya usan).
private val QrLocalDateTimeSaver =
    Saver<LocalDateTime, String>(
        save = { it.toString() },
        restore = { LocalDateTime.parse(it) },
    )

// ── Pantalla: Crear QR ────────────────────────────────────────────────────────
// HU-43: ExperimentalLayoutApi por el FlowRow del selector de tipo.
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Suppress("LongMethod")
@Composable
fun QrCreatorScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    // Atajo "Crear QR" desde el menú "⋮" de un archivo ya elegido (backlog
    // UX 2026-08-30, HU-UX-01) -- `initialFileType` es "image" o "document",
    // decide qué chip preseleccionar ya que ambos comparten el mismo
    // mecanismo de adjuntar un archivo.
    initialFileUri: String? = null,
    initialFileType: String? = null,
    initialFileName: String? = null,
    // Texto producido por otra herramienta (contraseña, resumen, texto leído...): abre en «Texto» ya cargado.
    initialText: String? = null,
    // HU-44: acceso al Historial de QR desde el banner.
    onHistoryClick: () -> Unit = {},
    viewModel: QrViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPremium by viewModel.adManager.isPremium.collectAsStateWithLifecycle()

    // Hallazgo real de la auditoría (Alta): QrCreatorScreen perdía TODO el
    // formulario al rotar pantalla porque ningún campo usaba
    // rememberSaveable -- se migran acá los campos de texto/selección
    // simples. El Bitmap del logo (`logoBitmap`) se deja en `remember`
    // normal más abajo (se regenera, aceptable perder solo el logo visual).
    // 0=URL, 1=Texto, 2=Email, 3=Teléfono, 4=Imagen, 5=Documento
    var selectedType by rememberSaveable { mutableIntStateOf(0) }
    var content by rememberSaveable { mutableStateOf("") }
    var selectedUri by rememberSaveable(stateSaver = QrUriSaver) { mutableStateOf<Uri?>(null) }
    var selectedName by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(initialFileUri) {
        if (initialFileUri != null) {
            selectedType = if (initialFileType == "image") 4 else 5
            selectedUri = Uri.parse(initialFileUri)
            selectedName = initialFileName ?: ""
            content = initialFileUri
        }
    }
    LaunchedEffect(initialText) {
        if (initialText != null) {
            selectedType = 1
            content = initialText
        }
    }
    // Revisión adversarial de seguridad (ronda 11): no persistir la
    // contraseña en texto plano en el Bundle de onSaveInstanceState.
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var usePassword by rememberSaveable { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // HU-43 (backlog UX 2026-08-30/09-14): estado de los 3 tipos nuevos --
    // cada uno con sus propios campos (no comparten `content` como URL/
    // Texto/Email/Teléfono), así que cambiar de tipo y volver conserva lo
    // ya escrito sin necesitar lógica extra de reset.
    var wifiSsid by rememberSaveable { mutableStateOf("") }
    // Revisión adversarial de seguridad (ronda 11): no persistir la
    // contraseña de Wi-Fi en texto plano en el Bundle de onSaveInstanceState.
    var wifiPassword by remember { mutableStateOf("") }
    var wifiShowPass by remember { mutableStateOf(false) }
    var wifiSecurity by rememberSaveable { mutableStateOf(QrWifiSecurity.WPA) }
    var contactName by rememberSaveable { mutableStateOf("") }
    var contactPhone by rememberSaveable { mutableStateOf("") }
    var contactEmail by rememberSaveable { mutableStateOf("") }
    var eventTitle by rememberSaveable { mutableStateOf("") }
    var eventLocation by rememberSaveable { mutableStateOf("") }
    var eventStart by rememberSaveable(stateSaver = QrLocalDateTimeSaver) {
        mutableStateOf(LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0))
    }
    var eventEnd by rememberSaveable(stateSaver = QrLocalDateTimeSaver) {
        mutableStateOf(eventStart.plusHours(1))
    }

    // HU-45 (backlog UX 2026-08-30/09-14): color de los módulos (RF1,
    // Negro por defecto -- AC3 de HU-43/mismo criterio de "sin cambios
    // para quien no toca la opción") y logo opcional (RF2).
    var moduleColor by rememberSaveable { mutableStateOf(QR_DEFAULT_MODULE_COLOR) }
    var logoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val types =
        listOf(
            stringResource(R.string.qr_chip_url),
            stringResource(R.string.qr_chip_text),
            stringResource(R.string.qr_chip_email),
            stringResource(R.string.qr_chip_phone),
            stringResource(R.string.qr_chip_image),
            stringResource(R.string.qr_chip_document),
            stringResource(R.string.qr_chip_wifi),
            stringResource(R.string.qr_chip_contact),
            stringResource(R.string.qr_chip_event),
        )
    val typeIcons =
        listOf(
            Icons.Rounded.Link,
            Icons.Rounded.TextFields,
            Icons.Rounded.Email,
            Icons.Rounded.Phone,
            Icons.Rounded.Image,
            Icons.Rounded.Description,
            Icons.Rounded.Wifi,
            Icons.Rounded.ContactPage,
            Icons.Rounded.Event,
        )

    val defaultImageName = stringResource(R.string.qr_chip_image)
    val defaultDocumentName = stringResource(R.string.pdf_pw_default_document_name)
    val persistPermissionFailedMsg = stringResource(R.string.qr_persist_permission_failed)

    // Launchers para seleccionar imagen o documento.
    // Hallazgo real de la revisión general 2026-09-16: con GetContent() el
    // content:// devuelto no admite takePersistableUriPermission -- el
    // permiso de lectura moría con el proceso y escanear el QR más tarde
    // (incluso en este mismo dispositivo) fallaba. OpenDocument() sí está
    // pensado para esto y permite persistir el permiso entre reinicios.
    val imageLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let {
                // Hallazgo real de la revisión de seguridad 2026-09-16 (#60): si
                // este permiso no se pudo persistir, el QR se generaba igual con
                // una URI que después no se podía leer -- reproduce el bug
                // original (#3) por un camino distinto. Se avisa y no se deja
                // seleccionar el archivo, en vez de fallar en silencio más tarde.
                try {
                    context.contentResolver.takePersistableUriPermission(
                        it,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (e: SecurityException) {
                    Timber.w("imageLauncher: no se pudo persistir el permiso de lectura (${e.javaClass.simpleName})")
                    errorMsg = persistPermissionFailedMsg
                    return@let
                }
                selectedUri = it
                selectedName = displayNameOf(context, it) ?: defaultImageName
                content = it.toString()
                qrBitmap = null
                savedMsg = null
                errorMsg = null
            }
        }

    val documentLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        it,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (e: SecurityException) {
                    Timber.w("documentLauncher: no se pudo persistir el permiso de lectura (${e.javaClass.simpleName})")
                    errorMsg = persistPermissionFailedMsg
                    return@let
                }
                selectedUri = it
                selectedName = displayNameOf(context, it) ?: defaultDocumentName
                content = it.toString()
                qrBitmap = null
                savedMsg = null
                errorMsg = null
            }
        }

    // HU-45 (RF2): selector de logo -- mismo patrón GetContent()/"image/*"
    // que ya usa el chip "Imagen" de arriba, pero acá se decodifica el
    // bitmap real de inmediato (para la vista previa y para pasarlo tal
    // cual a generateQrBitmap) en vez de guardar la Uri como contenido del
    // QR.
    val errorLogoLoad = stringResource(R.string.qr_error_logo_load)
    val logoLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val decoded =
                        withContext(Dispatchers.IO) {
                            runCatching { decodeSampledBitmap(context, uri, LOGO_TARGET_SIZE) }.getOrNull()
                        }
                    if (decoded != null) {
                        logoBitmap = decoded
                        qrBitmap = null
                        savedMsg = null
                        errorMsg = null
                    } else {
                        // Bug real encontrado en la revisión pre-fusión: un
                        // fallo de decodificación (imagen corrupta/formato no
                        // soportado) dejaba `logoBitmap` en null sin ningún
                        // aviso -- la opción de logo simplemente desaparecía
                        // sin explicación.
                        // Además del texto al final del formulario (errorMsg, que queda
                        // fuera de pantalla bajo el botón de logo), un aviso visible ya.
                        errorMsg = errorLogoLoad
                        // Un Toast exige el hilo principal; se garantiza explícitamente en vez de
                        // depender del dispatcher del scope (en pruebas de Compose reanuda en IO).
                        withContext(Dispatchers.Main.immediate) {
                            Toast.makeText(context, errorLogoLoad, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

    Scaffold(
        // Se excluye el inset inferior de systemBars (bug real "línea
        // blanca": este Scaffold lo reservaba por duplicado sobre el que ya
        // reserva MainActivity para DocuSmartBottomBar -- ver StudyScreen.kt
        // para el detalle completo).
        contentWindowInsets =
            WindowInsets.systemBars.only(WindowInsetsSides.Horizontal),
        // fondo animado global (backlog UX 2026-09-06)
        containerColor = Color.Transparent,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    // Hallazgo real de la auditoría general 2026-09-17 (octava
                    // ronda, Media -- G3, cierra el pendiente de la quinta
                    // pasada): mismo motivo que en la Column de arriba --
                    // separar horizontal/vertical unifica el margen lateral
                    // del banner con el resto de la app (16dp) sin tocar el
                    // espaciado vertical.
                    .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hallazgo real de la auditoría general 2026-09-17 (quinta
            // pasada, A5): el resto de la app (DocuSmartScreenHeader) pone
            // el banner de anuncios ANTES del banner de título -- acá el
            // orden estaba invertido. Se alinea el orden con el resto de
            // pantallas sin tocar el layout de márgenes propio de esta
            // pantalla (fuera de alcance de este fix puntual).
            // ── AdMob — solo para usuarios free (backlog UX §8) ───────────────
            if (!isPremium) {
                DocuSmartBannerAd(
                    adUnitId = AdConstants.BANNER_QR_ID,
                    adManager = viewModel.adManager,
                )
            }

            // Banner azul con degradado de acento (2026-09-08, pedido
            // explícito del usuario) -- reemplaza el TopAppBar plano de
            // antes, mismo componente que ya usan Estudio/Seguridad/Ajustes.
            DocuSmartTopBanner(
                // Fase 2 del plan de diseño: encabezado compacto en pantallas de trabajo.
                compact = true,
                screenTitle = stringResource(R.string.qr_creator_title),
                screenSubtitle = stringResource(R.string.qr_creator_subtitle),
                onBack = onBack,
                onHome = onHome,
            )

            // Acceso al historial como botón con texto (antes era solo un icono
            // dentro del banner y no se entendía qué hacía).
            OutlinedButton(
                onClick = onHistoryClick,
                // border = null: accentBorder ya dibuja el contorno (sin esto se veía doble).
                shape = MaterialTheme.shapes.medium,
                border = null,
                modifier = Modifier.fillMaxWidth().accentBorder(MaterialTheme.shapes.medium),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.qr_history_open))
            }

            // ── Selector de tipo ──────────────────────────────────────────────
            // Pedido explícito del usuario 2026-09-08: los chips sin
            // seleccionar se veían sueltos, sin borde ni fondo propios (solo
            // el contorno gris neutro por defecto de Material3). Ahora
            // siempre llevan un fondo tintado y un borde con el Color de
            // acento, más marcado cuando están seleccionados.
            // HU-43 (2026-09-14): antes eran 2 filas fijas de 3 chips
            // (`take(3)`/`drop(3)`), hardcodeadas para exactamente 6 tipos.
            // Al sumar Wi-Fi/Contacto/Evento (9 en total) se reemplaza por un
            // `FlowRow` que ajusta solo el número de filas necesarias --
            // mismo bug de overflow sin scroll que HU-41 encontró en los
            // chips de modo de color del Escáner, evitado acá desde el
            // diseño en vez de parchearlo después.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                types.indices.forEach { index ->
                    FilterChip(
                        selected = selectedType == index,
                        onClick = {
                            selectedType = index
                            content = ""
                            selectedUri = null
                            selectedName = ""
                            qrBitmap = null
                            savedMsg = null
                            errorMsg = null
                        },
                        label = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(typeIcons[index], null, modifier = Modifier.size(14.dp))
                                Text(types[index], style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        colors = qrTypeChipColors(),
                        border = qrTypeChipBorder(selectedType == index),
                    )
                }
            }

            // ── Entrada según tipo ────────────────────────────────────────────
            when (selectedType) {
                4 -> {
                    // Imagen
                    val imagePickerShape = MaterialTheme.shapes.large
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .accentShadow(imagePickerShape)
                                .clip(imagePickerShape)
                                .background(
                                    if (selectedUri != null) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                )
                                .accentBorder(imagePickerShape)
                                .clickable { imageLauncher.launch(arrayOf("image/*")) },
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (selectedUri != null) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.AddPhotoAlternate
                                },
                                null,
                                tint =
                                    if (selectedUri != null) {
                                        SuccessGreen
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                modifier = Modifier.size(28.dp),
                            )
                            Column {
                                Text(
                                    if (selectedUri != null) {
                                        selectedName
                                    } else {
                                        stringResource(R.string.qr_select_image)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color =
                                        if (selectedUri != null) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                )
                                Text(
                                    if (selectedUri != null) {
                                        stringResource(R.string.qr_image_selected)
                                    } else {
                                        stringResource(R.string.qr_image_formats_hint)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.qr_local_only_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                5 -> {
                    // Documento
                    val documentPickerShape = MaterialTheme.shapes.large
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .accentShadow(documentPickerShape)
                                .clip(documentPickerShape)
                                .background(
                                    if (selectedUri != null) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                )
                                .accentBorder(documentPickerShape)
                                .clickable { documentLauncher.launch(arrayOf("*/*")) },
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (selectedUri != null) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.FileOpen
                                },
                                null,
                                tint =
                                    if (selectedUri != null) {
                                        SuccessGreen
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                modifier = Modifier.size(28.dp),
                            )
                            Column {
                                Text(
                                    if (selectedUri != null) {
                                        selectedName
                                    } else {
                                        stringResource(R.string.qr_select_document)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color =
                                        if (selectedUri != null) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                )
                                Text(
                                    if (selectedUri != null) {
                                        stringResource(R.string.qr_document_selected)
                                    } else {
                                        stringResource(R.string.qr_document_formats_hint)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.qr_local_only_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                6 -> {
                    // HU-43: Wi-Fi
                    QrWifiForm(
                        ssid = wifiSsid,
                        onSsidChange = {
                            wifiSsid = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        password = wifiPassword,
                        onPasswordChange = {
                            wifiPassword = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        showPassword = wifiShowPass,
                        onShowPasswordToggle = { wifiShowPass = !wifiShowPass },
                        security = wifiSecurity,
                        onSecurityChange = {
                            wifiSecurity = it
                            qrBitmap = null
                            savedMsg = null
                        },
                    )
                }
                7 -> {
                    // HU-43: Contacto
                    QrContactForm(
                        name = contactName,
                        onNameChange = {
                            contactName = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        phone = contactPhone,
                        onPhoneChange = {
                            contactPhone = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        email = contactEmail,
                        onEmailChange = {
                            contactEmail = it
                            qrBitmap = null
                            savedMsg = null
                        },
                    )
                }
                8 -> {
                    // HU-43: Evento de calendario
                    QrEventForm(
                        title = eventTitle,
                        onTitleChange = {
                            eventTitle = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        location = eventLocation,
                        onLocationChange = {
                            eventLocation = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        start = eventStart,
                        onStartChange = {
                            eventStart = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        end = eventEnd,
                        onEndChange = {
                            eventEnd = it
                            qrBitmap = null
                            savedMsg = null
                        },
                    )
                }
                else -> {
                    // URL, Texto, Email, Teléfono
                    OutlinedTextField(
                        value = content,
                        onValueChange = {
                            content = it
                            qrBitmap = null
                            savedMsg = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                when (selectedType) {
                                    0 -> stringResource(R.string.qr_label_url)
                                    1 -> stringResource(R.string.qr_label_text)
                                    2 -> stringResource(R.string.qr_label_email)
                                    else -> stringResource(R.string.qr_label_phone)
                                },
                            )
                        },
                        placeholder = {
                            Text(
                                // Bug real encontrado 2026-09-14 (repaso
                                // general): estos placeholders estaban
                                // hardcodeados en español/formato colombiano,
                                // sin pasar por el sistema de 12 idiomas
                                // que ya usa el resto de la pantalla.
                                when (selectedType) {
                                    0 -> stringResource(R.string.qr_placeholder_url)
                                    1 -> stringResource(R.string.qr_placeholder_text)
                                    2 -> stringResource(R.string.qr_placeholder_email)
                                    else -> stringResource(R.string.qr_placeholder_phone)
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                typeIcons[selectedType],
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        keyboardOptions =
                            androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType =
                                    when (selectedType) {
                                        0 -> KeyboardType.Uri
                                        2 -> KeyboardType.Email
                                        3 -> KeyboardType.Phone
                                        else -> KeyboardType.Text
                                    },
                            ),
                        minLines = if (selectedType == 1) 3 else 1,
                        maxLines = if (selectedType == 1) 5 else 1,
                        shape = MaterialTheme.shapes.large,
                        // Pedido explícito del usuario 2026-09-08: borde con
                        // el Color de acento siempre visible (antes solo se
                        // notaba al enfocar el campo, el contorno normal era
                        // el gris neutro por defecto de Material3).
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                    )
                }
            }

            // ── Diseño (HU-45: color de módulos + logo) ────────────────────────
            QrDesignSection(
                selectedColor = moduleColor,
                onColorSelected = {
                    moduleColor = it
                    qrBitmap = null
                    savedMsg = null
                },
                hasSufficientContrast = hasSufficientContrast(moduleColor, android.graphics.Color.WHITE),
                logoBitmap = logoBitmap,
                onPickLogo = { logoLauncher.launch("image/*") },
                onRemoveLogo = {
                    logoBitmap = null
                    qrBitmap = null
                    savedMsg = null
                },
            )

            // ── Contraseña ────────────────────────────────────────────────────
            val passwordCardShape = MaterialTheme.shapes.large
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .accentShadow(passwordCardShape)
                        .clip(passwordCardShape)
                        .background(
                            if (usePassword) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        )
                        .accentBorder(passwordCardShape),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Pedido explícito del usuario 2026-09-08: ícono
                            // y título siempre con el Color de acento (antes
                            // el ícono se apagaba a gris con la contraseña
                            // desactivada).
                            Icon(
                                Icons.Rounded.Lock,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    stringResource(R.string.qr_protect_password),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    stringResource(R.string.qr_protect_password_desc),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = usePassword,
                            onCheckedChange = {
                                usePassword = it
                                if (!it) password = ""
                            },
                            colors =
                                SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.primary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    checkedBorderColor = MaterialTheme.colorScheme.primary,
                                ),
                        )
                    }
                    if (usePassword) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.qr_password_label)) },
                            placeholder = { Text(stringResource(R.string.qr_password_min_chars)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Key,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                // Hallazgo real de la auditoría general
                                // 2026-09-17 (séptima ronda, Alta -- A1).
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription =
                                            stringResource(
                                                if (showPassword) R.string.password_hide else R.string.password_show,
                                            ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            visualTransformation =
                                if (showPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                    }
                }
            }

            errorMsg?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // ── Botón generar ─────────────────────────────────────────────────
            // HU-43: Wi-Fi exige SSID (y contraseña salvo red abierta);
            // Contacto exige al menos el nombre; Evento exige título y que
            // el fin no sea anterior al inicio.
            // Ronda 17: validación y armado del payload en QrCreatorLogic.kt.
            fun currentCreatorInput() =
                QrCreatorInput(
                    selectedType = selectedType,
                    content = content,
                    selectedUri = selectedUri?.toString(),
                    wifi = QrWifiContent(wifiSsid, wifiPassword, wifiSecurity),
                    contact = QrContactContent(contactName, contactPhone, contactEmail),
                    event = QrEventContent(eventTitle, eventLocation, eventStart, eventEnd),
                )
            val contentError = qrContentError(currentCreatorInput())
            val hasContent = contentError == null

            val errorSelectImage = stringResource(R.string.qr_error_select_image)
            val errorSelectDocument = stringResource(R.string.qr_error_select_document)
            val errorEmptyContent = stringResource(R.string.qr_error_empty_content)
            val errorPasswordShort = stringResource(R.string.qr_error_password_short)
            val errorLowContrast = stringResource(R.string.qr_error_low_contrast)
            val errorGenerationFailed = stringResource(R.string.qr_error_generation_failed)
            val errorWifiIncomplete = stringResource(R.string.qr_error_wifi_incomplete)
            val errorContactRequired = stringResource(R.string.qr_error_contact_name_required)
            val errorEventTitle = stringResource(R.string.qr_error_event_title_required)
            val errorEventEndBefore = stringResource(R.string.qr_error_event_end_before_start)
            val savedDownloadsMsg = stringResource(R.string.general_saved_downloads)
            val shareQrChooserTitle = stringResource(R.string.qr_share_chooser_title)

            Button(
                onClick = {
                    // Hallazgo real de la revisión general 2026-09-16 (#6):
                    // sin este guard, dos toques rápidos alcanzaban a
                    // arrancar dos corrutinas de generación antes de que la
                    // primera pusiera isGenerating=true en la UI, duplicando
                    // la entrada en el Historial. Mismo criterio que el
                    // guard de re-entrada ya usado en ConverterViewModel.
                    if (isGenerating) return@Button
                    if (contentError != null) {
                        errorMsg =
                            when (contentError) {
                                QrContentError.SELECT_IMAGE -> errorSelectImage
                                QrContentError.SELECT_DOCUMENT -> errorSelectDocument
                                QrContentError.WIFI_INCOMPLETE -> errorWifiIncomplete
                                QrContentError.CONTACT_NAME_REQUIRED -> errorContactRequired
                                QrContentError.EVENT_TITLE_REQUIRED -> errorEventTitle
                                QrContentError.EVENT_END_BEFORE_START -> errorEventEndBefore
                                QrContentError.EMPTY_CONTENT -> errorEmptyContent
                            }
                        return@Button
                    }
                    if (isQrPasswordInvalid(usePassword, password)) {
                        errorMsg = errorPasswordShort
                        return@Button
                    }
                    // HU-45/AC1: en vez de generar un QR probablemente
                    // ilegible, se bloquea la generación y se pide elegir
                    // otro color -- mismo criterio que las validaciones de
                    // arriba (contenido vacío, contraseña corta).
                    if (!hasSufficientContrast(moduleColor, android.graphics.Color.WHITE)) {
                        errorMsg = errorLowContrast
                        return@Button
                    }
                    errorMsg = null
                    savedMsg = null
                    isGenerating = true
                    scope.launch {
                        // Hallazgo real de la auditoría (Media): cada QR
                        // guardado/compartido se escribía en
                        // cacheDir/qr/QR_<timestamp>.png y nunca se borraba
                        // -- "Limpiar caché" de Ajustes no toca cacheDir. El
                        // archivo recién compartido no puede borrarse de
                        // inmediato (FileProvider lo sirve de forma
                        // asíncrona a la app receptora), así que se limpian acá
                        // los archivos viejos (>1h) al iniciar una nueva
                        // generación.
                        cleanOldQrCacheFiles(context)
                        // Hallazgo real de la auditoría general 2026-09-17
                        // (B11): startsWith("http") sensible a mayúsculas
                        // -- "HTTP://ejemplo.com" no matcheaba y quedaba
                        // "https://HTTP://ejemplo.com", una URL rota (ver
                        // buildUrlQrPayload en buildQrRawContent).
                        val rawContent = buildQrRawContent(currentCreatorInput())
                        val finalContent =
                            if (usePassword && password.isNotBlank()) {
                                "${QrCrypto.PREFIX}${QrCrypto.encrypt(rawContent, password)}"
                            } else {
                                rawContent
                            }
                        val generated = generateQrBitmap(finalContent, moduleColor = moduleColor, logo = logoBitmap)
                        isGenerating = false
                        // Hallazgo real de la auditoría general 2026-09-17
                        // (quinta pasada): antes no se comprobaba el `null`
                        // que devuelve generateQrBitmap cuando el contenido
                        // excede la capacidad del QR (frecuente con
                        // logo+contraseña+texto largo, ya que el logo fuerza
                        // el nivel de corrección H, de menor capacidad) --
                        // el botón "Generar" no mostraba nada, sin error, y
                        // aun así se guardaba una entrada fantasma en el
                        // Historial sin bitmap real detrás.
                        if (generated == null) {
                            errorMsg = errorGenerationFailed
                            return@launch
                        }
                        qrBitmap = generated
                        // HU-43: Wi-Fi/Contacto/Evento no están en el
                        // QrContentType del Lector (namespace distinto, ver
                        // QrContentType.kt) -- alcanza con un literal para
                        // la analítica, que solo necesita el nombre.
                        val createdContentTypeName = qrCreatedTypeName(selectedType)
                        DocuSmartAnalytics.logQrCreated(createdContentTypeName, usePassword)
                        // HU-44: se guarda `finalContent` -- ya incluye el
                        // prefijo `PROTECTED:` + cifrado cuando usePassword
                        // está activo, nunca el texto plano -- RNF2. Bug real
                        // encontrado en la revisión pre-fusión: guardar acá
                        // `createdContentTypeName` (el tipo real, ej. "URL")
                        // hacía que la fila del Historial mostrara el
                        // ciphertext crudo sin enmascarar y sin ícono de
                        // candado -- mismo criterio que ya usa el Lector
                        // (`typeName = "PROTECTED"` cuando el QR está
                        // cifrado), para que "Contenido protegido con
                        // contraseña" se muestre en vez del contenido.
                        QrHistoryStorage.save(
                            context,
                            QrHistoryEntry(
                                id = java.util.UUID.randomUUID().toString(),
                                content = finalContent,
                                typeName =
                                    if (usePassword && password.isNotBlank()) {
                                        "PROTECTED"
                                    } else {
                                        createdContentTypeName
                                    },
                                source = QrHistorySource.CREATED,
                                createdAtMillis = System.currentTimeMillis(),
                            ),
                        )
                    }
                },
                enabled = hasContent && !isGenerating,
                modifier =
                    Modifier.fillMaxWidth().height(52.dp)
                        .accentBorder(MaterialTheme.shapes.medium),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.QrCode, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.qr_generate), style = MaterialTheme.typography.labelLarge)
                }
            }

            // ── QR generado ───────────────────────────────────────────────────
            qrBitmap?.let { bitmap ->
                val qrResultCardShape = MaterialTheme.shapes.large
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .accentShadow(qrResultCardShape)
                            .clip(qrResultCardShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .accentBorder(qrResultCardShape),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            stringResource(R.string.qr_your_code),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Box(
                            modifier =
                                Modifier
                                    .size(220.dp)
                                    .background(Color.White, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.qr_generated_content_desc),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    types[selectedType],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            if (usePassword) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = SuccessGreen.copy(alpha = 0.15f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            stringResource(R.string.qr_protected_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SuccessGreen,
                                        )
                                    }
                                }
                            }
                        }

                        savedMsg?.let { msg ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SuccessGreen,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val file = saveQrToFile(context, bitmap)
                                        if (file != null) {
                                            DownloadsSaver.saveFile(context, file, "image/png")
                                            savedMsg = savedDownloadsMsg
                                        }
                                    }
                                },
                                // Misma altura (52 dp) que "Generar QR" y sin el borde propio de
                                // OutlinedButton (accentBorder ya dibuja el contorno: se veía doble).
                                modifier =
                                    Modifier.weight(1f).height(52.dp)
                                        .accentBorder(MaterialTheme.shapes.medium),
                                shape = MaterialTheme.shapes.medium,
                                border = null,
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.general_save))
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        val file = saveQrToFile(context, bitmap)
                                        if (file != null) shareQrImage(context, file, shareQrChooserTitle)
                                    }
                                },
                                modifier =
                                    Modifier.weight(1f).height(52.dp)
                                        .accentBorder(MaterialTheme.shapes.medium),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.general_share))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private suspend fun loadBitmapFromUrl(url: String): Bitmap? =
    withContext(Dispatchers.IO) {
        // Solo http/https: un QR de tercero con file:// o ftp:// no debe abrirse desde aquí.
        if (!isRemoteHttpUrl(url)) return@withContext null
        try {
            val connection = java.net.URL(url.trim()).openConnection()
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            // Bug real encontrado 2026-09-14 (repaso general): el
            // InputStream de la conexión HTTP nunca se cerraba -- cada QR de
            // tipo Imagen escaneado dejaba un socket/stream filtrado.
            connection.getInputStream().use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            Timber.w("loadBitmapFromUrl: error ${e.javaClass.simpleName}")
            null
        }
    }

// Hallazgo real de la auditoría general 2026-09-17 (M6): sin ninguna app
// que maneje el Intent, antes no pasaba absolutamente nada visible.
internal fun openDocumentExternally(
    context: Context,
    uriString: String,
    chooserTitle: String,
) {
    if (isOwnContentUri(uriString, context.packageName)) {
        // Un QR de tercero no puede hacer que se conceda lectura sobre datos propios de la app.
        Toast.makeText(context, context.getString(R.string.qr_action_no_app), Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent =
            Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(uriString.trim())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    } catch (e: Exception) {
        Timber.w("openDocumentExternally: error ${e.javaClass.simpleName}")
        Toast.makeText(context, context.getString(R.string.qr_action_no_app), Toast.LENGTH_SHORT).show()
    }
}

// HU-45 (backlog UX 2026-08-30/09-14): `moduleColor` personaliza el color
// de los módulos (RF1, ya validado contra el fondo blanco antes de llegar
// acá -- ver `hasSufficientContrast` y el chequeo en el botón "Generar").
// `logo` superpone una imagen al centro (RF2); cuando hay logo se sube el
// nivel de corrección de errores a H (~30% de tolerancia a daño/oclusión,
// bastante más que el ~5% que tapa un logo de este tamaño) para que el QR
// siga siendo legible -- RNF1.
internal suspend fun generateQrBitmap(
    content: String,
    moduleColor: Int = QR_DEFAULT_MODULE_COLOR,
    logo: Bitmap? = null,
): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            // Antes: tamaño fijo 512 px y UTF-8 siempre -- un QR denso caía a 2-3 px
            // por módulo (ilegible al imprimir). encodeQrMatrix/qrPixelScale/
            // renderQrPixels (QrContentFormat.kt) eligen el nivel de corrección,
            // la zona de silencio y un mínimo de 8 px por módulo; null si no cabe.
            val matrix = encodeQrMatrix(content, hasLogo = logo != null) ?: return@withContext null
            val scale = qrPixelScale(matrix.width)
            val side = matrix.width * scale
            val pixels = renderQrPixels(matrix, scale, moduleColor, android.graphics.Color.WHITE)
            // ARGB_8888 mutable: hace falta canal alfa y un Canvas para el logo.
            val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, side, 0, 0, side, side)
            logo?.let { overlayQrLogo(bitmap, it) }
            bitmap
        } catch (e: Exception) {
            Timber.e("generateQrBitmap: error ${e.javaClass.simpleName}")
            null
        }
    }

// Logo centrado con su propio fondo blanco (mismo margen de "quiet zone"
// que usan los generadores de QR con logo estándar) para no perder
// contraste contra los módulos que quedan justo alrededor.
private fun overlayQrLogo(
    bitmap: Bitmap,
    logo: Bitmap,
) {
    val canvas = Canvas(bitmap)
    val logoSize = (bitmap.width * 0.22f).toInt()
    // Se escala conservando la proporción (antes se estiraba a un cuadrado y un
    // logo rectangular salía deformado) y se centra dentro del cuadrado blanco.
    val fit = logoSize.toFloat() / maxOf(logo.width, logo.height)
    val drawWidth = (logo.width * fit).toInt().coerceAtLeast(1)
    val drawHeight = (logo.height * fit).toInt().coerceAtLeast(1)
    val scaledLogo = Bitmap.createScaledBitmap(logo, drawWidth, drawHeight, true)
    val left = (bitmap.width - logoSize) / 2f
    val top = (bitmap.height - logoSize) / 2f
    val padding = logoSize * 0.1f
    val backgroundPaint =
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
        }
    canvas.drawRoundRect(
        left - padding,
        top - padding,
        left + logoSize + padding,
        top + logoSize + padding,
        16f,
        16f,
        backgroundPaint,
    )
    canvas.drawBitmap(
        scaledLogo,
        left + (logoSize - drawWidth) / 2f,
        top + (logoSize - drawHeight) / 2f,
        Paint().apply { isAntiAlias = true },
    )
    if (scaledLogo !== logo) scaledLogo.recycle()
}

// El logo termina reescalado a un cuadrado pequeño (`overlayQrLogo`), así
// que decodificarlo a su resolución de cámara/galería original (a veces
// 12-108 MP) desperdicia memoria sin ningún beneficio visual -- bug real
// encontrado en la revisión pre-fusión, riesgo de OutOfMemoryError en
// dispositivos con poca RAM. Mismo patrón estándar de Android (decodificar
// primero solo los bounds, calcular `inSampleSize`, volver a decodificar
// ya reducido) para no cargar más que [targetSize] px de lado.
private const val LOGO_TARGET_SIZE = 512

private fun decodeSampledBitmap(
    context: Context,
    uri: Uri,
    targetSize: Int,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // Bug real (2026-10-03): con inJustDecodeBounds = true decodeStream() devuelve
    // SIEMPRE null (solo rellena `bounds`), así que el `?: return null` de antes
    // abortaba en toda imagen y el logo NUNCA se podía agregar -- el aviso de error
    // salía al final de la pantalla, fuera de vista, y el botón "parecía no servir".
    // Se ignora el retorno y se valida con las dimensiones leídas.
    val boundsRead =
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
            bounds.outWidth > 0 && bounds.outHeight > 0
        } ?: false
    if (!boundsRead) return null

    val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetSize)

    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
}

internal suspend fun saveQrToFile(
    context: Context,
    bitmap: Bitmap,
): File? =
    withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "qr").apply { mkdirs() }
            val file = File(dir, "QR_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file
        } catch (e: Exception) {
            Timber.e("saveQrToFile: ${e.javaClass.simpleName}")
            null
        }
    }

// Hallazgo real de la auditoría (Media): los PNG temporales de
// cacheDir/qr/ (creados por saveQrToFile para compartir/guardar vía
// FileProvider) nunca se borraban -- "Limpiar caché" de Ajustes no toca
// cacheDir. Se borran acá los que tengan más de 1 hora, sin tocar el
// recién compartido (todavía puede estar siendo leído de forma asíncrona
// por la app receptora del Intent.ACTION_SEND).
internal suspend fun cleanOldQrCacheFiles(context: Context) {
    withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "qr")
            val now = System.currentTimeMillis()
            dir.listFiles()?.forEach { file ->
                if (isQrCacheFileStale(file.lastModified(), now)) file.delete()
            }
        } catch (e: Exception) {
            Timber.e("cleanOldQrCacheFiles: ${e.javaClass.simpleName}")
        }
    }
}

internal fun shareQrImage(
    context: Context,
    file: File,
    chooserTitle: String,
) {
    try {
        val uri =
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    } catch (e: Exception) {
        Timber.e("shareQrImage: ${e.javaClass.simpleName}")
    }
}

internal fun copyToClipboard(
    context: Context,
    text: String,
) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cb.setPrimaryClip(android.content.ClipData.newPlainText("QR", text))
}

// Hallazgo real de la auditoría general 2026-09-17 (M6): sin ninguna app
// que maneje el Intent, antes no pasaba absolutamente nada visible.
internal fun openUrl(
    context: Context,
    url: String,
) {
    if (!isOpenableScheme(url)) {
        Toast.makeText(context, context.getString(R.string.qr_action_no_app), Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalizeUriScheme(url))))
    } catch (e: Exception) {
        Timber.w("openUrl: ${e.javaClass.simpleName}")
        Toast.makeText(context, context.getString(R.string.qr_action_no_app), Toast.LENGTH_SHORT).show()
    }
}
