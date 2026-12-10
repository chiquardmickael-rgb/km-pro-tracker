package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.RateScale
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.VehicleType
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.components.DecimalField
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IntField
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.StatusBadge
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ScalesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val scales by vm.scales.collectAsState()
    val years = remember(scales) { (scales.map { it.year } + LocalDate.now().year).distinct().sortedDescending() }
    var year by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }
    var edit by remember { mutableStateOf<RateScale?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val list = scales.filter { it.year == year }

    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Barèmes kilométriques", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    years.forEach { y -> NeonChip("$y", y == year, { year = y }) }
                }
            }
            item {
                WarningBox(
                    "Valeurs pré-remplies avec le barème fiscal officiel (impots.gouv.fr / urssaf.fr) : À VÉRIFIER chaque année. " +
                        "Formule par tranche : d × a + b (d = cumul annuel de km du véhicule).",
                )
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("Dupliquer vers ${year + 1}", {
                        scope.launch {
                            val n = vm.repo.duplicateScaleYear(year, year + 1)
                            if (n > 0) { undo.message("$n tranches copiées vers ${year + 1}"); year += 1 }
                            else undo.message("Le barème ${year + 1} existe déjà ou $year est vide.")
                        }
                    }, icon = Icons.Filled.ContentCopy)
                    GhostButton("Ajouter une tranche", { edit = RateScale(year = year) }, icon = Icons.Filled.Add)
                    GhostButton("Barème officiel", { confirmReset = true }, icon = Icons.Filled.Restore, color = neon.warn)
                }
            }
            if (list.isEmpty()) item { Text("Aucun barème pour $year.", color = neon.textMuted) }
            VehicleType.entries.filter { it != VehicleType.VAN }.forEach { type ->
                val rows = list.filter { it.vehicleType == type }.sortedBy { it.hpMin }
                if (rows.isNotEmpty()) {
                    item(key = "t$type") { Text(if (type == VehicleType.CAR) "Voitures, camionnettes et pick-up" else type.label, style = MaterialTheme.typography.titleSmall, color = neon.text) }
                    items(rows, key = { it.id }) { r ->
                        val b = r.toBand()
                        SwipeToDelete(onDelete = { scope.launch { vm.repo.deleteScale(r.id) }; undo.show("Tranche supprimée") { vm.repo.restoreScale(r.id) } }) {
                            GlassCard(Modifier.fillMaxWidth(), onClick = { edit = r }, accent = neon.violet, contentPadding = PaddingValues(12.dp)) {
                                Row {
                                    Column(Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(b.hpLabel(), style = MaterialTheme.typography.titleSmall, color = neon.text)
                                            if (r.toVerify) StatusBadge("à vérifier", neon.warn)
                                        }
                                        Text("≤ ${r.limit1} km : ${b.formula(1)}", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                                        Text("${r.limit1 + 1} – ${r.limit2} km : ${b.formula(2)}", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                                        Text("> ${r.limit2} km : ${b.formula(3)}", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                                    }
                                    RowMenu(
                                        onEdit = { edit = r },
                                        onDuplicate = { scope.launch { vm.repo.duplicateScale(r.id) } },
                                        onDelete = { scope.launch { vm.repo.deleteScale(r.id) }; undo.show("Tranche supprimée") { vm.repo.restoreScale(r.id) } },
                                        extra = if (r.toVerify) listOf("Marquer comme vérifié" to { scope.launch { vm.repo.saveScale(r.copy(toVerify = false)) }; Unit }) else emptyList(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Rétablir le barème officiel $year ?") },
        text = { Text("Les tranches $year actuelles seront remplacées par les valeurs officielles pré-remplies dans l'application.") },
        confirmButton = { TextButton(onClick = { scope.launch { vm.repo.resetOfficialScales(year) }; confirmReset = false }) { Text("Rétablir") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Annuler") } },
    )

    edit?.let { r0 ->
        var r by remember(r0) { mutableStateOf(r0) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(if (r0.id == 0L) "Nouvelle tranche" else "Tranche de barème") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        FormRow {
                            IntField(r.year, { r = r.copy(year = it ?: r.year) }, "Année", Modifier.weight(1f))
                            DropdownField("Type", VehicleType.entries.filter { it != VehicleType.VAN }, r.vehicleType, { it.label }, { t -> t?.let { r = r.copy(vehicleType = it) } }, Modifier.weight(1.4f))
                        }
                    }
                    item {
                        FormRow {
                            IntField(r.hpMin, { r = r.copy(hpMin = it ?: 0) }, "CV min", Modifier.weight(1f))
                            IntField(r.hpMax, { r = r.copy(hpMax = it ?: 99) }, "CV max", Modifier.weight(1f))
                        }
                    }
                    item {
                        FormRow {
                            IntField(r.limit1, { r = r.copy(limit1 = it ?: 5000) }, "Limite 1", Modifier.weight(1f), suffix = "km")
                            IntField(r.limit2, { r = r.copy(limit2 = it ?: 20000) }, "Limite 2", Modifier.weight(1f), suffix = "km")
                        }
                    }
                    item { Text("Tranche 1 (≤ limite 1)", color = neon.textMuted, style = MaterialTheme.typography.labelMedium) }
                    item { FormRow { DecimalField(r.a1, { r = r.copy(a1 = it ?: 0.0) }, "a", Modifier.weight(1f), decimals = 4); DecimalField(r.b1, { r = r.copy(b1 = it ?: 0.0) }, "b", Modifier.weight(1f), suffix = "€") } }
                    item { Text("Tranche 2", color = neon.textMuted, style = MaterialTheme.typography.labelMedium) }
                    item { FormRow { DecimalField(r.a2, { r = r.copy(a2 = it ?: 0.0) }, "a", Modifier.weight(1f), decimals = 4); DecimalField(r.b2, { r = r.copy(b2 = it ?: 0.0) }, "b", Modifier.weight(1f), suffix = "€") } }
                    item { Text("Tranche 3 (> limite 2)", color = neon.textMuted, style = MaterialTheme.typography.labelMedium) }
                    item { FormRow { DecimalField(r.a3, { r = r.copy(a3 = it ?: 0.0) }, "a", Modifier.weight(1f), decimals = 4); DecimalField(r.b3, { r = r.copy(b3 = it ?: 0.0) }, "b", Modifier.weight(1f), suffix = "€") } }
                    item { SwitchRow("À vérifier", r.toVerify, { r = r.copy(toVerify = it) }) }
                    item {
                        val b = r.toBand()
                        Text(
                            "Exemple : 10 000 km/an → ${Money.format(b.annualAmount(10000.0))}" +
                                if (r0.id != 0L) "\nModifié le ${formatTimestamp(r0.updatedAt)}" else "",
                            style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { scope.launch { vm.repo.saveScale(r) }; edit = null }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { edit = null }) { Text("Annuler") } },
        )
    }
}
