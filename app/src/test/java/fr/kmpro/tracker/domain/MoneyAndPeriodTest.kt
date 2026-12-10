package fr.kmpro.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MoneyAndPeriodTest {
    @Test fun tva20() {
        val v = VatBreakdown.fromTtc(12000, 20.0)
        assertEquals(2000, v.vatCents)
        assertEquals(10000, v.htCents)
    }

    @Test fun tva10EtArrondi() {
        val v = VatBreakdown.fromTtc(1999, 10.0)
        // HT = 19,99 / 1,1 = 18,17
        assertEquals(1817, v.htCents)
        assertEquals(182, v.vatCents)
        assertEquals(v.ttcCents, v.htCents + v.vatCents)
    }

    @Test fun tva55EtZero() {
        assertEquals(0, VatBreakdown.fromTtc(1000, 0.0).vatCents)
        assertEquals(52, VatBreakdown.fromTtc(1000, 5.5).vatCents)
    }

    @Test fun parseEtFormat() {
        assertEquals(1234.5, Money.parse("1 234,50 €")!!, 0.0)
        assertEquals(12.5, Money.parse("12.5")!!, 0.0)
        assertEquals(1250, Money.toCents(12.5))
        assertEquals("12,50 €", Money.format(12.499))
        assertEquals(0.01, Money.round2(0.005), 0.0)
    }

    @Test fun periodes() {
        val ref = LocalDate.of(2025, 3, 12) // mercredi
        assertEquals(DateRange(ref, ref), Periods.range(PeriodType.DAY, ref))
        assertEquals(DateRange(LocalDate.of(2025, 3, 10), LocalDate.of(2025, 3, 16)), Periods.range(PeriodType.WEEK, ref))
        assertEquals(DateRange(LocalDate.of(2025, 3, 1), LocalDate.of(2025, 3, 31)), Periods.range(PeriodType.MONTH, ref))
        assertEquals(DateRange(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)), Periods.range(PeriodType.YEAR, ref))
        val c = Periods.range(PeriodType.CUSTOM, ref, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1))
        assertEquals(LocalDate.of(2025, 4, 1), c.start)
        assertTrue(LocalDate.of(2025, 4, 15) in c)
        assertFalse(LocalDate.of(2025, 5, 2) in c)
        assertTrue(c.containsEpochDay(LocalDate.of(2025, 5, 1).toEpochDay()))
    }

    @Test fun fevrierBissextile() {
        assertEquals(LocalDate.of(2024, 2, 29), Periods.range(PeriodType.MONTH, LocalDate.of(2024, 2, 3)).end)
    }

    @Test fun dates() {
        assertEquals("05/01/2025", Dates.format(LocalDate.of(2025, 1, 5)))
        assertEquals(LocalDate.of(2025, 1, 5), Dates.parse("05/01/2025"))
        assertEquals(8 * 60 + 30, Dates.parseMinutes("08:30"))
        assertEquals("08:30", Dates.formatMinutes(510))
    }
}
