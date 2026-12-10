package fr.kmpro.tracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import fr.kmpro.tracker.domain.CategoryKind
import fr.kmpro.tracker.domain.Energy
import fr.kmpro.tracker.domain.PaymentMethod
import fr.kmpro.tracker.domain.ScaleBand
import fr.kmpro.tracker.domain.TripMode
import fr.kmpro.tracker.domain.TripStatus
import fr.kmpro.tracker.domain.VehicleType
import kotlinx.serialization.Serializable

/*
 * Toutes les entités portent createdAt / updatedAt (historique) et deletedAt (corbeille : null = actif).
 * Les dates « métier » sont stockées en jours depuis l'époque (LocalDate.toEpochDay), les heures en minutes.
 * Les montants sont en centimes.
 */

@Serializable
@Entity(tableName = "vehicles")
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val brand: String = "",
    val model: String = "",
    val plate: String = "",
    val type: VehicleType = VehicleType.CAR,
    val fiscalHp: Int = 5,
    val energy: Energy = Energy.PETROL,
    val electricBonus: Boolean = false,
    val photoPath: String? = null,
    val isDefault: Boolean = false,
    val notes: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "clients")
data class Client(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val department: String = "",
    val contact: String = "",
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "categories", indices = [Index("kind")])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: CategoryKind = CategoryKind.TRIP,
    val name: String = "",
    /** Nom d'icône (voir ui.components.CategoryIcons). */
    val icon: String = "other",
    /** Code technique optionnel (carburant, repas, hôtel…) utilisé pour les règles de contrôle. */
    val code: String = "",
    val position: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "trips", indices = [Index("date"), Index("clientId"), Index("vehicleId")])
data class Trip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long = 0,
    val departureMin: Int? = null,
    val arrivalMin: Int? = null,
    val returnDate: Long? = null,
    val startPlace: String = "",
    val endPlace: String = "",
    val waypoints: String = "",
    val clientId: Long? = null,
    val contactPerson: String = "",
    val purpose: String = "",
    val categoryId: Long? = null,
    val project: String = "",
    val orderNumber: String = "",
    val costCenter: String = "",
    val vehicleId: Long? = null,
    val mode: TripMode = TripMode.MANUAL,
    val odoStart: Double? = null,
    val odoEnd: Double? = null,
    /** Distance de base : un aller (mode manuel / compteur) ou distance mesurée (GPS). */
    val baseKm: Double = 0.0,
    val roundTrip: Boolean = false,
    val deductCommute: Boolean = false,
    val deductionKm: Double = 0.0,
    val status: TripStatus = TripStatus.DRAFT,
    val reimbursedDate: Long? = null,
    val rebillable: Boolean = false,
    val notes: String = "",
    val durationSec: Long = 0,
    /** true pendant un enregistrement GPS non terminé (reprise après arrêt de l'app). */
    val recording: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "track_points", indices = [Index("tripId")])
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long = 0,
    val timeMs: Long = 0,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val accuracy: Float = 0f,
    /** Début d'un nouveau segment (après une pause). */
    val segmentStart: Boolean = false,
)

@Serializable
@Entity(tableName = "expenses", indices = [Index("date"), Index("tripId"), Index("categoryId")])
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long? = null,
    val date: Long = 0,
    val categoryId: Long? = null,
    val label: String = "",
    val amountCents: Long = 0,
    val vatRate: Double = 20.0,
    val vatCents: Long = 0,
    val supplier: String = "",
    val payment: PaymentMethod = PaymentMethod.PERSONAL,
    val clientId: Long? = null,
    val comment: String = "",
    /** Restauration */
    val covers: Int? = null,
    val guests: String = "",
    /** Hébergement */
    val nights: Int? = null,
    val breakfastIncluded: Boolean = false,
    val cityTaxCents: Long = 0,
    val parisArea: Boolean = false,
    val status: TripStatus = TripStatus.DRAFT,
    val reimbursedDate: Long? = null,
    val rebillable: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
enum class OwnerType { TRIP, EXPENSE, VEHICLE }

@Serializable
@Entity(tableName = "attachments", indices = [Index("ownerType", "ownerId")])
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: OwnerType = OwnerType.EXPENSE,
    val ownerId: Long = 0,
    /** Chemin relatif au dossier privé « files/ » de l'app. */
    val path: String = "",
    val mime: String = "image/jpeg",
    val label: String = "",
    val createdAt: Long = 0,
)

@Serializable
@Entity(tableName = "favorites")
data class FavoriteRoute(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val startPlace: String = "",
    val endPlace: String = "",
    val baseKm: Double = 0.0,
    val roundTrip: Boolean = false,
    val clientId: Long? = null,
    val purpose: String = "",
    val categoryId: Long? = null,
    val vehicleId: Long? = null,
    val useCount: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
)

@Serializable
@Entity(tableName = "rate_scales", indices = [Index("year")])
data class RateScale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val year: Int = 0,
    val vehicleType: VehicleType = VehicleType.CAR,
    val hpMin: Int = 0,
    val hpMax: Int = 99,
    val limit1: Int = 5000,
    val limit2: Int = 20000,
    val a1: Double = 0.0, val b1: Double = 0.0,
    val a2: Double = 0.0, val b2: Double = 0.0,
    val a3: Double = 0.0, val b3: Double = 0.0,
    val toVerify: Boolean = true,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
) {
    fun toBand() = ScaleBand(year, vehicleType, hpMin, hpMax, limit1, limit2, a1, b1, a2, b2, a3, b3)

    companion object {
        fun fromBand(b: ScaleBand, now: Long) = RateScale(
            year = b.year, vehicleType = b.vehicleType, hpMin = b.hpMin, hpMax = b.hpMax,
            limit1 = b.limit1, limit2 = b.limit2, a1 = b.a1, b1 = b.b1, a2 = b.a2, b2 = b.b2, a3 = b.a3, b3 = b.b3,
            toVerify = true, createdAt = now, updatedAt = now,
        )
    }
}
