package fr.kmpro.tracker.report

import fr.kmpro.tracker.data.AppSettings
import fr.kmpro.tracker.data.Attachment
import fr.kmpro.tracker.data.Category
import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.OwnerType
import fr.kmpro.tracker.data.RateScale
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.data.Vehicle
import fr.kmpro.tracker.data.km
import fr.kmpro.tracker.domain.DateRange
import fr.kmpro.tracker.domain.ExpenseLine
import fr.kmpro.tracker.domain.IkLine
import fr.kmpro.tracker.domain.IkResult
import fr.kmpro.tracker.domain.ReportTotals
import fr.kmpro.tracker.domain.TripStatus

/** Toutes les données nécessaires à un rapport, déjà filtrées. */
data class ReportData(
    val number: String,
    val range: DateRange?,
    val settings: AppSettings,
    val trips: List<Trip>,
    val expenses: List<Expense>,
    val vehicles: Map<Long, Vehicle>,
    val clients: Map<Long, Client>,
    val categories: Map<Long, Category>,
    val ik: Map<Long, IkResult>,
    val scales: List<RateScale>,
    val attachments: List<Attachment>,
    val filtersLabel: String,
) {
    val sortedTrips: List<Trip> get() = trips.sortedWith(compareBy({ it.date }, { it.departureMin ?: 0 }, { it.id }))
    val sortedExpenses: List<Expense> get() = expenses.sortedWith(compareBy({ it.date }, { it.id }))

    /** Justificatifs numérotés (J1, J2…) dans l'ordre des tableaux. */
    val numberedAttachments: List<Pair<String, Attachment>> by lazy {
        val out = mutableListOf<Pair<String, Attachment>>()
        var n = 1
        sortedTrips.forEach { t -> attachments.filter { it.ownerType == OwnerType.TRIP && it.ownerId == t.id }.forEach { out += "J${n++}" to it } }
        sortedExpenses.forEach { e -> attachments.filter { it.ownerType == OwnerType.EXPENSE && it.ownerId == e.id }.forEach { out += "J${n++}" to it } }
        out
    }

    fun refsFor(type: OwnerType, id: Long): String =
        numberedAttachments.filter { it.second.ownerType == type && it.second.ownerId == id }.joinToString(", ") { it.first }

    val totals: ReportTotals by lazy {
        ReportTotals.of(
            trips.map { IkLine(it.km, ik[it.id]?.amount ?: 0.0, it.status == TripStatus.REIMBURSED) },
            expenses.map { ExpenseLine(it.amountCents, it.vatCents, it.payment.reimbursable, it.status == TripStatus.REIMBURSED) },
        )
    }
}
