package com.docsmart.features.pdftools.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.features.pdftools.presentation.PdfTool

/** «¿Y ahora?»: herramientas que reciben el resultado tal cual, sin volver a elegir el archivo. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun PdfNextSteps(
    suggestions: List<PdfTool>,
    onSelect: (PdfTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.pdf_next_steps_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { tool ->
                AssistChip(onClick = { onSelect(tool) }, label = { Text(stringResource(nextStepTitle(tool))) })
            }
        }
    }
}

private val TITLES: Map<PdfTool, Int> =
    mapOf(
        PdfTool.MERGE to R.string.pdf_merge,
        PdfTool.SPLIT to R.string.pdf_split,
        PdfTool.COMPRESS to R.string.pdf_compress,
        PdfTool.ROTATE to R.string.pdf_rotate,
        PdfTool.NUMBER_PAGES to R.string.pdf_number_pages,
        PdfTool.WATERMARK to R.string.pdf_watermark,
        PdfTool.REORDER_PAGES to R.string.pdf_reorder_pages,
        PdfTool.COMPARE to R.string.pdf_compare,
        PdfTool.REDACT to R.string.pdf_redact,
        PdfTool.CROP to R.string.pdf_crop,
        PdfTool.EDIT_TEXT to R.string.pdf_edit_text,
        PdfTool.SIGN to R.string.pdf_sign,
        PdfTool.FILL_FORM to R.string.pdf_fill_form,
        PdfTool.OCR to R.string.pdf_ocr,
        PdfTool.EXTRACT_IMAGES to R.string.pdf_extract_images,
    )

@StringRes
private fun nextStepTitle(tool: PdfTool): Int = TITLES[tool] ?: R.string.pdf_tools_title
