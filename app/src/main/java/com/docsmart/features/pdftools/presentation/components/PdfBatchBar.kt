package com.docsmart.features.pdftools.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R

/** Lote: elegir varios PDF para aplicar la misma herramienta a todos; cada uno sale como archivo aparte. */
@Composable
internal fun PdfBatchBar(
    count: Int,
    truncated: Boolean,
    limit: Int,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.pdf_batch_pick, limit))
        }
        if (count > 1) {
            Text(
                text = stringResource(R.string.pdf_batch_count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (truncated) {
            Text(
                text = stringResource(R.string.pdf_batch_limit, limit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
