package fr.kmpro.tracker.domain

/**
 * Barème kilométrique fiscal officiel (publié par l'administration fiscale, repris par l'URSSAF),
 * en vigueur pour les revenus 2024 et reconduit depuis.
 * À VÉRIFIER chaque année sur impots.gouv.fr / urssaf.fr : toutes les valeurs sont modifiables dans l'app.
 */
object DefaultScales {
    fun forYear(year: Int): List<ScaleBand> = listOf(
        // Voitures (et camionnettes / pick-up)
        ScaleBand(year, VehicleType.CAR, 0, 3, a1 = 0.529, a2 = 0.316, b2 = 1065.0, a3 = 0.370),
        ScaleBand(year, VehicleType.CAR, 4, 4, a1 = 0.606, a2 = 0.340, b2 = 1330.0, a3 = 0.407),
        ScaleBand(year, VehicleType.CAR, 5, 5, a1 = 0.636, a2 = 0.357, b2 = 1395.0, a3 = 0.427),
        ScaleBand(year, VehicleType.CAR, 6, 6, a1 = 0.665, a2 = 0.374, b2 = 1457.0, a3 = 0.447),
        ScaleBand(year, VehicleType.CAR, 7, 99, a1 = 0.697, a2 = 0.394, b2 = 1515.0, a3 = 0.470),
        // Motos (> 50 cm3) : tranches 3 000 / 6 000 km
        ScaleBand(year, VehicleType.MOTO, 0, 2, 3000, 6000, a1 = 0.395, a2 = 0.099, b2 = 891.0, a3 = 0.248),
        ScaleBand(year, VehicleType.MOTO, 3, 5, 3000, 6000, a1 = 0.468, a2 = 0.082, b2 = 1158.0, a3 = 0.275),
        ScaleBand(year, VehicleType.MOTO, 6, 99, 3000, 6000, a1 = 0.606, a2 = 0.079, b2 = 1583.0, a3 = 0.343),
        // Cyclomoteurs (≤ 50 cm3)
        ScaleBand(year, VehicleType.MOPED, 0, 99, 3000, 6000, a1 = 0.315, a2 = 0.079, b2 = 711.0, a3 = 0.198),
        // Vélo : pas de barème fiscal officiel ; taux forfaitaire à définir selon l'employeur.
        ScaleBand(year, VehicleType.BIKE, 0, 99, a1 = 0.25, a2 = 0.25, a3 = 0.25),
    )
}
