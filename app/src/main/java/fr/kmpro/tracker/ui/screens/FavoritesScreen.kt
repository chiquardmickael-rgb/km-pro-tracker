package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.FavoriteRoute
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.vehicleLabel
import fr.kmpro.tracker.ui.components.AutoCompleteField
import fr.kmpro.tracker.ui.components.DecimalField
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IconBubble
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(vm: MainViewModel, onBack: () -> Unit, onOpenTrip: (Long) -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val favorites by vm.favorites.collectAsState()
    val clients by vm.clients.collectAsState()
    val cats by vm.tripCategories.collectAsState()
    val vehicles by vm.vehicles.collectAsState()
    val places by vm.places.collectAsState()
    val purposes by vm.purposes.collectAsState()
    var edit by remember { mutableStateOf<FavoriteRoute?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NeonTopBar("Trajets favoris", onBack = onBack)
            LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (favorites.isEmpty()) item { EmptyState(Icons.Filled.Star, "Aucun favori", "Créez un trajet récurrent (ex. Domicile → Client X) pour le réutiliser en un clic.") }
                items(favorites, key = { it.id }) { f ->
                    SwipeToDelete(onDelete = { scope.launch { vm.repo.deleteFavorite(f.id) }; undo.show("Favori supprimé") { vm.repo.restoreFavorite(f.id) } }) {
                        GlassCard(Modifier.fillMaxWidth(), onClick = { edit = f }, accent = neon.warn, contentPadding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBubble(Icons.Filled.Star, neon.warn)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, style = MaterialTheme.typography.titleSmall, color = neon.text)
                                    Text(
                                        "${f.startPlace} → ${f.endPlace} • ${Money.formatKm(f.baseKm)}" + (if (f.roundTrip) " A/R" else ""),
                                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                                    )
                                }
                                IconButton(onClick = { scope.launch { vm.repo.newTripFromFavorite(f.id)?.let(onOpenTrip) } }) {
                                    Icon(Icons.Filled.PlayArrow, "Créer un déplacement", tint = neon.green)
                                }
                                RowMenu(
                                    onEdit = { edit = f },
                                    onDuplicate = { scope.launch { vm.repo.duplicateFavorite(f.id) } },
                                    onDelete = { scope.launch { vm.repo.deleteFavorite(f.id) }; undo.show("Favori supprimé") { vm.repo.restoreFavorite(f.id) } },
                                )
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { edit = FavoriteRoute(vehicleId = vehicles.firstOrNull { it.isDefault }?.id) },
            containerColor = neon.cyan, contentColor = neon.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Filled.Add, "Ajouter un favori") }
    }

    edit?.let { f0 ->
        var f by remember(f0) { mutableStateOf(f0) }
        var clientText by remember(f0) { mutableStateOf(clients.firstOrNull { it.id == f0.clientId }?.name ?: "") }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(if (f0.id == 0L) "Nouveau favori" else "Trajet favori") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { NeonTextField(f.name, { f = f.copy(name = it) }, "Nom (ex. Domicile → Client X)") }
                    item { AutoCompleteField(f.startPlace, { f = f.copy(startPlace = it) }, "Départ", places) }
                    item { AutoCompleteField(f.endPlace, { f = f.copy(endPlace = it) }, "Arrivée", places) }
                    item { DecimalField(f.baseKm, { f = f.copy(baseKm = it ?: 0.0) }, "Distance (aller)", suffix = "km") }
                    item { SwitchRow("Aller-retour", f.roundTrip, { f = f.copy(roundTrip = it) }) }
                    item { AutoCompleteField(clientText, { clientText = it }, "Client", clients.map { it.name }) }
                    item { AutoCompleteField(f.purpose, { f = f.copy(purpose = it) }, "Motif", purposes) }
                    item { DropdownField("Catégorie", cats, cats.firstOrNull { it.id == f.categoryId }, { it.name }, { f = f.copy(categoryId = it?.id) }, noneLabel = "—") }
                    item { DropdownField("Véhicule", vehicles, vehicles.firstOrNull { it.id == f.vehicleId }, { vehicleLabel(it) }, { f = f.copy(vehicleId = it?.id) }, noneLabel = "Véhicule par défaut") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val cid = vm.repo.clientIdFor(clientText, create = true)
                        vm.repo.saveFavorite(f.copy(clientId = cid, name = f.name.ifBlank { "${f.startPlace} → ${f.endPlace}" }))
                    }
                    edit = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { edit = null }) { Text("Annuler") } },
        )
    }
}
