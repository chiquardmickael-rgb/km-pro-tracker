package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.GeoPoint
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.TripKm
import fr.kmpro.tracker.domain.TripMode
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.ui.AttachmentsSection
import fr.kmpro.tracker.ui.ExpenseRow
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.vehicleLabel
import fr.kmpro.tracker.ui.components.AutoCompleteField
import fr.kmpro.tracker.ui.components.DateField
import fr.kmpro.tracker.ui.components.DecimalField
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.NeonValue
import fr.kmpro.tracker.ui.components.OsmMap
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.components.TimeField
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TripEditScreen(
    vm: MainViewModel,
    tripId: Long,
    isNew: Boolean,
    onBack: () -> Unit,
    onOpenExpense: (Long) -> Unit,
    onOpenTrip: (Long) -> Unit,
) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val repo = vm.repo
    val settings by vm.settings.collectAsState()
    val vehicles by vm.vehicles.collectAsState()
    val clients by vm.clients.collectAsState()
    val cats by vm.tripCategories.collectAsState()
    val expCats by vm.expenseCategories.collectAsState()
    val places by vm.places.collectAsState()
    val purposes by vm.purposes.collectAsState()
    val ik by vm.ik.collectAsState()
    val attachments by vm.attachments.collectAsState()
    val expenses by remember(tripId) { repo.expensesForTrip(tripId) }.collectAsState(initial = emptyList())
    val points by remember(tripId) { repo.trackPoints(tripId) }.collectAsState(initial = emptyList())

    var form by remember { mutableStateOf<Trip?>(null) }
    var clientText by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var deleted by remember { mutableStateOf(false) }

    LaunchedEffect(tripId) {
        val t = repo.trip(tripId)
        form = t
        clientText = repo.clientName(t?.clientId)
    }

    suspend fun persist(f: Trip, client: String, final: Boolean) {
        val cid = if (client.isBlank()) null else repo.clientIdFor(client, create = final) ?: f.clientId
        repo.saveTrip(f.copy(clientId = cid))
    }

    // Enregistrement automatique (pas de bouton « Enregistrer » à oublier)
    LaunchedEffect(form, clientText) {
        val f = form ?: return@LaunchedEffect
        delay(400)
        if (!deleted) persist(f, clientText, final = false)
    }
    val latestForm by rememberUpdatedState(form)
    val latestClient by rememberUpdatedState(clientText)
    val latestDeleted by rememberUpdatedState(deleted)
    DisposableEffect(Unit) {
        onDispose {
            val f = latestForm
            val c = latestClient
            if (!latestDeleted) KmProApp.instance.appScope.launch {
                if (f != null) persist(f, c, final = true)
                if (isNew) repo.discardIfEmpty(tripId)
            }
        }
    }

    val f = form
    Column(Modifier.fillMaxSize()) {
        NeonTopBar(if (isNew) "Nouveau déplacement" else "Déplacement", onBack = onBack) {
            IconButton(onClick = {
                scope.launch { repo.favoriteFromTrip(tripId) }
                undo.message("Ajouté aux trajets favoris")
            }) { Icon(Icons.Filled.Star, "Favori", tint = neon.warn) }
            IconButton(onClick = {
                scope.launch {
                    form?.let { persist(it, clientText, true) }
                    repo.duplicateTrip(tripId)?.let { onOpenTrip(it) }
                }
            }) { Icon(Icons.Filled.ContentCopy, "Dupliquer", tint = neon.cyan) }
            IconButton(onClick = {
                deleted = true
                scope.launch { repo.deleteTrip(tripId) }
                undo.show("Déplacement supprimé (corbeille 30 j)") { repo.restoreTrip(tripId) }
                onBack()
            }) { Icon(Icons.Filled.Delete, "Supprimer", tint = neon.error) }
        }
        if (f == null) return@Column
        val locked = settings.lockSent && (f.status == TripStatus.SENT || f.status == TripStatus.REIMBURSED) && !unlocked
        val enabled = !locked
        fun update(t: Trip) { form = t }
        val result = ik.results[tripId]
        val vehicle = vehicles.firstOrNull { it.id == f.vehicleId }

        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (settings.lockSent && (f.status == TripStatus.SENT || f.status == TripStatus.REIMBURSED)) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen, null, tint = neon.violet)
                    Text(
                        if (locked) "Ligne verrouillée (déjà envoyée à la comptabilité)." else "Ligne déverrouillée : modifications autorisées.",
                        Modifier.weight(1f).padding(horizontal = 8.dp), color = neon.violet, style = MaterialTheme.typography.bodySmall,
                    )
                    GhostButton(if (locked) "Déverrouiller" else "Reverrouiller", { unlocked = !unlocked }, color = neon.violet)
                }
            }
            // Kilomètres
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Kilomètres")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (f.mode == TripMode.GPS) NeonChip("GPS", true, {})
                        NeonChip("Compteur", f.mode == TripMode.ODOMETER, { if (enabled) update(f.copy(mode = TripMode.ODOMETER)) })
                        NeonChip("Manuel", f.mode == TripMode.MANUAL, { if (enabled) update(f.copy(mode = TripMode.MANUAL)) })
                    }
                    Spacer(Modifier.height(8.dp))
                    when (f.mode) {
                        TripMode.GPS -> {
                            Text("Distance mesurée par GPS : ${Money.formatKm(f.baseKm)}", color = neon.text)
                            if (points.size >= 2) {
                                Spacer(Modifier.height(8.dp))
                                OsmMap(points.map { GeoPoint(it.lat, it.lon) }, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)))
                            }
                            DecimalField(f.baseKm, { update(f.copy(baseKm = it ?: 0.0)) }, "Distance corrigée", suffix = "km", enabled = enabled)
                        }
                        TripMode.ODOMETER -> {
                            FormRow {
                                DecimalField(f.odoStart, { v -> update(f.copy(odoStart = v, baseKm = TripKm.fromOdometer(v, f.odoEnd) ?: f.baseKm)) }, "Compteur départ", Modifier.weight(1f), enabled, "km", 1)
                                DecimalField(f.odoEnd, { v -> update(f.copy(odoEnd = v, baseKm = TripKm.fromOdometer(f.odoStart, v) ?: f.baseKm)) }, "Compteur arrivée", Modifier.weight(1f), enabled, "km", 1,
                                    isError = f.odoStart != null && f.odoEnd != null && f.odoEnd < f.odoStart)
                            }
                            Text("Distance : ${Money.formatKm(f.baseKm)}", color = neon.textMuted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            AttachmentsSection(vm, OwnerType.TRIP, tripId, enabled, title = "Photo du compteur (optionnel)", photoLabel = "Compteur")
                        }
                        TripMode.MANUAL -> DecimalField(f.baseKm, { update(f.copy(baseKm = it ?: 0.0)) }, "Distance (aller)", suffix = "km", enabled = enabled)
                    }
                    SwitchRow("Aller-retour", f.roundTrip, { rt ->
                        update(f.copy(roundTrip = rt, deductionKm = if (f.deductCommute) settings.commuteKm * (if (rt) 2 else 1) else f.deductionKm))
                    }, subtitle = "Double automatiquement la distance", enabled = enabled)
                    SwitchRow("Déduire le trajet domicile-travail", f.deductCommute, { on ->
                        update(f.copy(deductCommute = on, deductionKm = if (on && f.deductionKm == 0.0) settings.commuteKm * (if (f.roundTrip) 2 else 1) else f.deductionKm))
                    }, subtitle = if (settings.commuteKm > 0) "Trajet habituel : ${Money.formatKm(settings.commuteKm)} (aller)" else "Distance habituelle à régler dans les paramètres", enabled = enabled)
                    if (f.deductCommute) DecimalField(f.deductionKm, { update(f.copy(deductionKm = it ?: 0.0)) }, "Km déduits", suffix = "km", enabled = enabled)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        NeonValue(Money.formatKm(f.km), "Km indemnisables", Modifier.weight(1f))
                        NeonValue(result?.let { Money.format(it.amount) } ?: "—", "Indemnité", Modifier.weight(1f), color = neon.green)
                    }
                    Spacer(Modifier.height(6.dp))
                    when {
                        settings.ikMode == IkMode.SCALE && vehicle == null -> WarningBox("Choisissez un véhicule pour calculer l'indemnité au barème.")
                        result?.missingScale == true -> WarningBox("Aucun barème pour ce véhicule et cette année : ajoutez-le dans « Barèmes ».")
                        result != null -> {
                            Text(result.detail(), color = neon.textMuted, style = MaterialTheme.typography.bodySmall)
                            if (settings.ikMode == IkMode.SCALE) Text(
                                "Cumul annuel du véhicule : ${Money.formatKm(result.cumBeforeKm)} → ${Money.formatKm(result.cumAfterKm)}",
                                color = neon.textMuted, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            // Quand / où
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Date et lieux")
                    FormRow {
                        DateField("Date", f.date, { it?.let { d -> update(f.copy(date = d)) } }, Modifier.weight(1f), enabled)
                        DateField("Date de retour", f.returnDate, { update(f.copy(returnDate = it)) }, Modifier.weight(1f), enabled, clearable = true)
                    }
                    FormRow {
                        TimeField("Départ", f.departureMin, { update(f.copy(departureMin = it)) }, Modifier.weight(1f), enabled)
                        TimeField("Arrivée", f.arrivalMin, { update(f.copy(arrivalMin = it)) }, Modifier.weight(1f), enabled)
                    }
                    AutoCompleteField(f.startPlace, { update(f.copy(startPlace = it)) }, "Lieu / adresse de départ", places, enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    AutoCompleteField(f.endPlace, { update(f.copy(endPlace = it)) }, "Lieu / adresse d'arrivée", places, enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    NeonTextField(f.waypoints, { update(f.copy(waypoints = it)) }, "Étapes intermédiaires", enabled = enabled, singleLine = false)
                }
            }
            // Motif
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Client et motif")
                    AutoCompleteField(clientText, { clientText = it }, "Client / société / service", clients.map { it.name }, enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    NeonTextField(f.contactPerson, { update(f.copy(contactPerson = it)) }, "Interlocuteur rencontré", enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    AutoCompleteField(f.purpose, { update(f.copy(purpose = it)) }, "Objet / motif du déplacement", purposes, enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    DropdownField("Catégorie", cats, cats.firstOrNull { it.id == f.categoryId }, { it.name }, { update(f.copy(categoryId = it?.id)) }, enabled = enabled, noneLabel = "—")
                    FormRow {
                        NeonTextField(f.project, { update(f.copy(project = it)) }, "Projet / n° d'affaire", Modifier.weight(1f), enabled)
                        NeonTextField(f.orderNumber, { update(f.copy(orderNumber = it)) }, "N° bon de commande", Modifier.weight(1f), enabled)
                    }
                    NeonTextField(f.costCenter, { update(f.copy(costCenter = it)) }, "Centre de coût", enabled = enabled)
                }
            }
            // Véhicule et statut
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Véhicule et suivi")
                    DropdownField("Véhicule utilisé", vehicles, vehicle, { vehicleLabel(it) }, { update(f.copy(vehicleId = it?.id)) }, enabled = enabled, noneLabel = "—")
                    Spacer(Modifier.height(6.dp))
                    DropdownField("Statut", TripStatus.entries.toList(), f.status, { it.label }, { s ->
                        s?.let { update(f.copy(status = it, reimbursedDate = if (it == TripStatus.REIMBURSED) (f.reimbursedDate ?: java.time.LocalDate.now().toEpochDay()) else f.reimbursedDate)) }
                    })
                    if (f.status == TripStatus.REIMBURSED) {
                        Spacer(Modifier.height(6.dp))
                        DateField("Date de remboursement", f.reimbursedDate, { update(f.copy(reimbursedDate = it)) }, clearable = true)
                    }
                    SwitchRow("Refacturable au client", f.rebillable, { update(f.copy(rebillable = it)) }, enabled = enabled)
                    NeonTextField(f.notes, { update(f.copy(notes = it)) }, "Notes", enabled = enabled, singleLine = false, minLines = 2)
                }
            }
            if (f.mode != TripMode.ODOMETER) item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) { AttachmentsSection(vm, OwnerType.TRIP, tripId, enabled) }
            }
            // Frais rattachés
            item {
                SectionTitle("Frais du déplacement (${expenses.size})", action = {
                    GhostButton("Ajouter", {
                        scope.launch {
                            form?.let { persist(it, clientText, true) }
                            onOpenExpense(repo.newExpense(tripId))
                        }
                    }, icon = Icons.Filled.Add, color = neon.magenta, enabled = enabled)
                })
            }
            expenses.forEach { e ->
                item(key = "e${e.id}") {
                    ExpenseRow(e, expCats.firstOrNull { it.id == e.categoryId }, { onOpenExpense(e.id) },
                        hasReceipt = attachments.any { it.ownerType == OwnerType.EXPENSE && it.ownerId == e.id })
                }
            }
            if (expenses.isNotEmpty()) item {
                Text(
                    "Total frais : ${Money.formatCents(expenses.sumOf { it.amountCents })} TTC, dont ${Money.formatCents(expenses.filter { it.payment.reimbursable }.sumOf { it.amountCents })} à rembourser",
                    color = neon.textMuted, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                )
            }
            item {
                Text(
                    "Créé le ${formatTimestamp(f.createdAt)} • modifié le ${formatTimestamp(f.updatedAt)}",
                    color = neon.textMuted, style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
