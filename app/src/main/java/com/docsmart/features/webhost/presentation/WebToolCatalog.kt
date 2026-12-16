package com.docsmart.features.webhost.presentation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.docsmart.R
import com.docsmart.core.ui.theme.ColorExcel
import com.docsmart.core.ui.theme.ColorImage
import com.docsmart.core.ui.theme.ColorPowerPoint
import com.docsmart.core.ui.theme.InfoCyan
import com.docsmart.features.webhost.domain.WebToolRoutes

/** Una herramienta de la web que aparece como tarjeta en Utilidades y se abre embebida. */
data class WebToolEntry(
    val tool: String,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    val color: Color,
)

/**
 * Herramientas de la web embebidas que no tienen pantalla nativa. Las cuatro conversiones de Office
 * viven en el Convertidor (`WebToolRoutes.CONVERSIONS`). `WebToolRoutesTest` comprueba que toda
 * herramienta de `app/webhost-tools.json` esté aquí o en el Convertidor.
 */
object WebToolCatalog {
    val ENTRIES: List<WebToolEntry> =
        listOf(
            WebToolEntry("reparar-pdf", R.string.webtool_reparar_pdf, Icons.Rounded.Build, InfoCyan),
            WebToolEntry("quitar-metadatos", R.string.webtool_quitar_metadatos, Icons.Rounded.DeleteSweep, ColorImage),
            WebToolEntry("pdf-a-pdfa", R.string.webtool_pdf_a_pdfa, Icons.Rounded.Archive, InfoCyan),
            WebToolEntry("cuenta-de-cobro", R.string.webtool_cuenta_de_cobro, Icons.Rounded.Receipt, ColorExcel),
            WebToolEntry("hoja-de-vida", R.string.webtool_hoja_de_vida, Icons.Rounded.Badge, ColorPowerPoint),
            WebToolEntry(
                "pdf-a-powerpoint",
                R.string.webtool_pdf_a_powerpoint,
                Icons.Rounded.Slideshow,
                ColorPowerPoint,
            ),
            WebToolEntry("tiff-a-jpg", R.string.webtool_tiff_a_jpg, Icons.Rounded.Image, ColorImage),
            WebToolEntry("imagen-a-avif", R.string.webtool_imagen_a_avif, Icons.Rounded.Image, ColorImage),
            WebToolEntry("svg-a-png", R.string.webtool_svg_a_png, Icons.Rounded.Brush, ColorImage),
            WebToolEntry("recortar-imagen", R.string.webtool_recortar_imagen, Icons.Rounded.Crop, ColorImage),
            WebToolEntry(
                "marca-de-agua-imagen",
                R.string.webtool_marca_de_agua_imagen,
                Icons.Rounded.WaterDrop,
                ColorImage,
            ),
            WebToolEntry("comparar-textos", R.string.webtool_comparar_textos, Icons.Rounded.Compare, ColorExcel),
            WebToolEntry(
                "comprimir-archivos",
                R.string.webtool_comprimir_archivos,
                Icons.Rounded.FolderZip,
                InfoCyan,
            ),
            WebToolEntry(
                "descomprimir-archivos",
                R.string.webtool_descomprimir_archivos,
                Icons.Rounded.Unarchive,
                InfoCyan,
            ),
            WebToolEntry("comprimir-video", R.string.webtool_comprimir_video, Icons.Rounded.Compress, ColorImage),
            WebToolEntry("convertir-video", R.string.webtool_convertir_video, Icons.Rounded.Movie, ColorImage),
            WebToolEntry(
                "recortar-audio-video",
                R.string.webtool_recortar_audio_video,
                Icons.Rounded.ContentCut,
                ColorImage,
            ),
            WebToolEntry("unir-videos", R.string.webtool_unir_videos, Icons.Rounded.VideoLibrary, ColorImage),
            WebToolEntry("video-a-gif", R.string.webtool_video_a_gif, Icons.Rounded.Gif, ColorImage),
            WebToolEntry("video-a-mp3", R.string.webtool_video_a_mp3, Icons.Rounded.Audiotrack, ColorImage),
            WebToolEntry("audio-a-texto", R.string.webtool_audio_a_texto, Icons.Rounded.Mic, InfoCyan),
            WebToolEntry("firmar-pdf", R.string.webtool_firmar_pdf, Icons.Rounded.VerifiedUser, InfoCyan),
            WebToolEntry("editar-pdf", R.string.webtool_editar_pdf, Icons.Rounded.Edit, InfoCyan),
        )

    @StringRes
    fun titleRes(tool: String): Int? = ENTRIES.firstOrNull { it.tool == tool }?.titleRes
}

/** Título de la pantalla de una herramienta embebida: el de su conversión, el del menú o la clave. */
@Composable
fun webToolTitle(tool: String): String =
    WebToolRoutes.conversionTitleFor(tool) ?: WebToolCatalog.titleRes(tool)?.let { stringResource(it) } ?: tool
