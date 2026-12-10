package fr.kmpro.tracker.domain

/**
 * Une tranche de barème kilométrique pour une année, un type de véhicule et une plage de puissance fiscale.
 * Montant annuel pour une distance d :
 *   d ≤ limit1           : d × a1 + b1
 *   limit1 < d ≤ limit2  : d × a2 + b2
 *   d > limit2           : d × a3 + b3
 */
data class ScaleBand(
    val year: Int,
    val vehicleType: VehicleType,
    val hpMin: Int,
    val hpMax: Int,
    val limit1: Int = 5000,
    val limit2: Int = 20000,
    val a1: Double, val b1: Double = 0.0,
    val a2: Double, val b2: Double = 0.0,
    val a3: Double, val b3: Double = 0.0,
) {
    fun matches(type: VehicleType, hp: Int): Boolean =
        type.scaleType == vehicleType && hp >= hpMin && hp <= hpMax

    fun tierOf(d: Double): Int = when {
        d <= limit1 -> 1
        d <= limit2 -> 2
        else -> 3
    }

    fun annualAmount(d: Double): Double = when (tierOf(d)) {
        1 -> d * a1 + b1
        2 -> d * a2 + b2
        else -> d * a3 + b3
    }

    fun formula(tier: Int): String {
        val (a, b) = when (tier) { 1 -> a1 to b1; 2 -> a2 to b2; else -> a3 to b3 }
        val aStr = Money.formatNumber(a, 3)
        return if (b == 0.0) "d × $aStr" else "d × $aStr + ${Money.formatNumber(b, 0)}"
    }

    fun tierLabel(tier: Int): String = when (tier) {
        1 -> "jusqu'à ${limit1} km"
        2 -> "de ${limit1 + 1} à ${limit2} km"
        else -> "au-delà de ${limit2} km"
    }

    fun hpLabel(): String = when {
        hpMin <= 0 && hpMax >= 99 -> "toutes puissances"
        hpMin <= 0 -> "≤ $hpMax CV"
        hpMax >= 99 -> "≥ $hpMin CV"
        hpMin == hpMax -> "$hpMin CV"
        else -> "$hpMin à $hpMax CV"
    }
}

/** Entrée de calcul pour un trajet. */
data class IkTripInput(
    val tripId: Long,
    val vehicleId: Long?,
    val year: Int,
    /** Clé de tri chronologique (jour, minute de départ, id). */
    val sortKey: Long,
    val km: Double,
    val vehicleType: VehicleType,
    val fiscalHp: Int,
    val electricBonus: Boolean,
)

data class IkResult(
    val tripId: Long,
    val km: Double,
    val amount: Double,
    val cumBeforeKm: Double,
    val cumAfterKm: Double,
    val tier: Int,
    val mode: IkMode,
    val band: ScaleBand?,
    val electricBonus: Boolean,
    val missingScale: Boolean = false,
) {
    /** Taux moyen appliqué (€/km). */
    val effectiveRate: Double get() = if (km > 0) amount / km else 0.0

    /** Détail lisible du calcul : km × taux = montant. */
    fun detail(): String {
        val base = "${Money.formatNumber(km, 1)} km × ${Money.formatNumber(effectiveRate, 4)} €/km = ${Money.format(amount)}"
        return when (mode) {
            IkMode.REAL_COSTS -> "Frais réels : pas d'indemnité kilométrique"
            IkMode.FIXED_RATE -> "$base (taux employeur)"
            IkMode.SCALE -> if (missingScale || band == null) "Aucun barème pour ce véhicule / cette année" else
                "$base — tranche ${band.tierLabel(tier)} (${band.formula(tier)})" + (if (electricBonus) " +20 % électrique" else "")
        }
    }
}

data class IkYearSummary(
    val vehicleId: Long?,
    val year: Int,
    val totalKm: Double,
    val annualAmount: Double,
    val tier: Int,
    val band: ScaleBand?,
)

