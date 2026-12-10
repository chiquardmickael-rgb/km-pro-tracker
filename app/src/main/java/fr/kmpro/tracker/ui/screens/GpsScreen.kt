package fr.kmpro.tracker.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.gps.TrackStatus
import fr.kmpro.tracker.gps.TrackingService
import fr.kmpro.tracker.gps.TrackingState
import fr.kmpro.tracker.ui.MainViewModel
import fr.kmpro.tracker.ui.NeonTopBar
import fr.kmpro.tracker.ui.components.GhostButton
import fr.kmpro.tracker.ui.components.GlassCard
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonButton
import fr.kmpro.tracker.ui.components.NeonGauge
import fr.kmpro.tracker.ui.components.NeonValue
import fr.kmpro.tracker.ui.components.Odometer3D
import fr.kmpro.tracker.ui.components.OsmMap
import fr.kmpro.tracker.ui.components.WarningBox
import fr.kmpro.tracker.ui.theme.LocalNeon
import kotlinx.coroutines.launch

private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

fun hasLocation(ctx: Context) = granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION) || granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun hasBackground(ctx: Context) = Build.VERSION.SDK_INT < 29 || granted(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)

private fun isGpsOn(ctx: Context): Boolean {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(true)
}

private fun ignoresBattery(ctx: Context): Boolean {
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(ctx.packageName)
}

@SuppressLint("BatteryLife")
private fun requestIgnoreBattery(ctx: Context) {
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
    }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
}

@Composable
fun GpsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenTrip: (Long) -> Unit, onManual: () -> Unit) {
    val neon = LocalNeon.current
    val ctx = LocalContext.current
    val undo = LocalUndo.current
    val ui by TrackingState.ui.collectAsState()
    val scope = rememberCoroutineScope()
    // rafraîchit l'état des permissions au retour dans l'app
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { refresh++ } }
    val locOk = remember(refresh) { hasLocation(ctx) }
    val bgOk = remember(refresh) { hasBackground(ctx) }
    val gpsOn = remember(refresh) { isGpsOn(ctx) }
    val batteryOk = remember(refresh) { ignoresBattery(ctx) }

    LaunchedEffect(ui.finishedTripId) {
        ui.finishedTripId?.let { id ->
            TrackingState.consumeFinished()
            onOpenTrip(id)
        }
    }
    LaunchedEffect(ui.error) {
        ui.error?.let { undo.message(it); TrackingState.clearError() }
    }

    fun start() = TrackingService.send(ctx, TrackingService.ACTION_START)

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        refresh++
        if (res.values.any { it }) {
            if (Build.VERSION.SDK_INT >= 33 && !granted(ctx, Manifest.permission.POST_NOTIFICATIONS)) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else start()
        } else undo.message("Localisation refusée : utilisez la saisie manuelle ou le compteur.")
    }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    fun onStartClick() {
        when {
            !hasLocation(ctx) -> locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            Build.VERSION.SDK_INT >= 33 && !granted(ctx, Manifest.permission.POST_NOTIFICATIONS) -> notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> start()
        }
    }

    Column(Modifier.fillMaxSize()) {
        NeonTopBar("Enregistrement GPS", onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), glow = ui.status == TrackStatus.RECORDING, accent = if (ui.status == TrackStatus.PAUSED) neon.warn else neon.cyan) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            when (ui.status) {
                                TrackStatus.IDLE -> "PRÊT"
                                TrackStatus.RECORDING -> if (ui.gpsAvailable) "ENREGISTREMENT" else "SIGNAL GPS PERDU…"
                                TrackStatus.PAUSED -> "EN PAUSE"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = when {
                                ui.status == TrackStatus.PAUSED -> neon.warn
                                !ui.gpsAvailable -> neon.error
                                ui.status == TrackStatus.RECORDING -> neon.green
                                else -> neon.textMuted
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                        Odometer3D(ui.distanceM / 1000.0)
                        Spacer(Modifier.height(12.dp))
                        NeonGauge(ui.speedKmh, 140f, "km/h", Money.formatNumber(ui.speedKmh.toDouble(), 0))
                        Row(Modifier.fillMaxWidth()) {
                            NeonValue(Dates.formatDuration(ui.activeMs / 1000), "Durée", Modifier.weight(1f))
                            NeonValue(Money.formatNumber(ui.avgSpeedKmh, 0) + " km/h", "Vitesse moyenne", Modifier.weight(1f), color = neon.magenta)
                            NeonValue(ui.accuracy?.let { "± " + Money.formatNumber(it.toDouble(), 0) + " m" } ?: "—", "Précision", Modifier.weight(1f), color = neon.violet)
                        }
                    }
                }
            }
            item {
                when (ui.status) {
                    TrackStatus.IDLE -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NeonButton("Démarrer le trajet", { onStartClick() }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow)
                        GhostButton("Saisie manuelle / compteur", onManual, Modifier.fillMaxWidth(), icon = Icons.Filled.EditNote)
                    }
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (ui.status == TrackStatus.RECORDING) NeonButton("Pause", { TrackingService.send(ctx, TrackingService.ACTION_PAUSE) }, Modifier.weight(1f), icon = Icons.Filled.Pause, color = neon.warn, color2 = neon.magenta)
                        else NeonButton("Reprendre", { TrackingService.send(ctx, TrackingService.ACTION_RESUME) }, Modifier.weight(1f), icon = Icons.Filled.PlayArrow, color = neon.green, color2 = neon.cyan)
                        NeonButton("Terminer", { TrackingService.send(ctx, TrackingService.ACTION_STOP) }, Modifier.weight(1f), icon = Icons.Filled.Stop, color = neon.magenta, color2 = neon.violet)
                    }
                }
            }
            if (ui.points.isNotEmpty()) item {
                OsmMap(ui.points, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(20.dp)), follow = ui.status == TrackStatus.RECORDING)
            }
            if (!locOk) item { WarningBox("La localisation n'est pas autorisée. Elle sera demandée au démarrage du trajet ; sans elle, utilisez la saisie manuelle.") }
            if (locOk && !gpsOn) item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WarningBox("Le GPS du téléphone est désactivé.")
                GhostButton("Activer la localisation", { runCatching { ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }, icon = Icons.Filled.LocationOn)
                }
            }
            if (locOk && !bgOk) item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.warn, tilt = false) {
                    Text("Suivi écran éteint", style = MaterialTheme.typography.titleSmall, color = neon.text)
                    Text(
                        "L'enregistrement fonctionne écran éteint grâce à la notification permanente. Pour plus de fiabilité, " +
                            "vous pouvez autoriser la localisation « Toujours » (Android vous redirige vers les réglages).",
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Autoriser en arrière-plan", {
                        if (Build.VERSION.SDK_INT >= 29) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }, color = neon.warn)
                }
            }
            if (!batteryOk) item {
                GlassCard(Modifier.fillMaxWidth(), accent = neon.warn, tilt = false) {
                    Text("Optimisation de la batterie", style = MaterialTheme.typography.titleSmall, color = neon.text)
                    Text(
                        "Certains téléphones coupent les applications en arrière-plan. Excluez KM Pro de l'optimisation de batterie pour un suivi GPS fiable.",
                        style = MaterialTheme.typography.bodySmall, color = neon.textMuted,
                    )
                    Spacer(Modifier.height(8.dp))
                    GhostButton("Exclure de l'optimisation", { requestIgnoreBattery(ctx); scope.launch { vm.repo.settings.update { it.copy(batteryHintShown = true) } } }, icon = Icons.Filled.BatteryAlert, color = neon.warn)
                }
            }
        }
    }
}
