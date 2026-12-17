package com.docsmart.features.webhost.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** La burbuja aparece a los 3,5 s de verse el botón y se va sola a los 8 s, igual que en la web. */
internal const val TEASER_DELAY_MS = 3500L
internal const val TEASER_VISIBLE_MS = 8000L

/**
 * Burbuja de presentación junto al botón («¿Necesitas ayuda? Soy Smarthy, pregúntame.»). Tocarla abre el
 * asistente; la equis la cierra. La esquina que apunta a Smarthy es la menos redondeada.
 */
@Composable
internal fun SmarthyTeaser(
    text: String,
    closeLabel: String,
    pointsRight: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape =
        if (pointsRight) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 6.dp, bottomStart = 18.dp)
        } else {
            RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)
        }
    Surface(
        modifier = modifier.testTag("smarthy_teaser"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 8.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
            Text(
                text = text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false).clickable(onClick = onOpen).padding(vertical = 10.dp),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.padding(start = 2.dp).size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = closeLabel, modifier = Modifier.size(16.dp))
            }
        }
    }
}
