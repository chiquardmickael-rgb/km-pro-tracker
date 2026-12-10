package fr.kmpro.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TotalsTest {
    @Test fun totauxHtTvaTtc() {
        val exp = listOf(
            ExpenseLine(12000, 2000, reimbursable = true, reimbursed = false),   // hôtel 120 € TTC
            ExpenseLine(1100, 100, reimbursable = true, reimbursed = true),      // repas 11 € TTC (TVA 10 %)
            ExpenseLine(5000, 833, reimbursable = false, reimbursed = false),    // péage carte entreprise
        )
        val ik = listOf(IkLine(100.0, 63.6, reimbursed = false), IkLine(50.5, 32.12, reimbursed = true))
        val t = ReportTotals.of(ik, exp)
        assertEquals(18100, t.ttcCents)
        assertEquals(2933, t.vatCents)
        assertEquals(15167, t.htCents)
        assertEquals(13100, t.reimbursableExpCents)
        assertEquals(5000, t.nonReimbursableExpCents)
        assertEquals(150.5, t.km, 1e-9)
        assertEquals(95.72, t.ikTotal, 1e-9)
        assertEquals(95.72 + 131.0, t.toReimburse, 1e-9)
        assertEquals(32.12 + 11.0, t.alreadyReimbursed, 1e-9)
        assertEquals(Money.round2(95.72 + 131.0 - 43.12), t.remaining, 1e-9)
    }

    @Test fun vide() {
        val t = ReportTotals.of(emptyList(), emptyList())
        assertEquals(0.0, t.toReimburse, 0.0)
        assertEquals(0L, t.htCents)
    }
}
