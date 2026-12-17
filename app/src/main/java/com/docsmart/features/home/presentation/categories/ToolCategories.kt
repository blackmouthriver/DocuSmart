package com.docsmart.features.home.presentation.categories

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.docsmart.features.converter.domain.model.ConversionType

/** Las categorias de herramientas, en el mismo orden y con los mismos nombres que la web (barra lateral). */
enum class ToolCategoryId(
    val key: String,
) {
    ORGANIZE("organizar"),
    EDIT("editar"),
    DOCUMENTS("documentos"),
    SECURITY("seguridad"),
    OPTIMIZE("optimizar"),
    CONVERT("convertir"),
    IMAGE("imagen"),
    MEDIA("multimedia"),
    SCAN("escanear"),
    ARCHIVES("archivos"),
    QR("qr"),
    TEXT("texto"),
    ;

    companion object {
        fun fromKey(key: String?): ToolCategoryId? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Un boton dentro de una categoria. `route` es la ruta de navegacion de la app (nativa o la web embebida);
 * el nombre es un recurso, o el de la conversion cuando `conversion` no es null.
 */
data class CategoryTool(
    val key: String,
    @StringRes val titleRes: Int?,
    val icon: ImageVector,
    val route: String,
    val conversion: ConversionType? = null,
)

data class ToolCategory(
    val id: ToolCategoryId,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    val color: Color,
    val tools: List<CategoryTool>,
)

/**
 * Todas las categorias con sus botones. Son los mismos botones que ya tenia la app (PDF, Convertidor,
 * Utilidades, Escaner, QR...), solo que repartidos por categoria como en la web. `webHostBundled` dice si la
 * app trae las herramientas de la web empaquetadas (sin ellas, esos botones no se ofrecen).
 */
object ToolCategories {
    fun all(
        webHostBundled: Boolean,
        convertibles: List<ConversionType> = ConversionType.entries,
    ): List<ToolCategory> =
        listOf(
            organizeCategory(),
            editCategory(webHostBundled),
            documentsCategory(webHostBundled),
            securityCategory(webHostBundled),
            optimizeCategory(webHostBundled),
            convertCategory(webHostBundled, convertibles),
            imageCategory(webHostBundled),
            mediaCategory(webHostBundled),
            scanCategory(),
            archivesCategory(webHostBundled),
            qrCategory(),
            textCategory(webHostBundled),
        )

    fun find(
        id: ToolCategoryId,
        webHostBundled: Boolean,
        convertibles: List<ConversionType> = ConversionType.entries,
    ): ToolCategory = all(webHostBundled, convertibles).first { it.id == id }
}
