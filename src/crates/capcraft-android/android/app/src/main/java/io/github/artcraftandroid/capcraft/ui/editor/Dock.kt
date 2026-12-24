package io.github.artcraftandroid.capcraft.ui.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.capcraft.core.ClipView
import io.github.artcraftandroid.capcraft.core.RowKind
import io.github.artcraftandroid.capcraft.ui.Glyph
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.MaterialIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.Type
import io.github.artcraftandroid.capcraft.ui.common.MediaKinds
import io.github.artcraftandroid.capcraft.ui.common.MediaPick

/** One tool of the Motionx command deck. */
data class Tool(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    /** A thin separator between groups of tools rather than a tool. */
    val divider: Boolean = false,
    val action: () -> Unit,
)

/** Top-level command categories in Motionx's 2-tier deck. */
private data class DeckCategory(
    val id: String,
    val label: String,
    val tint: Color,
)

private val DECK_CATEGORIES = listOf(
    DeckCategory("cut", "Edit", Palette.Accent),
    DeckCategory("audio", "Audio", Palette.SignalCyan),
    DeckCategory("text", "Text", Palette.SignalAmber),
    DeckCategory("fx", "FX", Color(0xFFB388FF)),
    DeckCategory("color", "Color", Palette.SignalGreen),
    DeckCategory("canvas", "Canvas", Palette.TextSecondary),
)

/**
 * The deck while several clips are chosen together: count readout, add text, delete all, and exit.
 */
private fun multiTools(vm: EditorViewModel): List<Tool> {
    val chosen = vm.chosen.orEmpty()
    return listOf(
        Tool("addtext", "Add text", LucideIcons.Type) {
            vm.chosen = null
            vm.select(null)
            vm.panel = Panel.Text(null)
        },
        divider("d-multi"),
        Tool("delete", "Delete", LucideIcons.Trash2, enabled = chosen.isNotEmpty()) {
            vm.edit { delete(chosen.toList()) }
            vm.chosen = null
        },
        Tool("deselect", if (chosen.isEmpty()) "Done" else "Clear (${chosen.size})", LucideIcons.SquareCheckBig) { vm.chosen = null },
    )
}

/** A thin vertical rule between tool clusters. */
private fun divider(id: String) = Tool(id, "", LucideIcons.X, divider = true) {}

/** The pickers the command deck launches. */
class Pickers(
    val visual: (onPicked: (List<Uri>) -> Unit) -> Unit,
    val single: (onPicked: (Uri) -> Unit) -> Unit,
    val audio: (onPicked: (Uri) -> Unit) -> Unit,
    val video: (onPicked: (Uri) -> Unit) -> Unit,
    /** A caption file, through the system's document picker. */
    val captions: (onPicked: (Uri) -> Unit) -> Unit,
    /** Where a SubRip file of the captions goes, through the system's save dialog, starting from a name. */
    val saveCaptions: (name: String, onPicked: (Uri) -> Unit) -> Unit,
)

@Composable
fun rememberPickers(): Pickers {
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { PickerCallbacks.audio?.invoke(it) }
    }
    val captions = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { PickerCallbacks.captions?.invoke(it) }
    }
    val saveCaptions = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        uri?.let { PickerCallbacks.saveCaptions?.invoke(it) }
    }
    return Pickers(
        visual = { cb -> MediaPick.open(MediaKinds.BOTH, multiple = true) { cb(it) } },
        single = { cb -> MediaPick.open(MediaKinds.BOTH, multiple = false) { cb(it.first()) } },
        audio = { cb -> PickerCallbacks.audio = cb; audio.launch(arrayOf("audio/*")) },
        video = { cb -> MediaPick.open(MediaKinds.VIDEO, multiple = false) { cb(it.first()) } },
        captions = { cb ->
            PickerCallbacks.captions = cb
            captions.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/octet-stream"))
        },
        saveCaptions = { name, cb -> PickerCallbacks.saveCaptions = cb; saveCaptions.launch(name) },
    )
}

/** Where a picker's result goes (the launchers outlive the lambdas that start them). */
private object PickerCallbacks {
    var audio: ((Uri) -> Unit)? = null
    var captions: ((Uri) -> Unit)? = null
    var saveCaptions: ((Uri) -> Unit)? = null
}

/**
 * Motionx 2-tier Command Deck:
 * - At rest: Tier 1 is a fixed category rail (`Edit · Audio · Text · FX · Color · Canvas`);
 *   Tier 2 shows crisp compact action tiles for the active category (100% of tools accessible).
 * - With a clip selected: Tier 1 becomes a Clip Context Strip with a color-coded kind badge and
 *   instant pinned actions (`Split`, `Dup`, `Del`, `Close`); Tier 2 lists all contextual tools
 *   (and sub-levels like Speed / Transform / Remove BG / Effects).
 * - With multi-select active: dedicated batch strip.
 */
