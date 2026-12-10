package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.domain.Energy
import fr.kmpro.tracker.domain.IkCalculator
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.VehicleType
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.rememberPhotoCapture
import fr.kmpro.tracker.ui.components.CategoryIcons
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IconBubble
import fr.kmpro.tracker.ui.components.IntField
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.StatusBadge
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun VehiclesScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val vehicles by vm.vehicles.collectAsState()
    val ik by vm.ik.collectAsState()
    val files = KmProApp.instance.container.files
    val year = LocalDate.now().year
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NeonTopBar("Véhicules", onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (vehicles.isEmpty()) item { EmptyState(Icons.Filled.DirectionsCar, "Aucun véhicule", "Ajoutez votre véhicule avec sa puissance fiscale.") }
                items(vehicles, key = { it.id }) { v ->
                    val summary = ik.years.firstOrNull { it.vehicleId == v.id && it.year == year }
                    SwipeToDelete(onDelete = {
                        scope.launch { vm.repo.deleteVehicle(v.id) }
                        undo.show("Véhicule supprimé") { vm.repo.restoreVehicle(v.id) }
                    }) {
                        GlassCard(Modifier.fillMaxWidth(), onClick = { onOpen(v.id) }, accent = neon.violet) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (v.photoPath != null) AsyncImage(files.resolve(v.photoPath), null, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                                else IconBubble(CategoryIcons.vehicle(v.type), neon.violet, 56.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(v.name.ifBlank { "Véhicule" }, style = MaterialTheme.typography.titleSmall, color = neon.text)
                                    Text(listOf(v.model, v.plate).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge("${v.fiscalHp} CV", neon.cyan)
                                        StatusBadge(v.energy.label, neon.magenta)
                                        if (v.isDefault) StatusBadge("Par défaut", neon.green)
                                    }
                                    if (summary != null) Text(
                                        "$year : ${Money.formatKm(summary.totalKm)} • ${Money.format(summary.annualAmount)}" + (summary.band?.let { " • tranche ${it.tierLabel(summary.tier)}" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall, color = neon.green,
                                    )
                                }
                                RowMenu(
                                    onEdit = { onOpen(v.id) },
                                    onDuplicate = { scope.launch { vm.repo.duplicateVehicle(v.id)?.let(onOpen) } },
                                    onDelete = { scope.launch { vm.repo.deleteVehicle(v.id) }; undo.show("Véhicule supprimé") { vm.repo.restoreVehicle(v.id) } },
                                )
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { scope.launch { onOpen(vm.repo.saveVehicle(Vehicle(name = "Nouveau véhicule", isDefault = vehicles.isEmpty()))) } },
            containerColor = neon.cyan, contentColor = neon.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Filled.Add, "Ajouter un véhicule") }
    }
}

@Composable
fun VehicleEditScreen(vm: MainViewModel, id: Long, onBack: () -> Unit) {
    val neon = LocalNeon.current
    val scales by vm.scales.collectAsState()
    val files = KmProApp.instance.container.files
    var form by remember { mutableStateOf<Vehicle?>(null) }
    LaunchedEffect(id) { form = vm.repo.vehicle(id) }
    LaunchedEffect(form) { val v = form ?: return@LaunchedEffect; delay(400); vm.repo.saveVehicle(v) }
    val latest by rememberUpdatedState(form)
    DisposableEffect(Unit) { onDispose { latest?.let { v -> KmProApp.instance.appScope.launch { vm.repo.saveVehicle(v) } } } }
    val photo = rememberPhotoCapture { f -> form = form?.copy(photoPath = files.relativePath(f)) }

    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Véhicule", onBack = onBack)
        val v = form ?: return@Column
        fun update(x: Vehicle) { form = x }
        val band = IkCalculator.findBand(scales.map { it.toBand() }, LocalDate.now().year, v.type, v.fiscalHp)
        LazyColumn(Modifier.imePadding(), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.violet, tilt = false) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (v.photoPath != null) AsyncImage(files.resolve(v.photoPath), null, Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
                        else IconBubble(CategoryIcons.vehicle(v.type), neon.violet, 96.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            GhostButton("Photo", photo, icon = Icons.Filled.PhotoCamera)
                            if (v.photoPath != null) GhostButton("Retirer", { update(v.copy(photoPath = null)) }, color = neon.error)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    NeonTextField(v.name, { update(v.copy(name = it)) }, "Nom")
                    FormRow {
                        NeonTextField(v.brand, { update(v.copy(brand = it)) }, "Marque", Modifier.weight(1f))
                        NeonTextField(v.plate, { update(v.copy(plate = it.uppercase())) }, "Immatriculation", Modifier.weight(1f))
                    }
                    NeonTextField(v.model, { update(v.copy(model = it)) }, "Modèle / motorisation")
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.violet, tilt = false) {
                    SectionTitle("Caractéristiques fiscales")
                    Text("Type", style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VehicleType.entries.forEach { t -> NeonChip(t.label, v.type == t, { update(v.copy(type = t)) }) }
                    }
                    Spacer(Modifier.height(8.dp))
                    IntField(v.fiscalHp, { update(v.copy(fiscalHp = it ?: 0)) }, "Puissance fiscale (carte grise P.6)", suffix = "CV")
                    Spacer(Modifier.height(6.dp))
                    DropdownField("Énergie", Energy.entries.toList(), v.energy, { it.label }, { e ->
                        e?.let { update(v.copy(energy = it, electricBonus = if (it == Energy.ELECTRIC) true else v.electricBonus)) }
                    })
                    SwitchRow("Majoration de 20 % (véhicule électrique)", v.electricBonus, { update(v.copy(electricBonus = it)) })
                    SwitchRow("Véhicule par défaut", v.isDefault, { update(v.copy(isDefault = it)) }, subtitle = "Proposé pour les nouveaux trajets")
                    NeonTextField(v.notes, { update(v.copy(notes = it)) }, "Notes", singleLine = false)
                    Spacer(Modifier.height(8.dp))
                    if (band != null) Text(
                        "Barème ${band.year} appliqué : ${band.vehicleType.label} ${band.hpLabel()} — " +
                            "${band.formula(1)} | ${band.formula(2)} | ${band.formula(3)}",
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    ) else WarningBox("Aucun barème ${LocalDate.now().year} ne correspond à ce véhicule.")
                    Text("Créé le ${formatTimestamp(v.createdAt)} • modifié le ${formatTimestamp(v.updatedAt)}", color = neon.textMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
