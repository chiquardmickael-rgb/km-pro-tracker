package fr.kmpro.tracker.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val lat: Double,
    val lon: Double,
    val accuracy: Float = 0f,
    val timeMs: Long = 0L,
)

object Geo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Distance orthodromique (Haversine) en mètres. */
    fun haversineM(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}

/**
 * Filtre et cumule les points GPS :
 *  - rejette les points de précision insuffisante (> maxAccuracyM) ;
 *  - rejette les sauts aberrants (vitesse implicite > maxSpeedKmh) ;
 *  - ignore le bruit à l'arrêt (déplacement < minStepM, ou inférieur à la précision cumulée).
 */
class DistanceAccumulator(
    private val maxAccuracyM: Float = 30f,
    private val maxSpeedKmh: Double = 250.0,
    private val minStepM: Double = 5.0,
) {
    var distanceM: Double = 0.0
        private set
    var lastAccepted: GeoPoint? = null
        private set

    /** Réinitialise le point de référence (après une pause) sans perdre la distance. */
    fun resetAnchor() { lastAccepted = null }

    /** @return true si le point est retenu dans le tracé. */
    fun add(p: GeoPoint): Boolean {
        if (p.accuracy > maxAccuracyM) return false
        val last = lastAccepted
        if (last == null) { lastAccepted = p; return true }
        val d = Geo.haversineM(last, p)
        val dt = (p.timeMs - last.timeMs) / 1000.0
        if (dt > 0) {
            val speedKmh = d / dt * 3.6
            if (speedKmh > maxSpeedKmh) return false
        } else if (d > 50.0) {
            return false
        }
        val noise = maxOf(minStepM, (last.accuracy + p.accuracy) / 4.0)
        if (d < noise) return false
        distanceM += d
        lastAccepted = p
        return true
    }

    companion object {
        fun totalKm(points: List<GeoPoint>, maxAccuracyM: Float = 30f): Double {
            val acc = DistanceAccumulator(maxAccuracyM)
            points.forEach { acc.add(it) }
            return acc.distanceM / 1000.0
        }
    }
}
