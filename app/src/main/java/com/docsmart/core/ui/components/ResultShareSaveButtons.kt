package com.docsmart.core.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.core.rating.ToolSuccessRatingPrompt
import com.docsmart.core.util.ResultItem
import com.docsmart.core.util.commonMimeOf
import com.docsmart.core.util.copyResultTo
import com.docsmart.core.util.copyResultsToFolder
import com.docsmart.core.util.shareResultItems
import kotlinx.coroutines.launch

/**
 * «Compartir» y «Guardar en Drive, Dropbox u otra carpeta» para el resultado de cualquier herramienta.
 * Compartir abre la hoja del sistema (ahí salen Drive, Dropbox y demás apps instaladas). Guardar en… abre el
 * selector de archivos del sistema, que ofrece Drive y Dropbox como ubicaciones si están instalados, sin que
 * DocuSmart tenga que conectarse a ninguna nube: el archivo solo sale por donde el usuario lo envía.
 */
@Composable
fun ResultShareSaveButtons(
    items: List<ResultItem>,
    modifier: Modifier = Modifier,
    shareLabel: String = stringResource(R.string.general_share),
    showShare: Boolean = true,
) {
    if (items.isEmpty()) return
    ToolSuccessRatingPrompt(key = items.first().uri)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.result_saved_to_location)
    val errorMessage = stringResource(R.string.result_save_to_location_error)

    fun report(ok: Boolean) = Toast.makeText(context, if (ok) savedMessage else errorMessage, Toast.LENGTH_SHORT).show()
    val createLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(commonMimeOf(items))) { uri: Uri? ->
            if (uri != null) scope.launch { report(copyResultTo(context.contentResolver, items.first().uri, uri)) }
        }
    val folderLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree: Uri? ->
            if (tree != null) {
                scope.launch { report(copyResultsToFolder(context.contentResolver, items, tree) == items.size) }
            }
        }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showShare) {
            OutlinedButton(
                onClick = { shareResultItems(context, items, shareLabel) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                ButtonContent(Icons.Rounded.Share, shareLabel)
            }
        }
        OutlinedButton(
            onClick = {
                if (items.size == 1) createLauncher.launch(items.first().name) else folderLauncher.launch(null)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            ButtonContent(Icons.Rounded.CloudUpload, stringResource(R.string.result_save_to_location))
        }
    }
}

@Composable
private fun ButtonContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text = label)
    }
}
