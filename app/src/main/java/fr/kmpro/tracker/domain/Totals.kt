package fr.kmpro.tracker.domain

/** Ligne de frais réduite aux informations nécessaires aux totaux. */
data class ExpenseLine(
    val ttcCents: Long,
    val vatCents: Long,
    val reimbursable: Boolean,
    val reimbursed: Boolean,
)

/** Ligne d'indemnité kilométrique. */
data class IkLine(val km: Double, val amount: Double, val reimbursed: Boolean)

data class ReportTotals(
    val km: Double,
    val ikTotal: Double,
    val ttcCents: Long,
    val vatCents: Long,
    val htCents: Long,
    /** Frais payés personnellement (à rembourser). */
    val reimbursableExpCents: Long,
    /** Frais non remboursables (carte entreprise, espèces). */
    val nonReimbursableExpCents: Long,
    /** Total à rembourser = IK + frais payés personnellement. */
    val toReimburse: Double,
    /** Déjà remboursé (lignes au statut « Remboursé »). */
    val alreadyReimbursed: Double,
) {
    val remaining: Double get() = Money.round2(toReimburse - alreadyReimbursed)

    companion object {
        fun of(ik: List<IkLine>, expenses: List<ExpenseLine>): ReportTotals {
            val ikTotal = Money.round2(ik.sumOf { it.amount })
            val reimbursable = expenses.filter { it.reimbursable }.sumOf { it.ttcCents }
            val ttc = expenses.sumOf { it.ttcCents }
            val vat = expenses.sumOf { it.vatCents }
            val alreadyIk = ik.filter { it.reimbursed }.sumOf { it.amount }
            val alreadyExp = expenses.filter { it.reimbursable && it.reimbursed }.sumOf { it.ttcCents }
            return ReportTotals(
                km = Money.round2(ik.sumOf { it.km }),
                ikTotal = ikTotal,
                ttcCents = ttc,
                vatCents = vat,
                htCents = ttc - vat,
                reimbursableExpCents = reimbursable,
                nonReimbursableExpCents = ttc - reimbursable,
                toReimburse = Money.round2(ikTotal + Money.fromCents(reimbursable)),
                alreadyReimbursed = Money.round2(alreadyIk + Money.fromCents(alreadyExp)),
            )
        }
    }
}
