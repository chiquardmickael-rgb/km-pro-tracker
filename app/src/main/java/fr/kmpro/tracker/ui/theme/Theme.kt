package fr.kmpro.tracker.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.kmpro.tracker.R
import fr.kmpro.tracker.data.ThemeMode

@Immutable
data class NeonPalette(
    val isDark: Boolean,
    val bg: Color,
    val bg2: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val text: Color,
    val textMuted: Color,
    val cyan: Color,
    val magenta: Color,
    val violet: Color,
    val green: Color,
    val warn: Color,
    val error: Color,
    val grid: Color,
)

val DarkNeon = NeonPalette(
    isDark = true,
    bg = Color(0xFF05070F),
    bg2 = Color(0xFF0B1030),
    glass = Color(0x14FFFFFF),
    glassStrong = Color(0x26FFFFFF),
    glassBorder = Color(0x33FFFFFF),
    text = Color(0xFFE8F4FF),
    textMuted = Color(0xFF8C9DBE),
    cyan = Color(0xFF00E5FF),
    magenta = Color(0xFFFF2BD6),
    violet = Color(0xFF7C4DFF),
    green = Color(0xFF00FFA3),
    warn = Color(0xFFFFC23D),
    error = Color(0xFFFF4D6D),
    grid = Color(0xFF7C4DFF),
)

val LightNeon = NeonPalette(
    isDark = false,
    bg = Color(0xFFF1F5FD),
    bg2 = Color(0xFFE1E8FA),
    glass = Color(0xB3FFFFFF),
    glassStrong = Color(0xE6FFFFFF),
    glassBorder = Color(0x403A4A7A),
    text = Color(0xFF0B1430),
    textMuted = Color(0xFF55627F),
    cyan = Color(0xFF0090A8),
    magenta = Color(0xFFC0129F),
    violet = Color(0xFF5A35D6),
    green = Color(0xFF00916A),
    warn = Color(0xFFB37400),
    error = Color(0xFFD0223F),
    grid = Color(0xFF8DA2D8),
)

val LocalNeon = staticCompositionLocalOf { DarkNeon }
/** true si les animations doivent être réduites (réglage de l'app ou de l'accessibilité système). */
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalGyroEnabled = staticCompositionLocalOf { true }

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Orbitron = FontFamily(
    variable(R.font.orbitron, 400), variable(R.font.orbitron, 500), variable(R.font.orbitron, 600),
    variable(R.font.orbitron, 700), variable(R.font.orbitron, 900),
)

val Exo2 = FontFamily(
    variable(R.font.exo2, 300), variable(R.font.exo2, 400), variable(R.font.exo2, 500),
    variable(R.font.exo2, 600), variable(R.font.exo2, 700),
)

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.orb(w: FontWeight = FontWeight.SemiBold) = copy(fontFamily = Orbitron, fontWeight = w, letterSpacing = 0.5.sp)
    fun TextStyle.exo(w: FontWeight? = null) = copy(fontFamily = Exo2, fontWeight = w ?: fontWeight)
    return Typography(
        displayLarge = base.displayLarge.orb(FontWeight.Bold),
        displayMedium = base.displayMedium.orb(FontWeight.Bold),
        displaySmall = base.displaySmall.orb(FontWeight.Bold),
        headlineLarge = base.headlineLarge.orb(),
        headlineMedium = base.headlineMedium.orb(),
        headlineSmall = base.headlineSmall.orb(),
        titleLarge = base.titleLarge.orb(),
        titleMedium = base.titleMedium.exo(FontWeight.SemiBold),
        titleSmall = base.titleSmall.exo(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.exo(),
        bodyMedium = base.bodyMedium.exo(),
        bodySmall = base.bodySmall.exo(),
        labelLarge = base.labelLarge.exo(FontWeight.SemiBold),
        labelMedium = base.labelMedium.exo(FontWeight.Medium),
        labelSmall = base.labelSmall.exo(FontWeight.Medium),
    )
}

@Composable
fun KmProTheme(mode: ThemeMode, reduceAnimations: Boolean, gyro: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val neon = if (dark) DarkNeon else LightNeon
    val ctx = LocalContext.current
    val systemNoAnim = runCatching {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
    val scheme = if (dark) darkColorScheme(
        primary = neon.cyan, onPrimary = Color(0xFF001F26),
        secondary = neon.magenta, onSecondary = Color.White,
        tertiary = neon.green, onTertiary = Color(0xFF00281A),
        background = neon.bg, onBackground = neon.text,
        surface = Color(0xFF0D1226), onSurface = neon.text,
        surfaceVariant = Color(0xFF161D3A), onSurfaceVariant = neon.textMuted,
        surfaceContainer = Color(0xFF10162E), surfaceContainerHigh = Color(0xFF151C38),
        surfaceContainerHighest = Color(0xFF1B2342), surfaceContainerLow = Color(0xFF0C1124),
        outline = neon.glassBorder, outlineVariant = Color(0x22FFFFFF),
        error = neon.error, primaryContainer = Color(0xFF003A45), onPrimaryContainer = neon.cyan,
        secondaryContainer = Color(0xFF3D0B35), onSecondaryContainer = Color(0xFFFFB7EE),
    ) else lightColorScheme(
        primary = neon.cyan, onPrimary = Color.White,
        secondary = neon.magenta, onSecondary = Color.White,
        tertiary = neon.green, onTertiary = Color.White,
        background = neon.bg, onBackground = neon.text,
        surface = Color.White, onSurface = neon.text,
        surfaceVariant = Color(0xFFE3E9F7), onSurfaceVariant = neon.textMuted,
        outline = neon.glassBorder, error = neon.error,
        primaryContainer = Color(0xFFCCF4FA), onPrimaryContainer = Color(0xFF003A45),
        secondaryContainer = Color(0xFFFFD6F4), onSecondaryContainer = Color(0xFF4A0040),
    )
    CompositionLocalProvider(
        LocalNeon provides neon,
        LocalReduceMotion provides (reduceAnimations || systemNoAnim),
        LocalGyroEnabled provides (gyro && !reduceAnimations && !systemNoAnim),
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}
