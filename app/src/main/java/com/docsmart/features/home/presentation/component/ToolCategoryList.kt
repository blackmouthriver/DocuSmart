package com.docsmart.features.home.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.BuildConfig
import com.docsmart.R
import com.docsmart.core.ui.components.cards.DocuSmartQuickAccessCard
import com.docsmart.features.home.presentation.categories.ToolCategories

private const val CATEGORY_COLUMNS = 3

/**
 * Las categorias de herramientas de Inicio, como la barra lateral de la web pero con los mismos botones de
 * los accesos rapidos: un boton por categoria. Al tocar uno se abre la pantalla con los botones de sus herramientas.
 */
@Composable
fun ToolCategoryList(
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = ToolCategories.all(BuildConfig.WEB_HOST_BUNDLED)
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.home_categories_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            categories.chunked(CATEGORY_COLUMNS).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        DocuSmartQuickAccessCard(
                            icon = category.icon,
                            label = stringResource(category.titleRes),
                            onClick = { onOpenCategory(category.id.key) },
                            iconTint = category.color,
                            modifier = Modifier.weight(1f).testTag("category_${category.id.key}"),
                        )
                    }
                    repeat(CATEGORY_COLUMNS - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}
