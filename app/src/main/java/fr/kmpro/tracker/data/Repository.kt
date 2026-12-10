package fr.kmpro.tracker.data

import androidx.room.withTransaction
import fr.kmpro.tracker.domain.DefaultScales
import fr.kmpro.tracker.domain.IkCalculator
import fr.kmpro.tracker.domain.IkMode
import fr.kmpro.tracker.domain.IkResult
import fr.kmpro.tracker.domain.IkTripInput
import fr.kmpro.tracker.domain.IkYearSummary
import fr.kmpro.tracker.domain.TripKm
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.domain.VatBreakdown
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalTime

/** Kilomètres retenus pour l'indemnisation (A/R et déduction domicile-travail appliqués). */
val Trip.km: Double get() = TripKm.effective(baseKm, roundTrip, if (deductCommute) deductionKm else 0.0)
val Trip.localDate: LocalDate get() = LocalDate.ofEpochDay(date)
val Expense.localDate: LocalDate get() = LocalDate.ofEpochDay(date)
val Expense.htCents: Long get() = amountCents - vatCents
val Trip.title: String get() = when {
    startPlace.isNotBlank() || endPlace.isNotBlank() -> "${startPlace.ifBlank { "?" }} → ${endPlace.ifBlank { "?" }}"
    purpose.isNotBlank() -> purpose
    else -> "Déplacement"
}

enum class TrashType(val label: String) {
    TRIP("Déplacement"), EXPENSE("Frais"), VEHICLE("Véhicule"), CLIENT("Client"),
    CATEGORY("Catégorie"), FAVORITE("Trajet favori"), SCALE("Barème"),
}

data class TrashItem(val type: TrashType, val id: Long, val title: String, val deletedAt: Long)

data class IkState(
    val results: Map<Long, IkResult> = emptyMap(),
    val years: List<IkYearSummary> = emptyList(),
)

