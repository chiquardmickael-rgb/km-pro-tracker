package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.ui.ExpenseRow
import fr.kmpro.tracker.ui.Filters
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.TripRow
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.SectionTitle

/** Recherche globale dans les déplacements et les frais. */
@Composable
fun SearchScreen(vm: MainViewModel, onBack: () -> Unit, onOpenTrip: (Long) -> Unit, onOpenExpense: (Long) -> Unit) {
    val trips by vm.trips.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val clients by vm.clients.collectAsState()
    val cats by vm.categories.collectAsState()
    val ik by vm.ik.collectAsState()
    val attachments by vm.attachments.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    val clientMap = remember(clients) { clients.associateBy { it.id } }
    val catMap = remember(cats) { cats.associateBy { it.id } }
    val f = Filters(query = q)
    val tr = if (q.length < 2) emptyList() else trips.filter { f.matches(it, clientMap) }.take(100)
    val ex = if (q.length < 2) emptyList() else expenses.filter { f.matches(it, clientMap) }.take(100)
    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Recherche", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { NeonTextField(q, { q = it }, "Lieu, client, motif, établissement, n° d'affaire…", trailing = { Icon(Icons.Filled.Search, null) }) }
            if (q.length >= 2 && tr.isEmpty() && ex.isEmpty()) item { EmptyState(Icons.Filled.Search, "Aucun résultat", "Essayez un autre mot-clé.") }
            if (tr.isNotEmpty()) item { SectionTitle("Déplacements (${tr.size})") }
            items(tr, key = { "t${it.id}" }) { t -> TripRow(t, ik.results[t.id], t.clientId?.let { clientMap[it] }, t.categoryId?.let { catMap[it] }, { onOpenTrip(t.id) }) }
            if (ex.isNotEmpty()) item { SectionTitle("Frais (${ex.size})") }
            items(ex, key = { "e${it.id}" }) { e ->
                ExpenseRow(e, e.categoryId?.let { catMap[it] }, { onOpenExpense(e.id) }, hasReceipt = attachments.any { it.ownerType == OwnerType.EXPENSE && it.ownerId == e.id })
            }
            if (q.length < 2) item { Text("Saisissez au moins 2 caractères.") }
        }
    }
}
