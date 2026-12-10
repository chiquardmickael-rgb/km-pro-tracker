package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.domain.PeriodType
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.ui.Filters
import fr.kmpro.tracker.ui.components.DateField
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.theme.LocalNeon
import java.time.LocalDate

/** Sélecteur de période (chips + navigation précédente/suivante + dates personnalisées). */
@Composable
fun PeriodSelector(f: Filters, onChange: (Filters) -> Unit, allowAll: Boolean = true) {
    val neon = LocalNeon.current
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (allowAll) NeonChip("Tout", f.period == null, { onChange(f.copy(period = null)) })
            PeriodType.entries.forEach { p -> NeonChip(p.label, f.period == p, { onChange(f.copy(period = p)) }) }
        }
        val range = f.range
        if (f.period != null && f.period != PeriodType.CUSTOM && range != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChange(f.copy(refDate = shift(f.period, f.refDate, -1))) }) { Icon(Icons.Filled.ChevronLeft, "Précédent", tint = neon.cyan) }
                Text(range.label(), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = neon.text)
                IconButton(onClick = { onChange(f.copy(refDate = shift(f.period, f.refDate, 1))) }) { Icon(Icons.Filled.ChevronRight, "Suivant", tint = neon.cyan) }
            }
        }
        if (f.period == PeriodType.CUSTOM) {
            FormRow {
                DateField("Du", (f.customStart ?: LocalDate.now().withDayOfMonth(1)).toEpochDay(), { d -> onChange(f.copy(customStart = d?.let { LocalDate.ofEpochDay(it) })) }, Modifier.weight(1f))
                DateField("Au", (f.customEnd ?: LocalDate.now()).toEpochDay(), { d -> onChange(f.copy(customEnd = d?.let { LocalDate.ofEpochDay(it) })) }, Modifier.weight(1f))
            }
        }
    }
}

private fun shift(p: PeriodType, d: LocalDate, n: Long): LocalDate = when (p) {
    PeriodType.DAY -> d.plusDays(n)
    PeriodType.WEEK -> d.plusWeeks(n)
    PeriodType.MONTH -> d.plusMonths(n)
    PeriodType.YEAR -> d.plusYears(n)
    PeriodType.CUSTOM -> d
}

/** Filtres détaillés : client, catégorie, véhicule, statut, refacturable. */
@Composable
fun DetailFilters(
    f: Filters,
    onChange: (Filters) -> Unit,
    clients: List<Client>,
    categories: List<Category>,
    vehicles: List<Vehicle>,
    showVehicle: Boolean = true,
) {
    Column(Modifier.fillMaxWidth()) {
        FormRow {
            DropdownField("Client", clients, clients.firstOrNull { it.id == f.clientId }, { it.name }, { onChange(f.copy(clientId = it?.id)) }, Modifier.weight(1f), noneLabel = "Tous")
            DropdownField("Catégorie", categories, categories.firstOrNull { it.id == f.categoryId }, { it.name }, { onChange(f.copy(categoryId = it?.id)) }, Modifier.weight(1f), noneLabel = "Toutes")
        }
        FormRow {
            if (showVehicle) DropdownField("Véhicule", vehicles, vehicles.firstOrNull { it.id == f.vehicleId }, { it.name }, { onChange(f.copy(vehicleId = it?.id)) }, Modifier.weight(1f), noneLabel = "Tous")
            DropdownField("Statut", TripStatus.entries.toList(), f.status, { it.label }, { onChange(f.copy(status = it)) }, Modifier.weight(1f), noneLabel = "Tous")
        }
        FormRow {
            DropdownField(
                "Refacturable", listOf(true, false), f.rebillable, { if (it) "Oui" else "Non" }, { onChange(f.copy(rebillable = it)) },
                Modifier.weight(1f), noneLabel = "Indifférent",
            )
        }
    }
}