@Composable
fun Dock(vm: EditorViewModel) {
    val pickers = rememberPickers()
    val selected = vm.selectedClip
    val row = vm.selectedRow
    val choosing = vm.chosen != null
    val sub = vm.clipLevel

    // Sync any programmatic dock group push into activeCategory
    val pushedGroup = (vm.dock.lastOrNull() as? DockLevel.Group)?.id
    val categoryId = remember(vm.activeCategory, pushedGroup) {
        when (pushedGroup) {
            "audio" -> "audio"
            "text", "captions" -> "text"
            "effects" -> "fx"
            "filters" -> "color"
            "overlay" -> "cut"
            "background" -> "canvas"
            else -> vm.activeCategory.ifBlank { "cut" }
        }
    }

    val key = when {
        choosing -> "multi"
        selected != null -> "clip:$row:${selected.kind}:${sub.orEmpty()}"
        else -> "cat:$categoryId"
    }

    val tools = when {
        choosing -> multiTools(vm)
        selected != null && row != null && sub != null -> clipSubTools(vm, selected, sub)
        selected != null && row != null -> clipTools(vm, selected, row, pickers)
        else -> categoryTools(vm, categoryId, pickers)
    }

    val activeTint = when {
        choosing -> Palette.SignalAmber
        selected != null -> clipBadgeColor(selected, row)
        else -> DECK_CATEGORIES.firstOrNull { it.id == categoryId }?.tint ?: Palette.Accent
    }

    Column(
        Modifier
            .fillMaxWidth()
            .height(EditorMetrics.DockHeight)
            .background(Palette.Chrome),
    ) {
        // Architectural top hairline
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Divider))

        // Tier 1: Category Rail OR Clip Context Strip OR Multi-Select Bar
        when {
            choosing -> MultiContextRail(vm)
            selected != null && row != null -> ClipContextRail(vm, selected, row, sub, activeTint)
            else -> CategoryRail(
                activeId = categoryId,
                onSelect = { id ->
                    vm.activeCategory = id
                    vm.dock = listOf(DockLevel.Root)
                },
            )
        }

        // Hairline between Tier 1 and Tier 2
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))

        // Tier 2: Action Deck
        AnimatedContent(
            targetState = key,
            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
            label = "motionx-deck",
            modifier = Modifier.weight(1f).fillMaxWidth().background(if (selected != null || choosing) Palette.DockSelected else Palette.Chrome),
        ) { stateKey ->
            if (tools.size <= 5 && tools.none { it.divider }) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tools.forEach { tool ->
                        DeckActionTile(
                            tool = tool,
                            accent = activeTint,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                val listState = remember(stateKey, tools.firstOrNull()?.id) { LazyListState() }
                LazyRow(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(tools, key = { it.id }) { tool ->
                        if (tool.divider) {
                            Box(
                                Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(1.dp, 28.dp)
                                    .background(Palette.Rim),
                            )
                        } else {
                            DeckActionTile(tool = tool, accent = activeTint)
                        }
                    }
                }
            }
        }
    }
}

/** Tier 1 (at rest): crisp horizontal category rail with bottom color bar. */
@Composable
private fun CategoryRail(activeId: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(36.dp).background(Palette.Black),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DECK_CATEGORIES.forEach { cat ->
            val active = cat.id == activeId
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (active) Palette.Chrome else Color.Transparent)
                    .clickable { onSelect(cat.id) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cat.label.uppercase(),
                    style = Type.Badge.copy(
                        color = if (active) Palette.Text else Palette.TextTertiary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                if (active) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(0.72f)
                            .height(2.dp)
                            .background(cat.tint),
                    )
                }
            }
        }
    }
}

