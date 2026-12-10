package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.CategoryKind
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.components.CategoryIcons
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IconBubble
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch

@Composable
fun ClientsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val clients by vm.clients.collectAsState()
    val cats by vm.categories.collectAsState()
    val trips by vm.trips.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editClient by remember { mutableStateOf<Client?>(null) }
    var editCat by remember { mutableStateOf<Category?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NeonTopBar("Clients et catégories", onBack = onBack)
            TabRow(selectedTabIndex = tab, containerColor = neon.bg.copy(alpha = 0f), contentColor = neon.cyan) {
                listOf("Clients", "Catégories trajets", "Catégories frais").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
                }
            }
            if (tab == 0) {
                LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (clients.isEmpty()) item { EmptyState(Icons.Filled.Business, "Aucun client", "Les clients saisis dans les déplacements apparaissent ici.") }
                    items(clients, key = { it.id }) { c ->
                        val km = trips.filter { it.clientId == c.id }.sumOf { it.km }
                        SwipeToDelete(onDelete = { scope.launch { vm.repo.deleteClient(c.id) }; undo.show("Client supprimé") { vm.repo.restoreClient(c.id) } }) {
                            GlassCard(Modifier.fillMaxWidth(), onClick = { editClient = c }, contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBubble(Icons.Filled.Business, neon.cyan)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleSmall, color = neon.text)
                                        Text(listOf(c.department, c.contact, Money.formatKm(km)).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                                    }
                                    RowMenu(
                                        onEdit = { editClient = c },
                                        onDuplicate = { scope.launch { vm.repo.duplicateClient(c.id) } },
                                        onDelete = { scope.launch { vm.repo.deleteClient(c.id) }; undo.show("Client supprimé") { vm.repo.restoreClient(c.id) } },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val kind = if (tab == 1) CategoryKind.TRIP else CategoryKind.EXPENSE
                val list = cats.filter { it.kind == kind }
                LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.id }) { c ->
                        SwipeToDelete(onDelete = { scope.launch { vm.repo.deleteCategory(c.id) }; undo.show("Catégorie supprimée") { vm.repo.restoreCategory(c.id) } }) {
                            GlassCard(Modifier.fillMaxWidth(), onClick = { editCat = c }, accent = neon.magenta, contentPadding = PaddingValues(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBubble(CategoryIcons.get(c.icon), neon.magenta)
                                    Spacer(Modifier.width(10.dp))
                                    Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = neon.text)
                                    RowMenu(
                                        onEdit = { editCat = c },
                                        onDuplicate = { scope.launch { vm.repo.duplicateCategory(c.id) } },
                                        onDelete = { scope.launch { vm.repo.deleteCategory(c.id) }; undo.show("Catégorie supprimée") { vm.repo.restoreCategory(c.id) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = {
                when (tab) {
                    0 -> editClient = Client()
                    1 -> editCat = Category(kind = CategoryKind.TRIP, icon = "client", position = 99)
                    else -> editCat = Category(kind = CategoryKind.EXPENSE, icon = "other", position = 99)
                }
            },
            containerColor = neon.cyan, contentColor = neon.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Icon(Icons.Filled.Add, "Ajouter") }
    }

    editClient?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var dept by remember(c) { mutableStateOf(c.department) }
        var contact by remember(c) { mutableStateOf(c.contact) }
        var address by remember(c) { mutableStateOf(c.address) }
        var notes by remember(c) { mutableStateOf(c.notes) }
        AlertDialog(
            onDismissRequest = { editClient = null },
            title = { Text(if (c.id == 0L) "Nouveau client" else "Client") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeonTextField(name, { name = it }, "Nom / société")
                    NeonTextField(dept, { dept = it }, "Service")
                    NeonTextField(contact, { contact = it }, "Interlocuteur habituel")
                    NeonTextField(address, { address = it }, "Adresse", singleLine = false)
                    NeonTextField(notes, { notes = it }, "Notes", singleLine = false)
                    if (c.id != 0L) Text("Créé le ${formatTimestamp(c.createdAt)} • modifié le ${formatTimestamp(c.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = neon.textMuted)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch { vm.repo.saveClient(c.copy(name = name.trim(), department = dept, contact = contact, address = address, notes = notes)) }
                    editClient = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { editClient = null }) { Text("Annuler") } },
        )
    }

    editCat?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var icon by remember(c) { mutableStateOf(c.icon) }
        AlertDialog(
            onDismissRequest = { editCat = null },
            title = { Text(if (c.id == 0L) "Nouvelle catégorie" else "Catégorie") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonTextField(name, { name = it }, "Libellé")
                    Text("Icône", style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                    LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().size(width = 320.dp, height = 220.dp)) {
                        items(CategoryIcons.all) { (key, vector) ->
                            Box(
                                Modifier.padding(3.dp).size(40.dp).clip(RoundedCornerShape(10.dp)).clickable { icon = key },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(vector, key, tint = if (icon == key) neon.magenta else neon.textMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch { vm.repo.saveCategory(c.copy(name = name.trim(), icon = icon)) }
                    editCat = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { editCat = null }) { Text("Annuler") } },
        )
    }
}
