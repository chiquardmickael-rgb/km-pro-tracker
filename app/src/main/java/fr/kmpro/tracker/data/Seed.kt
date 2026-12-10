package fr.kmpro.tracker.data

import fr.kmpro.tracker.domain.CategoryKind
import fr.kmpro.tracker.domain.Energy
import fr.kmpro.tracker.domain.ExpenseCodes
import fr.kmpro.tracker.domain.VehicleType

object Seed {
    val tripCategories = listOf(
        "Visite client" to "client",
        "Prospection" to "prospect",
        "Chantier / intervention" to "construction",
        "SAV" to "service",
        "Livraison" to "delivery",
        "Réunion interne" to "meeting",
        "Rendez-vous fournisseur" to "supplier",
        "Formation" to "school",
        "Salon / séminaire" to "event",
        "Déplacement administratif (banque, poste, administration)" to "bank",
        "Autre" to "other",
    )

    /** (nom, icône, code) */
    val expenseCategories = listOf(
        Triple("Péage", "toll", ExpenseCodes.TOLL),
        Triple("Parking", "parking", ExpenseCodes.PARKING),
        Triple("Petit-déjeuner", "breakfast", ExpenseCodes.MEAL),
        Triple("Déjeuner", "meal", ExpenseCodes.MEAL),
        Triple("Dîner", "dinner", ExpenseCodes.MEAL),
        Triple("Hébergement / hôtel", "hotel", ExpenseCodes.HOTEL),
        Triple("Carburant", "fuel", ExpenseCodes.FUEL),
        Triple("Recharge électrique", "ev", ExpenseCodes.FUEL),
        Triple("Train", "train", ""),
        Triple("Avion", "flight", ""),
        Triple("Taxi / VTC", "taxi", ""),
        Triple("Transports en commun", "bus", ""),
        Triple("Location de véhicule", "rental", ""),
        Triple("Covoiturage", "carpool", ""),
        Triple("Lavage du véhicule", "wash", ""),
        Triple("Petit entretien (mission)", "repair", ""),
        Triple("Fournitures / matériel", "supplies", ""),
        Triple("Frais d'envoi / poste", "mail", ""),
        Triple("Téléphone / Internet", "phone", ""),
        Triple("Visas / frais de dossier", "visa", ""),
        Triple("Pourboires", "tip", ""),
        Triple("Frais bancaires / change", "bank", ""),
        Triple("Autre", "other", ExpenseCodes.OTHER),
    )

    fun categories(now: Long): List<Category> =
        tripCategories.mapIndexed { i, (n, ic) ->
            Category(kind = CategoryKind.TRIP, name = n, icon = ic, position = i, createdAt = now, updatedAt = now)
        } + expenseCategories.mapIndexed { i, (n, ic, code) ->
            Category(kind = CategoryKind.EXPENSE, name = n, icon = ic, code = code, position = i, createdAt = now, updatedAt = now)
        }

    fun exampleVehicle(now: Long) = Vehicle(
        name = "Dodge Ram",
        brand = "Dodge",
        model = "Ram 1500 2016 — V8 5.7 Hemi",
        type = VehicleType.VAN,
        fiscalHp = 7,
        energy = Energy.LPG_PETROL,
        isDefault = true,
        notes = "Puissance fiscale à vérifier sur la carte grise (case P.6).",
        createdAt = now, updatedAt = now,
    )
}
