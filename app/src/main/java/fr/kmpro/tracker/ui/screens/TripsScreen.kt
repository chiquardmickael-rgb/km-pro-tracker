package fr.kmpro.tracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.ui.Filters
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.TripRow
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.Orbitron
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TripsScreen(vm: MainViewModel, onOpen: (Long) -> Unit, onNew: () -> Unit, onFavorites: () -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val trips by vm.trips.collectAsState()
    val ik by vm.ik.collectAsState()
    val clients by vm.clients.collectAsState()
    val cats by vm.tripCategories.collectAsState()
    val vehicles by vm.vehicles.collectAsState()
    var filters by remember { mutableStateOf(Filters()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val clientMap = remember(clients) { clients.associateBy { it.id } }
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val filtered = remember(trips, filters, clientMap) { trips.filter { filters.matches(it, clientMap) } }
    val grouped = remember(filtered) { filtered.groupBy { it.date }.toSortedMap(compareByDescending { it }) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NeonTopBar("Déplacements") {
                IconButton(onClick = onFavorites) { Icon(Icons.Filled.Star, "Trajets favoris", tint = neon.warn) }
                IconButton(onClick = { showFilters = !showFilters }) {
                    BadgedBox(badge = { if (filters.activeCount > 0) Badge { Text("${filters.activeCount}") } }) {
                        Icon(Icons.Filled.FilterList, "Filtres", tint = neon.cyan)
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 160.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    NeonTextField(
                        filters.query, { filters = filters.copy(query = it) }, "Rechercher (lieu, client, motif, n° d'affaire…)",
                        trailing = { Icon(Icons.Filled.Search, null) },
                    )
                }
                item { PeriodSelector(filters, { filters = it }) }
                item {
                    AnimatedVisibility(showFilters) {
                        DetailFilters(filters, { filters = it }, clients, cats, vehicles)
                    }
                }
                item {
                    GlassCard(Modifier.fillMaxWidth(), tilt = false, contentPadding = PaddingValues(12.dp)) {
                        Row {
                            Text("${filtered.size} déplacement(s)", Modifier.weight(1f), color = neon.textMuted, style = MaterialTheme.typography.bodyMedium)
                            Text(Money.formatKm(filtered.sumOf { it.km }), fontFamily = Orbitron, color = neon.cyan)
                            Text("  " + Money.format(filtered.sumOf { ik.results[it.id]?.amount ?: 0.0 }), color = neon.green)
                        }
                    }
                }
                if (filtered.isEmpty()) item {
                    EmptyState(Icons.Filled.Map, "Aucun déplacement", "Ajoutez un déplacement avec le bouton +, un favori ou le GPS.")
                }
                grouped.forEach { (day, list) ->
                    item(key = "h$day") {
                        val d = LocalDate.ofEpochDay(day)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE).replaceFirstChar { it.uppercase() } + " " + Dates.format(d),
                                Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = neon.text,
                            )
                            Text(
                                Money.formatKm(list.sumOf { it.km }) + " • " + Money.format(list.sumOf { ik.results[it.id]?.amount ?: 0.0 }),
                                style = MaterialTheme.typography.labelMedium, color = neon.textMuted,
                            )
                        }
                    }
                    items(list, key = { it.id }) { t ->
                        SwipeToDelete(onDelete = {
                            scope.launch { vm.repo.deleteTrip(t.id) }
                            undo.show("Déplacement supprimé (corbeille 30 j)") { vm.repo.restoreTrip(t.id) }
                        }) {
                            TripRow(t, ik.results[t.id], t.clientId?.let { clientMap[it] }, t.categoryId?.let { catMap[it] }, onClick = { onOpen(t.id) }) {
                                RowMenu(
                                    onEdit = { onOpen(t.id) },
                                    onDuplicate = { scope.launch { vm.repo.duplicateTrip(t.id)?.let(onOpen) } },
                                    onDelete = {
                                        scope.launch { vm.repo.deleteTrip(t.id) }
                                        undo.show("Déplacement supprimé (corbeille 30 j)") { vm.repo.restoreTrip(t.id) }
                                    },
                                    extra = listOf("Ajouter aux favoris" to {
                                        scope.launch { vm.repo.favoriteFromTrip(t.id) }
                                        undo.message("Ajouté aux trajets favoris")
                                    }),
                                )
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onNew,
            containerColor = neon.cyan, contentColor = neon.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 110.dp),
        ) { Icon(Icons.Filled.Add, "Nouveau déplacement") }
    }
}
