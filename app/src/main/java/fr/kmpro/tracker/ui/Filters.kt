package fr.kmpro.tracker.ui

import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.domain.DateRange
import fr.kmpro.tracker.domain.PeriodType
import fr.kmpro.tracker.domain.Periods
import fr.kmpro.tracker.domain.TripStatus
import java.time.LocalDate

/** Filtres communs aux listes, à la recherche et aux rapports. */
data class Filters(
    val period: PeriodType? = null,
    val refDate: LocalDate = LocalDate.now(),
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val clientId: Long? = null,
    val categoryId: Long? = null,
    val vehicleId: Long? = null,
    val status: TripStatus? = null,
    val rebillable: Boolean? = null,
    val query: String = "",
) {
    val range: DateRange? get() = period?.let { Periods.range(it, refDate, customStart, customEnd) }

    val activeCount: Int get() = listOf(clientId, categoryId, vehicleId, status, rebillable).count { it != null }

    fun matches(t: Trip, clients: Map<Long, Client>): Boolean {
        range?.let { if (!it.containsEpochDay(t.date)) return false }
        if (clientId != null && t.clientId != clientId) return false
        if (categoryId != null && t.categoryId != categoryId) return false
        if (vehicleId != null && t.vehicleId != vehicleId) return false
        if (status != null && t.status != status) return false
        if (rebillable != null && t.rebillable != rebillable) return false
        if (query.isNotBlank()) {
            val q = query.trim()
            val client = t.clientId?.let { clients[it]?.name } ?: ""
            val hay = listOf(t.startPlace, t.endPlace, t.waypoints, t.purpose, t.notes, t.project, t.orderNumber, t.costCenter, t.contactPerson, client)
            if (hay.none { it.contains(q, ignoreCase = true) }) return false
        }
        return true
    }

    /** Pour les frais, la catégorie de déplacement et le véhicule sont ignorés (catégories différentes). */
    fun matches(e: Expense, clients: Map<Long, Client>, expenseCategoryFilter: Boolean = false): Boolean {
        range?.let { if (!it.containsEpochDay(e.date)) return false }
        if (clientId != null && e.clientId != clientId) return false
        if (expenseCategoryFilter && categoryId != null && e.categoryId != categoryId) return false
        if (status != null && e.status != status) return false
        if (rebillable != null && e.rebillable != rebillable) return false
        if (query.isNotBlank()) {
            val q = query.trim()
            val client = e.clientId?.let { clients[it]?.name } ?: ""
            val hay = listOf(e.label, e.supplier, e.comment, e.guests, client)
            if (hay.none { it.contains(q, ignoreCase = true) }) return false
        }
        return true
    }
}
