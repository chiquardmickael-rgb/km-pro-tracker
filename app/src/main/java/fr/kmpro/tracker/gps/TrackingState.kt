package fr.kmpro.tracker.gps

import fr.kmpro.tracker.domain.GeoPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

enum class TrackStatus { IDLE, RECORDING, PAUSED }

data class TrackingUi(
    val status: TrackStatus = TrackStatus.IDLE,
    val tripId: Long? = null,
    val distanceM: Double = 0.0,
    /** Durée d'enregistrement hors pauses (ms). */
    val activeMs: Long = 0,
    val speedKmh: Float = 0f,
    val accuracy: Float? = null,
    val gpsAvailable: Boolean = true,
    val points: List<GeoPoint> = emptyList(),
    /** Renseigné quand un trajet vient d'être terminé (pour ouvrir sa fiche). */
    val finishedTripId: Long? = null,
    val error: String? = null,
) {
    val avgSpeedKmh: Double get() = if (activeMs > 0) distanceM / 1000.0 / (activeMs / 3_600_000.0) else 0.0
}

/** État partagé entre le service d'enregistrement et l'interface. */
object TrackingState {
    private val _ui = MutableStateFlow(TrackingUi())
    val ui: StateFlow<TrackingUi> = _ui

    fun set(transform: (TrackingUi) -> TrackingUi) = _ui.update(transform)
    fun consumeFinished() = _ui.update { it.copy(finishedTripId = null) }
    fun clearError() = _ui.update { it.copy(error = null) }
}
