package com.docsmart.features.imagetools.presentation

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.docsmart.R
import com.docsmart.core.ui.components.ResultShareSaveButtons
import com.docsmart.core.ui.components.preview.BeforeAfterPreview
import com.docsmart.core.util.ResultItem
import com.docsmart.features.imagetools.domain.AdjustOptions
import com.docsmart.features.imagetools.domain.ImageMath
import com.docsmart.features.imagetools.domain.Orientation
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.UtilityCard
import com.docsmart.features.utilities.presentation.UtilityScaffold

private val PREVIEW_HEIGHT = 240.dp

private fun ImageTool.titleRes() =
    when (this) {
        ImageTool.COMPRESS -> R.string.img_compress
        ImageTool.RESIZE -> R.string.img_resize
        ImageTool.ROTATE -> R.string.img_rotate
        ImageTool.ADJUST -> R.string.img_adjust
        ImageTool.REMOVE_BG -> R.string.img_remove_bg
        ImageTool.ID_PHOTO -> R.string.img_id_photo
    }

private fun ImageTool.descriptionRes() =
    when (this) {
        ImageTool.COMPRESS -> R.string.img_compress_desc
        ImageTool.RESIZE -> R.string.img_resize_desc
        ImageTool.ROTATE -> R.string.img_rotate_desc
        ImageTool.ADJUST -> R.string.img_adjust_desc
        ImageTool.REMOVE_BG -> R.string.img_remove_bg_desc
        ImageTool.ID_PHOTO -> R.string.img_id_photo_desc
    }

@Composable
fun ImageToolScreen(
    tool: ImageTool,
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    viewModel: ImageToolViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), viewModel::onImagesPicked)

    UtilityScaffold(
        title = stringResource(tool.titleRes()),
        subtitle = stringResource(tool.descriptionRes()),
        onBack = onBack,
        onHome = onHome,
    ) {
        PickCard(state, onPick = { picker.launch(arrayOf("image/*")) })
        if (state.files.isNotEmpty()) {
            SourceAndResultPreview(tool, state)
            ToolOptions(tool, state, viewModel)
            RunCard(tool, state, viewModel)
        }
    }
}

/**
 * La imagen elegida («Antes») y, al terminar, el resultado («Después»), como en la web. Girar y Ajustar ya
 * muestran su propia vista en vivo: ahí el antes/después aparece solo cuando hay resultado.
 */
@Composable
private fun SourceAndResultPreview(
    tool: ImageTool,
    state: ImageToolUiState,
) {
    val result = state.results.firstNotNullOfOrNull { row -> row.file?.takeIf { it.exists() } }
    val hasLivePreview = tool == ImageTool.ROTATE || tool == ImageTool.ADJUST
    if (hasLivePreview && result == null) return
    UtilityCard {
        BeforeAfterPreview(
            before = state.files.singleOrNull()?.uri,
            beforeMany = state.files.map { it.uri },
            after = result?.let { Uri.fromFile(it) },
            afterMany = state.results.mapNotNull { row -> row.file?.takeIf { it.exists() }?.let { Uri.fromFile(it) } },
            title = stringResource(R.string.bap_title_image),
        )
    }
}

