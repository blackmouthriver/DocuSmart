package com.docsmart.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Botón de «elegir archivo» único de la app: el mismo en Utilidades, Imagen, Herramientas PDF, Convertidor y
 * Contraseña PDF (antes cada pantalla tenía el suyo: botón relleno, caja con borde o tarjeta punteada).
 * Las herramientas con la web embebida traen su propia zona de arrastre y no usan este botón.
 */
@Composable
fun FilePickButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.FolderOpen,
    enabled: Boolean = true,
) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(text = label, modifier = Modifier.padding(start = 8.dp))
    }
}
