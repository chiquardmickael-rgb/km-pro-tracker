package fr.kmpro.tracker.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.LocalReduceMotion
import kotlin.random.Random

private data class Particle(val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float)

/** Fond « synthwave » : dégradé profond, soleil diffus, grille en perspective animée et particules. */
@Composable
fun NeonBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val neon = LocalNeon.current
    val reduce = LocalReduceMotion.current
    val particles = remember { List(40) { Particle(Random.nextFloat(), Random.nextFloat() * 0.6f, Random.nextFloat() * 1.8f + 0.6f, Random.nextFloat() * 0.5f + 0.2f, Random.nextFloat()) } }
    val transition = rememberInfiniteTransition(label = "grid")
    val animT = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val parallax = LocalParallax.current
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = if (reduce) 0f else animT.value
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(neon.bg, neon.bg2, neon.bg)))
            val px = if (reduce) 0f else parallax.value.x * 18f
            val horizon = h * 0.58f
            // halo de l'horizon
            drawCircle(
                Brush.radialGradient(
                    listOf(neon.magenta.copy(alpha = if (neon.isDark) 0.22f else 0.12f), Color.Transparent),
                    center = Offset(w / 2 + px, horizon), radius = w * 0.75f,
                ),
                radius = w * 0.75f, center = Offset(w / 2 + px, horizon),
            )
            // particules / étoiles
            particles.forEach { p ->
                val tw = 0.4f + 0.6f * kotlin.math.abs(kotlin.math.sin((t + p.phase) * Math.PI * 2).toFloat())
                val y = ((p.y + t * p.speed * 0.05f) % 0.6f) * h
                drawCircle(neon.cyan.copy(alpha = (if (neon.isDark) 0.55f else 0.3f) * tw), p.r * density, Offset(p.x * w + px * p.speed, y))
            }
            // grille en perspective (sol)
            val gridColor = neon.grid
            val lines = 14
            for (i in 0..lines) {
                // lignes horizontales qui défilent vers le spectateur
                val z = ((i + t) / lines)
                val yy = horizon + (h - horizon) * z * z
                val a = (z * 0.6f).coerceIn(0f, 0.6f) * (if (neon.isDark) 1f else 0.5f)
                drawLine(gridColor.copy(alpha = a), Offset(0f, yy), Offset(w, yy), strokeWidth = 1.2f * density)
            }
            val vCount = 18
            for (i in -vCount..vCount) {
                val xBottom = w / 2 + i * (w / 6f) + px * 2
                val xTop = w / 2 + i * (w / 60f) + px * 0.3f
                drawLine(
                    Brush.verticalGradient(listOf(Color.Transparent, gridColor.copy(alpha = if (neon.isDark) 0.5f else 0.25f)), horizon, h),
                    Offset(xTop, horizon), Offset(xBottom, h), strokeWidth = 1f * density,
                )
            }
            // voile pour la lisibilité du contenu
            drawRect(Brush.verticalGradient(listOf(neon.bg.copy(alpha = 0.35f), Color.Transparent, neon.bg.copy(alpha = 0.55f))))
        }
        content()
    }
}
