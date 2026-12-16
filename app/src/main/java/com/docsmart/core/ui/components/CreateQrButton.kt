package com.docsmart.core.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R

/** Abre el creador de códigos QR con un texto ya cargado; lo provee el grafo de navegación. */
val LocalCreateQr = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Mayor texto que se manda al creador (un QR más grande ya no se lee bien con la cámara). */
const val QR_TEXT_LIMIT = 1200

/** «Crear código QR» con el texto que acaba de producir una herramienta (contraseña, resumen, texto leído...). */
@Composable
fun CreateQrButton(
    text: String,
    modifier: Modifier = Modifier,
) {
    val create = LocalCreateQr.current ?: return
    if (text.isBlank()) return
    OutlinedButton(onClick = { create(text.take(QR_TEXT_LIMIT)) }, modifier = modifier) {
        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = stringResource(R.string.qr_from_result), modifier = Modifier.padding(start = 8.dp))
    }
}
