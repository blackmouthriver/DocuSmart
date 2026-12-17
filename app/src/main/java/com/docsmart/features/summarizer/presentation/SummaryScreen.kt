package com.docsmart.features.summarizer.presentation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.docsmart.features.summarizer.domain.SummaryLength
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.UtilityCard
import com.docsmart.features.utilities.presentation.UtilityScaffold
import com.docsmart.features.utilities.presentation.copyText
import com.docsmart.features.utilities.presentation.shareText

@Composable
fun SummaryScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    viewModel: SummaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), viewModel::onDocumentPicked)

    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    UtilityScaffold(
        title = stringResource(R.string.sum_title),
        subtitle = stringResource(R.string.sum_desc),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityCard {
            Button(
                onClick = { picker.launch(arrayOf("application/pdf", "text/plain")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(text = stringResource(R.string.sum_pick), modifier = Modifier.padding(start = 8.dp))
            }
            state.errorRes?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
        state.source?.let { source ->
            UtilityCard { BeforeAfterPreview(before = source, after = null, showPlaceholder = false) }
        }
        if (state.working) ProgressCard(state, viewModel)
        if (state.summary != null && !state.working) ResultCard(state, viewModel)
    }
}

@Composable
private fun ProgressCard(
    state: SummaryUiState,
    viewModel: SummaryViewModel,
) {
    UtilityCard {
        if (state.total > 0) {
            LinearProgressIndicator(
                progress = { state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            val label = if (state.ocr) R.string.sum_working_ocr else R.string.sum_working
            Text(
                text = stringResource(label, minOf(state.done + 1, maxOf(state.total, 1)), maxOf(state.total, 1)),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = viewModel::cancel) { Text(stringResource(R.string.img_cancel)) }
        }
    }
}

@Composable
private fun ResultCard(
    state: SummaryUiState,
    viewModel: SummaryViewModel,
) {
    val summary = state.summary ?: return
    UtilityCard {
        if (state.fileName.isNotEmpty()) Text(text = state.fileName, style = MaterialTheme.typography.labelLarge)
        SectionTitle(R.string.sum_length)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                SummaryLength.SHORT to R.string.sum_short,
                SummaryLength.MEDIUM to R.string.sum_medium,
                SummaryLength.LONG to R.string.sum_long,
            ).forEach { (length, label) ->
                FilterChip(
                    selected = state.length == length,
                    onClick = { viewModel.setLength(length) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
        SectionTitle(R.string.sum_format)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.bullets,
                onClick = { viewModel.setBullets(true) },
                label = { Text(stringResource(R.string.sum_bullets)) },
            )
            FilterChip(
                selected = !state.bullets,
                onClick = { viewModel.setBullets(false) },
                label = { Text(stringResource(R.string.sum_paragraphs)) },
            )
        }
        Text(
            text = stringResource(R.string.sum_stats, summary.sentences.size, summary.total),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.scanned) {
            Text(
                text = stringResource(R.string.sum_scanned_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SelectionContainer { Text(text = state.text, modifier = Modifier.fillMaxWidth()) }
        if (summary.keywords.isNotEmpty()) {
            Text(
                text = stringResource(R.string.sum_keywords, summary.keywords.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ResultActions(state.text, viewModel)
        TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.util_clear)) }
    }
}

@Composable
private fun ResultActions(
    text: String,
    viewModel: SummaryViewModel,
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
        Text(text = stringResource(R.string.sum_save_txt), modifier = Modifier.padding(start = 8.dp))
    }
}
