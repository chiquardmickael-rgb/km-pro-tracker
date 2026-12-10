package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.AlertDialog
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
import fr.kmpro.tracker.data.TrashItem
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.components.EmptyState
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.StatusBadge
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch

@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit) {
    val neon = LocalNeon.current
    val scope = rememberCoroutineScope()
    val trash by vm.trash.collectAsState()
    var confirm by remember { mutableStateOf<TrashItem?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Corbeille", onBack = onBack) {
            if (trash.isNotEmpty()) IconButton(onClick = { confirmAll = true }) { Icon(Icons.Filled.DeleteSweep, "Vider", tint = neon.error) }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("Les éléments supprimés sont conservés 30 jours puis effacés définitivement.", style = MaterialTheme.typography.bodySmall, color = neon.textMuted) }
            if (trash.isEmpty()) item { EmptyState(Icons.Filled.RestoreFromTrash, "Corbeille vide", "Rien à restaurer.") }
            items(trash, key = { "${it.type}-${it.id}" }) { t ->
                GlassCard(Modifier.fillMaxWidth(), tilt = false, accent = neon.warn, contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            StatusBadge(t.type.label, neon.warn)
                            Text(t.title, style = MaterialTheme.typography.titleSmall, color = neon.text)
                            Text("Supprimé le ${formatTimestamp(t.deletedAt)}", style = MaterialTheme.typography.bodySmall, color = neon.textMuted)
                        }
                        IconButton(onClick = { scope.launch { vm.repo.restore(t) } }) { Icon(Icons.Filled.RestoreFromTrash, "Restaurer", tint = neon.green) }
                        IconButton(onClick = { confirm = t }) { Icon(Icons.Filled.DeleteForever, "Supprimer définitivement", tint = neon.error) }
                    }
                }
            }
        }
    }
    confirm?.let { t ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Supprimer définitivement ?") },
            text = { Text("« ${t.title} » sera effacé sans possibilité de retour.") },
            confirmButton = { TextButton(onClick = { scope.launch { vm.repo.deleteForever(t) }; confirm = null }) { Text("Supprimer", color = neon.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Annuler") } },
        )
    }
    if (confirmAll) AlertDialog(
        onDismissRequest = { confirmAll = false },
        title = { Text("Vider la corbeille ?") },
        text = { Text("${trash.size} élément(s) seront effacés définitivement.") },
        confirmButton = { TextButton(onClick = { val all = trash; scope.launch { all.forEach { vm.repo.deleteForever(it) } }; confirmAll = false }) { Text("Vider", color = neon.error) } },
        dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Annuler") } },
    )
}