@Composable
private fun PickCard(
    state: ImageToolUiState,
    onPick: () -> Unit,
) {
    UtilityCard {
        Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = stringResource(R.string.img_pick), modifier = Modifier.padding(start = 8.dp))
        }
        if (state.files.isNotEmpty()) {
            Text(
                text = stringResource(R.string.img_count, state.files.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.originalSize?.let {
                Text(
                    text = stringResource(R.string.img_original_size, it.first, it.second),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.truncated) {
            Text(
                text = stringResource(R.string.img_truncated, ImageToolViewModel.MAX_FILES),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ToolOptions(
    tool: ImageTool,
    state: ImageToolUiState,
    viewModel: ImageToolViewModel,
) {
    if (tool == ImageTool.ROTATE || tool == ImageTool.ADJUST) {
        PreviewCard(state, tool)
    }
    when (tool) {
        ImageTool.COMPRESS ->
            CompressOptions(state.quality, state.format, viewModel::setQuality, viewModel::setFormat)
        ImageTool.RESIZE ->
            ResizeOptionsCard(
                options = state.resize,
                format = state.format,
                finalSize = state.originalSize?.let { ImageMath.resizedSize(it.first, it.second, state.resize) },
                onOptions = viewModel::setResize,
                onFormat = viewModel::setFormat,
            )
        ImageTool.ROTATE -> RotateOptions(state.format, viewModel::turn, viewModel::setFormat)
        ImageTool.ADJUST ->
            AdjustOptionsCard(
                options = state.adjust,
                format = state.format,
                onOptions = viewModel::setAdjust,
                onReset = viewModel::resetAdjust,
                onFormat = viewModel::setFormat,
            )
        ImageTool.REMOVE_BG ->
            BackgroundOptions(state.background, state.format, viewModel::setBackground, viewModel::setFormat)
        ImageTool.ID_PHOTO -> IdPhotoOptionsCard(state.idPhoto, viewModel::setIdPhoto)
    }
}

/** Vista previa en vivo: el giro y el color se ven al instante sin procesar la imagen real. */
@Composable
private fun PreviewCard(
    state: ImageToolUiState,
    tool: ImageTool,
) {
    val bitmap = state.preview ?: return
    UtilityCard {
        Box(Modifier.fillMaxWidth().height(PREVIEW_HEIGHT), contentAlignment = Alignment.Center) {
            val orientation = if (tool == ImageTool.ROTATE) state.orientation else Orientation()
            val filter = if (tool == ImageTool.ADJUST) adjustFilter(state.adjust) else null
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = filter,
                modifier =
                    Modifier
                        .size(PREVIEW_HEIGHT)
                        .graphicsLayer {
                            scaleX = if (orientation.flipped) -1f else 1f
                            rotationZ = orientation.rotationDegrees
                        },
            )
        }
    }
}

private fun adjustFilter(options: AdjustOptions): ColorFilter? =
    if (options.isIdentity) null else ColorFilter.colorMatrix(ColorMatrix(ImageMath.colorMatrix(options)))

@Composable
private fun RunCard(
    tool: ImageTool,
    state: ImageToolUiState,
    viewModel: ImageToolViewModel,
) {
    UtilityCard {
        Text(
            text = stringResource(R.string.img_exif_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.working) {
            LinearProgressIndicator(
                progress = { state.done.toFloat() / state.files.size },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = stringResource(R.string.img_working, state.done + 1, state.files.size),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.img_cancel)) }
            }
        } else {
            Button(onClick = { viewModel.run(tool) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = stringResource(R.string.util_save_downloads), modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (state.results.isNotEmpty()) ResultsList(state)
        TextButton(onClick = viewModel::clear, enabled = !state.working) { Text(stringResource(R.string.util_clear)) }
    }
}

@Composable
private fun ResultsList(state: ImageToolUiState) {
    val context = LocalContext.current
    val saved = state.results.count { it.errorRes == null }
    SectionTitle(R.string.img_results)
    Text(
        text = stringResource(R.string.img_saved_summary, saved, state.files.size),
        style = MaterialTheme.typography.bodyMedium,
    )
    state.results.forEach { row ->
        Text(text = row.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val detail =
            row.errorRes?.let { stringResource(it) }
                ?: "${sizeText(context, row.sizeBefore)} → ${sizeText(context, row.sizeAfter)}"
        val color =
            if (row.errorRes == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        Text(text = detail, style = MaterialTheme.typography.bodySmall, color = color)
    }
    val items =
        state.results.mapNotNull { row ->
            row.file?.takeIf { it.exists() }?.let { ResultItem.fromFileOrNull(context, it, row.name) }
        }
    ResultShareSaveButtons(items = items)
}

private fun sizeText(
    context: android.content.Context,
    bytes: Long,
): String = if (bytes < 0) "?" else Formatter.formatShortFileSize(context, bytes)
