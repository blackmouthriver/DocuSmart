package com.docsmart.features.videotools.presentation

import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.docsmart.R
import com.docsmart.core.ui.components.ResultShareSaveButtons
import com.docsmart.core.ui.components.preview.BeforeAfterPreview
import com.docsmart.core.util.ResultItem
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.UtilityCard
import com.docsmart.features.utilities.presentation.UtilityScaffold
import com.docsmart.features.videotools.domain.VideoTransform

@StringRes
private fun labelOf(transform: VideoTransform): Int =
    when (transform) {
        VideoTransform.ROTATE_RIGHT -> R.string.vid_rotate_right
        VideoTransform.ROTATE_LEFT -> R.string.vid_rotate_left
        VideoTransform.ROTATE_180 -> R.string.vid_rotate_180
        VideoTransform.FLIP_HORIZONTAL -> R.string.vid_flip_horizontal
        VideoTransform.FLIP_VERTICAL -> R.string.vid_flip_vertical
    }

@Composable
fun VideoRotateScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    viewModel: VideoRotateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), viewModel::onVideoPicked)

    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    UtilityScaffold(
        title = stringResource(R.string.vid_title),
        subtitle = stringResource(R.string.vid_desc),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityCard {
            Button(
                onClick = { picker.launch(arrayOf("video/*")) },
                enabled = !state.working,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(text = stringResource(R.string.vid_pick), modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                text = stringResource(R.string.vid_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val video = state.video ?: return@UtilityScaffold
        UtilityCard {
            // El video elegido y, al terminar, el resultado: un cuadro de cada uno, como en la web.
            BeforeAfterPreview(
                before = video.uri,
                after = state.shareFile?.takeIf { it.exists() }?.let { Uri.fromFile(it) },
            )
        }
        UtilityCard {
            val size = if (video.size >= 0) " · " + Formatter.formatShortFileSize(context, video.size) else ""
            Text(text = video.name + size, fontWeight = FontWeight.SemiBold)
            SectionTitle(R.string.vid_transform)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoTransform.entries.forEach { transform ->
                    FilterChip(
                        selected = state.transform == transform,
                        onClick = { viewModel.setTransform(transform) },
                        enabled = !state.working,
                        label = { Text(stringResource(labelOf(transform))) },
                    )
                }
            }
            if (state.working) {
                LinearProgressIndicator(progress = { state.progress / PERCENT }, modifier = Modifier.fillMaxWidth())
                Text(text = stringResource(R.string.vid_working, state.progress))
                OutlinedButton(onClick = viewModel::cancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.img_cancel))
                }
            } else {
                Button(onClick = viewModel::apply, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text = stringResource(R.string.vid_apply), modifier = Modifier.padding(start = 8.dp))
                }
                state.shareFile?.takeIf { it.exists() }?.let { file ->
                    ResultShareSaveButtons(items = listOfNotNull(ResultItem.fromFileOrNull(LocalContext.current, file)))
                }
                TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.util_clear)) }
            }
        }
    }
}

private const val PERCENT = 100f
