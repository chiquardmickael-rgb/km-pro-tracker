package fr.kmpro.tracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.LocalReduceMotion

data class ChartEntry(val label: String, val value: Double)

@Composable
private fun rememberGrowth(key: Any?): Animatable<Float, *> {
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(key) {
        if (reduce) anim.snapTo(1f) else { anim.snapTo(0f); anim.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    }
    return anim
}

/** Histogramme en barres 3D (face avant, dessus et côté) qui poussent à l'affichage. */
@Composable
fun Bars3D(entries: List<ChartEntry>, modifier: Modifier = Modifier, height: Dp = 170.dp, highlightIndex: Int = -1) {
    val neon = LocalNeon.current
    val grow = rememberGrowth(entries)
    val max = (entries.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = entries.size.coerceAtLeast(1)
            val slot = size.width / n
            val depth = (slot * 0.22f).coerceAtMost(14f * density)
            val barW = slot * 0.5f
            val baseY = size.height - 2f
            // sol
            drawLine(neon.glassBorder, Offset(0f, baseY), Offset(size.width, baseY), 1.5f)
            entries.forEachIndexed { i, e ->
                val h = ((e.value / max) * (size.height - depth - 6f)).toFloat() * grow.value
                val x = i * slot + (slot - barW - depth) / 2
                val top = baseY - h
                val hi = i == highlightIndex
                val c1 = if (hi) neon.magenta else neon.cyan
                val c2 = if (hi) neon.violet else neon.violet
                // face avant
                drawRect(Brush.verticalGradient(listOf(c1, c2.copy(alpha = 0.55f)), top, baseY), Offset(x, top), Size(barW, h))
                if (h > 0.5f) {
                    // dessus
                    val topPath = Path().apply {
                        moveTo(x, top); lineTo(x + depth, top - depth); lineTo(x + barW + depth, top - depth); lineTo(x + barW, top); close()
                    }
                    drawPath(topPath, c1.copy(alpha = 0.95f))
                    drawPath(topPath, Color.White.copy(alpha = 0.25f))
                    // côté
                    val side = Path().apply {
                        moveTo(x + barW, top); lineTo(x + barW + depth, top - depth); lineTo(x + barW + depth, baseY - depth); lineTo(x + barW, baseY); close()
                    }
                    drawPath(side, c2.copy(alpha = 0.6f))
                    drawPath(side, Color.Black.copy(alpha = 0.3f))
                    // reflet néon
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(x + 1.5f, top), Offset(x + 1.5f, baseY), 1.2f)
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            entries.forEach { e ->
                Text(e.label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = neon.textMuted, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
fun chartPalette(): List<Color> {
    val n = LocalNeon.current
    return listOf(n.cyan, n.magenta, n.violet, n.green, n.warn, Color(0xFF4DA3FF), Color(0xFFFF7A45), Color(0xFFB2FF59))
}

/** Anneau de répartition animé avec légende. */
@Composable
fun DonutChart(entries: List<ChartEntry>, modifier: Modifier = Modifier, size: Dp = 150.dp, centerText: String = "", valueFormat: (Double) -> String = { it.toString() }) {
    val neon = LocalNeon.current
    val colors = chartPalette()
    val grow = rememberGrowth(entries)
    val total = entries.sumOf { it.value }.coerceAtLeast(0.0001)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size)) {
                val stroke = this.size.minDimension * 0.16f
                val inset = stroke / 2 + 4f
                val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                drawArc(neon.glassBorder, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                var start = -90f
                entries.forEachIndexed { i, e ->
                    val sweep = (e.value / total * 360.0).toFloat() * grow.value
                    val c = colors[i % colors.size]
                    drawArc(c.copy(alpha = 0.25f), start, sweep, false, Offset(inset, inset), arc, style = Stroke(stroke * 1.35f))
                    drawArc(c, start, (sweep - 1.5f).coerceAtLeast(0f), false, Offset(inset, inset), arc, style = Stroke(stroke))
                    start += sweep
                }
            }
            Text(centerText, style = MaterialTheme.typography.titleSmall, color = neon.text)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.take(7).forEachIndexed { i, e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors[i % colors.size]))
                    Spacer(Modifier.width(6.dp))
                    Text(e.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = neon.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(valueFormat(e.value), style = MaterialTheme.typography.labelMedium, color = neon.textMuted)
                }
            }
        }
    }
}

/** Classement horizontal (top clients). */
@Composable
fun HBarList(entries: List<ChartEntry>, valueFormat: (Double) -> String, modifier: Modifier = Modifier) {
    val neon = LocalNeon.current
    val grow = rememberGrowth(entries)
    val max = (entries.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(0.0001)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { e ->
            Column {
                Row {
                    Text(e.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = neon.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(valueFormat(e.value), style = MaterialTheme.typography.labelLarge, color = neon.cyan)
                }
                Spacer(Modifier.height(3.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(neon.glass)) {
                    Box(
                        Modifier
                            .fillMaxWidth((e.value / max).toFloat() * grow.value)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(listOf(neon.violet, neon.cyan)))
                    )
                }
            }
        }
    }
}
