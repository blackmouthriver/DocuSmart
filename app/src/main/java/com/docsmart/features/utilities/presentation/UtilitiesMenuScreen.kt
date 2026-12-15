package com.docsmart.features.utilities.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.core.ui.theme.ColorExcel
import com.docsmart.core.ui.theme.ColorImage
import com.docsmart.core.ui.theme.ColorPowerPoint
import com.docsmart.core.ui.theme.InfoCyan
import com.docsmart.core.ui.theme.accentBorder
import com.docsmart.core.ui.theme.accentShadow
import com.docsmart.features.imagetools.presentation.ImageTool
import com.docsmart.features.webhost.presentation.WebToolCatalog

@Composable
fun UtilitiesMenuScreen(
    onBack: () -> Unit = {},
    onHome: (() -> Unit)? = null,
    onHash: () -> Unit = {},
    onPassword: () -> Unit = {},
    onCounter: () -> Unit = {},
    onRename: () -> Unit = {},
    onImageTool: (ImageTool) -> Unit = {},
    onImageToText: () -> Unit = {},
    onSummarize: () -> Unit = {},
    onArchives: () -> Unit = {},
    onRotateVideo: () -> Unit = {},
    onWebTool: (String) -> Unit = {},
) {
    UtilityScaffold(
        title = stringResource(R.string.util_title),
        subtitle = stringResource(R.string.util_subtitle),
        onBack = onBack,
        onHome = onHome,
    ) {
        UtilityMenuCard(Icons.Rounded.Fingerprint, R.string.util_hash, R.string.util_hash_desc, InfoCyan, onHash)
        UtilityMenuCard(
            Icons.Rounded.Password,
            R.string.util_password,
            R.string.util_password_desc,
            ColorPowerPoint,
            onPassword,
        )
        UtilityMenuCard(
            Icons.Rounded.TextFields,
            R.string.util_counter,
            R.string.util_counter_desc,
            ColorExcel,
            onCounter,
        )
        UtilityMenuCard(
            Icons.Rounded.DriveFileRenameOutline,
            R.string.util_rename,
            R.string.util_rename_desc,
            ColorImage,
            onRename,
        )
        UtilityMenuCard(
            Icons.Rounded.Compress,
            R.string.img_compress,
            R.string.img_compress_desc,
            ColorImage,
        ) { onImageTool(ImageTool.COMPRESS) }
        UtilityMenuCard(
            Icons.Rounded.PhotoSizeSelectLarge,
            R.string.img_resize,
            R.string.img_resize_desc,
            ColorImage,
        ) { onImageTool(ImageTool.RESIZE) }
        UtilityMenuCard(
            Icons.Rounded.RotateRight,
            R.string.img_rotate,
            R.string.img_rotate_desc,
            ColorImage,
        ) { onImageTool(ImageTool.ROTATE) }
        UtilityMenuCard(
            Icons.Rounded.Tune,
            R.string.img_adjust,
            R.string.img_adjust_desc,
            ColorImage,
        ) { onImageTool(ImageTool.ADJUST) }
        UtilityMenuCard(
            Icons.Rounded.AutoFixHigh,
            R.string.img_remove_bg,
            R.string.img_remove_bg_desc,
            ColorImage,
        ) { onImageTool(ImageTool.REMOVE_BG) }
        UtilityMenuCard(
            Icons.Rounded.Badge,
            R.string.img_id_photo,
            R.string.img_id_photo_desc,
            ColorImage,
        ) { onImageTool(ImageTool.ID_PHOTO) }
        UtilityMenuCard(
            Icons.Rounded.DocumentScanner,
            R.string.ocr_title,
            R.string.ocr_desc,
            ColorImage,
            onImageToText,
        )
        UtilityMenuCard(
            Icons.Rounded.Summarize,
            R.string.sum_title,
            R.string.sum_desc,
            ColorPowerPoint,
            onSummarize,
        )
        UtilityMenuCard(
            Icons.Rounded.FolderZip,
            R.string.arc_title,
            R.string.arc_desc,
            InfoCyan,
            onArchives,
        )
        UtilityMenuCard(
            Icons.Rounded.ScreenRotation,
            R.string.vid_title,
            R.string.vid_desc,
            ColorImage,
            onRotateVideo,
        )
        if (BuildConfig.WEB_HOST_BUNDLED) {
            WebToolCatalog.ENTRIES.forEach { entry ->
                UtilityMenuCard(entry.icon, entry.titleRes, R.string.webtool_desc, entry.color) {
                    onWebTool(entry.tool)
                }
            }
        }
    }
}

@Composable
private fun UtilityMenuCard(
    icon: ImageVector,
    titleRes: Int,
    descriptionRes: Int,
    color: Color,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .accentShadow(shape = shape, elevation = 2.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .accentBorder(shape = shape)
                .clickable(onClick = onClick)
                .semantics { role = Role.Button },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = color.copy(alpha = 0.12f),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(30.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
