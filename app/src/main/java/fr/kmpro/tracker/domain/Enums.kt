package fr.kmpro.tracker.domain

import kotlinx.serialization.Serializable

@Serializable
enum class VehicleType(val label: String) {
    CAR("Voiture"),
    VAN("Camionnette / pick-up"),
    MOTO("Moto"),
    MOPED("Cyclomoteur"),
    BIKE("Vélo");

    /** Type de barème appliqué (les camionnettes suivent le barème automobile). */
    val scaleType: VehicleType get() = if (this == VAN) CAR else this
}

@Serializable
enum class Energy(val label: String) {
    PETROL("Essence"),
    DIESEL("Diesel"),
    LPG("GPL"),
    LPG_PETROL("Bicarburation GPL / essence"),
    HYBRID("Hybride"),
    ELECTRIC("Électrique"),
    NONE("Sans moteur");
}

@Serializable
enum class TripMode(val label: String) { GPS("GPS"), ODOMETER("Compteur"), MANUAL("Manuel") }

@Serializable
enum class TripStatus(val label: String) {
    DRAFT("Brouillon"),
    VALIDATED("Validé"),
    SENT("Envoyé à la compta"),
    REIMBURSED("Remboursé");
}

@Serializable
enum class PaymentMethod(val label: String) {
    PERSONAL("Payé personnellement"),
    COMPANY_CARD("Carte entreprise"),
    CASH("Espèces");

    /** Seuls les frais payés personnellement entrent dans le montant à rembourser. */
    val reimbursable: Boolean get() = this == PERSONAL
}

@Serializable
enum class CategoryKind { TRIP, EXPENSE }

@Serializable
enum class IkMode(val label: String) {
    SCALE("Barème fiscal annuel exact"),
    FIXED_RATE("Taux fixe employeur"),
    REAL_COSTS("Frais réels (sans barème)");
}

/** Codes techniques des catégories de frais (pour les règles particulières : carburant, repas, hôtel). */
object ExpenseCodes {
    const val TOLL = "toll"
    const val PARKING = "parking"
    const val MEAL = "meal"
    const val HOTEL = "hotel"
    const val FUEL = "fuel"
    const val OTHER = "other"
}
