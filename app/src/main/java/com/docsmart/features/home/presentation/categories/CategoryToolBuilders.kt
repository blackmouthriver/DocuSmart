package com.docsmart.features.home.presentation.categories

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import com.docsmart.R
import com.docsmart.core.navegation.NavRoutes
import com.docsmart.features.converter.domain.model.ConversionType
import com.docsmart.features.webhost.domain.WebToolRoutes

/** Los botones que solo existen cuando la app trae las herramientas de la web empaquetadas. */
internal inline fun webOnly(
    bundled: Boolean,
    tools: () -> List<CategoryTool>,
): List<CategoryTool> = if (bundled) tools() else emptyList()

internal fun pdf(
    tool: String,
    @StringRes title: Int,
    icon: ImageVector,
) = CategoryTool("pdf/$tool", title, icon, NavRoutes.PdfTools.createRoute(tool))

internal fun web(
    slug: String,
    @StringRes title: Int,
    icon: ImageVector,
) = CategoryTool("web/$slug", title, icon, NavRoutes.WebTool.createRoute(slug))

internal fun native(
    key: String,
    @StringRes title: Int,
    icon: ImageVector,
    route: String,
) = CategoryTool(key, title, icon, route)

internal fun conversion(type: ConversionType): CategoryTool {
    val webTool = WebToolRoutes.toolFor(type)
    val route = webTool?.let { NavRoutes.WebTool.createRoute(it) } ?: NavRoutes.Converter.createRoute(type.name)
    return CategoryTool("convert/${type.name}", null, conversionIcon(type), route, conversion = type)
}

internal fun conversionIcon(type: ConversionType): ImageVector =
    when (type) {
        ConversionType.IMAGE_TO_PDF,
        ConversionType.IMAGE_TO_JPG,
        ConversionType.IMAGE_TO_PNG,
        ConversionType.IMAGE_TO_WEBP,
        ConversionType.IMAGE_TO_BMP,
        ConversionType.IMAGE_TO_GIF,
        ConversionType.IMAGE_TO_ICO,
        -> Icons.Rounded.Image
        else -> Icons.Rounded.SwapHoriz
    }

/** Conversiones de imagen: aparecen en Convertir y tambien en Imagen (igual que en la web). */
internal val IMAGE_CONVERSIONS =
    listOf(
        ConversionType.IMAGE_TO_JPG,
        ConversionType.IMAGE_TO_PNG,
        ConversionType.IMAGE_TO_WEBP,
        ConversionType.IMAGE_TO_BMP,
        ConversionType.IMAGE_TO_GIF,
        ConversionType.IMAGE_TO_ICO,
    )

/** Herramientas de la web embebida que convierten imagenes (tambien salen en Convertir). */
internal val WEB_IMAGE_CONVERSIONS =
    listOf(
        Triple("tiff-a-jpg", R.string.webtool_tiff_a_jpg, Icons.Rounded.Image),
        Triple("svg-a-png", R.string.webtool_svg_a_png, Icons.Rounded.Brush),
        Triple("imagen-a-avif", R.string.webtool_imagen_a_avif, Icons.Rounded.Image),
    )
