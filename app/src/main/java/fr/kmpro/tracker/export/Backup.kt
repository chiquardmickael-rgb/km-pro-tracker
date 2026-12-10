package fr.kmpro.tracker.export

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import fr.kmpro.tracker.AppContainer
import fr.kmpro.tracker.BuildConfig
import fr.kmpro.tracker.data.AppSettings
import fr.kmpro.tracker.data.Attachment
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.FavoriteRoute
import fr.kmpro.tracker.data.IkState
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.RateScale
import fr.kmpro.tracker.data.TrackPoint
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.data.htCents
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.CategoryKind
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.PaymentMethod
import fr.kmpro.tracker.domain.TripMode
import fr.kmpro.tracker.domain.TripStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupData(
    val format: Int = 1,
    val appVersion: String = "",
    val exportedAt: Long = 0,
    val settings: AppSettings = AppSettings(),
    val vehicles: List<Vehicle> = emptyList(),
    val clients: List<Client> = emptyList(),
    val categories: List<Category> = emptyList(),
    val trips: List<Trip> = emptyList(),
    val trackPoints: List<TrackPoint> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val favorites: List<FavoriteRoute> = emptyList(),
    val scales: List<RateScale> = emptyList(),
)

data class ImportResult(val trips: Int, val expenses: Int, val others: Int) {
    override fun toString() = "$trips déplacement(s), $expenses frais, $others autre(s) élément(s)"
}