/** Tier 1 (clip selected): badge + sub-level breadcrumb + pinned instant Cut/Dup/Del/Done controls. */
@Composable
private fun ClipContextRail(
    vm: EditorViewModel,
    clip: ClipView,
    row: RowKind,
    sub: String?,
    tint: Color,
) {
    val inside = vm.playhead > clip.startUs + 30_000 && vm.playhead < clip.startUs + clip.durationUs - 30_000
    val badge = when {
        clip.kind == "image" && row == RowKind.TEXT -> "STK"
        clip.kind == "text" && clip.id in vm.captions -> "CAP"
        row == RowKind.MAIN -> "V1"
        row == RowKind.OVERLAY -> "OVL"
        row == RowKind.AUDIO || clip.kind == "audio" -> "AUD"
        row == RowKind.FILTER -> "FLT"
        row == RowKind.EFFECT -> "FX"
        clip.kind == "shape" -> "SHP"
        else -> "TXT"
    }
    Row(
        Modifier.fillMaxWidth().height(36.dp).background(Palette.Black).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Back from sub-level or close selection
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Card)
                .border(0.75.dp, Palette.Rim, RoundedCornerShape(4.dp))
                .clickable { if (sub != null) vm.clipLevel = null else vm.select(null) },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(
                if (sub != null) LucideIcons.ChevronLeft else LucideIcons.X,
                Palette.DockText,
                size = 15.dp,
                description = if (sub != null) "Back" else "Deselect",
            )
        }
        // Kind badge with left accent bar
        Row(
            Modifier
                .height(22.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(tint.copy(alpha = 0.16f))
                .border(0.75.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(badge, style = Type.Badge.copy(color = tint, fontSize = 10.sp))
        }
        if (sub != null) {
            Text(
                subLabel(sub),
                style = Type.Badge.copy(color = Palette.TextSecondary, fontSize = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.weight(1f))
        // Pinned quick actions so core editing never requires scrolling
        RailIconButton(LucideIcons.SquareSplitHorizontal, "Split", enabled = inside) {
            if (inside) vm.edit { split(listOf(clip.id), vm.playhead) }
            else vm.message = "Move the playhead inside the clip to split it"
        }
        RailIconButton(LucideIcons.Copy, "Duplicate", enabled = true) {
            vm.edit(select = { it.createdId.ifEmpty { null } }) { duplicate(clip.id) }
        }
        RailIconButton(LucideIcons.Trash2, "Delete", tint = Palette.Danger, enabled = true) {
            vm.edit { delete(listOf(clip.id)) }
            vm.select(null)
        }
    }
}

@Composable
private fun MultiContextRail(vm: EditorViewModel) {
    val count = vm.chosen?.size ?: 0
    Row(
        Modifier.fillMaxWidth().height(36.dp).background(Palette.Black).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$count SELECTED",
            style = Type.Badge.copy(color = Palette.SignalAmber, fontSize = 10.sp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            "DONE",
            style = Type.Badge.copy(color = Palette.Text, fontSize = 10.sp),
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Card)
                .border(0.75.dp, Palette.Rim, RoundedCornerShape(4.dp))
                .clickable { vm.chosen = null }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    description: String,
    tint: Color = Palette.DockText,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Palette.Card)
            .border(0.75.dp, Palette.Divider, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, if (enabled) tint else Palette.Disabled, size = 14.dp, description = description)
    }
}

private fun subLabel(sub: String): String = when (sub) {
    "speed" -> "SPEED"
    "transform" -> "TRANSFORM"
    "effects" -> "EFFECTS"
    "removebg" -> "CUTOUT"
    else -> sub.uppercase()
}

private fun clipBadgeColor(clip: ClipView, row: RowKind?): Color = when {
    row == RowKind.MAIN -> Palette.Accent
    row == RowKind.OVERLAY -> Color(0xFF4F9CF9)
    row == RowKind.AUDIO || clip.kind == "audio" -> Palette.SignalCyan
    row == RowKind.FILTER -> Palette.SignalGreen
    row == RowKind.EFFECT -> Color(0xFFB388FF)
    else -> Palette.SignalAmber
}

/** Compact architectural action tile for Tier 2. */
@Composable
private fun DeckActionTile(
    tool: Tool,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val tint = if (tool.enabled) Palette.DockText else Palette.Disabled
    Column(
        modifier
            .width(66.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (tool.enabled) Palette.Card.copy(alpha = 0.72f) else Palette.Card.copy(alpha = 0.30f))
            .border(0.75.dp, if (tool.enabled) Palette.Divider else Color.Transparent, RoundedCornerShape(6.dp))
            .clickable(enabled = tool.enabled, onClick = tool.action)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Glyph(tool.icon, if (tool.enabled && tool.id == "split") accent else tint, size = 19.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = tool.label,
            style = Type.DockLabel.copy(
                color = tint,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Organized category tools at rest — 100% of Motionx root and group tools, zero removals.
 */
private fun categoryTools(vm: EditorViewModel, categoryId: String, pickers: Pickers): List<Tool> = when (categoryId) {
    "audio" -> listOf(
        Tool("sounds", "Sounds", LucideIcons.Music2) { vm.panel = Panel.Sounds },
        Tool("soundfx", "Sound FX", LucideIcons.Sparkles) { vm.panel = Panel.SoundFx },
        Tool("voiceover", "Record", LucideIcons.Mic) { vm.panel = Panel.Voiceover },
        Tool("extracted", "Extract", LucideIcons.AudioLines) { pickers.video { vm.addFile(it, asAudio = true) } },
        divider("d-audio"),
        Tool("texttoaudio", "Text audio", LucideIcons.AudioLines) { vm.panel = Panel.Speech(null) },
        Tool("autolyrics", "Lyrics", LucideIcons.Music) { vm.panel = Panel.Lyrics },
    )
    "text" -> listOf(
        Tool("addtext", "Add text", LucideIcons.Type) { vm.panel = Panel.Text(null) },
        Tool("texttemplate", "Templates", LucideIcons.LayoutTemplate) { vm.panel = Panel.Text(null) },
        Tool("autocaptions", "Captions", LucideIcons.Captions) { vm.panel = Panel.Captions },
        Tool("entercaptions", "Manual cap", LucideIcons.TextCursorInput) { vm.panel = Panel.EnterCaptions },
        Tool("captiontemplates", "Cap styles", LucideIcons.LayoutTemplate) { vm.panel = Panel.CaptionTemplates },
        divider("d-text"),
        Tool("transcript", "Transcript", LucideIcons.FileText) { vm.panel = Panel.Transcript },
        Tool("autolyrics", "Lyrics", LucideIcons.Music) { vm.panel = Panel.Lyrics },
        Tool("importcaptions", "Import SRT", LucideIcons.FolderOpen) { pickers.captions { vm.importCaptions(it) } },
        Tool("exportcaptions", "Export SRT", LucideIcons.Download) { vm.exportCaptions { name -> pickers.saveCaptions(name) { vm.saveCaptions(it) } } },
        divider("d-text2"),
        Tool("stickers", "Stickers", LucideIcons.Sticker) { vm.panel = Panel.Stickers },
        Tool("draw", "Draw", LucideIcons.Paintbrush) { vm.panel = Panel.Draw },
        Tool("texttoaudio", "Text audio", LucideIcons.AudioLines) { vm.panel = Panel.Speech(null) },
    )
    "fx" -> listOf(
        Tool("videoeffects", "Video FX", LucideIcons.Star) { vm.panel = Panel.Packages("effect", Panel.Target.Layer) },
        Tool("bodyeffects", "Body FX", LucideIcons.UserRound) { vm.panel = Panel.BodyEffects },
        Tool("stickers", "Stickers", LucideIcons.Sticker) { vm.panel = Panel.Stickers },
        Tool("draw", "Draw", LucideIcons.Paintbrush) { vm.panel = Panel.Draw },
    )
    "color" -> listOf(
        Tool("adjust", "Adjust", LucideIcons.Settings2) { vm.panel = Panel.Adjust },
        Tool("filters", "Filters", LucideIcons.Blend) { vm.panel = Panel.Packages("filter", Panel.Target.Layer) },
    )
    "canvas" -> listOfNotNull(
        if (vm.isCollage) Tool("collage", "Layout", LucideIcons.LayoutTemplate) { vm.panel = Panel.Collage } else null,
        Tool("ratio", "Aspect", LucideIcons.Square) { vm.panel = Panel.Ratio },
        divider("d-bg"),
        Tool("bgcolor", "Color", LucideIcons.Palette) { vm.panel = Panel.Background(0) },
        Tool("bgimage", "Image", LucideIcons.Image) { vm.panel = Panel.Background(1) },
        Tool("bgblur", "Blur", LucideIcons.Droplet) { vm.panel = Panel.Background(2) },
    )
    // "cut" — primary editing entry points
    else -> listOfNotNull(
        if (vm.isCollage) Tool("collage", "Layout", LucideIcons.LayoutTemplate) { vm.panel = Panel.Collage } else null,
        Tool("edit", "Select clip", LucideIcons.Scissors) {
            vm.mainClipAtPlayhead()?.let { vm.select(it.id) } ?: run { vm.message = "Add a clip first" }
        },
        Tool("addoverlay", "Overlay", LucideIcons.SquarePlus) { pickers.single { vm.addFile(it, asAudio = false) } },
        Tool("addtext", "Text", LucideIcons.Type) { vm.panel = Panel.Text(null) },
        divider("d-cut"),
        Tool("captions", "Captions", LucideIcons.Captions) { vm.panel = Panel.Captions },
        Tool("transcript", "Transcript", LucideIcons.FileText) { vm.panel = Panel.Transcript },
        Tool("stickers", "Stickers", LucideIcons.Sticker) { vm.panel = Panel.Stickers },
        Tool("ratio", "Aspect", LucideIcons.Square) { vm.panel = Panel.Ratio },
    )
}

/** Kept so ToolSearch indexes every group cleanly. */
private fun groupTools(vm: EditorViewModel, id: String, pickers: Pickers): List<Tool> = when (id) {
    "audio" -> categoryTools(vm, "audio", pickers)
    "text", "captions" -> categoryTools(vm, "text", pickers)
    "effects" -> categoryTools(vm, "fx", pickers)
    "filters" -> categoryTools(vm, "color", pickers)
    "background" -> categoryTools(vm, "canvas", pickers)
    "overlay" -> listOf(Tool("addoverlay", "Add overlay", LucideIcons.SquarePlus) { pickers.single { vm.addFile(it, asAudio = false) } })
    else -> emptyList()
}

/** Second-level clip tools: Speed, Transform, Cutout (Remove BG), Effects. */
private fun clipSubTools(vm: EditorViewModel, clip: ClipView, level: String): List<Tool> = when (level) {
    "effects" -> listOf(
        Tool("videoeffects", "Video FX", LucideIcons.Star) { vm.panel = Panel.Packages("effect", Panel.Target.Clip) },
        Tool("bodyeffects", "Body FX", LucideIcons.UserRound) { vm.panel = Panel.BodyEffects },
    )
    "speed" -> listOf(
        Tool("normal", "Normal", LucideIcons.TrendingUp) { vm.panel = Panel.Speed(curve = false) },
        Tool("curve", "Curve", LucideIcons.ChartSpline) { vm.panel = Panel.Speed(curve = true) },
    )
    "transform" -> listOf(
        Tool("rotate", "Rotate", LucideIcons.RotateCw) { vm.rotate(clip) },
        Tool("mirror", "Mirror", LucideIcons.FlipVertical2) { vm.mirror(clip) },
        Tool("advanced", "Advanced", LucideIcons.SlidersHorizontal) { vm.panel = Panel.Basic },
    )
    "removebg" -> listOf(
        Tool("autoremove", "Auto cut", LucideIcons.UserRoundX) { vm.panel = Panel.RemoveBg },
        Tool("customremove", "Brush cut", LucideIcons.Paintbrush) { vm.panel = Panel.CustomCutout },
        Tool("chroma", "Chroma key", LucideIcons.Pipette) { vm.panel = Panel.Chroma },
        Tool("changebg", "Change BG", LucideIcons.ImagePlus, enabled = io.github.artcraftandroid.capcraft.ui.editor.panels.cutoutOn(vm, clip)) {
            vm.panel = Panel.Background(0)
        },
    )
    else -> emptyList()
}

private fun clipTools(vm: EditorViewModel, clip: ClipView, row: RowKind, pickers: Pickers): List<Tool> {
    val inside = vm.playhead > clip.startUs + 30_000 && vm.playhead < clip.startUs + clip.durationUs - 30_000
    val split = Tool("split", "Split", LucideIcons.SquareSplitHorizontal) {
        if (inside) vm.edit { split(listOf(clip.id), vm.playhead) } else vm.message = "Move the playhead inside the clip to split it"
    }
    val delete = Tool("delete", "Delete", LucideIcons.Trash) {
        vm.edit { delete(listOf(clip.id)) }
        vm.select(null)
    }
    val duplicate = Tool("duplicate", "Duplicate", LucideIcons.Copy) { vm.edit(select = { it.createdId.ifEmpty { null } }) { duplicate(clip.id) } }
    val graphs = Tool("graphs", "Graphs", LucideIcons.Spline, enabled = clip.keysUs.distinct().size >= 2) { vm.panel = Panel.Graphs }
    val layer = Tool("layer", "Layers", LucideIcons.Layers) { vm.panel = Panel.Layer }

    if (clip.kind == "image" && row == RowKind.TEXT) {
        return listOfNotNull(
            Tool("stickers", "Stickers", LucideIcons.Sticker) {
                vm.select(null)
                vm.panel = Panel.Stickers
            },
            divider("d-stickers"),
            split,
            Tool("animation", "Animate", LucideIcons.SquarePlay) { vm.panel = Panel.Animation },
            Tool("mirror", "Mirror", LucideIcons.FlipVertical2) { vm.mirror(clip) },
            Tool("basic", "Basic", LucideIcons.SlidersHorizontal) { vm.panel = Panel.Basic },
            layer,
            Tool("tracking", "Tracking", LucideIcons.Crosshair) { vm.panel = Panel.Tracking },
            Tool("multiselect", "Multi", LucideIcons.SquareCheckBig) {
                vm.select(null)
                vm.chosen = setOf(clip.id)
            },
            graphs.takeIf { it.enabled },
        )
    }
    if (clip.kind == "text" && clip.id in vm.captions) {
        return listOf(
            Tool("style", "Style", LucideIcons.ALargeSmall) { vm.panel = Panel.Text(clip.id) },
            Tool("editcaptions", "Batch edit", LucideIcons.TextCursorInput) { vm.panel = Panel.BatchEdit },
            Tool("tts", "Speech", LucideIcons.AudioLines) { vm.panel = Panel.Speech(clip.id) },
            Tool("basic", "Basic", LucideIcons.SlidersHorizontal) { vm.panel = Panel.Basic },
            layer,
            split,
            duplicate,
            delete,
        )
    }
    return when (clip.kind) {
        "video", "image" -> buildList {
            val video = clip.kind == "video"
            val main = row == RowKind.MAIN
            if (!main) {
                add(Tool("addoverlay", "Overlay", LucideIcons.SquarePlus) {
                    vm.select(null)
                    pickers.single { vm.addFile(it, asAudio = false) }
                })
                add(divider("d-addoverlay"))
            }
            val ownSound = video && (clip.audible || clip.muted) && !vm.extracted(clip)
            if (video) add(Tool("speed", "Speed", LucideIcons.Gauge) { vm.clipLevel = "speed" })
            if (ownSound) add(Tool("volume", "Volume", LucideIcons.Volume2) { vm.panel = Panel.Volume })
            if (!main) add(Tool("blend", "Blend", LucideIcons.Layers2) { vm.panel = Panel.Blend })
            add(Tool("animation", "Animate", LucideIcons.SquarePlay) { vm.panel = Panel.Animation })
            add(Tool("effects", "Effects", LucideIcons.Star) { vm.clipLevel = "effects" })
            add(Tool("adjust", "Adjust", LucideIcons.Settings2) { vm.panel = Panel.Adjust })
            add(Tool("filters", "Filters", LucideIcons.Blend) { vm.panel = Panel.Packages("filter", Panel.Target.Clip) })
            add(divider("d-frame"))
            add(Tool("crop", "Crop", LucideIcons.Crop) { vm.panel = Panel.Crop })
            add(Tool("transform", "Transform", LucideIcons.RotateCwSquare) { vm.clipLevel = "transform" })
            add(Tool("opacity", "Opacity", LucideIcons.Droplet) { vm.panel = Panel.Opacity })
            add(Tool("mask", "Mask", LucideIcons.CircleDashed) { vm.panel = Panel.Mask })
            if (!main) add(Tool("layer", "Layer", LucideIcons.Layers) { vm.panel = Panel.Layer })
            if (main) add(Tool("tooverlay", "To overlay", LucideIcons.Shuffle) { vm.switchToOverlay(clip) })
            else add(Tool("tomain", "To main", LucideIcons.Shuffle) { vm.switchToMain(clip) })
            add(Tool("replace", "Replace", LucideIcons.Repeat) { pickers.single { vm.replace(clip, it) } })
            add(divider("d-look"))
            add(Tool("retouch", "Retouch", LucideIcons.Smile) { vm.panel = Panel.Retouch })
            add(Tool("enhancequality", "Quality", MaterialIcons.Hd) { vm.panel = Panel.Quality })
            add(Tool("removebg", "Cutout", LucideIcons.UserRoundX) { vm.clipLevel = "removebg" })
            if (main) add(Tool("relight", "Relight", LucideIcons.Lightbulb) { vm.panel = Panel.Relight })
            if (video) add(Tool("motionblur", "Blur", LucideIcons.Wind) { vm.panel = Panel.MotionBlur })
            add(Tool("autoreframe", "Reframe", LucideIcons.Ratio) { vm.panel = Panel.AutoReframe })
            if (video) {
                add(Tool("stabilize", "Stabilize", LucideIcons.Vibrate) { vm.panel = Panel.Stabilize })
                add(Tool("cameratracking", "Cam track", LucideIcons.Crosshair) { vm.panel = Panel.CameraTracking })
            }
            if (!main) add(Tool("tracking", "Tracking", LucideIcons.Crosshair) { vm.panel = Panel.Tracking })
            if (video) {
                add(divider("d-sound"))
                add(Tool("beats", "Beats", LucideIcons.Flag, enabled = clip.audible) { vm.panel = Panel.Beats })
                if (vm.extracted(clip)) {
                    add(Tool("recover", "Recover", LucideIcons.Undo2) { vm.recoverAudio(clip) })
                } else {
                    add(Tool("extract", "Extract", LucideIcons.AudioLines, enabled = clip.audible) { vm.extractAudio(clip) })
                    add(Tool("isolate", "Voice", LucideIcons.Speech, enabled = clip.audible) { vm.panel = Panel.IsolateVoice })
                    add(Tool("noise", "Denoise", LucideIcons.AudioWaveform, enabled = clip.audible) { vm.toggleCleaner(clip, "concat.denoise", "Noise reduction") })
                    add(Tool("voice", "Audio FX", LucideIcons.Headphones, enabled = clip.audible) { vm.panel = Panel.Packages("audio", Panel.Target.Clip) })
                    add(Tool("enhance", "Enhance", LucideIcons.MicVocal, enabled = clip.audible) { vm.toggleCleaner(clip, "concat.enhance-voice", "Voice enhancement") })
                }
            }
            add(divider("d-time"))
            if (video) {
                add(Tool("freeze", "Freeze", LucideIcons.GalleryHorizontal, enabled = inside) { vm.freeze(clip) })
                add(Tool("reverse", "Reverse", LucideIcons.RotateCcw) { vm.reverse(clip) })
            }
            if (main) {
                val free = vm.unlinked(clip)
                add(Tool("unlink", if (free) "Link" else "Unlink", if (free) LucideIcons.Link2 else LucideIcons.Unlink2) { vm.toggleUnlinked(clip) })
            }
            if (video) add(Tool("transcript", "Transcript", LucideIcons.FileText) { vm.panel = Panel.Transcript })
            add(graphs)
        }
        "audio" -> listOf(
            Tool("volume", "Volume", LucideIcons.Volume2) { vm.panel = Panel.Volume },
            Tool("fade", "Fade", LucideIcons.ChartSpline) { vm.panel = Panel.Fade },
            Tool("speed", "Speed", LucideIcons.Gauge) { vm.panel = Panel.Speed(curve = false) },
            Tool("beats", "Beats", LucideIcons.Flag) { vm.panel = Panel.Beats },
            divider("d-audfx"),
            Tool("voice", "Audio FX", LucideIcons.Headphones) { vm.panel = Panel.Packages("audio", Panel.Target.Clip) },
            Tool("isolate", "Voice", LucideIcons.Speech) { vm.panel = Panel.IsolateVoice },
            Tool("enhance", "Enhance", LucideIcons.MicVocal) { vm.toggleCleaner(clip, "concat.enhance-voice", "Voice enhancement") },
            Tool("noise", "Denoise", LucideIcons.AudioWaveform) { vm.toggleCleaner(clip, "concat.denoise", "Noise reduction") },
            divider("d-audmore"),
            Tool("replace", "Replace", LucideIcons.Repeat) {
                vm.replacingSound = clip.id
                vm.panel = Panel.Sounds
            },
            Tool("record", "Record", LucideIcons.Mic) {
                vm.select(null)
                vm.panel = Panel.Voiceover
            },
            Tool("transcript", "Transcript", LucideIcons.FileText) { vm.panel = Panel.Transcript },
        )
        "text", "shape" -> listOf(
            Tool("style", "Style", LucideIcons.ALargeSmall) { vm.panel = if (clip.kind == "shape") Panel.ShapeStyle else Panel.Text(clip.id) },
            Tool("animation", "Animate", LucideIcons.SquarePlay) { vm.panel = Panel.Animation },
            Tool("texteffects", "Effects", LucideIcons.WandSparkles, enabled = clip.kind == "text") { vm.panel = Panel.Text(clip.id, tab = 4) },
            Tool("basic", "Basic", LucideIcons.SlidersHorizontal) { vm.panel = Panel.Basic },
            divider("d-txtmore"),
            Tool("addtext", "New text", LucideIcons.Type) {
                vm.select(null)
                vm.panel = Panel.Text(null)
            },
            Tool("tts", "Speech", LucideIcons.AudioLines, enabled = clip.kind == "text") { vm.panel = Panel.Speech(clip.id) },
            Tool("lasting", "Full span", LucideIcons.MoveHorizontal) {
                vm.edit(select = { clip.id }) { lastingText(clip.id) }
                vm.message = "The text now shows for the whole video"
            },
            Tool("autosplit", "Auto split", LucideIcons.SquareSplitHorizontal, enabled = clip.kind == "text") {
                vm.edit(select = { clip.id }) { autoSplitText(clip.id) }
            },
            Tool("tracking", "Tracking", LucideIcons.Crosshair) { vm.panel = Panel.Tracking },
            layer,
            Tool("multiselect", "Multi", LucideIcons.SquareCheckBig) {
                vm.select(null)
                vm.chosen = setOf(clip.id)
            },
        )
        else -> if (row == RowKind.FILTER) listOf(
            Tool("adjust", "Adjust", LucideIcons.SlidersHorizontal) {
                vm.panel = if (clip.effectId == "concat.adjust") Panel.Adjust else Panel.Packages("filter", Panel.Target.Layer)
            },
            Tool("layer", "Layer", LucideIcons.Layers) { vm.panel = Panel.Layer },
            split,
            duplicate,
            delete,
        ) else listOf(
            Tool("adjust", "Adjust", LucideIcons.SlidersHorizontal) { vm.panel = Panel.LayerAdjust },
            Tool("replace", "Replace", LucideIcons.Replace) { vm.panel = Panel.Packages("effect", Panel.Target.Layer) },
            Tool("object", "Target", LucideIcons.Database) { vm.panel = Panel.EffectObject },
            Tool("layer", "Layer", LucideIcons.Layers) { vm.panel = Panel.Layer },
            duplicate,
            delete,
        )
    }
}

private val FEATURED_EFFECTS = listOf("capcraft.disco-lights", "capcraft.confetti", "capcraft.twinkle", "capcraft.light-leak")

/**
 * Motionx Command Palette / Tool Search: architectural dark overlay with instant filtering across
 * every tool and effect, memoized to avoid rebuilding lists on every keystroke.
 */
@Composable
fun ToolSearch(vm: EditorViewModel, onClose: () -> Unit) {
    val pickers = rememberPickers()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    val selected = vm.selectedClip
    val row = vm.selectedRow
    val all = remember(selected?.id, row, vm.isCollage) {
        buildList {
            if (selected != null && row != null) addAll(clipTools(vm, selected, row, pickers))
            addAll(categoryTools(vm, "cut", pickers))
            for (group in listOf("audio", "text", "effects", "overlay", "captions", "filters", "background")) {
                addAll(groupTools(vm, group, pickers))
            }
        }.filter { !it.divider && it.enabled }.distinctBy { it.label }
    }
    val allEffects = io.github.artcraftandroid.capcraft.ui.editor.panels.rememberPackages("effect")
    val effects = remember(allEffects) {
        allEffects.filter { it.category !in setOf("Cutout", "Color", "Basic", "Text") }
    }
    val words = query.trim()
    val tools = remember(words, all) {
        if (words.isEmpty()) emptyList() else all.filter { it.label.contains(words, ignoreCase = true) }
    }
    val found = remember(words, effects) {
        if (words.isEmpty()) emptyList() else effects.filter { it.name.contains(words, ignoreCase = true) }.take(8)
    }

    fun target() = selected?.takeIf { it.kind == "video" || it.kind == "image" } ?: vm.mainClipAtPlayhead()

    BackHandler(onBack = onClose)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 60.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Palette.Panel)
                .border(1.dp, Palette.Rim, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    io.github.artcraftandroid.capcraft.ui.editor.panels.SearchField(query, { query = it }, "Search tools, effects, actions")
                }
                Text(
                    "CLOSE",
                    style = Type.Badge.copy(color = Palette.Accent, fontSize = 11.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (words.isEmpty()) {
                    SearchHeading("Quick actions")
                    listOf<Pair<String, () -> Unit>>(
                        "Mirror active clip horizontally" to { target()?.let { vm.mirror(it) } ?: run { vm.message = "Add a clip first" } },
                        "Open Auto Captions" to { vm.panel = Panel.Captions },
                        "Toggle Noise Reduction" to {
                            target()?.let { vm.toggleCleaner(it, "concat.denoise", "Noise reduction") } ?: run { vm.message = "Add a clip first" }
                        },
                    ).forEach { (line, act) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Palette.Card)
                                .border(0.75.dp, Palette.Divider, RoundedCornerShape(6.dp))
                                .clickable { onClose(); act() }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(3.dp, 14.dp).background(Palette.Accent))
                            Spacer(Modifier.width(10.dp))
                            Text(line, style = Type.Body.copy(color = Palette.Text, fontSize = 13.sp), modifier = Modifier.weight(1f))
                            Glyph(LucideIcons.ChevronRight, Palette.TextTertiary, size = 14.dp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    SearchSubheading("Featured FX") {
                        onClose()
                        vm.panel = Panel.Packages("effect", Panel.Target.Layer)
                    }
                    EffectRow(vm, effects.filter { it.id in FEATURED_EFFECTS }.sortedBy { FEATURED_EFFECTS.indexOf(it.id) }) { e ->
                        onClose()
                        vm.addLayer(e.id, e.name)
                    }
                    Spacer(Modifier.height(16.dp))
                    SearchSubheading("Built-in sounds") {
                        onClose()
                        vm.panel = Panel.SoundFx
                    }
                    io.github.artcraftandroid.capcraft.ui.editor.panels.TRENDING_SOUNDS.forEach { name ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Palette.Card)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(4.dp)).background(Palette.CardPressed),
                                contentAlignment = Alignment.Center,
                            ) {
                                Glyph(LucideIcons.Music, Palette.SignalCyan, size = 18.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, style = Type.Body.copy(color = Palette.Text, fontSize = 13.sp))
                                val seconds = io.github.artcraftandroid.capcraft.ui.editor.panels.soundFxSeconds(name) ?: 0.0
                                Text("00:%02d".format(kotlin.math.ceil(seconds).toInt()), style = Type.Timecode.copy(fontSize = 10.sp, color = Palette.TextTertiary))
                            }
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Palette.AccentSoft)
                                    .border(0.75.dp, Palette.Accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                    .clickable {
                                        io.github.artcraftandroid.capcraft.ui.editor.panels.addSoundFx(vm, name, scope)
                                        onClose()
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Glyph(LucideIcons.Plus, Palette.Accent, size = 16.dp, description = "Add $name") }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                } else {
                    if (tools.isEmpty() && found.isEmpty()) {
                        Text("No matching tools or effects", style = Type.Small, modifier = Modifier.padding(vertical = 24.dp))
                    }
                    if (tools.isNotEmpty()) {
                        SearchHeading("Tools")
                        tools.chunked(4).forEach { line ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                line.forEach { tool ->
                                    DeckActionTile(
                                        tool = tool.copy(action = { onClose(); tool.action() }),
                                        accent = Palette.Accent,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (found.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        SearchHeading("Effects")
                        found.chunked(4).forEach { line ->
                            EffectRow(vm, line) { e ->
                                onClose()
                                vm.addLayer(e.id, e.name)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHeading(title: String) {
    Text(
        title.uppercase(),
        style = Type.Badge.copy(color = Palette.TextSecondary, fontSize = 11.sp, letterSpacing = 0.8.sp),
        modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
    )
}

@Composable
private fun SearchSubheading(title: String, onMore: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title.uppercase(),
            style = Type.Badge.copy(color = Palette.TextSecondary, fontSize = 11.sp, letterSpacing = 0.8.sp),
            modifier = Modifier.weight(1f),
        )
        Row(Modifier.clickable(onClick = onMore).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ALL", style = Type.Badge.copy(color = Palette.Accent, fontSize = 10.sp))
            Glyph(LucideIcons.ChevronRight, Palette.Accent, size = 14.dp)
        }
    }
}

@Composable
private fun EffectRow(
    vm: EditorViewModel,
    line: List<io.github.artcraftandroid.capcraft.core.PackageInfo>,
    onPick: (io.github.artcraftandroid.capcraft.core.PackageInfo) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        line.forEach { e ->
            Column(Modifier.weight(1f).clickable { onPick(e) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(4.dp))
                        .border(0.75.dp, Palette.Divider, RoundedCornerShape(4.dp)),
                ) {
                    io.github.artcraftandroid.capcraft.ui.editor.panels.PreviewTile(vm, e.id)
                }
                Spacer(Modifier.height(4.dp))
                Text(e.name, style = Type.Small.copy(color = Palette.TextSecondary, fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
    }
}
