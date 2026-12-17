package com.docsmart.features.home.presentation.categories

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import com.docsmart.R
import com.docsmart.core.navegation.NavRoutes
import com.docsmart.core.ui.theme.ColorExcel
import com.docsmart.core.ui.theme.ColorImage
import com.docsmart.core.ui.theme.ColorZip
import com.docsmart.core.ui.theme.DocuBlue
import com.docsmart.core.ui.theme.IndigoAccent
import com.docsmart.core.ui.theme.InfoCyan
import com.docsmart.features.converter.domain.model.ConversionType

internal fun convertCategory(
    webHostBundled: Boolean,
    convertibles: List<ConversionType>,
) = ToolCategory(
    ToolCategoryId.CONVERT,
    R.string.home_cat_convert,
    Icons.Rounded.SwapHoriz,
    ColorExcel,
    convertibles.map(::conversion) +
        webOnly(webHostBundled) {
            listOf(web("pdf-a-powerpoint", R.string.webtool_pdf_a_powerpoint, Icons.Rounded.Slideshow)) +
                WEB_IMAGE_CONVERSIONS.map { (slug, title, icon) -> web(slug, title, icon) }
        },
)

internal fun imageCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.IMAGE,
        R.string.home_cat_image,
        Icons.Rounded.Image,
        ColorImage,
        listOf(
            native("img-compress", R.string.img_compress, Icons.Rounded.Compress, NavRoutes.ImageCompress.route),
            native("img-resize", R.string.img_resize, Icons.Rounded.PhotoSizeSelectLarge, NavRoutes.ImageResize.route),
            native("img-rotate", R.string.img_rotate, Icons.Rounded.RotateRight, NavRoutes.ImageRotate.route),
            native("img-adjust", R.string.img_adjust, Icons.Rounded.Tune, NavRoutes.ImageAdjust.route),
            native("img-remove-bg", R.string.img_remove_bg, Icons.Rounded.AutoFixHigh, NavRoutes.ImageRemoveBg.route),
            native("img-id-photo", R.string.img_id_photo, Icons.Rounded.Badge, NavRoutes.ImageIdPhoto.route),
        ) +
            webOnly(webHostBundled) {
                listOf(
                    web("recortar-imagen", R.string.webtool_recortar_imagen, Icons.Rounded.Crop),
                    web("marca-de-agua-imagen", R.string.webtool_marca_de_agua_imagen, Icons.Rounded.WaterDrop),
                ) + WEB_IMAGE_CONVERSIONS.map { (slug, title, icon) -> web(slug, title, icon) }
            } + IMAGE_CONVERSIONS.map(::conversion),
    )

internal fun mediaCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.MEDIA,
        R.string.home_cat_media,
        Icons.Rounded.Videocam,
        ColorImage,
        listOf(native("rotate-video", R.string.vid_title, Icons.Rounded.ScreenRotation, NavRoutes.RotateVideo.route)) +
            webOnly(webHostBundled) {
                listOf(
                    web("video-a-mp3", R.string.webtool_video_a_mp3, Icons.Rounded.Audiotrack),
                    web("convertir-video", R.string.webtool_convertir_video, Icons.Rounded.Movie),
                    web("recortar-audio-video", R.string.webtool_recortar_audio_video, Icons.Rounded.ContentCut),
                    web("comprimir-video", R.string.webtool_comprimir_video, Icons.Rounded.Compress),
                    web("video-a-gif", R.string.webtool_video_a_gif, Icons.Rounded.Gif),
                    web("unir-videos", R.string.webtool_unir_videos, Icons.Rounded.VideoLibrary),
                    web("audio-a-texto", R.string.webtool_audio_a_texto, Icons.Rounded.Mic),
                )
            },
    )

internal fun scanCategory() =
    ToolCategory(
        ToolCategoryId.SCAN,
        R.string.home_cat_scan,
        Icons.Rounded.CameraAlt,
        InfoCyan,
        listOf(
            native("scanner", R.string.home_scan, Icons.Rounded.DocumentScanner, NavRoutes.Scanner.route),
            pdf("OCR", R.string.pdf_ocr, Icons.Rounded.FindInPage),
            native("img-ocr", R.string.ocr_title, Icons.Rounded.DocumentScanner, NavRoutes.ImageToText.route),
        ),
    )

internal fun archivesCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.ARCHIVES,
        R.string.home_cat_archives,
        Icons.Rounded.FolderZip,
        ColorZip,
        listOf(
            native("archives", R.string.arc_title, Icons.Rounded.FolderZip, NavRoutes.Archives.route),
            native("rename", R.string.util_rename, Icons.Rounded.DriveFileRenameOutline, NavRoutes.UtilityRename.route),
        ) +
            webOnly(webHostBundled) {
                listOf(
                    web("comprimir-archivos", R.string.webtool_comprimir_archivos, Icons.Rounded.FolderZip),
                    web("descomprimir-archivos", R.string.webtool_descomprimir_archivos, Icons.Rounded.Unarchive),
                )
            },
    )

internal fun qrCategory() =
    ToolCategory(
        ToolCategoryId.QR,
        R.string.home_cat_qr,
        Icons.Rounded.QrCode,
        DocuBlue,
        listOf(
            native("qr-create", R.string.home_qr_create, Icons.Rounded.QrCode, NavRoutes.QrCreator.createRoute()),
            native("qr-read", R.string.home_qr_read, Icons.Rounded.QrCodeScanner, NavRoutes.QrReader.route),
            native("qr-history", R.string.qr_history_title, Icons.Rounded.History, NavRoutes.QrHistory.route),
        ),
    )

internal fun textCategory(webHostBundled: Boolean) =
    ToolCategory(
        ToolCategoryId.TEXT,
        R.string.home_cat_text,
        Icons.Rounded.TextFields,
        IndigoAccent,
        listOf(
            native("counter", R.string.util_counter, Icons.Rounded.TextFields, NavRoutes.UtilityCounter.route),
            native("password", R.string.util_password, Icons.Rounded.Password, NavRoutes.UtilityPassword.route),
            native("summarize", R.string.sum_title, Icons.Rounded.Summarize, NavRoutes.Summarize.route),
            native("img-ocr", R.string.ocr_title, Icons.Rounded.DocumentScanner, NavRoutes.ImageToText.route),
        ) +
            webOnly(webHostBundled) {
                listOf(
                    web("comparar-textos", R.string.webtool_comparar_textos, Icons.Rounded.Compare),
                    web("audio-a-texto", R.string.webtool_audio_a_texto, Icons.Rounded.Mic),
                )
            },
    )
