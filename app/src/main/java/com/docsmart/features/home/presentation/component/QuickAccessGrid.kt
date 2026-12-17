package com.docsmart.features.home.presentation.component

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.docsmart.R
import com.docsmart.core.ui.components.cards.DocuSmartQuickAccessCard
import com.docsmart.core.ui.theme.*

// Bug real reportado por el usuario 2026-08-30: con 9 accesos en un
// carrusel horizontal (LazyRow), varios quedaban fuera de vista y había
// que descubrirlos deslizando -- se pasó a una grilla fija de 3 columnas
// (sin scroll propio) para que los 9 se vean de un vistazo.
private const val QUICK_ACCESS_COLUMNS = 3

data class QuickAccessItem(
    val icon: ImageVector,
    val label: String,
    val color: Color,
    val onClick: () -> Unit,
)

@Composable
fun QuickAccessGrid(
    onSafeBoxClick: () -> Unit,
    onStudyModeClick: () -> Unit,
    // ← NUEVO: menú de Modo Estudio (Lectura, Notas, Pomodoro y Agenda)
    onStudyMenuClick: () -> Unit = {},
    // ← NUEVO: notas de Estudio
    onNotesClick: () -> Unit = {},
    // ← NUEVO: pomodoro de Estudio
    onPomodoroClick: () -> Unit = {},
    // ← NUEVO: agenda y calendario
    onAgendaClick: () -> Unit = {},
    // ← NUEVO: papelera de Biblioteca
    onTrashClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Los accesos a herramientas (escanear, QR, convertir, utilidades...) viven ahora en las categorías de
    // Inicio (ToolCategoryList), igual que en la web; aquí quedan Estudio y Protección, que no son herramientas
    // de documentos. Rediseño 2026-09-21: agrupados por intención en vez de una lista de tarjetas iguales.
    val sections =
        listOf(
            R.string.home_section_study to
                listOf(
                    QuickAccessItem(
                        icon = Icons.Rounded.School,
                        label = stringResource(R.string.study_title),
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onStudyMenuClick,
                    ),
                    QuickAccessItem(
                        icon = Icons.Rounded.MenuBook,
                        label = stringResource(R.string.study_tab_reading),
                        color = SuccessGreen,
                        onClick = onStudyModeClick,
                    ),
                    QuickAccessItem(
                        icon = Icons.Rounded.EditNote,
                        label = stringResource(R.string.study_tab_notes),
                        color = IndigoAccent,
                        onClick = onNotesClick,
                    ),
                    QuickAccessItem(
                        icon = Icons.Rounded.Timer,
                        label = stringResource(R.string.study_tab_pomodoro),
                        color = WarningAmber,
                        onClick = onPomodoroClick,
                    ),
                    QuickAccessItem(
                        icon = Icons.Rounded.CalendarMonth,
                        label = stringResource(R.string.home_agenda),
                        color = MaterialTheme.colorScheme.tertiary,
                        onClick = onAgendaClick,
                    ),
                ),
            R.string.home_section_protection to
                listOf(
                    QuickAccessItem(
                        icon = Icons.Rounded.Lock,
                        label = stringResource(R.string.security_secure_folder),
                        color = PremiumGold,
                        onClick = onSafeBoxClick,
                    ),
                    QuickAccessItem(
                        icon = Icons.Rounded.DeleteOutline,
                        label = stringResource(R.string.library_trash),
                        color = MaterialTheme.colorScheme.error,
                        onClick = onTrashClick,
                    ),
                ),
        )

    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.home_quick_access),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        sections.forEach { (titleRes, sectionItems) ->
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sectionItems.chunked(QUICK_ACCESS_COLUMNS).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { item ->
                            DocuSmartQuickAccessCard(
                                icon = item.icon,
                                label = item.label,
                                onClick = item.onClick,
                                iconTint = item.color,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // Última fila incompleta de la sección: se rellena con espacios
                        // vacíos del mismo peso para que las tarjetas no se estiren.
                        repeat(QUICK_ACCESS_COLUMNS - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
