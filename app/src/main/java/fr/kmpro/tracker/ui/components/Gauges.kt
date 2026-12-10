package fr.kmpro.tracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.LocalReduceMotion
import fr.kmpro.tracker.ui.theme.Orbitron
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Compteur kilométrique façon tableau de bord : tambours de chiffres qui défilent (comme un vrai compteur mécanique),
 * avec effet de cylindre 3D (dégradés haut/bas) et inclinaison en perspective.
 * @param value valeur en km (affichée avec 1 décimale)
 */
@Composable
fun Odometer3D(value: Double, modifier: Modifier = Modifier, intDigits: Int = 5, digitHeight: Dp = 56.dp) {
    val neon = LocalNeon.current
    val reduce = LocalReduceMotion.current
    val animated by animateFloatAsState(
        targetValue = (value * 10).toFloat(), animationSpec = tween(if (reduce) 0 else 900), label = "odo",
    )
    val total = intDigits + 1
    Row(
        modifier
            .graphicsLayer { rotationX = if (reduce) 0f else 14f; cameraDistance = 10f * density }
            .background(Brush.verticalGradient(listOf(Color(0xFF02040A), Color(0xFF0C1430), Color(0xFF02040A))), RoundedCornerShape(12.dp))
            .border(1.5.dp, Brush.horizontalGradient(listOf(neon.cyan, neon.violet, neon.magenta)), RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in total - 1 downTo 0) {
            val place = 10.0.pow(i).toFloat()
            // valeur du tambour : chiffre entier + fraction de défilement (uniquement quand les tambours inférieurs passent de 9 à 0)
            val raw = animated / place
            val digit = floor(raw % 10f)
            val lower = animated % place
            val frac = if (i == 0) raw - floor(raw) else ((lower - (place - 1f)).coerceIn(0f, 1f))
            DigitDrum(digit.toInt(), frac, digitHeight, isDecimal = i == 0)
            if (i == 1) {
                Text(",", color = neon.cyan, fontFamily = Orbitron, fontSize = (digitHeight.value * 0.5f).sp, modifier = Modifier.padding(horizontal = 1.dp))
            } else if (i > 0) Spacer(Modifier.width(3.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text("km", color = neon.textMuted, fontFamily = Orbitron, fontSize = 12.sp)
    }
}

@Composable
private fun DigitDrum(digit: Int, frac: Float, h: Dp, isDecimal: Boolean) {
    val neon = LocalNeon.current
    val color = if (isDecimal) neon.magenta else neon.cyan
    Box(
        Modifier
            .size(width = h * 0.62f, height = h)
            .clipToBounds()
            .background(Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF111A3A), Color(0xFF000000))), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.requiredHeight(h * 2).graphicsLayer { translationY = -frac * h.toPx() + h.toPx() / 2f }) {
            Text(
                "$digit", color = color, fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = (h.value * 0.62f).sp,
                modifier = Modifier.height(h).padding(top = (h.value * 0.08f).dp),
                style = MaterialTheme.typography.displaySmall.copy(shadow = androidx.compose.ui.graphics.Shadow(color, blurRadius = 16f)),
            )
            Text(
                "${(digit + 1) % 10}", color = color, fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = (h.value * 0.62f).sp,
                modifier = Modifier.height(h).padding(top = (h.value * 0.08f).dp),
                style = MaterialTheme.typography.displaySmall.copy(shadow = androidx.compose.ui.graphics.Shadow(color, blurRadius = 16f)),
            )
        }
        // reflets du cylindre
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.75f), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
    }
}

/** Jauge circulaire néon (vitesse, progression…). */
@Composable
fun NeonGauge(
    value: Float,
    max: Float,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    color: Color = LocalNeon.current.cyan,
    color2: Color = LocalNeon.current.magenta,
) {
    val neon = LocalNeon.current
    val reduce = LocalReduceMotion.current
    val progress by animateFloatAsState((value / max).coerceIn(0f, 1f), tween(if (reduce) 0 else 700), label = "gauge")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.07f
            val inset = stroke * 1.5f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val tl = Offset(inset, inset)
            val start = 135f
            val sweepMax = 270f
            drawArc(neon.glassBorder, start, sweepMax, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            // graduations
            val c = center
            val r = arcSize.width / 2
            for (i in 0..27) {
                val ang = Math.toRadians((start + sweepMax * i / 27.0))
                val inner = r - stroke * (if (i % 3 == 0) 1.6f else 1.1f)
                drawLine(
                    neon.textMuted.copy(alpha = 0.6f),
                    Offset(c.x + cos(ang).toFloat() * inner, c.y + sin(ang).toFloat() * inner),
                    Offset(c.x + cos(ang).toFloat() * (r - stroke * 0.7f), c.y + sin(ang).toFloat() * (r - stroke * 0.7f)),
                    strokeWidth = if (i % 3 == 0) 3f else 1.5f,
                )
            }
            val brush = Brush.sweepGradient(listOf(color, color2, color), c)
            // halo
            for (g in 3 downTo 1) {
                drawArc(color.copy(alpha = 0.12f), start, sweepMax * progress, false, tl, arcSize, style = Stroke(stroke + g * stroke * 0.6f, cap = StrokeCap.Round))
            }
            drawArc(brush, start, sweepMax * progress, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            // aiguille
            val ang = Math.toRadians((start + sweepMax * progress).toDouble())
            drawLine(color2, c, Offset(c.x + cos(ang).toFloat() * r * 0.72f, c.y + sin(ang).toFloat() * r * 0.72f), strokeWidth = stroke * 0.35f, cap = StrokeCap.Round)
            drawCircle(color, stroke * 0.6f, c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = size * 0.42f)) {
            Text(valueText, color = neon.text, fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.11f).sp)
            Text(label, color = neon.textMuted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
