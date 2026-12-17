package com.docsmart.core.ui.components.preview

import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docsmart.R

private const val MAX_TILES = 4
private const val TILE_COLUMNS = 2
private const val TILE_ASPECT = 0.75f

/** Varios archivos de origen (los PDF de Unir, las fotos de Imágenes a PDF) como miniaturas, en la columna «Antes». */
@Composable
internal fun FileTilesPane(
    label: String,
    uris: List<Uri>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val total by produceState(0L, uris) {
        value = uris.sumOf { describePreview(context, it).sizeBytes.coerceAtLeast(0) }
    }
    val count =
        if (uris.size == 1) {
            stringResource(R.string.bap_file_one)
        } else {
            stringResource(R.string.bap_files, uris.size)
        }
    val meta = count + " · " + Formatter.formatShortFileSize(context, total)
    PaneFrame(label = label, meta = meta, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            uris.take(MAX_TILES).chunked(TILE_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { uri -> FileThumb(uri = uri, modifier = Modifier.weight(1f).aspectRatio(TILE_ASPECT)) }
                    if (row.size < TILE_COLUMNS) Box(modifier = Modifier.weight(1f))
                }
            }
            if (uris.size > MAX_TILES) {
                Text(
                    text = "+" + (uris.size - MAX_TILES),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}
