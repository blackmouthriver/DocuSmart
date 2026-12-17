package com.docsmart.features.archives.presentation

import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.docsmart.features.archives.data.ExtractResult
import com.docsmart.features.archives.domain.ZipLevel
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.UtilityCard
import com.docsmart.features.utilities.presentation.UtilityScaffold

@Composable
fun ArchiveScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    viewModel: ArchiveViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    UtilityScaffold(
        title = stringResource(R.string.arc_title),
        subtitle = stringResource(R.string.arc_desc),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.mode == ArchiveMode.COMPRESS,
                    onClick = { viewModel.setMode(ArchiveMode.COMPRESS) },
                    label = { Text(stringResource(R.string.arc_mode_compress)) },
                )
                FilterChip(
                    selected = state.mode == ArchiveMode.EXTRACT,
                    onClick = { viewModel.setMode(ArchiveMode.EXTRACT) },
                    label = { Text(stringResource(R.string.arc_mode_extract)) },
                )
            }
        }
        if (state.mode == ArchiveMode.COMPRESS) CompressCards(state, viewModel) else ExtractCards(state, viewModel)
    }
}

@Composable
private fun CompressCards(
    state: ArchiveUiState,
    viewModel: ArchiveViewModel,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), viewModel::onFilesPicked)
    UtilityCard {
        Button(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = stringResource(R.string.arc_pick_files), modifier = Modifier.padding(start = 8.dp))
        }
        if (state.truncated) {
            Text(
                text = stringResource(R.string.arc_truncated, state.files.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (state.files.isEmpty()) return
    val context = LocalContext.current
    UtilityCard {
        // Los archivos elegidos y, al crear el ZIP, el comprimido, como en la web.
        BeforeAfterPreview(
            before = state.files.singleOrNull()?.uri,
            beforeMany = state.files.map { it.uri },
            after = state.shareFile?.takeIf { it.exists() }?.let { Uri.fromFile(it) },
        )
        SectionTitle(R.string.arc_files)
        state.files.take(MAX_LISTED).forEach { file ->
            val size = if (file.size >= 0) " · " + Formatter.formatShortFileSize(context, file.size) else ""
            Text(text = file.name + size, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (state.files.size > MAX_LISTED) {
            Text(
                text = stringResource(R.string.arc_more, state.files.size - MAX_LISTED),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = state.zipName,
            onValueChange = viewModel::setZipName,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.arc_zip_name)) },
            singleLine = true,
        )
        SectionTitle(R.string.arc_level)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ZipLevel.FAST to R.string.arc_level_fast,
                ZipLevel.NORMAL to R.string.arc_level_normal,
                ZipLevel.MAX to R.string.arc_level_max,
            ).forEach { (level, label) ->
                FilterChip(
                    selected = state.level == level,
                    onClick = { viewModel.setLevel(level) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
        Button(onClick = viewModel::createZip, enabled = !state.working, modifier = Modifier.fillMaxWidth()) {
            if (state.working) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(text = stringResource(R.string.arc_creating), modifier = Modifier.padding(start = 8.dp))
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = stringResource(R.string.arc_create_zip), modifier = Modifier.padding(start = 8.dp))
            }
        }
        state.shareFile?.takeIf { it.exists() }?.let { file ->
            ResultShareSaveButtons(items = listOfNotNull(ResultItem.fromFileOrNull(LocalContext.current, file)))
        }
        TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.util_clear)) }
    }
}

@Composable
private fun ExtractCards(
    state: ArchiveUiState,
    viewModel: ArchiveViewModel,
) {
    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree(), viewModel::extractTo)
    val archivePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            viewModel.onArchivePicked(uri)
            if (uri != null) folderPicker.launch(null)
        }
    UtilityCard {
        Button(
            onClick = { archivePicker.launch(arrayOf("*/*")) },
            enabled = !state.working,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = stringResource(R.string.arc_pick_archive), modifier = Modifier.padding(start = 8.dp))
        }
        Text(
            text = stringResource(R.string.arc_extract_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val archive = state.archive
    if (archive != null && !state.working) {
        UtilityCard {
            Text(text = archive.name, fontWeight = FontWeight.SemiBold)
            Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.arc_choose_folder))
            }
        }
    }
    if (state.working) {
        UtilityCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(text = stringResource(R.string.arc_extracting, state.extracted), modifier = Modifier.weight(1f))
                OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.img_cancel)) }
            }
        }
    }
    state.result?.let { ExtractResultCard(it, viewModel) }
}

@Composable
private fun ExtractResultCard(
    result: ExtractResult,
    viewModel: ArchiveViewModel,
) {
    val isError = result !is ExtractResult.Done
    val text =
        when (result) {
            is ExtractResult.Done -> stringResource(R.string.arc_done, result.files, result.folder)
            ExtractResult.Unreadable -> stringResource(R.string.arc_error_read)
            ExtractResult.Unsupported -> stringResource(R.string.arc_error_unsupported)
            ExtractResult.Protected -> stringResource(R.string.arc_error_protected)
            ExtractResult.UnsafePath -> stringResource(R.string.arc_error_unsafe)
            is ExtractResult.TooBig ->
                stringResource(R.string.arc_error_too_big, result.maxMegabytes / MB_PER_GB, result.maxFiles)
            ExtractResult.WriteFailed -> stringResource(R.string.arc_error_write)
        }
    UtilityCard {
        Text(text = text, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.util_clear)) }
    }
}

private const val MAX_LISTED = 8
private const val MB_PER_GB = 1024L
