package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.PeriodType
import fr.kmpro.tracker.domain.Periods
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.gps.TrackStatus
import fr.kmpro.tracker.gps.TrackingState
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.TripRow
import fr.kmpro.tracker.ui.components.Bars3D
import fr.kmpro.tracker.ui.components.ChartEntry
import fr.kmpro.tracker.ui.components.DonutChart
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.HBarList
import fr.kmpro.tracker.ui.components.NeonButton
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.NeonValue
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.Orbitron
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DashboardScreen(
    vm: MainViewModel,
    onStartGps: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onNewTrip: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onTrips: () -> Unit,
    onVehicles: () -> Unit,
) {
    val neon = LocalNeon.current
    val trips by vm.trips.collectAsState()
    val expenses by vm.expenses.collectAsState()
    val ik by vm.ik.collectAsState()
    val clients by vm.clients.collectAsState()
    val categories by vm.categories.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val vehicles by vm.vehicles.collectAsState()
    val settings by vm.settings.collectAsState()
    val tracking by TrackingState.ui.collectAsState()
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf(PeriodType.MONTH) }
    val today = LocalDate.now()
    val clientMap = remember(clients) { clients.associateBy { it.id } }
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val range = Periods.range(period, today)
    val pTrips = trips.filter { range.containsEpochDay(it.date) }
    val pExp = expenses.filter { range.containsEpochDay(it.date) }
    val pKm = pTrips.sumOf { it.km }
    val pIk = pTrips.sumOf { ik.results[it.id]?.amount ?: 0.0 }
    val pExpTotal = pExp.sumOf { it.amountCents }
    // À rembourser (toutes périodes) : IK + frais payés personnellement, non encore remboursés
    val dueIk = trips.filter { it.status != TripStatus.REIMBURSED }.sumOf { ik.results[it.id]?.amount ?: 0.0 }
    val dueExp = expenses.filter { it.status != TripStatus.REIMBURSED && it.payment.reimbursable }.sumOf { it.amountCents }
    val due = dueIk + Money.fromCents(dueExp)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("KM PRO", fontFamily = Orbitron, fontWeight = FontWeight.Black, fontSize = 28.sp, color = neon.cyan,
                        style = MaterialTheme.typography.displaySmall.copy(shadow = androidx.compose.ui.graphics.Shadow(neon.cyan, blurRadius = 24f)))
                    Text(
                        today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE).replaceFirstChar { it.uppercase() } + " " + Dates.format(today) +
                            (if (settings.fullName.isNotBlank()) " • " + settings.fullName else ""),
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    )
                }
                IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Recherche", tint = neon.cyan) }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Paramètres", tint = neon.cyan) }
            }
        }
        // Montant à rembourser
        item {
            GlassCard(Modifier.fillMaxWidth(), accent = neon.green, glow = true) {
                Text("MONTANT À REMBOURSER", style = MaterialTheme.typography.labelMedium, color = neon.textMuted, fontFamily = Orbitron)
                Spacer(Modifier.height(4.dp))
                NeonValue(Money.format(due), "IK ${Money.format(dueIk)} + frais ${Money.formatCents(dueExp)}", color = neon.green, big = true)
            }
        }
        // Raccourcis
        item {
            GlassCard(Modifier.fillMaxWidth(), accent = neon.magenta) {
                if (tracking.status != TrackStatus.IDLE) {
                    NeonButton(
                        "Trajet en cours • " + Money.formatKm(tracking.distanceM / 1000), onStartGps,
                        Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, color = neon.magenta, color2 = neon.violet,
                    )
                } else {
                    NeonButton("Démarrer un trajet", onStartGps, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow)
                }
                Spacer(Modifier.height(10.dp))
                GhostButton("Saisie rapide d'un déplacement", onNewTrip, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                if (favorites.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Trajets favoris", style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(favorites, key = { it.id }) { f ->
                            GhostButton(f.name.ifBlank { "${f.startPlace} → ${f.endPlace}" }, {
                                scope.launch { vm.repo.newTripFromFavorite(f.id)?.let(onOpenTrip) }
                            }, icon = Icons.Filled.Star, color = neon.warn)
                        }
                    }
                }
            }
        }
        if (vehicles.isEmpty()) item { WarningBox("Ajoutez un véhicule pour calculer les indemnités au barème.", Modifier.padding(top = 4.dp)) }
        // Statistiques de période
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PeriodType.DAY, PeriodType.WEEK, PeriodType.MONTH, PeriodType.YEAR).forEach { p ->
                    NeonChip(p.label, period == p, { period = p })
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(range.label().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                Spacer(Modifier.height(8.dp))
                Row {
                    NeonValue(Money.formatKm(pKm), "${pTrips.size} déplacement(s)", Modifier.weight(1f), color = neon.cyan)
                    NeonValue(Money.format(pIk), if (settings.ikMode == IkMode.REAL_COSTS) "Frais réels" else "Indemnités km", Modifier.weight(1f), color = neon.green)
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    NeonValue(Money.formatCents(pExpTotal), "${pExp.size} frais (TTC)", Modifier.weight(1f), color = neon.magenta)
                    NeonValue(Money.format(pIk + Money.fromCents(pExp.filter { it.payment.reimbursable }.sumOf { it.amountCents })), "Total à rembourser", Modifier.weight(1f), color = neon.warn)
                }
            }
        }
        // Cumul annuel par véhicule
        val year = today.year
        val yearSummaries = ik.years.filter { it.year == year }
        if (yearSummaries.isNotEmpty()) item {
            GlassCard(Modifier.fillMaxWidth(), accent = neon.violet, onClick = onVehicles) {
                SectionTitle("Cumul $year par véhicule")
                yearSummaries.forEach { s ->
                    val v = vehicles.firstOrNull { it.id == s.vehicleId }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v?.name ?: "Véhicule", style = MaterialTheme.typography.titleSmall, color = neon.text)
                            Text(
                                s.band?.let { "Tranche ${it.tierLabel(s.tier)} • ${it.formula(s.tier)}" } ?: "Aucun barème pour $year",
                                style = MaterialTheme.typography.bodySmall, color = if (s.band == null) neon.warn else neon.textMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.formatKm(s.totalKm), fontFamily = Orbitron, color = neon.cyan, style = MaterialTheme.typography.bodyMedium)
                            Text(Money.format(s.annualAmount), color = neon.green, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        // Graphiques
        item {
            val months = (1..12).map { m ->
                val km = trips.filter { val d = LocalDate.ofEpochDay(it.date); d.year == year && d.monthValue == m }.sumOf { it.km }
                ChartEntry(java.time.Month.of(m).getDisplayName(TextStyle.NARROW, Locale.FRANCE), km)
            }
            GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                SectionTitle("Kilomètres par mois — $year")
                Bars3D(months, highlightIndex = today.monthValue - 1)
            }
        }
        item {
            val yExp = expenses.filter { LocalDate.ofEpochDay(it.date).year == year }
            val byCat = yExp.groupBy { it.categoryId }.map { (cid, l) -> ChartEntry(cid?.let { catMap[it]?.name } ?: "Sans catégorie", Money.fromCents(l.sumOf { it.amountCents })) }
                .sortedByDescending { it.value }
            if (byCat.isNotEmpty()) GlassCard(Modifier.fillMaxWidth(), accent = neon.magenta, tilt = false) {
                SectionTitle("Répartition des frais — $year")
                DonutChart(byCat, centerText = Money.format(byCat.sumOf { it.value }), valueFormat = { Money.format(it) })
            }
        }
        item {
            val yTrips = trips.filter { LocalDate.ofEpochDay(it.date).year == year && it.clientId != null }
            val top = yTrips.groupBy { it.clientId }.map { (cid, l) -> ChartEntry(clientMap[cid]?.name ?: "?", l.sumOf { it.km }) }
                .sortedByDescending { it.value }.take(5)
            if (top.isNotEmpty()) GlassCard(Modifier.fillMaxWidth(), accent = neon.violet, tilt = false) {
                SectionTitle("Top clients (km) — $year")
                HBarList(top, { Money.formatKm(it) })
            }
        }
        item { SectionTitle("Derniers déplacements", action = { GhostButton("Tout voir", onTrips) }) }
        if (trips.isEmpty()) item {
            Text("Aucun déplacement pour l'instant. Démarrez un trajet GPS ou faites une saisie rapide.", color = neon.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
        items(trips.take(5), key = { it.id }) { t ->
            TripRow(t, ik.results[t.id], t.clientId?.let { clientMap[it] }, t.categoryId?.let { catMap[it] }, onClick = { onOpenTrip(t.id) })
        }
        item { Spacer(Modifier.width(1.dp)) }
    }
}