class BackupManager(private val context: Context, private val c: AppContainer) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val db get() = c.db

    suspend fun snapshot(): BackupData = BackupData(
        appVersion = BuildConfig.VERSION_NAME,
        exportedAt = System.currentTimeMillis(),
        settings = c.settings.current(),
        vehicles = db.vehicles().all(),
        clients = db.clients().all(),
        categories = db.categories().all(),
        trips = db.trips().all(),
        trackPoints = db.trackPoints().all(),
        expenses = db.expenses().all(),
        attachments = db.attachments().all(),
        favorites = db.favorites().all(),
        scales = db.rateScales().all(),
    )

    suspend fun exportJson(out: OutputStream) {
        out.write(json.encodeToString(BackupData.serializer(), snapshot()).toByteArray(Charsets.UTF_8))
        out.flush()
    }

    /** Sauvegarde complète : data.json + photos/justificatifs, dans un .zip. */
    suspend fun writeZip(out: OutputStream) {
        val data = snapshot()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(json.encodeToString(BackupData.serializer(), data).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            val logo = data.settings.logoPath.takeIf { it.isNotBlank() }
            val paths = (data.attachments.map { it.path } + data.vehicles.mapNotNull { it.photoPath } + listOfNotNull(logo)).distinct()
            paths.forEach { rel ->
                val f = c.files.resolve(rel)
                if (f.exists()) {
                    zip.putNextEntry(ZipEntry("files/$rel"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** Lit une sauvegarde .zip ou un fichier .json. Les fichiers sont copiés dans le dossier privé. */
    suspend fun read(input: InputStream, isZip: Boolean): BackupData {
        if (!isZip) return json.decodeFromString(BackupData.serializer(), input.readBytes().toString(Charsets.UTF_8))
        var data: BackupData? = null
        val root = c.files.root.canonicalFile
        ZipInputStream(input).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                when {
                    e.name == "data.json" -> data = json.decodeFromString(BackupData.serializer(), zip.readBytes().toString(Charsets.UTF_8))
                    e.name.startsWith("files/") && !e.isDirectory -> {
                        val dest = File(root, e.name.removePrefix("files/")).canonicalFile
                        // protection contre les chemins sortant du dossier privé
                        if (dest.path.startsWith(root.path + File.separator)) {
                            dest.parentFile?.mkdirs()
                            dest.outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                zip.closeEntry()
                e = zip.nextEntry
            }
        }
        return data ?: error("Fichier de sauvegarde invalide (data.json absent)")
    }

    /** Remplace toutes les données par celles de la sauvegarde. */
    suspend fun restoreReplace(d: BackupData): ImportResult {
        db.withTransaction {
            db.trackPoints().deleteAll(); db.attachments().deleteAll(); db.expenses().deleteAll(); db.trips().deleteAll()
            db.favorites().deleteAll(); db.vehicles().deleteAll(); db.clients().deleteAll(); db.categories().deleteAll(); db.rateScales().deleteAll()
            db.vehicles().upsertAll(d.vehicles); db.clients().upsertAll(d.clients); db.categories().upsertAll(d.categories)
            db.rateScales().upsertAll(d.scales); db.favorites().upsertAll(d.favorites); db.trips().upsertAll(d.trips)
            db.trackPoints().upsertAll(d.trackPoints); db.expenses().upsertAll(d.expenses); db.attachments().upsertAll(d.attachments)
        }
        c.settings.update { d.settings.copy(seeded = true, autoBackupTreeUri = it.autoBackupTreeUri, autoBackupEnabled = it.autoBackupEnabled) }
        return ImportResult(d.trips.size, d.expenses.size, d.vehicles.size + d.clients.size + d.categories.size + d.scales.size + d.favorites.size)
    }

    /** Fusionne la sauvegarde avec les données existantes (nouveaux identifiants, références conservées). */
    suspend fun restoreMerge(d: BackupData): ImportResult {
        var others = 0
        db.withTransaction {
            val now = System.currentTimeMillis()
            val vehicleMap = HashMap<Long, Long>()
            val existingV = db.vehicles().all().filter { it.deletedAt == null }
            d.vehicles.forEach { v ->
                val same = existingV.firstOrNull { it.name == v.name && it.plate == v.plate }
                vehicleMap[v.id] = same?.id ?: db.vehicles().insert(v.copy(id = 0, isDefault = false)).also { others++ }
            }
            val clientMap = HashMap<Long, Long>()
            val existingC = db.clients().all().filter { it.deletedAt == null }
            d.clients.forEach { cl ->
                clientMap[cl.id] = existingC.firstOrNull { it.name.equals(cl.name, true) }?.id ?: db.clients().insert(cl.copy(id = 0)).also { others++ }
            }
            val catMap = HashMap<Long, Long>()
            val existingK = db.categories().all().filter { it.deletedAt == null }
            d.categories.forEach { k ->
                catMap[k.id] = existingK.firstOrNull { it.kind == k.kind && it.name.equals(k.name, true) }?.id ?: db.categories().insert(k.copy(id = 0)).also { others++ }
            }
            val existingS = db.rateScales().all().filter { it.deletedAt == null }
            d.scales.filter { s -> existingS.none { it.year == s.year && it.vehicleType == s.vehicleType && it.hpMin == s.hpMin && it.hpMax == s.hpMax } }
                .forEach { db.rateScales().insert(it.copy(id = 0)); others++ }
            d.favorites.forEach { f ->
                db.favorites().insert(f.copy(id = 0, clientId = f.clientId?.let { clientMap[it] }, categoryId = f.categoryId?.let { catMap[it] }, vehicleId = f.vehicleId?.let { vehicleMap[it] }))
                others++
            }
            val tripMap = HashMap<Long, Long>()
            d.trips.forEach { t ->
                tripMap[t.id] = db.trips().insert(
                    t.copy(id = 0, clientId = t.clientId?.let { clientMap[it] }, categoryId = t.categoryId?.let { catMap[it] }, vehicleId = t.vehicleId?.let { vehicleMap[it] }, recording = false, updatedAt = now)
                )
            }
            d.trackPoints.forEach { p -> tripMap[p.tripId]?.let { db.trackPoints().insert(p.copy(id = 0, tripId = it)) } }
            val expMap = HashMap<Long, Long>()
            d.expenses.forEach { e ->
                expMap[e.id] = db.expenses().insert(
                    e.copy(id = 0, tripId = e.tripId?.let { tripMap[it] }, categoryId = e.categoryId?.let { catMap[it] }, clientId = e.clientId?.let { clientMap[it] }, updatedAt = now)
                )
            }
            d.attachments.forEach { a ->
                val owner = when (a.ownerType) { OwnerType.TRIP -> tripMap[a.ownerId]; OwnerType.EXPENSE -> expMap[a.ownerId]; OwnerType.VEHICLE -> vehicleMap[a.ownerId] }
                if (owner != null) db.attachments().insert(a.copy(id = 0, ownerId = owner))
            }
        }
        return ImportResult(d.trips.size, d.expenses.size, others)
    }

    // ---------- Tableaux (CSV / Excel) ----------
    fun tripsTable(trips: List<Trip>, vehicles: Map<Long, Vehicle>, clients: Map<Long, Client>, cats: Map<Long, Category>, ik: IkState) = Table(
        "Déplacements",
        listOf(
            "Date", "Heure départ", "Heure arrivée", "Date retour", "Départ", "Arrivée", "Étapes", "Client", "Interlocuteur", "Motif", "Catégorie",
            "Projet", "Bon de commande", "Centre de coût", "Véhicule", "Mode", "Km base", "Aller-retour", "Km déduits", "Km retenus",
            "Indemnité (€)", "Taux moyen (€/km)", "Statut", "Date remboursement", "Refacturable", "Notes", "Créé le", "Modifié le",
        ),
        trips.sortedWith(compareBy({ it.date }, { it.departureMin ?: 0 })).map { t ->
            val r = ik.results[t.id]
            listOf(
                Dates.formatEpochDay(t.date), Dates.formatMinutes(t.departureMin), Dates.formatMinutes(t.arrivalMin), t.returnDate?.let { Dates.formatEpochDay(it) } ?: "",
                t.startPlace, t.endPlace, t.waypoints, t.clientId?.let { clients[it]?.name } ?: "", t.contactPerson, t.purpose, t.categoryId?.let { cats[it]?.name } ?: "",
                t.project, t.orderNumber, t.costCenter, t.vehicleId?.let { vehicles[it]?.name } ?: "", t.mode.label, t.baseKm, if (t.roundTrip) "Oui" else "Non",
                if (t.deductCommute) t.deductionKm else 0.0, t.km, r?.amount ?: 0.0, r?.let { Money.round2(it.effectiveRate * 1000) / 1000 } ?: 0.0, t.status.label,
                t.reimbursedDate?.let { Dates.formatEpochDay(it) } ?: "", if (t.rebillable) "Oui" else "Non", t.notes,
                fr.kmpro.tracker.ui.formatTimestamp(t.createdAt), fr.kmpro.tracker.ui.formatTimestamp(t.updatedAt),
            )
        },
    )

    fun expensesTable(expenses: List<Expense>, trips: Map<Long, Trip>, clients: Map<Long, Client>, cats: Map<Long, Category>) = Table(
        "Frais",
        listOf(
            "Date", "Catégorie", "Libellé", "Établissement", "HT (€)", "Taux TVA (%)", "TVA (€)", "TTC (€)", "Paiement", "À rembourser",
            "Client", "Déplacement", "Couverts", "Invités", "Nuitées", "Petit-déjeuner inclus", "Taxe de séjour (€)", "Paris/IDF",
            "Statut", "Date remboursement", "Refacturable", "Commentaire", "Créé le", "Modifié le",
        ),
        expenses.sortedBy { it.date }.map { e ->
            listOf(
                Dates.formatEpochDay(e.date), e.categoryId?.let { cats[it]?.name } ?: "", e.label, e.supplier, Money.fromCents(e.htCents), e.vatRate,
                Money.fromCents(e.vatCents), Money.fromCents(e.amountCents), e.payment.label, if (e.payment.reimbursable) "Oui" else "Non",
                e.clientId?.let { clients[it]?.name } ?: "", e.tripId?.let { trips[it] }?.let { Dates.formatEpochDay(it.date) + " " + it.startPlace + " → " + it.endPlace } ?: "",
                e.covers?.toDouble(), e.guests, e.nights?.toDouble(), if (e.breakfastIncluded) "Oui" else "Non", Money.fromCents(e.cityTaxCents), if (e.parisArea) "Oui" else "Non",
                e.status.label, e.reimbursedDate?.let { Dates.formatEpochDay(it) } ?: "", if (e.rebillable) "Oui" else "Non", e.comment,
                fr.kmpro.tracker.ui.formatTimestamp(e.createdAt), fr.kmpro.tracker.ui.formatTimestamp(e.updatedAt),
            )
        },
    )

    /** Import d'un CSV exporté par l'application (déplacements ou frais), en fusion. */
    suspend fun importCsv(text: String): ImportResult {
        val rows = CsvWriter.parse(text)
        if (rows.size < 2) return ImportResult(0, 0, 0)
        val h = rows.first().map { it.trim() }
        fun idx(name: String) = h.indexOf(name)
        fun List<String>.v(name: String) = idx(name).let { if (it >= 0 && it < size) this[it].trim() else "" }
        fun num(s: String) = Money.parse(s) ?: 0.0
        val now = System.currentTimeMillis()
        var trips = 0
        var exps = 0
        val cats = db.categories().all().filter { it.deletedAt == null }
        val vehicles = db.vehicles().all().filter { it.deletedAt == null }
        db.withTransaction {
            if ("Km retenus" in h || "Départ" in h) {
                rows.drop(1).forEach { r ->
                    val date = Dates.parse(r.v("Date")) ?: return@forEach
                    val client = c.repository.clientIdFor(r.v("Client"), true)
                    val cat = cats.firstOrNull { it.kind == CategoryKind.TRIP && it.name.equals(r.v("Catégorie"), true) }
                    val veh = vehicles.firstOrNull { it.name.equals(r.v("Véhicule"), true) }
                    val roundTrip = r.v("Aller-retour").equals("Oui", true)
                    val base = num(r.v("Km base")).takeIf { it > 0 } ?: num(r.v("Km retenus")).let { if (roundTrip) it / 2 else it }
                    val deduction = num(r.v("Km déduits"))
                    db.trips().insert(
                        Trip(
                            date = date.toEpochDay(), departureMin = Dates.parseMinutes(r.v("Heure départ")), arrivalMin = Dates.parseMinutes(r.v("Heure arrivée")),
                            returnDate = Dates.parse(r.v("Date retour"))?.toEpochDay(),
                            startPlace = r.v("Départ"), endPlace = r.v("Arrivée"), waypoints = r.v("Étapes"), clientId = client, contactPerson = r.v("Interlocuteur"),
                            purpose = r.v("Motif"), categoryId = cat?.id, project = r.v("Projet"), orderNumber = r.v("Bon de commande"), costCenter = r.v("Centre de coût"),
                            vehicleId = veh?.id, mode = TripMode.MANUAL, baseKm = base, roundTrip = roundTrip, deductCommute = deduction > 0, deductionKm = deduction,
                            status = TripStatus.entries.firstOrNull { it.label == r.v("Statut") } ?: TripStatus.DRAFT,
                            reimbursedDate = Dates.parse(r.v("Date remboursement"))?.toEpochDay(), rebillable = r.v("Refacturable").equals("Oui", true),
                            notes = r.v("Notes"), createdAt = now, updatedAt = now,
                        )
                    )
                    trips++
                }
            } else if ("TTC (€)" in h) {
                rows.drop(1).forEach { r ->
                    val date = Dates.parse(r.v("Date")) ?: return@forEach
                    val cat = cats.firstOrNull { it.kind == CategoryKind.EXPENSE && it.name.equals(r.v("Catégorie"), true) }
                    val ttc = Money.toCents(num(r.v("TTC (€)")))
                    val rate = num(r.v("Taux TVA (%)"))
                    val vatTxt = r.v("TVA (€)")
                    db.expenses().insert(
                        Expense(
                            date = date.toEpochDay(), categoryId = cat?.id, label = r.v("Libellé"), supplier = r.v("Établissement"), amountCents = ttc,
                            vatRate = rate, vatCents = if (vatTxt.isNotBlank()) Money.toCents(num(vatTxt)) else fr.kmpro.tracker.domain.VatBreakdown.fromTtc(ttc, rate).vatCents,
                            payment = PaymentMethod.entries.firstOrNull { it.label == r.v("Paiement") } ?: PaymentMethod.PERSONAL,
                            clientId = c.repository.clientIdFor(r.v("Client"), true), covers = r.v("Couverts").toDoubleOrNull()?.toInt(), guests = r.v("Invités"),
                            nights = r.v("Nuitées").toDoubleOrNull()?.toInt(), breakfastIncluded = r.v("Petit-déjeuner inclus").equals("Oui", true),
                            cityTaxCents = Money.toCents(num(r.v("Taxe de séjour (€)"))), parisArea = r.v("Paris/IDF").equals("Oui", true),
                            status = TripStatus.entries.firstOrNull { it.label == r.v("Statut") } ?: TripStatus.DRAFT,
                            reimbursedDate = Dates.parse(r.v("Date remboursement"))?.toEpochDay(), rebillable = r.v("Refacturable").equals("Oui", true),
                            comment = r.v("Commentaire"), createdAt = now, updatedAt = now,
                        )
                    )
                    exps++
                }
            }
        }
        return ImportResult(trips, exps, 0)
    }

    fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
            if (cur.moveToFirst()) cur.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: ""
}
