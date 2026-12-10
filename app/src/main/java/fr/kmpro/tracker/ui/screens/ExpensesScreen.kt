package fr.kmpro.tracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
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
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.htCents
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.ui.ExpenseRow
import fr.kmpro.tracker.ui.Filters
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.NeonValue
import fr.kmpro.tracker.ui.components.RowMenu
import fr.kmpro.tracker.ui.components.SwipeToDelete
import fr.kmpro.tracker.ui.rememberPhotoCapture
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch

@Composable
fun ExpensesScreen(vm: MainViewModel, onOpen: (Long) -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val expenses by vm.expenses.collectAsState()
    val clients by vm.clients.collectAsState()
    val cats by vm.expenseCategories.collectAsState()
    val vehicles by vm.vehicles.collectAsState()
    val attachments by vm.attachments.collectAsState()
    var filters by remember { mutableStateOf(Filters()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val clientMap = remember(clients) { clients.associateBy { it.id } }
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val filtered = remember(expenses, filters, clientMap) { expenses.filter { filters.matches(it, clientMap, expenseCategoryFilter = true) } }
    val withReceipt = remember(attachments) { attachments.filter { it.ownerType == OwnerType.EXPENSE }.map { it.ownerId }.toSet() }
    val files = KmProApp.instance.container.files

    // Ajout rapide : photo du ticket d'abord, puis saisie du montant
    val quickPhoto = rememberPhotoCapture { file ->
        scope.launch {
            val id = vm.repo.newExpense()
            vm.repo.addAttachment(OwnerType.EXPENSE, id, files.relativePath(file), "image/jpeg", "Ticket")
            onOpen(id)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            NeonTopBar("Frais") {
                IconButton(onClick = { showFilters = !showFilters }) {
                    BadgedBox(badge = { if (filters.activeCount > 0) Badge { Text("${filters.activeCount}") } }) {
                        Icon(Icons.Filled.FilterList, "Filtres", tint = neon.cyan)
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { NeonTextField(filters.query, { filters = filters.copy(query = it) }, "Rechercher (établissement, libellé…)", trailing = { Icon(Icons.Filled.Search, null) }) }
                item { PeriodSelector(filters, { filters = it }) }
                item { AnimatedVisibility(showFilters) { DetailFilters(filters, { filters = it }, clients, cats, vehicles, showVehicle = false) } }
                item {
                    GlassCard(Modifier.fillMaxWidth(), accent = neon.magenta, tilt = false) {
                        Row {
                            NeonValue(Money.formatCents(filtered.sumOf { it.amountCents }), "Total TTC (${filtered.size})", Modifier.weight(1f), color = neon.magenta)
                            NeonValue(Money.formatCents(filtered.sumOf { it.vatCents }), "dont TVA", Modifier.weight(1f), color = neon.violet)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row {
                            NeonValue(Money.formatCents(filtered.sumOf { it.htCents }), "Total HT", Modifier.weight(1f), color = neon.cyan)
                            NeonValue(Money.formatCents(filtered.filter { it.payment.reimbursable }.sumOf { it.amountCents }), "À rembourser", Modifier.weight(1f), color = neon.green)
                        }
                    }
                }
                if (filtered.isEmpty()) item {
                    EmptyState(Icons.Filled.ReceiptLong, "Aucun frais", "Photographiez un ticket ou ajoutez un frais avec le bouton +.")
                }
                items(filtered, key = { it.id }) { e ->
                    SwipeToDelete(onDelete = {
                        scope.launch { vm.repo.deleteExpense(e.id) }
                        undo.show("Frais supprimé (corbeille 30 j)") { vm.repo.restoreExpense(e.id) }
                    }) {
                        ExpenseRow(e, e.categoryId?.let { catMap[it] }, { onOpen(e.id) }, hasReceipt = e.id in withReceipt) {
                            RowMenu(
                                onEdit = { onOpen(e.id) },
                                onDuplicate = { scope.launch { vm.repo.duplicateExpense(e.id)?.let(onOpen) } },
                                onDelete = {
                                    scope.launch { vm.repo.deleteExpense(e.id) }
                                    undo.show("Frais supprimé (corbeille 30 j)") { vm.repo.restoreExpense(e.id) }
                                },
                            )
                        }
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 110.dp), horizontalAlignment = Alignment.End) {
            SmallFloatingActionButton(onClick = quickPhoto, containerColor = neon.magenta, contentColor = neon.bg) {
                Icon(Icons.Filled.PhotoCamera, "Photo du ticket")
            }
            Spacer(Modifier.height(12.dp))
            FloatingActionButton(
                onClick = { scope.launch { onOpen(vm.repo.newExpense()) } },
                containerColor = neon.cyan, contentColor = neon.bg,
            ) { Icon(Icons.Filled.Add, "Nouveau frais") }
        }
    }
}
