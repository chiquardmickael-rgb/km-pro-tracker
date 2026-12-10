package fr.kmpro.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    @Test fun parisLyon() {
        val paris = GeoPoint(48.8566, 2.3522)
        val lyon = GeoPoint(45.7640, 4.8357)
        assertEquals(392.0, Geo.haversineM(paris, lyon) / 1000, 2.0)
    }

    @Test fun filtrePrecision() {
        val acc = DistanceAccumulator()
        assertTrue(acc.add(GeoPoint(45.0, 5.0, 10f, 0)))
        assertFalse(acc.add(GeoPoint(45.001, 5.0, 50f, 10_000)))
        assertTrue(acc.add(GeoPoint(45.001, 5.0, 10f, 10_000)))
        assertEquals(111.2, acc.distanceM, 1.0)
    }

    @Test fun filtreSautAberrant() {
        val acc = DistanceAccumulator()
        acc.add(GeoPoint(45.0, 5.0, 5f, 0))
        // 11 km en 10 s = 4000 km/h : rejeté
        assertFalse(acc.add(GeoPoint(45.1, 5.0, 5f, 10_000)))
        assertTrue(acc.add(GeoPoint(45.0005, 5.0, 5f, 20_000)))
        assertEquals(55.6, acc.distanceM, 1.0)
    }

    @Test fun bruitALArret() {
        val acc = DistanceAccumulator()
        acc.add(GeoPoint(45.0, 5.0, 8f, 0))
        // 1 m : bruit ignoré
        assertFalse(acc.add(GeoPoint(45.000009, 5.0, 8f, 1000)))
        assertEquals(0.0, acc.distanceM, 0.0)
    }

    @Test fun trajetComplet() {
        val pts = (0..100).map { GeoPoint(45.0 + it * 0.0009, 5.0, 5f, it * 5_000L) }
        assertEquals(10.0, DistanceAccumulator.totalKm(pts), 0.1)
    }
}
