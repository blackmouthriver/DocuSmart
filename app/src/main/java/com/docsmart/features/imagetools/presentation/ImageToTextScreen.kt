package com.docsmart.features.imagetools.presentation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.docsmart.R
import com.docsmart.core.rating.ToolSuccessRatingPrompt
import com.docsmart.core.ui.components.CreateQrButton
import com.docsmart.core.ui.components.preview.BeforeAfterPreview
import com.docsmart.features.imagetools.domain.OcrScript
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.SwitchRow
import com.docsmart.features.utilities.presentation.UtilityCard
import com.docsmart.features.utilities.presentation.UtilityScaffold
import com.docsmart.features.utilities.presentation.copyText
import com.docsmart.features.utilities.presentation.shareText

@Composable
fun ImageToTextScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    viewModel: ImageToTextViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), viewModel::onImagesPicked)

    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    UtilityScaffold(
        title = stringResource(R.string.ocr_title),
        subtitle = stringResource(R.string.ocr_desc),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityCard {
            SectionTitle(R.string.ocr_script_title)
            ScriptChips(state.script, viewModel::setScript)
            Button(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(text = stringResource(R.string.img_pick), modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                text = stringResource(R.string.ocr_latin_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.truncated) {
                Text(
                    text = stringResource(R.string.img_truncated, state.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (state.sources.isNotEmpty()) {
            UtilityCard {
                BeforeAfterPreview(
                    before = state.sources.singleOrNull(),
                    beforeMany = state.sources,
                    after = null,
                    showPlaceholder = false,
                    title = stringResource(R.string.bap_title_image),
                )
            }
        }
        if (state.working) ProgressCard(state, viewModel)
        if (state.modelUnavailable) {
            UtilityCard {
                Text(stringResource(R.string.ocr_model_unavailable), color = MaterialTheme.colorScheme.error)
            }
        } else if (state.total > 0 && !state.working) {
            ResultCard(state, viewModel)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun ScriptChips(
    selected: OcrScript,
    onSelect: (OcrScript) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OcrScript.entries.forEach { script ->
            FilterChip(
                selected = script == selected,
                onClick = { onSelect(script) },
                label = { Text(stringResource(scriptLabel(script))) },
            )
        }
    }
}

private fun scriptLabel(script: OcrScript): Int =
    when (script) {
        OcrScript.LATIN -> R.string.ocr_script_latin
        OcrScript.CHINESE -> R.string.ocr_script_chinese
        OcrScript.JAPANESE -> R.string.ocr_script_japanese
        OcrScript.KOREAN -> R.string.ocr_script_korean
        OcrScript.DEVANAGARI -> R.string.ocr_script_devanagari
    }

@Composable
private fun ProgressCard(
    state: ImageToTextUiState,
    viewModel: ImageToTextViewModel,
) {
    UtilityCard {
        LinearProgressIndicator(progress = { state.done.toFloat() / state.total }, modifier = Modifier.fillMaxWidth())
        if (state.script.needsModuleInstall && state.done == 0) {
            Text(
                text = stringResource(R.string.ocr_preparing_model),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.ocr_working, minOf(state.done + 1, state.total), state.total),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.img_cancel)) }
        }
    }
}

@Composable
private fun ResultCard(
    state: ImageToTextUiState,
    viewModel: ImageToTextViewModel,
) {
    val text = state.text
    UtilityCard {
        if (state.finishedWithoutText) {
            Text(stringResource(R.string.ocr_none), color = MaterialTheme.colorScheme.error)
        } else {
            SectionTitle(R.string.ocr_result)
            SwitchRow(R.string.ocr_join_lines, state.joinLines, viewModel::setJoinLines)
            SelectionContainer {
                Text(text = text, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
            }
            ResultActions(text, viewModel)
        }
        if (state.unreadable > 0 && !state.finishedWithoutText) {
            Text(
                text = stringResource(R.string.ocr_failed, state.unreadable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.util_clear)) }
    }
}

@Composable
private fun ResultActions(
    text: String,
    viewModel: ImageToTextViewModel,
) {
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.util_share)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { copyText(context, text) }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = stringResource(R.string.util_copy), modifier = Modifier.padding(start = 6.dp))
        }
        OutlinedButton(onClick = { shareText(context, text, shareTitle) }) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = stringResource(R.string.util_share), modifier = Modifier.padding(start = 6.dp))
        }
    }
    ToolSuccessRatingPrompt()
    CreateQrButton(text = text, modifier = Modifier.fillMaxWidth())
    OutlinedButton(onClick = viewModel::saveTxt, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = stringResource(R.string.ocr_save_txt), modifier = Modifier.padding(start = 8.dp))
    }
}
