package fr.kmpro.tracker.gps

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import fr.kmpro.tracker.KmProApp
import fr.kmpro.tracker.MainActivity
import fr.kmpro.tracker.R
import fr.kmpro.tracker.data.TrackPoint
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.domain.DistanceAccumulator
import fr.kmpro.tracker.domain.GeoPoint
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.domain.TripMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime

/**
 * Service de premier plan qui enregistre la position pendant un trajet (écran éteint compris).
 * Chaque point retenu est écrit immédiatement en base : en cas d'arrêt brutal de l'app, rien n'est perdu
 * et le trajet peut être repris ou complété manuellement.
 */
class TrackingService : LifecycleService() {
    private val repo get() = (application as KmProApp).container.repository
    private val db get() = (application as KmProApp).container.db
    private lateinit var fused: FusedLocationProviderClient
    private var acc = DistanceAccumulator()
    private var tripId: Long = 0
    private var activeMsBefore = 0L
    private var segmentStart = 0L
    private var newSegment = false
    private var tickJob: Job? = null
    private val mutex = Mutex()

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { loc ->
                val p = GeoPoint(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 99f, loc.time)
                lifecycleScope.launch { onPoint(p, if (loc.hasSpeed()) loc.speed * 3.6f else null) }
            }
        }

        override fun onLocationAvailability(availability: LocationAvailability) {
            TrackingState.set { it.copy(gpsAvailable = availability.isLocationAvailable) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> { goForeground(); lifecycleScope.launch { start(intent.getLongExtra(EXTRA_TRIP, 0L)) } }
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> { goForeground(); resume() }
            ACTION_STOP -> lifecycleScope.launch { stop() }
            else -> {
                // Redémarrage par le système (START_STICKY) : reprise du trajet en cours s'il existe.
                goForeground()
                lifecycleScope.launch {
                    val rec = db.trips().currentRecording()
                    if (rec != null) start(rec.id) else stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun goForeground() {
        val n = buildNotification()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        runCatching { ServiceCompat.startForeground(this, NOTIF_ID, n, type) }
            .onFailure { e ->
                TrackingState.set { it.copy(error = "Impossible de lancer le suivi GPS : ${e.message}") }
                stopSelf()
            }
    }

    private suspend fun start(existingTripId: Long) {
        if (!hasLocationPermission()) {
            TrackingState.set { it.copy(error = "Permission de localisation refusée : passez en saisie manuelle.") }
            stopSelf(); return
        }
        mutex.withLock { startLocked(existingTripId) }
    }

    private suspend fun startLocked(existingTripId: Long) {
        acc = DistanceAccumulator()
        activeMsBefore = 0
        val existing = if (existingTripId > 0) db.trips().get(existingTripId) else null
        if (existing != null) {
            // Reprise : on recalcule la distance à partir des points sauvegardés.
            tripId = existing.id
            val pts = db.trackPoints().forTrip(tripId)
            pts.forEach { tp ->
                if (tp.segmentStart) acc.resetAnchor()
                acc.add(GeoPoint(tp.lat, tp.lon, tp.accuracy, tp.timeMs))
            }
            activeMsBefore = existing.durationSec * 1000
            newSegment = true
            acc.resetAnchor()
            if (!existing.recording) db.trips().update(existing.copy(recording = true, mode = TripMode.GPS))
            TrackingState.set {
                TrackingUi(status = TrackStatus.RECORDING, tripId = tripId, distanceM = acc.distanceM, activeMs = activeMsBefore,
                    points = pts.map { p -> GeoPoint(p.lat, p.lon, p.accuracy, p.timeMs) })
            }
        } else {
            val id = repo.newTrip()
            val t = db.trips().get(id)!!
            db.trips().update(t.copy(mode = TripMode.GPS, recording = true, roundTrip = false, deductCommute = false, deductionKm = 0.0))
            tripId = id
            newSegment = true
            TrackingState.set { TrackingUi(status = TrackStatus.RECORDING, tripId = id) }
        }
        segmentStart = SystemClock.elapsedRealtime()
        requestUpdates()
        startTicker()
        updateNotification()
    }

    private fun requestUpdates() {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMinUpdateDistanceMeters(3f)
            .setWaitForAccurateLocation(false)
            .build()
        try {
            fused.requestLocationUpdates(req, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            TrackingState.set { it.copy(error = "Localisation indisponible (permission).") }
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = lifecycleScope.launch {
            var n = 0
            while (isActive) {
                delay(1000)
                val ui = TrackingState.ui.value
                if (ui.status == TrackStatus.RECORDING) {
                    val active = activeMsBefore + (SystemClock.elapsedRealtime() - segmentStart)
                    TrackingState.set { it.copy(activeMs = active) }
                    if (++n % 10 == 0) { persistProgress(); updateNotification() }
                }
            }
        }
    }

    private suspend fun onPoint(p: GeoPoint, speed: Float?) {
        if (TrackingState.ui.value.status != TrackStatus.RECORDING || tripId == 0L) return
        mutex.withLock { onPointLocked(p, speed) }
    }

    private suspend fun onPointLocked(p: GeoPoint, speed: Float?) {
        TrackingState.set { it.copy(accuracy = p.accuracy, speedKmh = speed ?: it.speedKmh) }
        if (acc.add(p)) {
            db.trackPoints().insert(TrackPoint(tripId = tripId, timeMs = p.timeMs, lat = p.lat, lon = p.lon, accuracy = p.accuracy, segmentStart = newSegment))
            newSegment = false
            TrackingState.set { it.copy(distanceM = acc.distanceM, points = it.points + p) }
        }
    }

    private suspend fun persistProgress() {
        val t = db.trips().get(tripId) ?: return
        val ui = TrackingState.ui.value
        db.trips().update(t.copy(baseKm = Money.round2(acc.distanceM / 1000.0), durationSec = ui.activeMs / 1000, updatedAt = System.currentTimeMillis()))
    }

    private fun pause() {
        if (TrackingState.ui.value.status != TrackStatus.RECORDING) return
        activeMsBefore += SystemClock.elapsedRealtime() - segmentStart
        fused.removeLocationUpdates(callback)
        TrackingState.set { it.copy(status = TrackStatus.PAUSED, activeMs = activeMsBefore, speedKmh = 0f) }
        lifecycleScope.launch { persistProgress() }
        updateNotification()
    }

    private fun resume() {
        if (TrackingState.ui.value.status != TrackStatus.PAUSED) return
        segmentStart = SystemClock.elapsedRealtime()
        acc.resetAnchor()
        newSegment = true
        TrackingState.set { it.copy(status = TrackStatus.RECORDING) }
        requestUpdates()
        updateNotification()
    }

    private suspend fun stop() {
        mutex.withLock {
            fused.removeLocationUpdates(callback)
            tickJob?.cancel()
            val ui = TrackingState.ui.value
            val active = if (ui.status == TrackStatus.RECORDING) activeMsBefore + (SystemClock.elapsedRealtime() - segmentStart) else activeMsBefore
            val id = tripId
            if (id != 0L) finalizeTrip(this, id, acc.distanceM, active / 1000)
            TrackingState.set { TrackingUi(finishedTripId = if (id != 0L) id else null) }
            tripId = 0
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Enregistrement des trajets", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notification affichée pendant l'enregistrement GPS d'un trajet"
            })
        }
    }

    private fun pending(action: String, req: Int): PendingIntent =
        PendingIntent.getService(this, req, Intent(this, TrackingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun buildNotification(): android.app.Notification {
        val ui = TrackingState.ui.value
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_GPS).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val paused = ui.status == TrackStatus.PAUSED
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (paused) "Trajet en pause" else "Trajet en cours d'enregistrement")
            .setContentText("${Money.formatKm(ui.distanceM / 1000.0)} • ${fr.kmpro.tracker.domain.Dates.formatDuration(ui.activeMs / 1000)}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, if (paused) "Reprendre" else "Pause", pending(if (paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, "Terminer", pending(ACTION_STOP, 2))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        runCatching { androidx.core.app.NotificationManagerCompat.from(this).notify(NOTIF_ID, buildNotification()) }
    }

    override fun onDestroy() {
        runCatching { fused.removeLocationUpdates(callback) }
        if (TrackingState.ui.value.status != TrackStatus.IDLE && tripId != 0L) {
            // Arrêt inattendu : l'état « recording » reste en base pour proposer la reprise.
            TrackingState.set { TrackingUi() }
        }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "tracking"
        const val NOTIF_ID = 42
        const val ACTION_START = "fr.kmpro.tracker.START"
        const val ACTION_PAUSE = "fr.kmpro.tracker.PAUSE"
        const val ACTION_RESUME = "fr.kmpro.tracker.RESUME"
        const val ACTION_STOP = "fr.kmpro.tracker.STOP"
        const val EXTRA_TRIP = "trip"

        fun send(ctx: Context, action: String, tripId: Long = 0L) {
            val i = Intent(ctx, TrackingService::class.java).setAction(action).putExtra(EXTRA_TRIP, tripId)
            if (action == ACTION_START || action == ACTION_RESUME) ContextCompat.startForegroundService(ctx, i) else ctx.startService(i)
        }

        /** Termine un trajet (utilisé aussi pour finaliser un trajet interrompu sans le service). */
        suspend fun finalizeTrip(ctx: Context, id: Long, distanceM: Double?, durationSec: Long?) {
            val db = (ctx.applicationContext as KmProApp).container.db
            val t: Trip = db.trips().get(id) ?: return
            val km = distanceM?.let { Money.round2(it / 1000.0) } ?: t.baseKm
            val now = LocalTime.now()
            db.trips().update(
                t.copy(
                    baseKm = km,
                    durationSec = durationSec ?: t.durationSec,
                    arrivalMin = now.hour * 60 + now.minute,
                    returnDate = if (LocalDate.now().toEpochDay() != t.date) LocalDate.now().toEpochDay() else t.returnDate,
                    recording = false,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }
}
