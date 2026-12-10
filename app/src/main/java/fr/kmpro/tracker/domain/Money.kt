package fr.kmpro.tracker.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

object Money {
    private val FR = Locale.FRANCE

    /** Arrondi au centime (demi supérieur). */
    fun round2(v: Double): Double = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun toCents(euros: Double): Long = BigDecimal.valueOf(euros).setScale(2, RoundingMode.HALF_UP)
        .movePointRight(2).toLong()

    fun fromCents(cents: Long): Double = BigDecimal.valueOf(cents).movePointLeft(2).toDouble()

    fun format(euros: Double): String {
        val nf = NumberFormat.getCurrencyInstance(FR)
        return nf.format(round2(euros)).replace(' ', ' ').replace(' ', ' ')
    }

    fun formatCents(cents: Long): String = format(fromCents(cents))

    fun formatNumber(v: Double, decimals: Int = 2): String {
        val nf = NumberFormat.getNumberInstance(FR)
        nf.minimumFractionDigits = decimals
        nf.maximumFractionDigits = decimals
        return nf.format(v).replace(' ', ' ').replace(' ', ' ')
    }

    fun formatKm(km: Double): String = formatNumber(km, 1) + " km"

    /** Analyse une saisie française ("12,50", "12.5", "1 234,5"). */
    fun parse(text: String): Double? {
        val t = text.trim().replace(" ", "").replace(' '.toString(), "").replace(' '.toString(), "")
            .replace("€", "").replace(',', '.')
        if (t.isEmpty()) return null
        return t.toDoubleOrNull()
    }
}

/** Ventilation TTC / TVA / HT d'un frais, en centimes. */
data class VatBreakdown(val ttcCents: Long, val vatCents: Long) {
    val htCents: Long get() = ttcCents - vatCents

    companion object {
        /** TVA incluse dans un montant TTC pour un taux donné en pourcentage (ex. 20.0). */
        fun fromTtc(ttcCents: Long, ratePercent: Double): VatBreakdown {
            if (ratePercent <= 0.0) return VatBreakdown(ttcCents, 0)
            val ttc = BigDecimal.valueOf(ttcCents)
            val ht = ttc.divide(BigDecimal.ONE + BigDecimal.valueOf(ratePercent).movePointLeft(2), 0, RoundingMode.HALF_UP)
            return VatBreakdown(ttcCents, ttcCents - ht.toLong())
        }
    }
}
