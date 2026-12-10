package fr.kmpro.tracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.htCents
import fr.kmpro.tracker.data.title
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.ExpenseCodes
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.PaymentMethod
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.domain.VatBreakdown
import fr.kmpro.tracker.ui.AttachmentsSection
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.formatTimestamp
import fr.kmpro.tracker.ui.components.AutoCompleteField
import fr.kmpro.tracker.ui.components.DateField
import fr.kmpro.tracker.ui.components.DecimalField
import fr.kmpro.tracker.ui.components.DropdownField
import fr.kmpro.tracker.ui.components.FormRow
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.IntField
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.MoneyField
import fr.kmpro.tracker.ui.components.NeonChip
import fr.kmpro.tracker.ui.components.NeonTextField
import fr.kmpro.tracker.ui.components.NeonValue
import fr.kmpro.tracker.ui.components.SectionTitle
import fr.kmpro.tracker.ui.components.SwitchRow
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Contrôles de plafonds et règles (carburant + barème kilométrique). */
fun expenseWarnings(
    e: Expense, code: String, capMeal: Long, capParis: Long, capProvince: Long, ikMode: IkMode, tripHasIk: Boolean,
): List<String> {
    val w = mutableListOf<String>()
    if (code == ExpenseCodes.FUEL && ikMode != IkMode.REAL_COSTS && (tripHasIk || e.tripId == null)) {
        w += "Attention : le carburant / la recharge est déjà inclus dans l'indemnité kilométrique. " +
            "Le rembourser en plus créerait un double remboursement."
    }
    if (code == ExpenseCodes.MEAL && capMeal > 0) {
        val perCover = e.amountCents / (e.covers ?: 1).coerceAtLeast(1)
        if (perCover > capMeal) w += "Plafond repas dépassé : ${Money.formatCents(perCover)} par couvert (plafond ${Money.formatCents(capMeal)})."
    }
    if (code == ExpenseCodes.HOTEL) {
        val cap = if (e.parisArea) capParis else capProvince
        if (cap > 0) {
            val perNight = (e.amountCents - e.cityTaxCents) / (e.nights ?: 1).coerceAtLeast(1)
            if (perNight > cap) w += "Plafond nuitée ${if (e.parisArea) "Paris" else "province"} dépassé : ${Money.formatCents(perNight)} / nuit (plafond ${Money.formatCents(cap)})."
        }
    }
    return w
}

