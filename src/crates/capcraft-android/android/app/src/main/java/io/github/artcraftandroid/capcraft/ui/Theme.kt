package io.github.artcraftandroid.capcraft.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Motionx's visual identity: deep cinema obsidian surfaces with a kinetic coral-vermilion accent. */
object Palette {
    val Black = Color(0xFF08090C)
    /** The editor's chrome: top bar, timeline and dock. */
    val Chrome = Color(0xFF0D0F14)
    /** Panels and sheets over the editor. */
    val Panel = Color(0xFF14171F)
    /** Cards and raised rows. */
    val Card = Color(0xFF1B1F29)
    val CardPressed = Color(0xFF242A37)
    val Divider = Color(0xFF232834)
    /** Motionx signature accent: kinetic coral-vermilion. */
    val Accent = Color(0xFFFF5436)
    val AccentSoft = Color(0x26FF5436)
    /** Crisp ink on the coral accent. */
    val OnAccent = Color(0xFFFFFFFF)
    /** The editor's top part: top bar, preview surround and play bar. */
    val EditorTop = Color(0xFF0C0E12)
    /** The timeline and the bottom bar under it. */
    val Timeline = Color(0xFF12151C)
    /** The bottom bar while a clip is selected, and the panels. */
    val DockSelected = Color(0xFF191D26)
    /** The back button of a bottom bar level. */
    val DockBack = Color(0xFF272D3B)
    /** Labels and icons in the bottom bar. */
    val DockText = Color(0xFFD8DCE6)
    /** The resolution chip in the top bar. */
    val Chip = Color(0xFF1F2430)
    /** The "add audio" / "add text" rows and their tiles. */
    val HintRow = Color(0xFF1A1E27)
    val HintIcon = Color(0xFF687082)
    val Text = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFF949CAE)
    val TextTertiary = Color(0xFF5F6677)
    val Disabled = Color(0xFF424857)
    /** Timeline clip colours by row — refined studio hues. */
    val TextClip = Color(0xFFE87A3E)
    /** Captions, a warm amber distinct from titles. */
    val CaptionClip = Color(0xFFDFA028)
    val EffectClip = Color(0xFF7B6AF0)
    val FilterClip = Color(0xFFD964A8)
    val StickerClip = Color(0xFFD8B731)
    val AudioClip = Color(0xFF1D464D)
    /** Beat marks on sound clips. */
    val Beat = Color(0xFFFFCE3A)
    val AudioWave = Color(0xFF39C0C8)
    val OverlayClip = Color(0xFF252A36)
    val Danger = Color(0xFFFF4D5A)
}

object Type {
    val Title = TextStyle(color = Palette.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val Body = TextStyle(color = Palette.Text, fontSize = 14.sp, letterSpacing = 0.sp)
    val BodyStrong = TextStyle(color = Palette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp)
    val Small = TextStyle(color = Palette.TextSecondary, fontSize = 12.sp)
    val Tiny = TextStyle(color = Palette.TextSecondary, fontSize = 10.sp, letterSpacing = 0.1.sp)
    val DockLabel = TextStyle(color = Palette.DockText, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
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
