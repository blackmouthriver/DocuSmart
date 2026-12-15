package com.docsmart.features.imagetools.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.features.imagetools.domain.BackgroundFill
import com.docsmart.features.imagetools.domain.IdLayout
import com.docsmart.features.imagetools.domain.IdPhotoMath
import com.docsmart.features.imagetools.domain.IdPhotoOptions
import com.docsmart.features.imagetools.domain.IdPreset
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.UtilityCard

private val ID_BACKGROUNDS =
    listOf(
        null to R.string.img_format_original,
        BackgroundFill.WHITE to R.string.img_bg_white,
        BackgroundFill.LIGHT_BLUE to R.string.img_bg_blue,
        BackgroundFill.LIGHT_GRAY to R.string.img_bg_gray,
    )

@Composable
internal fun IdPhotoOptionsCard(
    options: IdPhotoOptions,
    onOptions: (IdPhotoOptions) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    UtilityCard {
        SectionTitle(R.string.img_id_size)
        ChipRow {
            IdPreset.entries.forEach { preset ->
                FilterChip(
                    selected = !options.custom && options.preset == preset,
                    onClick = { onOptions(options.copy(preset = preset, custom = false)) },
                    label = { Text("${IdPhotoMath.formatMm(preset.size, locale)} mm") },
                )
            }
            FilterChip(
                selected = options.custom,
                onClick = { onOptions(options.copy(custom = true)) },
                label = { Text(stringResource(R.string.img_id_custom)) },
            )
        }
        if (options.custom) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(R.string.img_id_width, options.customWidthMm, Modifier.weight(1f)) {
                    onOptions(options.copy(customWidthMm = it))
                }
                NumberField(R.string.img_id_height, options.customHeightMm, Modifier.weight(1f)) {
                    onOptions(options.copy(customHeightMm = it))
                }
            }
        }
        SectionTitle(R.string.img_bg_title)
        ChipRow {
            ID_BACKGROUNDS.forEach { (fill, labelRes) ->
                FilterChip(
                    selected = options.background == fill,
                    onClick = { onOptions(options.copy(background = fill)) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
        ChipRow {
            listOf(
                IdLayout.SINGLE to R.string.img_id_layout_single,
                IdLayout.SHEET to R.string.img_id_layout_sheet,
            ).forEach { (layout, labelRes) ->
                FilterChip(
                    selected = options.layout == layout,
                    onClick = { onOptions(options.copy(layout = layout)) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
        Text(
            text = stringResource(R.string.img_id_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}
