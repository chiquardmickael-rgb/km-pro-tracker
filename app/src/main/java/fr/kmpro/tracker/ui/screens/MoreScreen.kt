package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IconBubble
import fr.kmpro.tracker.ui.theme.LocalNeon

data class MoreEntry(val title: String, val subtitle: String, val icon: ImageVector, val color: Color, val route: String)

@Composable
fun MoreScreen(onNavigate: (String) -> Unit) {
    val n = LocalNeon.current
    val entries = listOf(
        MoreEntry("Rapports PDF", "Jour, semaine, mois, année ou dates libres", Icons.Filled.PictureAsPdf, n.green, "reports"),
        MoreEntry("Véhicules", "Puissance fiscale, énergie, cumul annuel", Icons.Filled.DirectionsCar, n.violet, "vehicles"),
        MoreEntry("Clients et catégories", "Listes modifiables", Icons.Filled.Business, n.cyan, "clients"),
        MoreEntry("Trajets favoris", "Trajets récurrents en un clic", Icons.Filled.Star, n.warn, "favorites"),
        MoreEntry("Barèmes kilométriques", "Barème fiscal éditable par année", Icons.Filled.Calculate, n.magenta, "scales"),
        MoreEntry("Recherche globale", "Déplacements et frais", Icons.Filled.Search, n.cyan, "search"),
        MoreEntry("Sauvegarde et exports", "ZIP, CSV, Excel, JSON", Icons.Filled.Backup, n.green, "backup"),
        MoreEntry("Corbeille", "Éléments supprimés (30 jours)", Icons.Filled.Delete, n.error, "trash"),
        MoreEntry("Paramètres", "Profil, taux, plafonds, thème", Icons.Filled.Settings, n.textMuted, "settings"),
    )
    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Plus")
        LazyColumn(contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(entries) { e ->
                GlassCard(Modifier.fillMaxWidth(), accent = e.color, onClick = { onNavigate(e.route) }, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(e.icon, e.color, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(e.title, style = MaterialTheme.typography.titleMedium, color = n.text)
                            Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = n.textMuted)
                        }
                    }
                }
            }
        }
    }
}