class Repository(
    val db: AppDatabase,
    val settings: SettingsStore,
    val files: FileStore,
) {
    private fun now() = System.currentTimeMillis()

    // ---------- Flux observables ----------
    val trips: Flow<List<Trip>> = db.trips().observeActive()
    val expenses: Flow<List<Expense>> = db.expenses().observeActive()
    val vehicles: Flow<List<Vehicle>> = db.vehicles().observeActive()
    val clients: Flow<List<Client>> = db.clients().observeActive()
    val categories: Flow<List<Category>> = db.categories().observeActive()
    val scales: Flow<List<RateScale>> = db.rateScales().observeActive()
    val favorites: Flow<List<FavoriteRoute>> = db.favorites().observeActive()
    val attachments: Flow<List<Attachment>> = db.attachments().observeAll()
    val places: Flow<List<String>> = db.trips().observePlaces()
    val purposes: Flow<List<String>> = db.trips().observePurposes()
    val suppliers: Flow<List<String>> = db.expenses().observeSuppliers()

    val ik: Flow<IkState> = combine(trips, vehicles, scales, settings.flow) { t, v, s, st ->
        computeIk(t, v, s, st)
    }

    val trash: Flow<List<TrashItem>> = combine(
        combine(db.trips().observeTrash(), db.expenses().observeTrash(), db.vehicles().observeTrash()) { a, b, c ->
            a.map { TrashItem(TrashType.TRIP, it.id, it.title + " (" + fr.kmpro.tracker.domain.Dates.formatEpochDay(it.date) + ")", it.deletedAt ?: 0L) } +
                b.map { TrashItem(TrashType.EXPENSE, it.id, it.label.ifBlank { it.supplier.ifBlank { "Frais" } } + " — " + fr.kmpro.tracker.domain.Money.formatCents(it.amountCents), it.deletedAt ?: 0L) } +
                c.map { TrashItem(TrashType.VEHICLE, it.id, it.name, it.deletedAt ?: 0L) }
        },
        combine(db.clients().observeTrash(), db.categories().observeTrash(), db.favorites().observeTrash(), db.rateScales().observeTrash()) { a, b, c, d ->
            a.map { TrashItem(TrashType.CLIENT, it.id, it.name, it.deletedAt ?: 0L) } +
                b.map { TrashItem(TrashType.CATEGORY, it.id, it.name, it.deletedAt ?: 0L) } +
                c.map { TrashItem(TrashType.FAVORITE, it.id, it.name, it.deletedAt ?: 0L) } +
                d.map { TrashItem(TrashType.SCALE, it.id, "Barème ${it.year} ${it.vehicleType.label} ${it.toBand().hpLabel()}", it.deletedAt ?: 0L) }
        },
    ) { x, y -> (x + y).sortedByDescending { it.deletedAt } }

    fun computeIk(t: List<Trip>, v: List<Vehicle>, s: List<RateScale>, st: AppSettings): IkState {
        val byId = v.associateBy { it.id }
        val inputs = t.filter { !it.recording }.mapNotNull { trip ->
            val veh = trip.vehicleId?.let { byId[it] }
            if (st.ikMode == IkMode.SCALE && veh == null) return@mapNotNull null
            IkTripInput(
                tripId = trip.id,
                vehicleId = veh?.id,
                year = trip.localDate.year,
                sortKey = trip.date * 1440 + (trip.departureMin ?: 0),
                km = trip.km,
                vehicleType = veh?.type ?: fr.kmpro.tracker.domain.VehicleType.CAR,
                fiscalHp = veh?.fiscalHp ?: 0,
                electricBonus = veh?.electricBonus ?: false,
            )
        }
        val bands = s.map { it.toBand() }
        return IkState(
            IkCalculator.compute(inputs, bands, st.ik),
            if (st.ikMode == IkMode.SCALE) IkCalculator.yearSummaries(inputs, bands) else emptyList(),
        )
    }

    // ---------- Initialisation ----------
    suspend fun initialize() {
        val st = settings.current()
        if (!st.seeded) {
            val n = now()
            if (db.categories().count() == 0) db.categories().insertAll(Seed.categories(n))
            if (db.rateScales().count() == 0) {
                val year = LocalDate.now().year
                db.rateScales().insertAll((DefaultScales.forYear(year - 1) + DefaultScales.forYear(year)).map { RateScale.fromBand(it, n) })
            }
            if (db.vehicles().all().isEmpty()) db.vehicles().insert(Seed.exampleVehicle(n))
            settings.update { it.copy(seeded = true) }
        }
        // Barème de l'année en cours absent (changement d'année) : duplication de la dernière année connue.
        val year = LocalDate.now().year
        if (db.rateScales().forYear(year).isEmpty()) {
            val last = db.rateScales().all().filter { it.deletedAt == null }.maxOfOrNull { it.year }
            if (last != null) duplicateScaleYear(last, year)
        }
        purgeTrash()
    }

    /** Supprime définitivement les éléments de la corbeille de plus de 30 jours. */
    suspend fun purgeTrash(days: Int = 30) {
        val before = now() - days * 24L * 3600 * 1000
        db.trips().purgeable(before).forEach { hardDeleteTrip(it) }
        db.expenses().purgeable(before).forEach { hardDeleteExpense(it) }
        db.vehicles().purge(before)
        db.clients().purge(before)
        db.categories().purge(before)
        db.favorites().purge(before)
        db.rateScales().purge(before)
    }

    // ---------- Déplacements ----------
    suspend fun trip(id: Long) = db.trips().get(id)
    fun observeTrip(id: Long) = db.trips().observe(id)

    suspend fun newTrip(): Long {
        val st = settings.current()
        val veh = db.vehicles().all().filter { it.deletedAt == null }.let { l -> l.firstOrNull { it.isDefault } ?: l.firstOrNull() }
        val n = now()
        val time = LocalTime.now()
        return db.trips().insert(
            Trip(
                date = LocalDate.now().toEpochDay(),
                departureMin = time.hour * 60 + time.minute,
                vehicleId = veh?.id,
                roundTrip = st.defaultRoundTrip,
                deductCommute = st.deductCommuteByDefault && st.commuteKm > 0,
                deductionKm = if (st.deductCommuteByDefault) st.commuteKm * (if (st.defaultRoundTrip) 2 else 1) else 0.0,
                createdAt = n, updatedAt = n,
            )
        )
    }

    suspend fun newTripFromFavorite(favId: Long): Long? {
        val f = db.favorites().get(favId) ?: return null
        val id = newTrip()
        val t = db.trips().get(id) ?: return null
        val st = settings.current()
        db.trips().update(
            t.copy(
                startPlace = f.startPlace, endPlace = f.endPlace, baseKm = f.baseKm, roundTrip = f.roundTrip,
                clientId = f.clientId, purpose = f.purpose, categoryId = f.categoryId,
                vehicleId = f.vehicleId ?: t.vehicleId,
                deductionKm = if (t.deductCommute) st.commuteKm * (if (f.roundTrip) 2 else 1) else 0.0,
            )
        )
        db.favorites().incrementUse(favId)
        return id
    }

    suspend fun saveTrip(t: Trip): Long {
        val n = now()
        return if (t.id == 0L) db.trips().insert(t.copy(createdAt = n, updatedAt = n))
        else { db.trips().update(t.copy(updatedAt = n)); t.id }
    }

    suspend fun duplicateTrip(id: Long): Long? {
        val t = db.trips().get(id) ?: return null
        val n = now()
        val newId = db.trips().insert(
            t.copy(
                id = 0, date = LocalDate.now().toEpochDay(), status = TripStatus.DRAFT, reimbursedDate = null,
                mode = if (t.mode == fr.kmpro.tracker.domain.TripMode.GPS) fr.kmpro.tracker.domain.TripMode.MANUAL else t.mode,
                recording = false, createdAt = n, updatedAt = n, deletedAt = null,
            )
        )
        return newId
    }

    suspend fun deleteTrip(id: Long) = db.trips().softDelete(id, now())
    suspend fun restoreTrip(id: Long) = db.trips().restore(id)

    suspend fun hardDeleteTrip(id: Long) {
        db.attachments().forOwner(OwnerType.TRIP, id).forEach { files.delete(it.path) }
        db.attachments().deleteFor(OwnerType.TRIP, id)
        db.trackPoints().deleteForTrip(id)
        // les frais rattachés deviennent indépendants
        db.expenses().forTrip(id).forEach { db.expenses().update(it.copy(tripId = null)) }
        db.trips().hardDelete(id)
    }

    /** Supprime un brouillon jamais rempli (ouvert puis quitté sans saisie). */
    suspend fun discardIfEmpty(id: Long) {
        val t = db.trips().get(id) ?: return
        val empty = t.baseKm == 0.0 && t.startPlace.isBlank() && t.endPlace.isBlank() && t.purpose.isBlank() &&
            t.clientId == null && t.notes.isBlank() && t.mode != fr.kmpro.tracker.domain.TripMode.GPS &&
            db.expenses().forTrip(id).isEmpty() && db.attachments().forOwner(OwnerType.TRIP, id).isEmpty()
        if (empty) db.trips().hardDelete(id)
    }

    // ---------- Frais ----------
    suspend fun expense(id: Long) = db.expenses().get(id)
    fun expensesForTrip(tripId: Long) = db.expenses().observeForTrip(tripId)

    suspend fun newExpense(tripId: Long? = null, categoryId: Long? = null): Long {
        val st = settings.current()
        val trip = tripId?.let { db.trips().get(it) }
        val n = now()
        return db.expenses().insert(
            Expense(
                tripId = tripId,
                date = trip?.date ?: LocalDate.now().toEpochDay(),
                categoryId = categoryId,
                clientId = trip?.clientId,
                vatRate = st.defaultVatRate,
                rebillable = trip?.rebillable ?: false,
                createdAt = n, updatedAt = n,
            )
        )
    }

    suspend fun saveExpense(e: Expense): Long {
        val n = now()
        return if (e.id == 0L) db.expenses().insert(e.copy(createdAt = n, updatedAt = n))
        else { db.expenses().update(e.copy(updatedAt = n)); e.id }
    }

    suspend fun duplicateExpense(id: Long): Long? {
        val e = db.expenses().get(id) ?: return null
        val n = now()
        return db.expenses().insert(e.copy(id = 0, status = TripStatus.DRAFT, reimbursedDate = null, createdAt = n, updatedAt = n, deletedAt = null))
    }

    suspend fun deleteExpense(id: Long) = db.expenses().softDelete(id, now())
    suspend fun restoreExpense(id: Long) = db.expenses().restore(id)
    suspend fun hardDeleteExpense(id: Long) {
        db.attachments().forOwner(OwnerType.EXPENSE, id).forEach { files.delete(it.path) }
        db.attachments().deleteFor(OwnerType.EXPENSE, id)
        db.expenses().hardDelete(id)
    }

    suspend fun discardExpenseIfEmpty(id: Long) {
        val e = db.expenses().get(id) ?: return
        if (e.amountCents == 0L && e.supplier.isBlank() && e.label.isBlank() && e.comment.isBlank() &&
            db.attachments().forOwner(OwnerType.EXPENSE, id).isEmpty()
        ) db.expenses().hardDelete(id)
    }

    fun vatFor(amountCents: Long, rate: Double) = VatBreakdown.fromTtc(amountCents, rate).vatCents

    // ---------- Pièces jointes ----------
    fun attachmentsFor(type: OwnerType, ownerId: Long) = db.attachments().observeFor(type, ownerId)
    suspend fun addAttachment(type: OwnerType, ownerId: Long, relativePath: String, mime: String, label: String = ""): Long =
        db.attachments().insert(Attachment(ownerType = type, ownerId = ownerId, path = relativePath, mime = mime, label = label, createdAt = now()))
    suspend fun deleteAttachment(a: Attachment) {
        files.delete(a.path)
        db.attachments().delete(a.id)
    }

    // ---------- Statuts ----------
    suspend fun setTripsStatus(ids: Collection<Long>, status: TripStatus) {
        val n = now()
        val list = ids.mapNotNull { db.trips().get(it) }.map {
            it.copy(status = status, reimbursedDate = if (status == TripStatus.REIMBURSED) (it.reimbursedDate ?: LocalDate.now().toEpochDay()) else it.reimbursedDate, updatedAt = n)
        }
        db.trips().updateAll(list)
    }

    suspend fun setExpensesStatus(ids: Collection<Long>, status: TripStatus) {
        val n = now()
        val list = ids.mapNotNull { db.expenses().get(it) }.map {
            it.copy(status = status, reimbursedDate = if (status == TripStatus.REIMBURSED) (it.reimbursedDate ?: LocalDate.now().toEpochDay()) else it.reimbursedDate, updatedAt = n)
        }
        db.expenses().updateAll(list)
    }

    // ---------- Véhicules ----------
    suspend fun vehicle(id: Long) = db.vehicles().get(id)
    suspend fun saveVehicle(v: Vehicle): Long {
        val n = now()
        if (v.isDefault) db.vehicles().clearDefault()
        return if (v.id == 0L) db.vehicles().insert(v.copy(createdAt = n, updatedAt = n))
        else { db.vehicles().update(v.copy(updatedAt = n)); v.id }
    }
    suspend fun duplicateVehicle(id: Long): Long? = db.vehicles().get(id)?.let {
        val n = now(); db.vehicles().insert(it.copy(id = 0, name = it.name + " (copie)", isDefault = false, createdAt = n, updatedAt = n, deletedAt = null))
    }
    suspend fun deleteVehicle(id: Long) = db.vehicles().softDelete(id, now())
    suspend fun restoreVehicle(id: Long) = db.vehicles().restore(id)

    // ---------- Clients ----------
    suspend fun saveClient(c: Client): Long {
        val n = now()
        return if (c.id == 0L) db.clients().insert(c.copy(createdAt = n, updatedAt = n))
        else { db.clients().update(c.copy(updatedAt = n)); c.id }
    }
    /** Retrouve un client par son nom ou le crée (saisie rapide). */
    suspend fun ensureClient(name: String): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return db.clients().findByName(clean)?.id ?: saveClient(Client(name = clean))
    }
    /** Identifiant du client portant ce nom ; création seulement si [create]. */
    suspend fun clientIdFor(name: String, create: Boolean): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        return db.clients().findByName(clean)?.id ?: if (create) saveClient(Client(name = clean)) else null
    }
    suspend fun clientName(id: Long?): String = id?.let { db.clients().get(it)?.name } ?: ""
    fun trackPoints(tripId: Long) = db.trackPoints().observeForTrip(tripId)
    suspend fun duplicateClient(id: Long): Long? = db.clients().get(id)?.let {
        val n = now(); db.clients().insert(it.copy(id = 0, name = it.name + " (copie)", createdAt = n, updatedAt = n, deletedAt = null))
    }
    suspend fun deleteClient(id: Long) = db.clients().softDelete(id, now())
    suspend fun restoreClient(id: Long) = db.clients().restore(id)

    // ---------- Catégories ----------
    suspend fun saveCategory(c: Category): Long {
        val n = now()
        return if (c.id == 0L) db.categories().insert(c.copy(createdAt = n, updatedAt = n))
        else { db.categories().update(c.copy(updatedAt = n)); c.id }
    }
    suspend fun duplicateCategory(id: Long): Long? = db.categories().get(id)?.let {
        val n = now(); db.categories().insert(it.copy(id = 0, name = it.name + " (copie)", createdAt = n, updatedAt = n, deletedAt = null))
    }
    suspend fun deleteCategory(id: Long) = db.categories().softDelete(id, now())
    suspend fun restoreCategory(id: Long) = db.categories().restore(id)

    // ---------- Favoris ----------
    suspend fun favorite(id: Long) = db.favorites().get(id)
    suspend fun saveFavorite(f: FavoriteRoute): Long {
        val n = now()
        return if (f.id == 0L) db.favorites().insert(f.copy(createdAt = n, updatedAt = n))
        else { db.favorites().update(f.copy(updatedAt = n)); f.id }
    }
    suspend fun favoriteFromTrip(tripId: Long): Long? {
        val t = db.trips().get(tripId) ?: return null
        val name = t.title
        return saveFavorite(
            FavoriteRoute(
                name = name, startPlace = t.startPlace, endPlace = t.endPlace, baseKm = t.baseKm, roundTrip = t.roundTrip,
                clientId = t.clientId, purpose = t.purpose, categoryId = t.categoryId, vehicleId = t.vehicleId,
            )
        )
    }
    suspend fun duplicateFavorite(id: Long): Long? = db.favorites().get(id)?.let {
        val n = now(); db.favorites().insert(it.copy(id = 0, name = it.name + " (copie)", useCount = 0, createdAt = n, updatedAt = n, deletedAt = null))
    }
    suspend fun deleteFavorite(id: Long) = db.favorites().softDelete(id, now())
    suspend fun restoreFavorite(id: Long) = db.favorites().restore(id)

    // ---------- Barèmes ----------
    suspend fun scale(id: Long) = db.rateScales().get(id)
    suspend fun saveScale(r: RateScale): Long {
        val n = now()
        return if (r.id == 0L) db.rateScales().insert(r.copy(createdAt = n, updatedAt = n))
        else { db.rateScales().update(r.copy(updatedAt = n)); r.id }
    }
    suspend fun duplicateScale(id: Long): Long? = db.rateScales().get(id)?.let {
        val n = now(); db.rateScales().insert(it.copy(id = 0, createdAt = n, updatedAt = n, deletedAt = null))
    }
    /** Copie toutes les tranches d'une année vers une autre (si l'année cible est vide). */
    suspend fun duplicateScaleYear(from: Int, to: Int): Int {
        if (db.rateScales().forYear(to).isNotEmpty()) return 0
        val n = now()
        val src = db.rateScales().forYear(from)
        db.rateScales().insertAll(src.map { it.copy(id = 0, year = to, toVerify = true, createdAt = n, updatedAt = n) })
        return src.size
    }
    suspend fun resetOfficialScales(year: Int) {
        db.withTransaction {
            db.rateScales().forYear(year).forEach { db.rateScales().hardDelete(it.id) }
            db.rateScales().insertAll(DefaultScales.forYear(year).map { RateScale.fromBand(it, now()) })
        }
    }
    suspend fun deleteScale(id: Long) = db.rateScales().softDelete(id, now())
    suspend fun restoreScale(id: Long) = db.rateScales().restore(id)

    // ---------- Corbeille ----------
    suspend fun restore(item: TrashItem) = when (item.type) {
        TrashType.TRIP -> restoreTrip(item.id)
        TrashType.EXPENSE -> restoreExpense(item.id)
        TrashType.VEHICLE -> restoreVehicle(item.id)
        TrashType.CLIENT -> restoreClient(item.id)
        TrashType.CATEGORY -> restoreCategory(item.id)
        TrashType.FAVORITE -> restoreFavorite(item.id)
        TrashType.SCALE -> restoreScale(item.id)
    }

    suspend fun deleteForever(item: TrashItem) = when (item.type) {
        TrashType.TRIP -> hardDeleteTrip(item.id)
        TrashType.EXPENSE -> hardDeleteExpense(item.id)
        TrashType.VEHICLE -> db.vehicles().hardDelete(item.id)
        TrashType.CLIENT -> db.clients().hardDelete(item.id)
        TrashType.CATEGORY -> db.categories().hardDelete(item.id)
        TrashType.FAVORITE -> db.favorites().hardDelete(item.id)
        TrashType.SCALE -> db.rateScales().hardDelete(item.id)
    }
}
