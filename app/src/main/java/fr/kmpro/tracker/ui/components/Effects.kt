package fr.kmpro.tracker.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.ui.theme.LocalGyroEnabled
import fr.kmpro.tracker.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

/** Inclinaison de l'appareil normalisée (-1..1), utilisée pour la parallaxe. */
val LocalParallax = compositionLocalOf<State<Offset>> { mutableStateOf(Offset.Zero) }

/** Écoute le capteur de gravité (ou l'accéléromètre) et produit une inclinaison lissée relative à la position de départ. */
@Composable
fun rememberParallaxState(enabled: Boolean): State<Offset> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled) {
        if (!enabled) {
            state.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var baseX = Float.NaN
        var baseY = Float.NaN
        var sx = 0f
        var sy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = e.values[0] / SensorManager.GRAVITY_EARTH
                val y = e.values[1] / SensorManager.GRAVITY_EARTH
                if (baseX.isNaN()) { baseX = x; baseY = y }
                // la position de référence suit lentement la tenue du téléphone
                baseX += (x - baseX) * 0.01f
                baseY += (y - baseY) * 0.01f
                sx += ((x - baseX) - sx) * 0.15f
                sy += ((y - baseY) - sy) * 0.15f
                state.value = Offset((sx * 2.5f).coerceIn(-1f, 1f), (sy * 2.5f).coerceIn(-1f, 1f))
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }
    return state
}

/**
 * Effet 3D : la carte s'incline vers le point touché et suit l'inclinaison du téléphone (parallaxe gyroscopique).
 */
fun Modifier.tilt3d(maxDegrees: Float = 7f, parallax: Boolean = true): Modifier = composed {
    val reduce = LocalReduceMotion.current
    if (reduce) return@composed this
    val gyroOn = LocalGyroEnabled.current && parallax
    val tilt = LocalParallax.current
    val rx = remember { Animatable(0f) }
    val ry = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                val nx = (down.position.x / w - 0.5f) * 2f
                val ny = (down.position.y / h - 0.5f) * 2f
                scope.launch { ry.animateTo(nx * maxDegrees, spring(stiffness = Spring.StiffnessMedium)) }
                scope.launch { rx.animateTo(-ny * maxDegrees, spring(stiffness = Spring.StiffnessMedium)) }
                scope.launch { press.animateTo(0.97f, spring(stiffness = Spring.StiffnessMedium)) }
                do {
                    val ev = awaitPointerEvent()
                } while (ev.changes.any { it.pressed })
                scope.launch { rx.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
                scope.launch { ry.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
                scope.launch { press.animateTo(1f, spring(dampingRatio = 0.5f)) }
            }
        }
        .graphicsLayer {
            val g = if (gyroOn) tilt.value else Offset.Zero
            rotationX = rx.value + g.y * maxDegrees * 0.6f
            rotationY = ry.value - g.x * maxDegrees * 0.6f
            scaleX = press.value
            scaleY = press.value
            cameraDistance = 14f * density
        }
}

/** Halo néon autour d'un élément (traits concentriques de plus en plus transparents). */
fun Modifier.neonGlow(color: Color, radius: Dp = 16.dp, glow: Dp = 10.dp, alpha: Float = 0.55f): Modifier =
    this.drawBehind {
        val steps = 6
        val g = glow.toPx()
        for (i in steps downTo 1) {
            val spread = g * i / steps
            drawRoundRect(
                color = color.copy(alpha = alpha * (1f - i.toFloat() / (steps + 1)) * 0.5f),
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + spread * 2, size.height + spread * 2),
                cornerRadius = CornerRadius(radius.toPx() + spread),
                style = Stroke(width = g / steps * 1.6f),
            )
        }
    }
