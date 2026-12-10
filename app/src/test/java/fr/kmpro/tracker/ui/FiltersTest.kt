package fr.kmpro.tracker.ui

import fr.kmpro.tracker.data.Client
import fr.kmpro.tracker.data.Expense
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.domain.PaymentMethod
import fr.kmpro.tracker.domain.PeriodType
import fr.kmpro.tracker.domain.TripStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FiltersTest {
    private val clients = mapOf(1L to Client(id = 1, name = "Acme Industrie"), 2L to Client(id = 2, name = "Durand SARL"))
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()

    private val trips = listOf(
        Trip(id = 1, date = d(2025, 3, 3), clientId = 1, startPlace = "Lyon", endPlace = "Grenoble", status = TripStatus.DRAFT),
        Trip(id = 2, date = d(2025, 3, 20), clientId = 2, purpose = "Réunion chantier", status = TripStatus.SENT, rebillable = true),
        Trip(id = 3, date = d(2025, 4, 1), clientId = 1, status = TripStatus.REIMBURSED, vehicleId = 7),
    )

    @Test fun filtreMois() {
        val f = Filters(period = PeriodType.MONTH, refDate = LocalDate.of(2025, 3, 15))
        assertEquals(listOf(1L, 2L), trips.filter { f.matches(it, clients) }.map { it.id })
    }

    @Test fun filtreSemaine() {
        val f = Filters(period = PeriodType.WEEK, refDate = LocalDate.of(2025, 3, 5))
        assertEquals(listOf(1L), trips.filter { f.matches(it, clients) }.map { it.id })
    }

    @Test fun filtreEntreDeuxDates() {
        val f = Filters(period = PeriodType.CUSTOM, customStart = LocalDate.of(2025, 3, 10), customEnd = LocalDate.of(2025, 4, 1))
        assertEquals(listOf(2L, 3L), trips.filter { f.matches(it, clients) }.map { it.id })
    }

    @Test fun filtresCombines() {
        assertEquals(listOf(1L, 3L), trips.filter { Filters(clientId = 1).matches(it, clients) }.map { it.id })
        assertEquals(listOf(2L), trips.filter { Filters(status = TripStatus.SENT).matches(it, clients) }.map { it.id })
        assertEquals(listOf(2L), trips.filter { Filters(rebillable = true).matches(it, clients) }.map { it.id })
        assertEquals(listOf(3L), trips.filter { Filters(vehicleId = 7).matches(it, clients) }.map { it.id })
    }

    @Test fun recherche() {
        assertEquals(listOf(1L, 3L), trips.filter { Filters(query = "acme").matches(it, clients) }.map { it.id })
        assertEquals(listOf(2L), trips.filter { Filters(query = "chantier").matches(it, clients) }.map { it.id })
        assertEquals(listOf(1L), trips.filter { Filters(query = "grenoble").matches(it, clients) }.map { it.id })
    }

    @Test fun frais() {
        val e = Expense(id = 1, date = d(2025, 3, 3), supplier = "Hôtel du Parc", payment = PaymentMethod.PERSONAL, clientId = 2)
        assertTrue(Filters(query = "parc").matches(e, clients))
        assertTrue(Filters(query = "durand").matches(e, clients))
        assertFalse(Filters(period = PeriodType.YEAR, refDate = LocalDate.of(2024, 1, 1)).matches(e, clients))
    }
}
