package com.docsmart.features.pdftools.presentation.components

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.core.ui.components.FilePickButton
import com.docsmart.core.ui.components.PdfFirstPageThumb
import com.docsmart.core.ui.components.preview.PreviewInfo
import com.docsmart.core.ui.components.preview.describePreview
import com.docsmart.core.ui.theme.accentBorder
import com.docsmart.core.ui.theme.accentShadow

@Composable
fun MergePdfScreen(
    selectedPdfs: List<Uri>,
    isProcessing: Boolean,
    fileName: String,
    onFileNameChange: (String) -> Unit,
    onSelectPdfs: () -> Unit,
    onRemovePdf: (Uri) -> Unit,
    onExecute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.pdf_merge),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.pdf_merge_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ── Zona de selección ─────────────────────────
        MergePdfSelectZone(selectedPdfs.isEmpty(), onSelectPdfs)

        // ── Lista de PDFs seleccionados ───────────────
        if (selectedPdfs.isNotEmpty()) {
            SelectedPdfsList(selectedPdfs, onRemovePdf)

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.pdf_merge_order_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutputFileNameField(
                fileName = fileName,
                onFileNameChange = onFileNameChange,
            )
        }

        // ── Progreso o botón ──────────────────────────
        val count = selectedPdfs.size
        PdfProcessingFooter(
            isProcessing = isProcessing,
            enabled = canExecuteMerge(count),
            progressText = stringResource(R.string.pdf_merge_progress, count),
            buttonLabel =
                if (!canExecuteMerge(count)) {
                    stringResource(R.string.pdf_merge_select_at_least_2)
                } else {
                    stringResource(R.string.pdf_merge_execute, count)
                },
            buttonIcon = Icons.Rounded.MergeType,
            onExecute = onExecute,
        )
    }
}

@Composable
private fun MergePdfSelectZone(
    isEmpty: Boolean,
    onSelectPdfs: () -> Unit,
) {
    FilePickButton(
        label = stringResource(if (isEmpty) R.string.pdf_merge_select_prompt else R.string.pdf_merge_add_more),
        onClick = onSelectPdfs,
        icon = if (isEmpty) Icons.Rounded.FolderOpen else Icons.Rounded.Add,
    )
}

@Composable
private fun SelectedPdfsList(
    selectedPdfs: List<Uri>,
    onRemovePdf: (Uri) -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Box(
        modifier =
            Modifier
                .accentShadow(shape = shape, elevation = 2.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .accentBorder(shape = shape),
    ) {
        Column {
            selectedPdfs.forEachIndexed { index, uri ->
                SelectedPdfRow(index, uri, onRemovePdf)
                if (index < selectedPdfs.size - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedPdfRow(
    index: Int,
    uri: Uri,
    onRemovePdf: (Uri) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(32.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        // Miniatura de la primera página (como las de la web) en vez de un ícono genérico.
        PdfFirstPageThumb(uri = uri, width = MERGE_THUMB_WIDTH, height = MERGE_THUMB_HEIGHT)
        val context = LocalContext.current
        val info by produceState<PreviewInfo?>(null, uri) { value = describePreview(context, uri) }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                // El nombre real del archivo; el último tramo de un content:// es solo un identificador (msf:123).
                text = info?.name ?: stringResource(R.string.pdf_merge_file_fallback, index + 1),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            info?.sizeBytes?.takeIf { it >= 0 }?.let { bytes ->
                Text(
                    text = Formatter.formatShortFileSize(context, bytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // Subido de 32dp a 48dp (auditoría de testers 2026-09-12, "botones pequeños").
        IconButton(
            onClick = { onRemovePdf(uri) },
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.pdf_merge_remove_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val MERGE_THUMB_WIDTH = 44.dp
private val MERGE_THUMB_HEIGHT = 58.dp
