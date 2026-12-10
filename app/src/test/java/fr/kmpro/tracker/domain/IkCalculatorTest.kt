package fr.kmpro.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IkCalculatorTest {
    private val scales = DefaultScales.forYear(2025)
    private fun band(hp: Int) = IkCalculator.findBand(scales, 2025, VehicleType.CAR, hp)!!

    private fun trip(id: Long, km: Double, hp: Int = 5, electric: Boolean = false, year: Int = 2025, vehicle: Long = 1, type: VehicleType = VehicleType.CAR) =
        IkTripInput(id, vehicle, year, id, km, type, hp, electric)

    @Test fun tranche1() {
        assertEquals(1, band(5).tierOf(4000.0))
        assertEquals(4000 * 0.636, band(5).annualAmount(4000.0), 1e-9)
    }

    @Test fun tranche2() {
        assertEquals(2, band(5).tierOf(10000.0))
        assertEquals(10000 * 0.357 + 1395, band(5).annualAmount(10000.0), 1e-9)
    }

    @Test fun tranche3() {
        assertEquals(3, band(7).tierOf(25000.0))
        assertEquals(25000 * 0.470, band(7).annualAmount(25000.0), 1e-9)
    }

    @Test fun limites() {
        assertEquals(1, band(5).tierOf(5000.0))
        assertEquals(2, band(5).tierOf(5000.1))
        assertEquals(2, band(5).tierOf(20000.0))
        assertEquals(3, band(5).tierOf(20000.5))
    }

    @Test fun puissancesExtremes() {
        assertEquals(0.529, IkCalculator.findBand(scales, 2025, VehicleType.CAR, 2)!!.a1, 0.0)
        assertEquals(0.697, IkCalculator.findBand(scales, 2025, VehicleType.CAR, 41)!!.a1, 0.0)
        // Camionnette / pick-up : barème automobile
        assertEquals(0.697, IkCalculator.findBand(scales, 2025, VehicleType.VAN, 30)!!.a1, 0.0)
        assertNull(IkCalculator.findBand(scales, 2030, VehicleType.CAR, 5))
    }

    @Test fun changementDeTrancheEnCoursDAnnee() {
        val trips = listOf(trip(1, 3000.0), trip(2, 3000.0), trip(3, 100.0))
        val r = IkCalculator.compute(trips, scales, IkSettings())
        assertEquals(Money.round2(3000 * 0.636), r[1]!!.amount, 0.001)
        assertEquals(1, r[1]!!.tier)
        // 2e trajet : cumul 6000 km -> tranche 2, montant = f(6000) - f(3000)
        val f6000 = 6000 * 0.357 + 1395
        assertEquals(Money.round2(f6000 - 3000 * 0.636), r[2]!!.amount, 0.001)
        assertEquals(2, r[2]!!.tier)
        // la somme des trajets = montant annuel exact
        val total = r.values.sumOf { it.amount }
        assertEquals(Money.round2(6100 * 0.357 + 1395), total, 0.001)
    }

    @Test fun majorationElectrique() {
        val r = IkCalculator.compute(listOf(trip(1, 100.0, electric = true)), scales, IkSettings())
        assertEquals(Money.round2(100 * 0.636 * 1.2), r[1]!!.amount, 0.001)
        assertTrue(r[1]!!.detail().contains("électrique"))
    }

    @Test fun cumulParVehiculeEtParAnnee() {
        val trips = listOf(trip(1, 4000.0, vehicle = 1), trip(2, 4000.0, vehicle = 2), trip(3, 4000.0, year = 2026, vehicle = 1))
        val all = scales + DefaultScales.forYear(2026)
        val r = IkCalculator.compute(trips, all, IkSettings())
        r.values.forEach { assertEquals(1, it.tier) }
        assertEquals(0.0, r[3]!!.cumBeforeKm, 0.0)
    }

    @Test fun tauxFixeEtFraisReels() {
        val fixed = IkCalculator.compute(listOf(trip(1, 123.4)), scales, IkSettings(IkMode.FIXED_RATE, 0.32))
        assertEquals(39.49, fixed[1]!!.amount, 0.001)
        val real = IkCalculator.compute(listOf(trip(1, 123.4)), scales, IkSettings(IkMode.REAL_COSTS))
        assertEquals(0.0, real[1]!!.amount, 0.0)
    }

    @Test fun baremeManquant() {
        val r = IkCalculator.compute(listOf(trip(1, 10.0, year = 2031)), scales, IkSettings())
        assertTrue(r[1]!!.missingScale)
    }

    @Test fun motoTranches() {
        val r = IkCalculator.compute(listOf(trip(1, 3500.0, hp = 4, type = VehicleType.MOTO)), scales, IkSettings())
        assertEquals(2, r[1]!!.tier)
        assertEquals(Money.round2(3500 * 0.082 + 1158), r[1]!!.amount, 0.001)
    }

    @Test fun kmEffectifs() {
        assertEquals(50.0, TripKm.effective(25.0, true, 0.0), 0.0)
        assertEquals(30.0, TripKm.effective(25.0, true, 20.0), 0.0)
        assertEquals(0.0, TripKm.effective(5.0, false, 20.0), 0.0)
        assertEquals(152.0, TripKm.fromOdometer(1000.0, 1152.0)!!, 0.0)
        assertNull(TripKm.fromOdometer(1200.0, 1100.0))
    }
}