data class IkSettings(
    val mode: IkMode = IkMode.SCALE,
    val fixedRatePerKm: Double = 0.0,
)

object IkCalculator {
    const val ELECTRIC_BONUS = 1.20

    fun findBand(scales: List<ScaleBand>, year: Int, type: VehicleType, hp: Int): ScaleBand? =
        scales.firstOrNull { it.year == year && it.matches(type, hp) }

    /** Montant annuel du barème pour un cumul donné (majoration électrique incluse). */
    fun annual(band: ScaleBand, km: Double, electric: Boolean): Double =
        band.annualAmount(km) * if (electric) ELECTRIC_BONUS else 1.0

    /**
     * Calcule l'indemnité de chaque trajet.
     * Mode barème : les trajets sont regroupés par véhicule et par année civile, triés chronologiquement ;
     * l'indemnité d'un trajet = f(cumul après) − f(cumul avant). La somme de l'année vaut donc exactement
     * le montant annuel du barème : la régularisation (changement de tranche) est intégrée au fil de l'eau.
     */
    fun compute(trips: List<IkTripInput>, scales: List<ScaleBand>, settings: IkSettings): Map<Long, IkResult> {
        val out = HashMap<Long, IkResult>()
        trips.groupBy { it.vehicleId to it.year }.forEach { (_, group) ->
            var cum = 0.0
            var amountsSoFar = 0.0
            for (t in group.sortedWith(compareBy({ it.sortKey }, { it.tripId }))) {
                val before = cum
                val after = cum + t.km
                cum = after
                val res = when (settings.mode) {
                    IkMode.REAL_COSTS -> IkResult(t.tripId, t.km, 0.0, before, after, 0, settings.mode, null, false)
                    IkMode.FIXED_RATE -> IkResult(t.tripId, t.km, Money.round2(t.km * settings.fixedRatePerKm), before, after, 0, settings.mode, null, false)
                    IkMode.SCALE -> {
                        val band = findBand(scales, t.year, t.vehicleType, t.fiscalHp)
                        if (band == null) {
                            IkResult(t.tripId, t.km, 0.0, before, after, 0, settings.mode, null, false, missingScale = true)
                        } else {
                            // Arrondi cumulatif : la somme des trajets arrondis = montant annuel arrondi.
                            val target = Money.round2(annual(band, after, t.electricBonus))
                            val amount = Money.round2(target - amountsSoFar)
                            amountsSoFar = target
                            IkResult(t.tripId, t.km, amount, before, after, band.tierOf(after), settings.mode, band, t.electricBonus)
                        }
                    }
                }
                out[t.tripId] = res
            }
        }
        return out
    }

    fun yearSummaries(trips: List<IkTripInput>, scales: List<ScaleBand>, electricByVehicle: Map<Long?, Boolean> = emptyMap()): List<IkYearSummary> =
        trips.groupBy { it.vehicleId to it.year }.map { (key, group) ->
            val total = group.sumOf { it.km }
            val first = group.first()
            val band = findBand(scales, key.second, first.vehicleType, first.fiscalHp)
            val electric = electricByVehicle[key.first] ?: first.electricBonus
            IkYearSummary(
                key.first, key.second, total,
                band?.let { Money.round2(annual(it, total, electric)) } ?: 0.0,
                band?.tierOf(total) ?: 0, band,
            )
        }
}

/** Calcul des kilomètres retenus pour un trajet. */
object TripKm {
    /**
     * @param baseKm distance d'un aller (ou distance totale GPS)
     * @param roundTrip double la distance
     * @param deductionKm kilomètres domicile-travail à déduire (déjà calculés)
     */
    fun effective(baseKm: Double, roundTrip: Boolean, deductionKm: Double): Double {
        val gross = if (roundTrip) baseKm * 2 else baseKm
        return Money.round2((gross - deductionKm).coerceAtLeast(0.0))
    }

    fun fromOdometer(start: Double?, end: Double?): Double? =
        if (start != null && end != null && end >= start) end - start else null
}
