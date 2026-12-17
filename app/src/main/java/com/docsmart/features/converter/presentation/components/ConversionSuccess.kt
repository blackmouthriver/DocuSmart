package com.docsmart.features.converter.presentation.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.docsmart.R
import com.docsmart.core.ui.components.ResultShareSaveButtons
import com.docsmart.core.ui.components.preview.BeforeAfterPreview
import com.docsmart.core.ui.theme.ColorExcel
import com.docsmart.core.ui.theme.ColorImage
import com.docsmart.core.ui.theme.ColorOcr
import com.docsmart.core.ui.theme.ColorPdf
import com.docsmart.core.ui.theme.ColorPowerPoint
import com.docsmart.core.ui.theme.ColorText
import com.docsmart.core.ui.theme.ColorWord
import com.docsmart.core.ui.theme.accentBorder
import com.docsmart.core.ui.theme.accentShadow
import com.docsmart.core.util.ResultItem
import com.docsmart.features.converter.domain.model.ConversionResult
import timber.log.Timber
import java.io.File

@Composable
fun ConversionSuccess(
    result: ConversionResult.Success,
    savedToDownloads: Boolean,
    // Los archivos de origen, para mostrarlos al lado del resultado (Antes / Después).
    beforeUris: List<Uri> = emptyList(),
    // Hallazgo real de la revisión general 2026-09-16 (cuarta pasada): sin
    // esto, un doble-toque rápido en "Guardar" lanzaba saveToDownloads()
    // dos veces en paralelo -- mismo patrón ya corregido para "Convertir".
    isSaving: Boolean = false,
    onConvertAnother: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onOpenDocument: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shareLabel = stringResource(R.string.converter_share)
    val (fileIcon, fileColor) = formatIconForExtension(result.outputFile.extension)

    val shape = MaterialTheme.shapes.large
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .accentShadow(shape = shape)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .accentBorder(shape = shape),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SuccessBadge()

            // ── Título ────────────────────────────────
            Text(
                text = stringResource(R.string.converter_success_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // ── Antes / Después, como en la web ───────
            BeforeAfterPreview(
                before = beforeUris.singleOrNull(),
                beforeMany = beforeUris,
                after = Uri.fromFile(result.outputFile),
            )

            // ── Detalles del archivo ──────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                elevation = CardDefaults.cardElevation(0.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = null,
                            tint = fileColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = result.outputFile.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text =
                            if (result.pageCount > 0) {
                                stringResource(
                                    R.string.converter_success_page_count_size,
                                    result.pageCount,
                                    result.fileSizeKb,
                                )
                            } else {
                                Formatter.formatShortFileSize(context, result.outputFile.length())
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // Hallazgo real de la revisión general 2026-09-16
                    // (#45): PDF→Imagen con varias páginas genera un
                    // archivo por página (extraFiles), pero nunca se
                    // mostraba que existían -- quedaban en disco sin forma
                    // de verlas/guardarlas/compartirlas desde esta pantalla.
                    if (result.extraFiles.isNotEmpty()) {
                        Text(
                            text =
                                stringResource(
                                    R.string.converter_success_extra_files,
                                    result.extraFiles.size,
                                ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // ── Confirmación de guardado ──────────────
            if (savedToDownloads) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.converter_saved_to_downloads),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // ── Botones ───────────────────────────────
            ConversionSuccessButtons(
                result = result,
                savedToDownloads = savedToDownloads,
                isSaving = isSaving,
                shareLabel = shareLabel,
                onConvertAnother = onConvertAnother,
                onSaveToDownloads = onSaveToDownloads,
                onOpenDocument = onOpenDocument,
                context = context,
            )
        }
    }
}

// Extraído de ConversionSuccess (detekt: LongMethod) -- la columna de 4
// botones (Ver documento/Guardar/Compartir/Convertir otro) es una unidad
// visual propia, sin lógica compartida con el resto de la card.
// Rediseño 2026-09-21: el ícono de éxito aparece con un rebote suave en vez de
// estar ya dibujado; refuerza que la conversión terminó sin añadir espera.
@Composable
private fun SuccessBadge() {
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    Box(
        modifier =
            Modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }.background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.extraLarge,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
        )
    }
}

@Composable
private fun ConversionSuccessButtons(
    result: ConversionResult.Success,
    savedToDownloads: Boolean,
    isSaving: Boolean,
    shareLabel: String,
    onConvertAnother: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onOpenDocument: () -> Unit,
    context: Context,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Pedido explícito del usuario 2026-09-12 (feedback de
        // testers): antes de esto, tras convertir solo se podía
        // guardar o compartir -- no había forma de ver el documento
        // recién creado sin salir a buscarlo manualmente. Es la
        // acción principal (botón lleno), Guardar pasa a contorno.
        Button(
            onClick = onOpenDocument,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            shape = MaterialTheme.shapes.medium,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Visibility,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.converter_view_document),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        if (!savedToDownloads) {
            OutlinedButton(
                onClick = onSaveToDownloads,
                enabled = !isSaving,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.converter_save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        OutlinedButton(
            onClick = {
                // Hallazgo real #45: antes solo se compartía outputFile --
                // si había extraFiles (PDF→Imagen con varias páginas), el
                // resto quedaba sin ninguna forma de compartirse.
                val allFiles = filesToShare(result)
                if (shouldShareMultiple(allFiles)) {
                    shareFiles(context, allFiles, shareLabel)
                } else {
                    shareFile(context, result.outputFile, shareLabel)
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = shareLabel,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        ResultShareSaveButtons(
            items = filesToShare(result).filter { it.exists() }.mapNotNull { ResultItem.fromFileOrNull(context, it) },
            showShare = false,
        )

        TextButton(
            onClick = onConvertAnother,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.converter_convert_another),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// ── Ícono/color por extensión real del archivo de salida ──────────────────
// ConversionSuccess se reutiliza para las 17 conversiones (no solo
// PDF/imagen) -- antes el ícono, el MIME type al compartir y el texto de
// los botones asumían PDF/imagen a propósito fijo, mostrando el ícono y
// el MIME equivocados para el resto (Excel→CSV, Word→HTML, PPT→Texto...).
internal fun formatIconForExtension(extension: String): Pair<ImageVector, Color> =
    when (outputFileKindForExtension(extension)) {
        OutputFileKind.PDF -> Icons.Rounded.PictureAsPdf to ColorPdf
        OutputFileKind.IMAGE -> Icons.Rounded.Image to ColorImage
        OutputFileKind.WORD -> Icons.Rounded.Description to ColorWord
        OutputFileKind.EXCEL -> Icons.Rounded.TableChart to ColorExcel
        OutputFileKind.POWERPOINT -> Icons.Rounded.Slideshow to ColorPowerPoint
        OutputFileKind.TEXT -> Icons.Rounded.TextSnippet to ColorText
        OutputFileKind.HTML -> Icons.Rounded.Code to ColorOcr
        OutputFileKind.OTHER -> Icons.Rounded.InsertDriveFile to ColorText
    }

// ── Fix Sentinel: manejo de errores en FileProvider ───
// Antes: si el archivo no existía o FileProvider fallaba
// la app crasheaba sin mensaje al usuario
// Ahora: captura la excepción y loguea con Timber
internal fun shareFile(
    context: Context,
    file: File,
    shareLabel: String,
) {
    try {
        // ── Verificar que el archivo existe antes de compartir
        if (!file.exists()) {
            Timber.e("shareFile: archivo no encontrado")
            return
        }

        val uri =
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )

        val mimeType =
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"

        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                // ── Permisos explícitos para el receptor ──
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }

        context.startActivity(Intent.createChooser(intent, shareLabel))
        Timber.d("shareFile: compartiendo ${file.name}")
    } catch (e: IllegalArgumentException) {
        // FileProvider no encontró el archivo en las rutas configuradas
        // Solo el tipo: el mensaje de FileProvider incluye la ruta real del archivo
        // y CrashlyticsTree reenvía todo >= WARN a Firebase.
        Timber.e("shareFile: archivo fuera de rutas FileProvider: ${e.javaClass.simpleName}")
    } catch (e: Exception) {
        Timber.e("shareFile: error inesperado: ${e.javaClass.simpleName}")
    }
}

// Hallazgo real de la revisión general 2026-09-16 (#45): variante de
// shareFile() para compartir outputFile + extraFiles juntos (PDF→Imagen
// con varias páginas) en un solo Intent, en vez de perder el resto de las
// páginas generadas.
internal fun shareFiles(
    context: Context,
    files: List<File>,
    shareLabel: String,
) {
    try {
        val existing = existingFilesOnly(files)
        if (existing.isEmpty()) {
            Timber.e("shareFiles: ningún archivo encontrado de ${files.size}")
            return
        }

        val uris =
            existing.map { file ->
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }
        val mimeType =
            MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(existing.first().extension.lowercase()) ?: "*/*"

        val intent =
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        context.startActivity(Intent.createChooser(intent, shareLabel))
        Timber.d("shareFiles: compartiendo ${existing.size} archivos")
    } catch (e: IllegalArgumentException) {
        Timber.e("shareFiles: archivo fuera de rutas FileProvider: ${e.javaClass.simpleName}")
    } catch (e: Exception) {
        Timber.e("shareFiles: error inesperado: ${e.javaClass.simpleName}")
    }
}
