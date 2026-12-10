package fr.kmpro.tracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.Orbitron

/** Carte en verre dépoli avec bord lumineux en dégradé. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = LocalNeon.current.cyan,
    tilt: Boolean = true,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val neon = LocalNeon.current
    val shape = RoundedCornerShape(20.dp)
    var m = modifier
    if (tilt) m = m.tilt3d()
    if (glow) m = m.neonGlow(accent, 20.dp)
    Column(
        m
            .shadow(if (neon.isDark) 0.dp else 6.dp, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(neon.glassStrong, neon.glass, neon.glass.copy(alpha = neon.glass.alpha * 0.6f))
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), neon.glassBorder, neon.magenta.copy(alpha = 0.55f)))
                ),
                shape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Bouton néon en relief : dégradé, halo, enfoncement au toucher. */
@Composable
fun NeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = LocalNeon.current.cyan,
    color2: Color = LocalNeon.current.violet,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val neon = LocalNeon.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 0f, label = "press")
    val shape = RoundedCornerShape(16.dp)
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier
            .graphicsLayer {
                translationY = depth * 3.dp.toPx()
                scaleX = 1f - depth * 0.03f
                scaleY = 1f - depth * 0.03f
                this.alpha = alpha
            }
            .then(if (enabled) Modifier.neonGlow(color, 16.dp, glow = if (pressed) 4.dp else 9.dp) else Modifier)
            .shadow((6 - depth * 4).dp, shape, ambientColor = color, spotColor = color)
            .clip(shape)
            .background(Brush.linearGradient(listOf(color, color2)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.Transparent)), shape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .defaultMinSize(minHeight = if (compact) 40.dp else 52.dp)
            .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 8.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, null, tint = if (neon.isDark) Color(0xFF02121A) else Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text.uppercase(), color = if (neon.isDark) Color(0xFF02121A) else Color.White,
                fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 14.sp,
                letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Bouton secondaire au contour néon. */
@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = LocalNeon.current.cyan, enabled: Boolean = true) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(shape)
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .background(color.copy(alpha = 0.08f))
            .clickable(enabled = enabled, onClick = onClick)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    val neon = LocalNeon.current
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).background(Brush.verticalGradient(listOf(neon.cyan, neon.magenta)), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.titleSmall.copy(fontFamily = Orbitron, letterSpacing = 1.5.sp), color = neon.text, modifier = Modifier.weight(1f))
        action?.invoke(this)
    }
}

/** Valeur clé lumineuse (chiffre en Orbitron avec halo de texte). */
@Composable
fun NeonValue(value: String, label: String, modifier: Modifier = Modifier, color: Color = LocalNeon.current.cyan, big: Boolean = false) {
    val neon = LocalNeon.current
    Column(modifier, horizontalAlignment = Alignment.Start) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = if (big) 26.sp else 18.sp,
                shadow = if (neon.isDark) androidx.compose.ui.graphics.Shadow(color.copy(alpha = 0.8f), blurRadius = 18f) else null,
            ),
            color = color, maxLines = 1,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = neon.textMuted, maxLines = 2)
    }
}

@Composable
fun NeonChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalNeon.current.cyan) {
    val neon = LocalNeon.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) color.copy(alpha = 0.22f) else neon.glass)
            .border(1.dp, if (selected) color else neon.glassBorder, shape)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 36.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) color else neon.text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun StatusBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        maxLines = 1,
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val neon = LocalNeon.current
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = neon.cyan.copy(alpha = 0.7f), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = neon.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = neon.textMuted, textAlign = TextAlign.Center)
    }
}

@Composable
fun WarningBox(text: String, modifier: Modifier = Modifier, color: Color = LocalNeon.current.warn) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(androidx.compose.material.icons.Icons.Filled.Warning, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun IconBubble(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.08f))))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.55f)) }
}
