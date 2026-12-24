package io.github.artcraftandroid.capcraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Motionx original studio visual system: precision carbon-graphite broadcast surfaces,
 * sharp hairline boundaries, tabular telemetry typography, and kinetic vermilion signal accents.
 */
object Palette {
    /** Deep calibrated carbon canvas. */
    val Black = Color(0xFF07080A)
    /** Console chrome: top bar, rail headers and status strips. */
    val Chrome = Color(0xFF0E1015)
    /** Inspector panels and elevated drawers. */
    val Panel = Color(0xFF13161D)
    /** Raised control wells and cards. */
    val Card = Color(0xFF1A1E28)
    val CardPressed = Color(0xFF232938)
    val Divider = Color(0xFF252B38)
    val Rim = Color(0xFF333B4D)
    /** Motionx signature signal: kinetic vermilion. */
    val Accent = Color(0xFFFF5A36)
    val AccentSoft = Color(0x28FF5A36)
    val AccentGlow = Color(0x55FF5A36)
    /** Crisp ink on vermilion. */
    val OnAccent = Color(0xFFFFFFFF)
    /** Editor monitor stage. */
    val EditorTop = Color(0xFF090B0E)
    /** Precision multi-track timeline deck. */
    val Timeline = Color(0xFF0F1218)
    /** Timeline track header rail. */
    val TrackHeader = Color(0xFF141821)
    /** Active command deck / selected context surface. */
    val DockSelected = Color(0xFF161A23)
    /** Back / neutral action well. */
    val DockBack = Color(0xFF242A38)
    /** Primary deck ink. */
    val DockText = Color(0xFFE0E4EE)
    /** Telemetry chip surface. */
    val Chip = Color(0xFF1B202C)
    /** Track lane empty bands. */
    val HintRow = Color(0xFF131720)
    val HintIcon = Color(0xFF6B7488)
    val Text = Color(0xFFF5F7FC)
    val TextSecondary = Color(0xFF939DB2)
    val TextTertiary = Color(0xFF5D6679)
    val Disabled = Color(0xFF3F4656)
    /** Precision status & track identity hues. */
    val SignalCyan = Color(0xFF2EC4D6)
    val SignalAmber = Color(0xFFF5A623)
    val SignalGreen = Color(0xFF3AD29F)
    /** Timeline clip surfaces by track type. */
    val TextClip = Color(0xFFCF6B2F)
    val CaptionClip = Color(0xFFC8901E)
    val EffectClip = Color(0xFF6D5CE6)
    val FilterClip = Color(0xFFC94F92)
    val StickerClip = Color(0xFFBF9E24)
    val AudioClip = Color(0xFF143C44)
    val Beat = Color(0xFFFFD147)
    val AudioWave = Color(0xFF2EC4D6)
    val OverlayClip = Color(0xFF222938)
    val Danger = Color(0xFFFF4757)
}

object Type {
    val Title = TextStyle(
        color = Palette.Text,
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
    )
    val Body = TextStyle(
        color = Palette.Text,
        fontSize = 14.sp,
        letterSpacing = 0.sp,
    )
    val BodyStrong = TextStyle(
        color = Palette.Text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    )
    val Small = TextStyle(
        color = Palette.TextSecondary,
        fontSize = 12.sp,
    )
    val Tiny = TextStyle(
        color = Palette.TextSecondary,
        fontSize = 10.sp,
        letterSpacing = 0.2.sp,
    )
    val DockLabel = TextStyle(
        color = Palette.DockText,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    )
    /** Tabular monospaced style for timecodes, FPS, durations, and render telemetry. */
    val Timecode = TextStyle(
        color = Palette.Text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.3.sp,
    )
    val Badge = TextStyle(
        color = Palette.TextSecondary,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
    )
}

@Composable
fun CapCraftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.OnAccent,
            background = Palette.Black,
            surface = Palette.Panel,
            surfaceVariant = Palette.Card,
            outline = Palette.Divider,
            onSurface = Palette.Text,
            onBackground = Palette.Text,
            error = Palette.Danger,
        ),
        content = content,
    )
}
