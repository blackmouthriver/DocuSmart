package com.docsmart.features.utilities.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.core.ui.theme.ErrorRed
import com.docsmart.core.ui.theme.SuccessGreen
import com.docsmart.core.ui.theme.WarningAmber
import com.docsmart.features.utilities.domain.Passphrase
import com.docsmart.features.utilities.domain.PassphraseOptions
import com.docsmart.features.utilities.domain.PassphraseWords
import com.docsmart.features.utilities.domain.PasswordGenerator
import com.docsmart.features.utilities.domain.PasswordOptions
import com.docsmart.features.utilities.domain.PasswordStrength
import kotlin.math.roundToInt

@Composable
fun PasswordScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var length by rememberSaveable { mutableIntStateOf(PasswordGenerator.DEFAULT_LENGTH) }
    var lower by rememberSaveable { mutableStateOf(true) }
    var upper by rememberSaveable { mutableStateOf(true) }
    var digits by rememberSaveable { mutableStateOf(true) }
    var symbols by rememberSaveable { mutableStateOf(true) }
    var avoidAmbiguous by rememberSaveable { mutableStateOf(false) }
    var exclude by rememberSaveable { mutableStateOf("") }
    var nonce by rememberSaveable { mutableIntStateOf(0) }
    var password by rememberSaveable { mutableStateOf("") }
    val options = PasswordOptions(length, lower, upper, digits, symbols, avoidAmbiguous, exclude)
    var phrase by rememberSaveable { mutableStateOf(false) }
    var words by rememberSaveable { mutableIntStateOf(Passphrase.DEFAULT_WORDS) }
    var separator by rememberSaveable { mutableStateOf(Passphrase.SEPARATORS.first()) }
    var capitalize by rememberSaveable { mutableStateOf(true) }
    var number by rememberSaveable { mutableStateOf(true) }
    val phraseOptions = PassphraseOptions(words, separator, capitalize, number)
    val wordList = PassphraseWords.forLanguage(LocalConfiguration.current.locales[0].language)

    // Al girar la pantalla se conserva la contraseña que ya se veía en vez de generar otra.
    var skipInitial by remember { mutableStateOf(password.isNotEmpty()) }
    LaunchedEffect(options, phraseOptions, phrase, nonce) {
        if (skipInitial) {
            skipInitial = false
        } else {
            password =
                if (phrase) Passphrase.generate(phraseOptions, wordList) else PasswordGenerator.generate(options)
        }
    }

    UtilityScaffold(
        title = stringResource(R.string.util_password),
        subtitle = stringResource(R.string.util_password_desc),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityCard {
            ModeChips(phrase) { phrase = it }
            if (password.isEmpty()) {
                Text(stringResource(R.string.pw_pick_one), color = ErrorRed)
            } else {
                Text(
                    text = password,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                val phraseBits = Passphrase.entropyBits(phraseOptions, wordList.size)
                StrengthMeter(if (phrase) phraseBits else PasswordGenerator.entropyBits(options))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { copyText(context, password) }, enabled = password.isNotEmpty()) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text = stringResource(R.string.util_copy), modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(onClick = { nonce++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(text = stringResource(R.string.pw_generate), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        if (phrase) {
            PassphraseOptionsCard(
                words = words,
                separator = separator,
                capitalize = capitalize,
                number = number,
                onWords = { words = it },
                onSeparator = { separator = it },
                onCapitalize = { capitalize = it },
                onNumber = { number = it },
            )
            return@UtilityScaffold
        }
        UtilityCard {
            val shownLength = PasswordGenerator.clampLength(length)
            Text(stringResource(R.string.pw_length, shownLength), fontWeight = FontWeight.SemiBold)
            Slider(
                value = length.toFloat(),
                onValueChange = { length = it.roundToInt() },
                valueRange = PasswordGenerator.MIN_LENGTH.toFloat()..PasswordGenerator.MAX_LENGTH.toFloat(),
            )
            SwitchRow(R.string.pw_lower, lower) { lower = it }
            SwitchRow(R.string.pw_upper, upper) { upper = it }
            SwitchRow(R.string.pw_digits, digits) { digits = it }
            SwitchRow(R.string.pw_symbols, symbols) { symbols = it }
            SwitchRow(R.string.pw_avoid_ambiguous, avoidAmbiguous) { avoidAmbiguous = it }
            OutlinedTextField(
                value = exclude,
                onValueChange = { exclude = it.take(MAX_EXCLUDE) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.pw_exclude)) },
                singleLine = true,
            )
        }
    }
}

@Composable
private fun ModeChips(
    phrase: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !phrase,
            onClick = { onChange(false) },
            label = { Text(stringResource(R.string.pw_mode_password)) },
        )
        FilterChip(
            selected = phrase,
            onClick = { onChange(true) },
            label = { Text(stringResource(R.string.pw_mode_phrase)) },
        )
    }
}

@Composable
private fun PassphraseOptionsCard(
    words: Int,
    separator: String,
    capitalize: Boolean,
    number: Boolean,
    onWords: (Int) -> Unit,
    onSeparator: (String) -> Unit,
    onCapitalize: (Boolean) -> Unit,
    onNumber: (Boolean) -> Unit,
) {
    UtilityCard {
        Text(stringResource(R.string.pw_words, Passphrase.clampWords(words)), fontWeight = FontWeight.SemiBold)
        Slider(
            value = words.toFloat(),
            onValueChange = { onWords(it.roundToInt()) },
            valueRange = Passphrase.MIN_WORDS.toFloat()..Passphrase.MAX_WORDS.toFloat(),
        )
        Text(stringResource(R.string.pw_separator), fontWeight = FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Passphrase.SEPARATORS.forEach { sep ->
                FilterChip(
                    selected = separator == sep,
                    onClick = { onSeparator(sep) },
                    label = { Text(if (sep == " ") stringResource(R.string.pw_sep_space) else sep) },
                )
            }
        }
        SwitchRow(R.string.pw_capitalize, capitalize, onCapitalize)
        SwitchRow(R.string.pw_add_number, number, onNumber)
    }
}

private const val MAX_EXCLUDE = 40
private const val STRENGTH_FULL_BITS = 128f

@Composable
private fun StrengthMeter(bits: Int) {
    val strength = PasswordGenerator.strength(bits)
    val (labelRes, color) =
        when (strength) {
            PasswordStrength.WEAK -> R.string.pw_strength_weak to ErrorRed
            PasswordStrength.FAIR -> R.string.pw_strength_fair to WarningAmber
            PasswordStrength.STRONG -> R.string.pw_strength_strong to SuccessGreen
            PasswordStrength.VERY_STRONG -> R.string.pw_strength_very_strong to SuccessGreen
        }
    LinearProgressIndicator(
        progress = { (bits / STRENGTH_FULL_BITS).coerceIn(0.05f, 1f) },
        modifier = Modifier.fillMaxWidth(),
        color = color,
        trackColor = Color.Transparent.copy(alpha = 0.1f),
    )
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(labelRes), color = color, fontWeight = FontWeight.SemiBold)
        Text(
            text = stringResource(R.string.pw_entropy, bits),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwitchRow(
    labelRes: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(labelRes), modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
