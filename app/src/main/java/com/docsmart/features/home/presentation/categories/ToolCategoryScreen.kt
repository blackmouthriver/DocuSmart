package com.docsmart.features.home.presentation.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.core.ui.components.cards.DocuSmartQuickAccessCard
import com.docsmart.features.converter.presentation.conversionLabel
import com.docsmart.features.converter.presentation.visibleConversionTypes
import com.docsmart.features.utilities.presentation.UtilityScaffold

private const val TOOL_COLUMNS = 3

/** Los botones de una categoria de herramientas (los mismos de siempre, agrupados como en la web). */
@Composable
fun ToolCategoryScreen(
    categoryKey: String?,
    onBack: () -> Unit,
    onHome: (() -> Unit)?,
    onOpenRoute: (String) -> Unit,
) {
    val webHost = BuildConfig.WEB_HOST_BUNDLED
    val category =
        remember(categoryKey) {
            ToolCategoryId.fromKey(categoryKey)?.let {
                ToolCategories.find(it, webHost, visibleConversionTypes(webHost))
            }
        }
    if (category == null) {
        // Categoria desconocida (enlace viejo): no hay nada que mostrar.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    UtilityScaffold(
        title = stringResource(category.titleRes),
        subtitle = stringResource(R.string.home_category_subtitle),
        onBack = onBack,
        onHome = onHome,
    ) {
        category.tools.chunked(TOOL_COLUMNS).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { tool ->
                    DocuSmartQuickAccessCard(
                        icon = tool.icon,
                        label = toolLabel(tool),
                        onClick = { onOpenRoute(tool.route) },
                        iconTint = category.color,
                        modifier = Modifier.weight(1f).testTag("category_tool_${tool.key}"),
                    )
                }
                repeat(TOOL_COLUMNS - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun toolLabel(tool: CategoryTool): String =
    tool.titleRes?.let { stringResource(it) } ?: conversionLabel(checkNotNull(tool.conversion))