@Composable
fun ExpenseEditScreen(vm: MainViewModel, expenseId: Long, isNew: Boolean, onBack: () -> Unit, onOpenExpense: (Long) -> Unit) {
    val neon = LocalNeon.current
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val repo = vm.repo
    val settings by vm.settings.collectAsState()
    val cats by vm.expenseCategories.collectAsState()
    val clients by vm.clients.collectAsState()
    val trips by vm.trips.collectAsState()
    val suppliers by vm.suppliers.collectAsState()
    val ik by vm.ik.collectAsState()

    var form by remember { mutableStateOf<Expense?>(null) }
    var clientText by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var deleted by remember { mutableStateOf(false) }

    LaunchedEffect(expenseId) {
        val e = repo.expense(expenseId)
        form = e
        clientText = repo.clientName(e?.clientId)
    }
    suspend fun persist(e: Expense, client: String, final: Boolean) {
        val cid = if (client.isBlank()) null else repo.clientIdFor(client, final) ?: e.clientId
        repo.saveExpense(e.copy(clientId = cid))
    }
    LaunchedEffect(form, clientText) {
        val e = form ?: return@LaunchedEffect
        delay(400)
        if (!deleted) persist(e, clientText, false)
    }
    val latestForm by rememberUpdatedState(form)
    val latestClient by rememberUpdatedState(clientText)
    val latestDeleted by rememberUpdatedState(deleted)
    DisposableEffect(Unit) {
        onDispose {
            val e = latestForm
            val c = latestClient
            if (!latestDeleted) KmProApp.instance.appScope.launch {
                if (e != null) persist(e, c, true)
                if (isNew) repo.discardExpenseIfEmpty(expenseId)
            }
        }
    }

    val e = form
    Column(Modifier.fillMaxSize()) {
        NeonTopBar(if (isNew) "Nouveau frais" else "Frais", onBack = onBack) {
            IconButton(onClick = {
                scope.launch { form?.let { persist(it, clientText, true) }; repo.duplicateExpense(expenseId)?.let(onOpenExpense) }
            }) { Icon(Icons.Filled.ContentCopy, "Dupliquer", tint = neon.cyan) }
            IconButton(onClick = {
                deleted = true
                scope.launch { repo.deleteExpense(expenseId) }
                undo.show("Frais supprimé (corbeille 30 j)") { repo.restoreExpense(expenseId) }
                onBack()
            }) { Icon(Icons.Filled.Delete, "Supprimer", tint = neon.error) }
        }
        if (e == null) return@Column
        val locked = settings.lockSent && (e.status == TripStatus.SENT || e.status == TripStatus.REIMBURSED) && !unlocked
        val enabled = !locked
        val cat = cats.firstOrNull { it.id == e.categoryId }
        val code = cat?.code ?: ""
        fun update(x: Expense) { form = x }
        fun withAmount(x: Expense) = x.copy(vatCents = VatBreakdown.fromTtc(x.amountCents, x.vatRate).vatCents)
        val tripHasIk = e.tripId?.let { (ik.results[it]?.amount ?: 0.0) > 0.0 } ?: false
        val warnings = expenseWarnings(e, code, settings.mealCapCents, settings.hotelParisCapCents, settings.hotelProvinceCapCents, settings.ikMode, tripHasIk)

        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (settings.lockSent && (e.status == TripStatus.SENT || e.status == TripStatus.REIMBURSED)) item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WarningBox(if (locked) "Frais verrouillé (déjà envoyé à la comptabilité)." else "Frais déverrouillé : modifications autorisées.", color = neon.violet)
                    fr.kmpro.tracker.ui.components.GhostButton(if (locked) "Déverrouiller" else "Reverrouiller", { unlocked = !unlocked }, color = neon.violet)
                }
            }
            warnings.forEach { w -> item { WarningBox(w) } }
            item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.magenta, tilt = false) {
                    SectionTitle("Montant")
                    DropdownField("Catégorie", cats, cat, { it.name }, { update(e.copy(categoryId = it?.id, label = if (e.label.isBlank() || e.label == cat?.name) it?.name ?: "" else e.label)) }, enabled = enabled, noneLabel = "—")
                    Spacer(Modifier.height(6.dp))
                    NeonTextField(e.label, { update(e.copy(label = it)) }, "Libellé / nature", enabled = enabled)
                    FormRow {
                        DateField("Date", e.date, { it?.let { d -> update(e.copy(date = d)) } }, Modifier.weight(1f), enabled)
                        MoneyField(e.amountCents, { update(withAmount(e.copy(amountCents = it))) }, "Montant TTC", Modifier.weight(1f), enabled)
                    }
                    Text("Taux de TVA", style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(20.0, 10.0, 5.5, 2.1, 0.0).forEach { r ->
                            NeonChip(Money.formatNumber(r, if (r % 1.0 == 0.0) 0 else 1) + " %", e.vatRate == r, { if (enabled) update(withAmount(e.copy(vatRate = r))) }, color = neon.violet)
                        }
                    }
                    FormRow {
                        DecimalField(e.vatRate, { r -> update(withAmount(e.copy(vatRate = r ?: 0.0))) }, "Taux", Modifier.weight(1f), enabled, "%", 2)
                        MoneyField(e.vatCents, { update(e.copy(vatCents = it.coerceAtMost(e.amountCents))) }, "Montant TVA", Modifier.weight(1f), enabled,
                            supporting = "Modifiable (tickets multi-taux)")
                    }
                    Row {
                        NeonValue(Money.formatCents(e.htCents), "HT", Modifier.weight(1f), color = neon.cyan)
                        NeonValue(Money.formatCents(e.vatCents), "TVA", Modifier.weight(1f), color = neon.violet)
                        NeonValue(Money.formatCents(e.amountCents), "TTC", Modifier.weight(1f), color = neon.magenta)
                    }
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.magenta, tilt = false) {
                    SectionTitle("Paiement")
                    AutoCompleteField(e.supplier, { update(e.copy(supplier = it)) }, "Fournisseur / établissement", suppliers, enabled = enabled)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentMethod.entries.forEach { p -> NeonChip(p.label, e.payment == p, { if (enabled) update(e.copy(payment = p)) }, color = neon.green) }
                    }
                    Text(
                        if (e.payment.reimbursable) "Inclus dans le montant à rembourser." else "Non inclus dans le montant à rembourser (mais présent dans le rapport).",
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    )
                }
            }
            if (code == ExpenseCodes.MEAL) item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.warn, tilt = false) {
                    SectionTitle("Restauration")
                    IntField(e.covers, { update(e.copy(covers = it)) }, "Nombre de couverts", enabled = enabled)
                    NeonTextField(e.guests, { update(e.copy(guests = it)) }, "Invités (repas d'affaires)", enabled = enabled, singleLine = false)
                }
            }
            if (code == ExpenseCodes.HOTEL) item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.warn, tilt = false) {
                    SectionTitle("Hébergement")
                    FormRow {
                        IntField(e.nights, { update(e.copy(nights = it)) }, "Nuitées", Modifier.weight(1f), enabled)
                        MoneyField(e.cityTaxCents, { update(e.copy(cityTaxCents = it)) }, "Taxe de séjour", Modifier.weight(1f), enabled)
                    }
                    SwitchRow("Petit-déjeuner inclus", e.breakfastIncluded, { update(e.copy(breakfastIncluded = it)) }, enabled = enabled)
                    SwitchRow("Paris / Île-de-France", e.parisArea, { update(e.copy(parisArea = it)) }, subtitle = "Détermine le plafond de nuitée appliqué", enabled = enabled)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) {
                    SectionTitle("Rattachement et suivi")
                    val recent = trips.take(200)
                    DropdownField("Déplacement", recent, recent.firstOrNull { it.id == e.tripId }, { Dates.formatEpochDay(it.date) + " — " + it.title },
                        { update(e.copy(tripId = it?.id, clientId = it?.clientId ?: e.clientId)) }, enabled = enabled, noneLabel = "Frais indépendant")
                    Spacer(Modifier.height(6.dp))
                    AutoCompleteField(clientText, { clientText = it }, "Client", clients.map { it.name }, enabled = enabled)
                    Spacer(Modifier.height(6.dp))
                    DropdownField("Statut", TripStatus.entries.toList(), e.status, { it.label }, { s ->
                        s?.let { update(e.copy(status = it, reimbursedDate = if (it == TripStatus.REIMBURSED) (e.reimbursedDate ?: java.time.LocalDate.now().toEpochDay()) else e.reimbursedDate)) }
                    })
                    if (e.status == TripStatus.REIMBURSED) {
                        Spacer(Modifier.height(6.dp))
                        DateField("Date de remboursement", e.reimbursedDate, { update(e.copy(reimbursedDate = it)) }, clearable = true)
                    }
                    SwitchRow("Refacturable au client", e.rebillable, { update(e.copy(rebillable = it)) }, enabled = enabled)
                    NeonTextField(e.comment, { update(e.copy(comment = it)) }, "Commentaire", enabled = enabled, singleLine = false, minLines = 2)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), tilt = false) { AttachmentsSection(vm, OwnerType.EXPENSE, expenseId, enabled, title = "Justificatif (photo du ticket, facture PDF)") }
            }
            item {
                Text("Créé le ${formatTimestamp(e.createdAt)} • modifié le ${formatTimestamp(e.updatedAt)}", color = neon.textMuted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
