package com.docsmart.features.imagetools.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.features.imagetools.domain.AdjustOptions
import com.docsmart.features.imagetools.domain.BackgroundFill
import com.docsmart.features.imagetools.domain.ImageFormat
import com.docsmart.features.imagetools.domain.ImageMath
import com.docsmart.features.imagetools.domain.Orientation
import com.docsmart.features.imagetools.domain.ResizeMode
import com.docsmart.features.imagetools.domain.ResizeOptions
import com.docsmart.features.utilities.presentation.SectionTitle
import com.docsmart.features.utilities.presentation.SwitchRow
import com.docsmart.features.utilities.presentation.UtilityCard

private const val FIELD_MAX_CHARS = 5
private val FORMAT_LABELS = listOf(ImageFormat.JPEG to "JPG", ImageFormat.PNG to "PNG", ImageFormat.WEBP to "WebP")

@Composable
internal fun FormatChips(
    selected: ImageFormat?,
    onSelect: (ImageFormat?) -> Unit,
) {
    SectionTitle(R.string.img_format)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.img_format_original)) },
        )
        FORMAT_LABELS.forEach { (format, label) ->
            FilterChip(selected = selected == format, onClick = { onSelect(format) }, label = { Text(label) })
        }
    }
}

@Composable
internal fun CompressOptions(
    quality: Int,
    format: ImageFormat?,
    onQuality: (Int) -> Unit,
    onFormat: (ImageFormat?) -> Unit,
) {
    UtilityCard {
        Text(text = stringResource(R.string.img_quality, quality), style = MaterialTheme.typography.titleSmall)
        Slider(
            value = quality.toFloat(),
            onValueChange = { onQuality(it.toInt()) },
            valueRange = ImageMath.MIN_QUALITY.toFloat()..ImageMath.MAX_QUALITY.toFloat(),
        )
        Text(
            text = stringResource(R.string.img_quality_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FormatChips(format, onFormat)
    }
}

@Composable
internal fun ResizeOptionsCard(
    options: ResizeOptions,
    format: ImageFormat?,
    finalSize: Pair<Int, Int>?,
    onOptions: (ResizeOptions) -> Unit,
    onFormat: (ImageFormat?) -> Unit,
) {
    UtilityCard {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ResizeMode.PERCENT to R.string.img_mode_percent,
                ResizeMode.MAX_SIDE to R.string.img_mode_side,
                ResizeMode.EXACT to R.string.img_mode_exact,
            ).forEach { (mode, labelRes) ->
                FilterChip(
                    selected = options.mode == mode,
                    onClick = { onOptions(options.copy(mode = mode)) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
        when (options.mode) {
            ResizeMode.PERCENT -> PercentField(options, onOptions)
            ResizeMode.MAX_SIDE -> {
                NumberField(R.string.img_max_side, options.maxSide, Modifier.fillMaxWidth()) {
                    onOptions(options.copy(maxSide = it))
                }
            }
            ResizeMode.EXACT -> ExactFields(options, onOptions)
        }
        finalSize?.let {
            Text(
                text = stringResource(R.string.img_final_size, it.first, it.second),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FormatChips(format, onFormat)
    }
}

@Composable
private fun PercentField(
    options: ResizeOptions,
    onOptions: (ResizeOptions) -> Unit,
) {
    Text(text = stringResource(R.string.img_percent, options.percent), style = MaterialTheme.typography.titleSmall)
    Slider(
        value = options.percent.toFloat(),
        onValueChange = { onOptions(options.copy(percent = it.toInt())) },
        valueRange = ImageMath.MIN_PERCENT.toFloat()..ImageMath.MAX_PERCENT.toFloat(),
    )
}

@Composable
private fun ExactFields(
    options: ResizeOptions,
    onOptions: (ResizeOptions) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val half = Modifier.weight(1f)
        NumberField(R.string.img_width, options.width, half) { onOptions(options.copy(width = it)) }
        NumberField(R.string.img_height, options.height, half) { onOptions(options.copy(height = it)) }
    }
    SwitchRow(R.string.img_keep_ratio, options.keepRatio) { onOptions(options.copy(keepRatio = it)) }
}

@Composable
internal fun NumberField(
    labelRes: Int,
    value: Int,
    modifier: Modifier,
    onChange: (Int) -> Unit,
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { text ->
            val parsed = text.filter { it.isDigit() }.take(FIELD_MAX_CHARS).toIntOrNull() ?: 0
            onChange(parsed.coerceAtMost(ImageMath.MAX_SIDE))
        },
        modifier = modifier,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

private val BACKGROUND_LABELS =
    listOf(
        BackgroundFill.TRANSPARENT to R.string.img_bg_transparent,
        BackgroundFill.WHITE to R.string.img_bg_white,
        BackgroundFill.LIGHT_BLUE to R.string.img_bg_blue,
        BackgroundFill.LIGHT_GRAY to R.string.img_bg_gray,
    )

@Composable
internal fun BackgroundOptions(
    fill: BackgroundFill,
    format: ImageFormat?,
    onFill: (BackgroundFill) -> Unit,
    onFormat: (ImageFormat?) -> Unit,
) {
    UtilityCard {
        SectionTitle(R.string.img_bg_title)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BACKGROUND_LABELS.forEach { (option, labelRes) ->
                FilterChip(
                    selected = fill == option,
                    onClick = { onFill(option) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
        // Transparente solo cabe en PNG: el formato se elige únicamente con un fondo de color.
        if (!fill.isTransparent) FormatChips(format, onFormat)
        Text(
            text = stringResource(R.string.img_bg_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun RotateOptions(
    format: ImageFormat?,
    onTurn: ((Orientation) -> Orientation) -> Unit,
    onFormat: (ImageFormat?) -> Unit,
) {
    UtilityCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val half = Modifier.weight(1f)
            TurnButton(Icons.AutoMirrored.Rounded.RotateLeft, R.string.img_rotate_left, half) {
                onTurn { it.rotateLeft() }
            }
            TurnButton(Icons.AutoMirrored.Rounded.RotateRight, R.string.img_rotate_right, half) {
                onTurn { it.rotateRight() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val half = Modifier.weight(1f)
            TurnButton(Icons.Rounded.SwapHoriz, R.string.img_flip_h, half) { onTurn { it.flipHorizontal() } }
            TurnButton(Icons.Rounded.SwapVert, R.string.img_flip_v, half) { onTurn { it.flipVertical() } }
        }
        TextButton(onClick = { onTurn { Orientation() } }) { Text(stringResource(R.string.img_reset)) }
        FormatChips(format, onFormat)
    }
}

@Composable
private fun TurnButton(
    icon: ImageVector,
    labelRes: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null)
        Text(text = stringResource(labelRes), modifier = Modifier.padding(start = 6.dp), maxLines = 2)
    }
}

@Composable
internal fun AdjustOptionsCard(
    options: AdjustOptions,
    format: ImageFormat?,
    onOptions: (AdjustOptions) -> Unit,
    onReset: () -> Unit,
    onFormat: (ImageFormat?) -> Unit,
) {
    UtilityCard {
        AdjustSlider(R.string.img_brightness, options.brightness) { onOptions(options.copy(brightness = it)) }
        AdjustSlider(R.string.img_contrast, options.contrast) { onOptions(options.copy(contrast = it)) }
        AdjustSlider(R.string.img_saturation, options.saturation, enabled = !options.grayscale) {
            onOptions(options.copy(saturation = it))
        }
        SwitchRow(R.string.img_grayscale, options.grayscale) { onOptions(options.copy(grayscale = it)) }
        TextButton(onClick = onReset, enabled = !options.isIdentity) { Text(stringResource(R.string.img_reset)) }
        FormatChips(format, onFormat)
    }
}

@Composable
private fun AdjustSlider(
    labelRes: Int,
    value: Int,
    enabled: Boolean = true,
    onChange: (Int) -> Unit,
) {
    Text(text = "${stringResource(labelRes)}: $value", style = MaterialTheme.typography.titleSmall)
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.toInt()) },
        valueRange = -ImageMath.ADJUST_RANGE.toFloat()..ImageMath.ADJUST_RANGE.toFloat(),
        enabled = enabled,
    )
}
