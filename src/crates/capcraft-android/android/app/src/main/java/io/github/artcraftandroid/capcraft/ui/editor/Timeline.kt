package io.github.artcraftandroid.capcraft.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.capcraft.core.ClipView
import io.github.artcraftandroid.capcraft.core.RowKind
import io.github.artcraftandroid.capcraft.core.RowView
import io.github.artcraftandroid.capcraft.engine.seconds1
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The Motionx timeline's fixed sizes (in dp): one second is 52dp at zoom 1. */
object Track {
    /** Ruler height at the top of the deck. */
    const val RULER = 24f
    /** Gap between ruler ticks and the main video track. */
    const val RULER_GAP = 14f
    const val MAIN = 52f
    const val ROW = 30f
    const val ADD_ROW = 28f
    const val FIRST_GAP = 12f
    const val GAP = 7f
    const val DP_PER_SECOND = 52f
    const val HANDLE = 14f
    const val HEADER_W = 46f
    const val MIN_ZOOM = 0.1f
    const val MAX_ZOOM = 20f
}

/** Cached text styles to prevent per-frame allocations inside Canvas draw blocks. */
private class TimelineStyles {
    val ruler = TextStyle(color = Palette.TextTertiary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")
    val headerBadge = TextStyle(color = Palette.Text, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp)
    val clipLabel = TextStyle(color = Palette.Text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    val chipLabel = TextStyle(color = Palette.Text, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    val speedBadge = TextStyle(color = Palette.Text, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    val durationBadge = TextStyle(color = Palette.Text, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
    val hintText = TextStyle(color = Palette.TextTertiary, fontSize = 11.sp)
    val coverLabel = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, shadow = Shadow(Color(0xCC000000), blurRadius = 4f))
}

private val KIND_ORDER = listOf(RowKind.OVERLAY, RowKind.AUDIO, RowKind.TEXT, RowKind.EFFECT, RowKind.FILTER)

fun orderedRows(rows: List<RowView>): List<RowView> =
    rows.filter { it.kind == RowKind.MAIN } + KIND_ORDER.flatMap { kind -> rows.filter { it.kind == kind } }

private fun mergedRows(rows: List<RowView>): List<RowView> =
    rows.filter { it.kind == RowKind.MAIN } + KIND_ORDER.mapNotNull { kind ->
        val lanes = rows.filter { it.kind == kind }
        if (lanes.isEmpty()) null else RowView(
            trackId = "",
            kind = kind,
            muted = lanes.all { it.muted },
            visible = lanes.any { it.visible },
            allVideos = false,
            clips = lanes.flatMap { it.clips },
        )
    }

private fun trackAccent(kind: RowKind): Color = when (kind) {
    RowKind.MAIN -> Palette.Accent
    RowKind.OVERLAY -> Color(0xFF4F9CF9)
    RowKind.AUDIO -> Palette.SignalCyan
    RowKind.TEXT -> Palette.SignalAmber
    RowKind.EFFECT -> Color(0xFFB388FF)
    RowKind.FILTER -> Palette.SignalGreen
}

private fun trackCode(kind: RowKind): String = when (kind) {
    RowKind.MAIN -> "V1"
    RowKind.OVERLAY -> "OVL"
    RowKind.AUDIO -> "AUD"
    RowKind.TEXT -> "TXT"
    RowKind.EFFECT -> "FX"
    RowKind.FILTER -> "FLT"
}

private fun openKinds(vm: EditorViewModel): Set<RowKind>? {
    val row = vm.selectedRow?.takeIf { vm.selected != null }
    if (row == RowKind.MAIN) return groupKinds(vm)
    row?.let { return setOf(it) }
    return groupKinds(vm)
}

private fun groupKinds(vm: EditorViewModel): Set<RowKind>? = when (val level = vm.dock.lastOrNull()) {
    is DockLevel.Group -> when (level.id) {
        "audio" -> setOf(RowKind.AUDIO)
        "text", "captions" -> setOf(RowKind.TEXT)
        "effects" -> setOf(RowKind.EFFECT)
        "filters" -> setOf(RowKind.FILTER)
        "overlay" -> setOf(RowKind.OVERLAY)
        else -> emptySet()
    }
    else -> null
}

/** Ruler steps, seconds. */
private val STEPS = doubleArrayOf(1.0 / 30, 0.05, 1.0 / 12, 1.0 / 6, 0.25, 0.5, 1.0, 1.5, 2.5, 5.0, 10.0, 15.0, 30.0, 60.0, 90.0, 150.0, 300.0, 600.0, 900.0)

/** Geometry for one frame of the Motionx multi-track timeline. */
private class Layout(
    val width: Float,
    val height: Float,
    val dp: Float,
    val playhead: Long,
    val pxPerUs: Float,
    val vScroll: Float,
    val rows: List<RowView>,
    val open: Set<RowKind>? = null,
) {
    val headerW = Track.HEADER_W * dp
    val trackCenterX = headerW + (width - headerW) / 2f
    val rulerH = Track.RULER * dp
    val mainTop = (Track.RULER + Track.RULER_GAP) * dp
    val mainH = Track.MAIN * dp
    val rowH = Track.ROW * dp
    val gap = Track.GAP * dp
    val addH = Track.ADD_ROW * dp

    val showAddAudio = open == null && rows.firstOrNull()?.clips?.isNotEmpty() == true && rows.none { it.kind == RowKind.AUDIO }
    val showAddText = open == null && rows.firstOrNull()?.clips?.isNotEmpty() == true && rows.none { it.kind == RowKind.TEXT }
    val foldH = 2f * dp

    fun folded(index: Int): Boolean = open != null && index > 0 && rows.getOrNull(index)?.kind?.let { it !in open } == true
    private fun foldedAbove(index: Int): Boolean = folded(index) && rows.getOrNull(index)?.kind != RowKind.AUDIO

    private val tops = FloatArray(maxOf(rows.size + 1, 2)).also { t ->
        var y = mainTop + mainH
        var above = 0
        var below = 0
        var lastFolded = false
        for (i in 1..rows.size) {
            if (i < rows.size && foldedAbove(i)) {
                above++
                t[i] = mainTop - above * (foldH + 3 * dp)
                continue
            }
            val f = i < rows.size && folded(i)
            val before = when {
                i == rows.size -> if (below == 0) Track.FIRST_GAP * dp else gap
                below == 0 -> if (f) 6 * dp else Track.FIRST_GAP * dp
                f || lastFolded -> 4 * dp
                else -> gap
            }
            t[i] = y + before
            if (i < rows.size) {
                y = t[i] + rowHeight(i)
                below++
                lastFolded = f
            }
        }
    }
    private val adds = (if (showAddAudio) 1 else 0) + (if (showAddText) 1 else 0)

    fun x(t: Long): Float = trackCenterX + (t - playhead) * pxPerUs
    fun time(x: Float): Long = playhead + ((x - trackCenterX) / pxPerUs).toLong()

    fun rowTop(index: Int): Float =
        if (index == 0) mainTop - vScroll else tops[index.coerceIn(1, rows.size.coerceAtLeast(1))] - vScroll

    private fun hintTop(slot: Int): Float = rowTop(max(1, rows.size)) + slot * (addH + gap)

    fun rowHeight(index: Int): Float = when {
        index == 0 -> mainH
        folded(index) -> foldH
        else -> rowH
    }

    val maxScroll: Float
        get() = max(0f, hintTop(adds) + vScroll + 24 * dp - height)

    fun clipRect(rowIndex: Int, clip: ClipView): Rect {
        val top = rowTop(rowIndex)
        val left = x(clip.startUs)
        val right = x(clip.startUs + clip.durationUs)
        return Rect(left, top, right, top + rowHeight(rowIndex))
    }

    fun headerRect(rowIndex: Int): Rect {
        val top = rowTop(rowIndex)
        return Rect(0f, top, headerW, top + rowHeight(rowIndex))
    }

    fun hitHeader(at: Offset): Int? {
        if (at.x > headerW || at.y < rulerH) return null
        rows.forEachIndexed { i, _ ->
            if (folded(i)) return@forEachIndexed
            if (headerRect(i).contains(at)) return i
        }
        return null
    }

    fun hit(at: Offset): Pair<Int, ClipView>? {
        if (at.x < headerW) return null
        rows.forEachIndexed { i, row ->
            if (folded(i)) return@forEachIndexed
            row.clips.lastOrNull { c -> clipRect(i, c).contains(at) }?.let { return i to it }
        }
        return null
    }

    /** Pinned add-media button at the right edge of V1. */
    val addButton: Rect
        get() {
            val s = 34 * dp
            val top = mainTop - vScroll + (mainH - s) / 2
            return Rect(width - s - 10 * dp, top, width - 10 * dp, top + s)
        }

    /** Cover tile positioned immediately before time 0 on V1. */
    val coverTile: Rect
        get() {
            val right = x(0) - (Track.HANDLE + 8) * dp
            return Rect(right - mainH, mainTop - vScroll, right, mainTop - vScroll + mainH)
        }

    fun transitionButtons(selected: String?): List<Pair<Rect, ClipView>> {
        val main = rows.firstOrNull() ?: return emptyList()
        val s = 20 * dp
        val cy = mainTop - vScroll + mainH / 2
        return main.clips.zipWithNext().filter { (prev, next) -> prev.id != selected && next.id != selected }.map { (_, next) ->
            val cx = x(next.startUs)
            Rect(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2) to next
        }
    }

    val addAudioRow: Rect?
        get() {
            if (!showAddAudio) return null
            val top = hintTop(0)
            return Rect(max(headerW, x(0)), top, width, top + addH)
        }

    val addTextRow: Rect?
        get() {
            if (!showAddText) return null
            val top = hintTop(if (showAddAudio) 1 else 0)
            return Rect(max(headerW, x(0)), top, width, top + addH)
        }
}

@Composable
fun Timeline(vm: EditorViewModel, modifier: Modifier) {
    val density = LocalDensity.current
    val dp = density.density
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val measurer = rememberTextMeasurer()
    val styles = remember { TimelineStyles() }
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    var vScroll by remember { mutableFloatStateOf(0f) }
    var trim by remember { mutableStateOf<Triple<String, Boolean, Long>?>(null) }
    var snapGuideUs by remember { mutableStateOf<Long?>(null) }
    var fling by remember { mutableStateOf<Job?>(null) }
    var drag by remember { mutableStateOf<Drag?>(null) }
    val haptics = LocalHapticFeedback.current
    val thumbsVersion = Thumbs.version.intValue

    val mainPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        if (uris.isNotEmpty()) vm.addToMain(uris)
    }

    val plus = rememberVectorPainter(LucideIcons.Plus)
    val volumeOn = rememberVectorPainter(LucideIcons.Volume2)
    val volumeOff = rememberVectorPainter(LucideIcons.VolumeX)
    val textIcon = rememberVectorPainter(LucideIcons.Type)
    val musicIcon = rememberVectorPainter(LucideIcons.Music)
    val pencilIcon = rememberVectorPainter(LucideIcons.Pencil)
    val hintPlus = rememberVectorPainter(LucideIcons.Plus)

    val timeline = vm.timeline
    val projectFps = remember(timeline?.fpsNum, timeline?.fpsDen) {
        val num = timeline?.fpsNum?.toInt() ?: 30
        val den = (timeline?.fpsDen?.toInt() ?: 1).coerceAtLeast(1)
        (num.toDouble() / den).roundToInt().coerceIn(1, 240)
    }
    val resting = openKinds(vm) == null
    val rows = remember(timeline, resting) {
        timeline?.rows?.let(::orderedRows)?.let { if (resting) mergedRows(it) else it }.orEmpty()
    }
    val currentRows = rememberUpdatedState(rows)

    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(vm) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fling?.cancel()
                        val pxPerUs0 = Track.DP_PER_SECOND * dp * zoom / 1_000_000f
                        val rows = currentRows.value
                        val layout0 = Layout(size.width.toFloat(), size.height.toFloat(), dp, vm.playhead, pxPerUs0, vScroll, rows, openKinds(vm))

                        // Tap inside left track header rail
                        val headerHit = layout0.hitHeader(down.position)
                        if (headerHit != null) {
                            var movedHeader = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.first()
                                if ((c.position - down.position).getDistance() > touchSlop) movedHeader = true
                                if (!c.pressed) break
                            }
                            if (!movedHeader) {
                                val row = rows.getOrNull(headerHit)
                                if (row != null) {
                                    when (row.kind) {
                                        RowKind.MAIN -> vm.toggleMainSound()
                                        RowKind.AUDIO -> {
                                            vm.select(row.clips.firstOrNull()?.id)
                                            vm.activeCategory = "audio"
                                        }
                                        RowKind.TEXT -> {
                                            vm.select(row.clips.firstOrNull()?.id)
                                            vm.activeCategory = "text"
                                        }
                                        RowKind.EFFECT -> {
                                            vm.select(row.clips.firstOrNull()?.id)
                                            vm.activeCategory = "fx"
                                        }
                                        RowKind.FILTER -> {
                                            vm.select(row.clips.firstOrNull()?.id)
                                            vm.activeCategory = "color"
                                        }
                                        RowKind.OVERLAY -> {
                                            vm.select(row.clips.firstOrNull()?.id)
                                            vm.activeCategory = "cut"
                                        }
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }

                        val sel = vm.selected?.let { id ->
                            rows.indexOfFirst { r -> r.clips.any { it.id == id } }.takeIf { it >= 0 }?.let { i ->
                                i to rows[i].clips.first { it.id == id }
                            }
                        }
                        val handle = sel?.let { (i, c) ->
                            val r = layout0.clipRect(i, c)
                            val h = Track.HANDLE * dp
                            when {
                                Rect(max(layout0.headerW, r.left - h - 6 * dp), r.top, r.left + 6 * dp, r.bottom).contains(down.position) -> c.id to true
                                Rect(r.right - 6 * dp, r.top, r.right + h + 6 * dp, r.bottom).contains(down.position) -> c.id to false
                                else -> null
                            }
                        }
                        val under = if (handle == null) layout0.hit(down.position) else null
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var mode = if (handle != null) 3 else 0
                        var moved = Offset.Zero
                        var startSpan = 0f
                        var startZoom = zoom
                        val startPlayhead = vm.playhead
                        var trimDelta = 0L
                        var snapped: Long? = null
                        var lifted = false
                        var fingerX = down.position.x

                        fun showTrim(threshold: Long) {
                            val (id, head) = handle!!
                            val clip = vm.clip(id)
                            if (clip != null) trimDelta = trimDelta.coerceIn(trimRange(clip, head))
                            var shown = trimDelta
                            if (clip != null) {
                                val origin = if (head) clip.startUs else clip.startUs + clip.durationUs
                                val target = snapTarget(origin + trimDelta, snapTargets(currentRows.value, id, vm.playhead) + vm.allBeatTimes(), threshold)
                                if (target != null) shown = (target - origin).coerceIn(trimRange(clip, head))
                                if (target != snapped && target != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                snapped = target
                                snapGuideUs = target
                            }
                            trim = Triple(id, head, shown)
                        }

                        if (under != null) {
                            val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.first()
                                    if (!c.pressed) { lifted = true; break }
                                    if (e.changes.count { it.pressed } > 1) break
                                    moved += c.positionChange()
                                    tracker.addPosition(c.uptimeMillis, c.position)
                                    if (abs(moved.x) > touchSlop || abs(moved.y) > touchSlop) break
                                }
                                false
                            } == null
                            if (held) {
                                mode = 5
                                if (vm.playing) vm.stop()
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.select(under.second.id)
                                val opened = vm.timeline?.rows?.let(::orderedRows).orEmpty()
                                val lane = opened.indexOfFirst { r -> r.clips.any { it.id == under.second.id } }
                                drag = Drag(under.second.id, if (lane >= 0) lane else under.first, 0f, 0f)
                            } else if (abs(moved.x) > touchSlop || abs(moved.y) > touchSlop) {
                                mode = if (abs(moved.y) > abs(moved.x) * 1.2f && layout0.maxScroll > 0f) 4 else 1
                                if (mode == 1 && vm.playing) vm.stop()
                            }
                        }

                        while (!lifted) {
                            val edgeZone = 38 * dp
                            val atSide = mode == 3 && (fingerX < layout0.headerW + edgeZone || fingerX > size.width - edgeZone)
                            val event = if (atSide) withTimeoutOrNull(16L) { awaitPointerEvent() } else awaitPointerEvent()
                            if (event == null) {
                                val pxPerUs = Track.DP_PER_SECOND * dp * zoom / 1_000_000f
                                val depth = if (fingerX < layout0.headerW + edgeZone) {
                                    (layout0.headerW + edgeZone - fingerX) / edgeZone
                                } else {
                                    (fingerX - (size.width - edgeZone)) / edgeZone
                                }
                                val stepPx = (4 + 12 * depth.coerceIn(0f, 1f)) * dp * (if (fingerX < layout0.headerW + edgeZone) -1 else 1)
                                val (id, head) = handle!!
                                val step = vm.clip(id)?.let { clip ->
                                    (trimDelta + (stepPx / pxPerUs).toLong()).coerceIn(trimRange(clip, head)) - trimDelta
                                } ?: 0L
                                if (step != 0L) {
                                    val before = vm.playhead
                                    vm.scrub(before + step)
                                    trimDelta += vm.playhead - before
                                    showTrim((8 * dp / pxPerUs).toLong())
                                }
                                continue
                            }
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2 && mode != 3 && mode != 5) {
                                val a = pressed[0].position
                                val b = pressed[1].position
                                val span = hypot(a.x - b.x, a.y - b.y)
                                if (mode != 2) {
                                    mode = 2
                                    startSpan = span
                                    startZoom = zoom
                                    if (vm.playing) vm.stop()
                                } else if (startSpan > 0f) {
                                    zoom = (startZoom * span / startSpan).coerceIn(Track.MIN_ZOOM, Track.MAX_ZOOM)
                                }
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            val change = event.changes.first()
                            val delta = change.positionChange()
                            fingerX = change.position.x
                            moved += delta
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val pxPerUs = Track.DP_PER_SECOND * dp * zoom / 1_000_000f
                            val threshold = (8 * dp / pxPerUs).toLong()
                            when (mode) {
                                0 -> if (abs(moved.x) > touchSlop || abs(moved.y) > touchSlop) {
                                    mode = if (abs(moved.y) > abs(moved.x) * 1.2f && layout0.maxScroll > 0f) 4 else 1
                                    if (mode == 1 && vm.playing) vm.stop()
                                }
                                1 -> vm.scrub(vm.playhead - (delta.x / pxPerUs).toLong())
                                3 -> {
                                    trimDelta += (delta.x / pxPerUs).toLong()
                                    showTrim(threshold)
                                }
                                4 -> {
                                    val l = Layout(size.width.toFloat(), size.height.toFloat(), dp, vm.playhead, pxPerUs, vScroll, currentRows.value, openKinds(vm))
                                    vScroll = (vScroll - delta.y).coerceIn(0f, l.maxScroll)
                                }
                                5 -> {
                                    val d = drag
                                    if (d != null) {
                                        val raw = d.dx + delta.x
                                        var shownDx = raw
                                        val clip = vm.clip(d.clipId)
                                        if (clip != null && d.row != 0) {
                                            val start = clip.startUs + (raw / pxPerUs).toLong()
                                            val end = start + clip.durationUs
                                            val targets = snapTargets(currentRows.value, clip.id, vm.playhead) + vm.allBeatTimes()
                                            val shift = snapTarget(start, targets, threshold)?.let { it - start }
                                                ?: snapTarget(end, targets, threshold)?.let { it - end }
                                            if (shift != null) shownDx = raw + shift * pxPerUs
                                            val now = shift?.let { start + it }
                                            if (now != snapped && now != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            snapped = now
                                            snapGuideUs = now
                                        }
                                        drag = d.copy(dx = raw, dy = d.dy + delta.y, shownDx = shownDx)
                                    }
                                }
                            }
                            if (mode != 0) change.consume()
                        }
                        snapGuideUs = null
                        when (mode) {
                            0 -> onTap(vm, layout0, down.position, startPlayhead, mainPicker::launch)
                            1 -> {
                                val v = tracker.calculateVelocity().x
                                val pxPerUs = Track.DP_PER_SECOND * dp * zoom / 1_000_000f
                                if (abs(v) > 300f) {
                                    fling = scope.launch {
                                        var last = 0f
                                        AnimationState(0f, -v).animateDecay(exponentialDecay(frictionMultiplier = 1.6f)) {
                                            val d = value - last
                                            last = value
                                            vm.scrub(vm.playhead + (d / pxPerUs).toLong())
                                        }
                                    }
                                }
                            }
                            3 -> {
                                val shown = trim?.third ?: trimDelta
                                trim = null
                                if (shown != 0L) vm.edit { trim(handle!!.first, handle.second, shown) }
                            }
                            5 -> {
                                val d = drag
                                drag = null
                                if (d != null) dropClip(vm, currentRows.value, d, Track.DP_PER_SECOND * dp * zoom / 1_000_000f, dp)
                            }
                        }
                    }
                },
        ) {
            @Suppress("UNUSED_EXPRESSION") thumbsVersion
            val pxPerUs = Track.DP_PER_SECOND * dp * zoom / 1_000_000f
            val layout = Layout(size.width, size.height, dp, vm.playhead, pxPerUs, vScroll.coerceAtMost(Float.MAX_VALUE), rows, openKinds(vm))

            // Deck background
            drawRect(Palette.Timeline)

            // Ruler strip across track area
            drawRect(Palette.Black, Offset(0f, 0f), Size(size.width, layout.rulerH))
            drawLine(Palette.Divider, Offset(0f, layout.rulerH), Offset(size.width, layout.rulerH), 1.dp.toPx())
            clipRect(left = layout.headerW, top = 0f, right = size.width, bottom = layout.rulerH) {
                drawRuler(layout, measurer, styles, projectFps)
            }

            // Clipped scrolling tracks viewport (always right of track headers)
            clipRect(left = layout.headerW, top = layout.rulerH + 1f, right = size.width, bottom = size.height) {
                // Subtle horizontal lane guides
                rows.forEachIndexed { index, row ->
                    if (layout.folded(index)) return@forEachIndexed
                    val top = layout.rowTop(index)
                    val h = layout.rowHeight(index)
                    drawRect(
                        if (index == 0) Color(0xFF0E1117) else Color(0xFF0B0D12),
                        Offset(layout.headerW, top),
                        Size(size.width - layout.headerW, h),
                    )
                    drawLine(
                        Palette.Divider.copy(alpha = 0.35f),
                        Offset(layout.headerW, top + h),
                        Offset(size.width, top + h),
                        0.75.dp.toPx(),
                    )
                }

                // Draw clips
                rows.forEachIndexed { index, row ->
                    row.clips.sortedBy { it.id == vm.selected }.forEach { clip ->
                        var r = layout.clipRect(index, clip)
                        val t = trim
                        if (t != null && t.first == clip.id) {
                            val dx = t.third * pxPerUs
                            r = if (t.second) r.copy(left = min(r.left + dx, r.right - 4 * dp)) else r.copy(right = max(r.right + dx, r.left + 4 * dp))
                        }
                        val d = drag
                        if (d != null && d.clipId == clip.id) return@forEach
                        if (r.right < layout.headerW || r.left > size.width) return@forEach
                        if (layout.folded(index)) {
                            drawRect(trackAccent(row.kind).copy(alpha = 0.8f), Offset(r.left, r.top), Size(r.width, layout.foldH))
                            return@forEach
                        }
                        drawClip(vm, row.kind, clip, r, layout, measurer, styles, textIcon, musicIcon)
                    }
                }

                // Dragged clip floating preview
                drag?.let { d ->
                    val row = rows.getOrNull(d.row) ?: return@let
                    val clip = row.clips.firstOrNull { it.id == d.clipId } ?: return@let
                    val r = layout.clipRect(d.row, clip).translate(d.shownDx, if (d.row == 0) 0f else d.dy)
                    drawRoundRect(Color(0x66000000), r.topLeft + Offset(0f, 4 * dp), r.size, CornerRadius(3 * dp))
                    drawClip(vm, row.kind, clip, r, layout, measurer, styles, textIcon, musicIcon)
                    if (d.row == 0) {
                        val x = mainDropX(layout, row, clip, r.center.x)
                        drawLine(Palette.Accent, Offset(x, r.top - 4 * dp), Offset(x, r.bottom + 4 * dp), 3 * dp)
                    }
                }

                // Transition buttons on V1 cuts
                layout.transitionButtons(vm.selected).forEach { (r, next) ->
                    if (r.right < layout.headerW || r.left > size.width) return@forEach
                    val has = next.transitionId.isNotEmpty()
                    drawRoundRect(if (has) Palette.Accent else Palette.Card, r.topLeft, r.size, CornerRadius(3 * dp))
                    drawRoundRect(if (has) Palette.Accent else Palette.Rim, r.topLeft, r.size, CornerRadius(3 * dp), style = Stroke(1.dp.toPx()))
                    if (has) {
                        val hw = 4.5f * dp
                        val hh = 4f * dp
                        val c = r.center
                        val bow = Path().apply {
                            moveTo(c.x - hw, c.y - hh); lineTo(c.x, c.y); lineTo(c.x - hw, c.y + hh); close()
                            moveTo(c.x + hw, c.y - hh); lineTo(c.x, c.y); lineTo(c.x + hw, c.y + hh); close()
                        }
                        drawPath(bow, Color.White, style = Stroke(1.4f * dp, join = StrokeJoin.Round))
                    } else {
                        drawRect(Palette.DockText, Offset(r.center.x - 1 * dp, r.center.y - 4.5f * dp), Size(2 * dp, 9 * dp))
                    }
                }

                // Cover tile before time 0
                drawCoverTile(layout, measurer, styles, pencilIcon)

                // Empty hint rows when project has main media but no audio/text yet
                listOfNotNull(layout.addAudioRow?.let { it to "Add audio track" }, layout.addTextRow?.let { it to "Add text layer" }).forEach { (r, text) ->
                    drawRoundRect(Palette.HintRow, r.topLeft, Size(r.width - 8 * dp, r.height), CornerRadius(3 * dp))
                    val s = 13 * dp
                    translate(r.left + 8 * dp, r.top + (r.height - s) / 2) {
                        with(hintPlus) { draw(Size(s, s), colorFilter = ColorFilter.tint(Palette.TextTertiary)) }
                    }
                    val label = measurer.measure(text, styles.hintText)
                    drawText(label, topLeft = Offset(r.left + 8 * dp + s + 6 * dp, r.top + (r.height - label.size.height) / 2))
                }

                // Snap magnetic guide line
                snapGuideUs?.let { us ->
                    val sx = layout.x(us)
                    if (sx in layout.headerW..size.width) {
                        drawLine(Palette.SignalAmber, Offset(sx, layout.rulerH), Offset(sx, size.height), 1.5f * dp)
                    }
                }

                // Pinned Add Clip button on V1 right edge
                val a = layout.addButton
                drawRoundRect(Palette.Accent, a.topLeft, a.size, CornerRadius(5 * dp))
                translate(a.left + 8 * dp, a.top + 8 * dp) {
                    with(plus) { draw(Size(a.width - 16 * dp, a.height - 16 * dp), colorFilter = ColorFilter.tint(Palette.OnAccent)) }
                }
            }

            // Fixed left track-header rail
            drawRect(Palette.TrackHeader, Offset(0f, layout.rulerH), Size(layout.headerW, size.height - layout.rulerH))
            // Header corner label (zoom readout)
            val zoomText = measurer.measure(if (zoom >= 10f) "${zoom.roundToInt()}x" else "%.1fx".format(zoom), styles.ruler)
            drawText(
                zoomText,
                topLeft = Offset((layout.headerW - zoomText.size.width) / 2f, (layout.rulerH - zoomText.size.height) / 2f),
            )
            clipRect(left = 0f, top = layout.rulerH + 1f, right = layout.headerW, bottom = size.height) {
                rows.forEachIndexed { index, row ->
                    if (layout.folded(index)) return@forEachIndexed
                    val r = layout.headerRect(index)
                    val accent = trackAccent(row.kind)
                    drawRect(Palette.TrackHeader, r.topLeft, r.size)
                    // Left color bar identifying track type
                    drawRect(accent, r.topLeft, Size(3 * dp, r.height))
                    drawLine(Palette.Divider.copy(alpha = 0.6f), Offset(0f, r.bottom), Offset(layout.headerW, r.bottom), 0.75.dp.toPx())
                    val code = measurer.measure(trackCode(row.kind), styles.headerBadge.copy(color = if (row.kind == RowKind.MAIN) Palette.Text else accent))
                    if (row.kind == RowKind.MAIN) {
                        drawText(code, topLeft = Offset((layout.headerW - code.size.width) / 2f + 1.5f * dp, r.top + 9 * dp))
                        val muteIcon = if (row.muted) volumeOff else volumeOn
                        val ms = 14 * dp
                        translate((layout.headerW - ms) / 2f + 1.5f * dp, r.top + 27 * dp) {
                            with(muteIcon) {
                                draw(
                                    Size(ms, ms),
                                    colorFilter = ColorFilter.tint(if (row.muted) Palette.Danger else Palette.TextSecondary),
                                )
                            }
                        }
                    } else {
                        drawText(code, topLeft = Offset((layout.headerW - code.size.width) / 2f + 1.5f * dp, r.top + (r.height - code.size.height) / 2f))
                    }
                }
            }
            // Crisp vertical rail border separating headers from timeline canvas
            drawLine(Palette.Rim, Offset(layout.headerW, 0f), Offset(layout.headerW, size.height), 1.dp.toPx())

            // Motionx precision vermilion playhead (notched shield head + crisp vertical beam)
            val cx = layout.trackCenterX
            // Subtle glow behind beam
            drawLine(Palette.Accent.copy(alpha = 0.22f), Offset(cx, layout.rulerH), Offset(cx, size.height), 5 * dp)
            drawLine(Palette.Accent, Offset(cx, layout.rulerH), Offset(cx, size.height), 1.8f * dp)
            val hw = 6.5f * dp
            val hh = 11f * dp
            val head = Path().apply {
                moveTo(cx - hw, layout.rulerH - hh)
                lineTo(cx + hw, layout.rulerH - hh)
                lineTo(cx + hw, layout.rulerH - 3.5f * dp)
                lineTo(cx, layout.rulerH + 2f * dp)
                lineTo(cx - hw, layout.rulerH - 3.5f * dp)
                close()
            }
            drawPath(head, Palette.Accent)
            drawRect(Color.White.copy(alpha = 0.85f), Offset(cx - 0.7f * dp, layout.rulerH - hh + 2.5f * dp), Size(1.4f * dp, 4.5f * dp))
        }
    }
}

private data class Drag(val clipId: String, val row: Int, val dx: Float, val dy: Float, val shownDx: Float = dx)

private fun trimRange(clip: ClipView, head: Boolean): LongRange {
    val file = clip.kind == "video" || clip.kind == "audio"
    val speed = clip.speed.takeIf { it > 0 } ?: 1.0
    val least = 100_000L
    return if (head) {
        val earliest = if (file) -(clip.sourceStartUs / speed).toLong() else -clip.startUs
        earliest..(clip.durationUs - least).coerceAtLeast(earliest)
    } else {
        val latest = if (file && clip.mediaDurationUs > 0) {
            ((clip.mediaDurationUs - clip.sourceStartUs) / speed).toLong() - clip.durationUs
        } else {
            Long.MAX_VALUE / 4
        }
        (least - clip.durationUs).coerceAtMost(latest)..latest
    }
}

private fun snapTargets(rows: List<RowView>, except: String, playhead: Long): List<Long> =
    listOf(playhead) + rows.flatMap { r -> r.clips.filter { it.id != except }.flatMap { listOf(it.startUs, it.startUs + it.durationUs) } }

private fun snapTarget(time: Long, targets: List<Long>, threshold: Long): Long? =
    targets.minByOrNull { abs(it - time) }?.takeIf { abs(it - time) <= threshold }

private fun mainDropX(layout: Layout, row: RowView, moving: ClipView, centerX: Float): Float {
    val others = row.clips.filter { it.id != moving.id }
    var t = 0L
    for (c in others) {
        val mid = layout.x(t + c.durationUs / 2)
        if (centerX < mid) return layout.x(t)
        t += c.durationUs
    }
    return layout.x(t)
}

private fun dropClip(vm: EditorViewModel, rows: List<RowView>, d: Drag, pxPerUs: Float, dp: Float) {
    val row = rows.getOrNull(d.row) ?: return
    val clip = row.clips.firstOrNull { it.id == d.clipId } ?: return
    if (d.row == 0) {
        val others = row.clips.filter { it.id != clip.id }
        val centre = clip.startUs + clip.durationUs / 2 + (d.shownDx / pxPerUs).toLong()
        var t = 0L
        var index = others.size
        for ((i, c) in others.withIndex()) {
            if (centre < t + c.durationUs / 2) { index = i; break }
            t += c.durationUs
        }
        val from = row.clips.indexOfFirst { it.id == clip.id }
        if (index != from) vm.edit { reorderMain(clip.id, index.toUInt()) }
        return
    }
    val step = (Track.ROW + Track.GAP) * dp
    val target = (d.row + (d.dy / step).roundToInt()).coerceIn(1, rows.size - 1)
    val trackId = rows.getOrNull(target)?.takeIf { it.kind == row.kind }?.trackId ?: ""
    val start = (clip.startUs + (d.shownDx / pxPerUs).toLong()).coerceAtLeast(0)
    if (start != clip.startUs || (trackId.isNotEmpty() && trackId != row.trackId)) {
        vm.edit(select = { clip.id }) { moveClip(clip.id, trackId, start) }
    }
}

private fun onTap(vm: EditorViewModel, layout: Layout, at: Offset, playhead: Long, pickMain: (PickVisualMediaRequest) -> Unit) {
    vm.chosen?.let { set ->
        val id = layout.hit(at)?.second?.id ?: return
        vm.chosen = if (id in set) set - id else set + id
        return
    }
    if (layout.addButton.contains(at)) {
        pickMain(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        return
    }
    layout.transitionButtons(vm.selected).firstOrNull { it.first.inflate(6 * layout.dp).contains(at) }?.let { (_, next) ->
        vm.select(null)
        vm.panel = Panel.Transition(next.id)
        return
    }
    if (layout.coverTile.contains(at) && at.x >= layout.headerW) {
        vm.select(null)
        vm.editingCover = true
        return
    }
    layout.addAudioRow?.let { r ->
        if (r.contains(at)) {
            vm.select(null)
            vm.activeCategory = "audio"
            vm.panel = Panel.Sounds
            return
        }
    }
    layout.addTextRow?.let { r ->
        if (r.contains(at)) {
            vm.select(null)
            vm.activeCategory = "text"
            vm.panel = Panel.Text(null)
            return
        }
    }
    val hit = layout.hit(at)
    if (hit == null) {
        vm.select(null)
        return
    }
    val clip = hit.second
    vm.select(if (vm.selected == clip.id) null else clip.id)
    @Suppress("UNUSED_VARIABLE") val unused = playhead
}

/** Draws timecode ticks using the actual project FPS instead of hardcoded 30 fps. */
private fun DrawScope.drawRuler(layout: Layout, measurer: TextMeasurer, styles: TimelineStyles, fps: Int) {
    val dp = layout.dp
    val secondPx = layout.pxPerUs * 1_000_000f
    val half = Track.DP_PER_SECOND * dp / 2
    val step = STEPS.firstOrNull { it * secondPx > half * 1.01f } ?: STEPS.last()
    val stepUs = (step * 1_000_000).toLong().coerceAtLeast(1)
    val first = floor(layout.time(layout.headerW - 50f).toDouble() / stepUs).toLong().coerceAtLeast(0)
    val last = ceil(layout.time(layout.width + 50f).toDouble() / stepUs).toLong()
    for (i in first..last) {
        val t = i * stepUs
        val x = layout.x(t)
        if (i % 2 == 0L) {
            val label = if (step < 1.0) {
                val frames = ((t % 1_000_000) * fps / 1_000_000).toInt()
                if (t % 1_000_000 == 0L) mmss(t) else "${frames}f"
            } else mmss(t)
            val m = measurer.measure(label, styles.ruler)
            drawText(m, topLeft = Offset(x - m.size.width / 2f, 2 * dp))
            drawLine(Palette.Rim, Offset(x, layout.rulerH - 6 * dp), Offset(x, layout.rulerH), 1.dp.toPx())
        } else {
            drawLine(Palette.Divider, Offset(x, layout.rulerH - 3.5f * dp), Offset(x, layout.rulerH), 1.dp.toPx())
        }
    }
}

private fun mmss(us: Long): String {
    val s = us / 1_000_000
    return "%02d:%02d".format(s / 60, s % 60)
}

private fun DrawScope.drawCoverTile(
    layout: Layout,
    measurer: TextMeasurer,
    styles: TimelineStyles,
    pencil: VectorPainter,
) {
    val dp = layout.dp
    val main = layout.rows.firstOrNull() ?: return
    if (main.clips.isEmpty()) return
    val cover = layout.coverTile
    if (cover.right <= layout.headerW) return
    val first = main.clips.first()
    val pic = coverPicture(first, cover.height.roundToInt())
    drawRoundRect(Palette.Card, cover.topLeft, cover.size, CornerRadius(4 * dp))
    clipRectRounded(cover, 4 * dp) {
        if (pic != null) drawCropped(pic, cover)
        drawRect(Color(0x55000000), cover.topLeft, cover.size)
    }
    drawRoundRect(Palette.Rim, cover.topLeft, cover.size, CornerRadius(4 * dp), style = Stroke(0.75.dp.toPx()))
    val p = 15 * dp
    translate(cover.left + (cover.width - p) / 2, cover.top + 10 * dp) {
        with(pencil) { draw(Size(p, p), colorFilter = ColorFilter.tint(Color.White)) }
    }
    val label = measurer.measure("Cover", styles.coverLabel)
    drawText(label, topLeft = Offset(cover.left + (cover.width - label.size.width) / 2, cover.top + 30 * dp))
}

private fun coverPicture(clip: ClipView, height: Int): Bitmap? = when (clip.kind) {
    "video" -> Thumbs.still(clip.path, clip.sourceStartUs, height)
    "image" -> Thumbs.still(clip.path, 0, height)
    else -> null
}

private fun DrawScope.clipRectRounded(r: Rect, radius: Float, block: DrawScope.() -> Unit) {
    val path = Path().apply { addRoundRect(RoundRect(r, CornerRadius(radius))) }
    clipPath(path) { block() }
}

private fun DrawScope.drawFitted(b: Bitmap, r: Rect) {
    val scale = min(r.width / b.width, r.height / b.height)
    val w = b.width * scale
    val h = b.height * scale
    drawImage(
        b.asImageBitmap(),
        dstOffset = IntOffset((r.left + (r.width - w) / 2).roundToInt(), (r.top + (r.height - h) / 2).roundToInt()),
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
    )
}

private fun DrawScope.drawCropped(b: Bitmap, r: Rect) {
    val img = b.asImageBitmap()
    val scale = max(r.width / b.width, r.height / b.height)
    val sw = r.width / scale
    val sh = r.height / scale
    val sx = ((b.width - sw) / 2).coerceAtLeast(0f)
    val sy = ((b.height - sh) / 2).coerceAtLeast(0f)
    drawImage(
        img,
        srcOffset = IntOffset(sx.roundToInt(), sy.roundToInt()),
        srcSize = IntSize(sw.roundToInt().coerceIn(1, b.width), sh.roundToInt().coerceIn(1, b.height)),
        dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
        dstSize = IntSize(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)),
    )
}

private fun DrawScope.drawClip(
    vm: EditorViewModel,
    kind: RowKind,
    clip: ClipView,
    r: Rect,
    layout: Layout,
    measurer: TextMeasurer,
    styles: TimelineStyles,
    textIcon: VectorPainter,
    musicIcon: VectorPainter,
) {
    val dp = layout.dp
    val selected = vm.selected == clip.id
    val inner = Rect(r.left + 1 * dp, r.top + 1 * dp, r.right - 1 * dp, r.bottom - 1 * dp)
    if (inner.width <= 0f || inner.height <= 0f) return
    val radius = 3 * dp
    val accent = trackAccent(kind)

    when (clip.kind) {
        "video", "image" -> if (kind == RowKind.TEXT) {
            drawRoundRect(Palette.StickerClip, inner.topLeft, inner.size, CornerRadius(radius))
            clipRectRounded(inner, radius) {
                drawRect(Palette.SignalAmber, inner.topLeft, Size(3 * dp, inner.height))
                val s = inner.height - 10 * dp
                Thumbs.still(clip.path, 0, 96)?.let { drawFitted(it, Rect(Offset(max(inner.left, layout.headerW) + 6 * dp, inner.top + 5 * dp), Size(s, s))) }
            }
        } else {
            drawRoundRect(Palette.OverlayClip, inner.topLeft, inner.size, CornerRadius(radius))
            clipRectRounded(inner, radius) { drawFrames(clip, inner, layout) }
            if (kind == RowKind.OVERLAY) {
                drawRoundRect(Color(0xFF4F9CF9).copy(alpha = 0.55f), inner.topLeft, inner.size, CornerRadius(radius), style = Stroke(1.dp.toPx()))
            }
        }
        "audio" -> {
            drawRoundRect(Palette.AudioClip, inner.topLeft, inner.size, CornerRadius(radius))
            clipRectRounded(inner, radius) {
                drawRect(Palette.SignalCyan, inner.topLeft, Size(2.5f * dp, inner.height))
                drawWave(vm, clip, inner, layout)
                drawLabel(clip.name, musicIcon, inner, layout.headerW, measurer, styles.clipLabel, dp)
                if (clip.fadeInUs > 0) {
                    val x = layout.x(clip.startUs + clip.fadeInUs)
                    drawPath(Path().apply { moveTo(inner.left, inner.top); lineTo(x, inner.top); lineTo(inner.left, inner.bottom); close() }, Color(0x88000000))
                    drawLine(Palette.SignalCyan, Offset(inner.left, inner.bottom), Offset(x, inner.top), 1.4f * dp)
                }
                if (clip.fadeOutUs > 0) {
                    val x = layout.x(clip.startUs + clip.durationUs - clip.fadeOutUs)
                    drawPath(Path().apply { moveTo(inner.right, inner.top); lineTo(x, inner.top); lineTo(inner.right, inner.bottom); close() }, Color(0x88000000))
                    drawLine(Palette.SignalCyan, Offset(x, inner.top), Offset(inner.right, inner.bottom), 1.4f * dp)
                }
            }
            vm.beatTimes(clip).forEach { t ->
                val bx = layout.x(t)
                if (bx in inner.left..inner.right) drawCircle(Palette.SignalAmber, 2.2f * dp, Offset(bx, inner.bottom - 4.5f * dp))
            }
        }
        "text", "shape" -> {
            val fill = if (clip.id in vm.captions) Palette.CaptionClip else Palette.TextClip
            drawRoundRect(fill, inner.topLeft, inner.size, CornerRadius(radius))
            clipRectRounded(inner, radius) {
                drawRect(accent, inner.topLeft, Size(2.5f * dp, inner.height))
                drawLabel(clip.text.ifBlank { clip.name }.replace('\n', ' '), if (clip.kind == "text") null else textIcon, inner, layout.headerW, measurer, styles.clipLabel, dp)
            }
        }
        else -> {
            val filter = kind == RowKind.FILTER
            val fill = if (filter) Palette.FilterClip else Palette.EffectClip
            drawRoundRect(fill, inner.topLeft, inner.size, CornerRadius(radius))
            clipRectRounded(inner, radius) {
                drawRect(accent, inner.topLeft, Size(2.5f * dp, inner.height))
                var x = max(inner.left, layout.headerW) + 6 * dp
                if (!filter && layout.open != null) {
                    val all = vm.rowOf(clip.id)?.allVideos == true
                    x = drawChip(if (all) "ALL" else "V1", x, inner, accent, Color.Black, measurer, styles.chipLabel, dp)
                }
                drawChip(clip.name, x, inner, Color(0x33000000), Palette.Text, measurer, styles.chipLabel, dp)
            }
        }
    }

    if (clip.speed != 1.0 && (clip.kind == "video" || clip.kind == "audio")) {
        val chip = measurer.measure("%.1fx".format(clip.speed), styles.speedBadge)
        val cx = max(inner.left, layout.headerW) + 4 * dp
        drawRoundRect(Color(0xCC07080A), Offset(cx, inner.bottom - chip.size.height - 4 * dp), Size(chip.size.width + 6f * dp, chip.size.height + 2f * dp), CornerRadius(2 * dp))
        drawText(chip, topLeft = Offset(cx + 3 * dp, inner.bottom - chip.size.height - 3 * dp))
    }

    if (vm.chosen?.contains(clip.id) == true) {
        drawRoundRect(Palette.SignalAmber, Offset(r.left, r.top), r.size, CornerRadius(radius), style = Stroke(1.8f * dp))
    }

    if (selected) {
        val h = Track.HANDLE * dp
        drawRoundRect(Palette.Accent, Offset(r.left, r.top), r.size, CornerRadius(radius), style = Stroke(2 * dp))
        // Precision vermilion trim handles
        drawRoundRect(Palette.Accent, Offset(r.left - h, r.top), Size(h, r.height), CornerRadius(radius))
        drawRoundRect(Palette.Accent, Offset(r.right, r.top), Size(h, r.height), CornerRadius(radius))
        drawLine(Palette.OnAccent, Offset(r.left - h * 0.62f, r.top + r.height * 0.3f), Offset(r.left - h * 0.62f, r.bottom - r.height * 0.3f), 1.4f * dp)
        drawLine(Palette.OnAccent, Offset(r.left - h * 0.38f, r.top + r.height * 0.3f), Offset(r.left - h * 0.38f, r.bottom - r.height * 0.3f), 1.4f * dp)
        drawLine(Palette.OnAccent, Offset(r.right + h * 0.38f, r.top + r.height * 0.3f), Offset(r.right + h * 0.38f, r.bottom - r.height * 0.3f), 1.4f * dp)
        drawLine(Palette.OnAccent, Offset(r.right + h * 0.62f, r.top + r.height * 0.3f), Offset(r.right + h * 0.62f, r.bottom - r.height * 0.3f), 1.4f * dp)

        if (kind == RowKind.MAIN) {
            val label = measurer.measure(seconds1(clip.durationUs), styles.durationBadge)
            drawRoundRect(Color(0xD907080A), Offset(r.left + 4 * dp, r.top + 3 * dp), Size(label.size.width + 8f * dp, label.size.height + 2f * dp), CornerRadius(2 * dp))
            drawText(label, topLeft = Offset(r.left + 8 * dp, r.top + 4 * dp))
        }
        // Amber diamond keyframes
        clip.keysUs.forEach { k ->
            val kx = layout.x(clip.startUs + k)
            val cy = r.bottom - 6 * dp
            val d = 4.2f * dp
            val p = Path().apply { moveTo(kx, cy - d); lineTo(kx + d, cy); lineTo(kx, cy + d); lineTo(kx - d, cy); close() }
            drawPath(p, Palette.SignalAmber)
            drawPath(p, Color.Black, style = Stroke(0.75.dp.toPx()))
        }
    }
}

private fun DrawScope.drawChip(
    text: String,
    x: Float,
    r: Rect,
    fill: Color,
    ink: Color,
    measurer: TextMeasurer,
    baseStyle: TextStyle,
    dp: Float,
): Float {
    val room = (r.right - x - 12 * dp).roundToInt()
    if (room <= 10 * dp) return r.right
    val m = measurer.measure(
        text,
        baseStyle.copy(color = ink),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = room),
    )
    val h = m.size.height + 2 * dp
    val top = r.top + (r.height - h) / 2
    drawRoundRect(fill, Offset(x, top), Size(m.size.width + 8 * dp, h), CornerRadius(2 * dp))
    drawText(m, topLeft = Offset(x + 4 * dp, top + 1 * dp))
    return x + m.size.width + 10 * dp
}

private fun DrawScope.drawLabel(
    text: String,
    icon: VectorPainter?,
    r: Rect,
    minX: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    dp: Float,
) {
    val s = if (icon == null) 0f else 12 * dp
    val left = max(r.left, minX) + 6 * dp
    if (icon != null) {
        translate(left, r.top + (r.height - s) / 2) {
            with(icon) { draw(Size(s, s), colorFilter = ColorFilter.tint(Color.White)) }
        }
    }
    val room = (r.right - left - s - 8 * dp).roundToInt()
    if (room <= 8) return
    val m = measurer.measure(
        text,
        style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = room),
    )
    drawText(m, topLeft = Offset(left + s + if (icon == null) 0f else 4 * dp, r.top + (r.height - m.size.height) / 2))
}

private fun DrawScope.drawFrames(clip: ClipView, r: Rect, layout: Layout) {
    val tile = r.height
    if (r.width <= 0f || tile <= 0f) return
    if (clip.kind == "image") {
        val pic = Thumbs.still(clip.path, 0, (tile * 1.2f).roundToInt()) ?: return
        var x = r.left
        while (x < r.right) {
            if (x + tile > layout.headerW && x < layout.width) drawCropped(pic, Rect(x, r.top, x + tile, r.bottom))
            x += tile
        }
        return
    }
    val needed = ceil(r.width / tile).toInt().coerceAtLeast(1)
    val count = when {
        needed <= 4 -> needed
        needed <= 8 -> 8
        needed <= 16 -> 16
        needed <= 32 -> 32
        else -> 60
    }
    val from = clip.sourceStartUs
    val to = clip.sourceStartUs + (clip.durationUs * clip.speed).toLong()
    val strip = Thumbs.strip(clip.path, from, to, count, (tile * 0.8f).roundToInt().coerceAtLeast(16)) ?: return
    val frameW = strip.width.toFloat() / count
    val img = strip.asImageBitmap()
    for (i in 0 until needed) {
        val x = r.left + i * tile
        if (x + tile < layout.headerW || x > layout.width) continue
        val src = min(count - 1, (i.toLong() * count / needed).toInt())
        val srcW = min(frameW, strip.height.toFloat())
        val srcX = src * frameW + (frameW - srcW) / 2
        drawImage(
            img,
            srcOffset = IntOffset(srcX.roundToInt(), 0),
            srcSize = IntSize(srcW.roundToInt().coerceAtLeast(1), strip.height),
            dstOffset = IntOffset(x.roundToInt(), r.top.roundToInt()),
            dstSize = IntSize(tile.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)),
        )
    }
}

private fun DrawScope.drawWave(vm: EditorViewModel, clip: ClipView, r: Rect, layout: Layout) {
    val dp = layout.dp
    val bucketPx = 3 * dp
    val buckets = (r.width / bucketPx).roundToInt().coerceIn(8, 2048)
    val quant = 1 shl (32 - Integer.numberOfLeadingZeros(buckets - 1)).coerceIn(3, 11)
    val from = clip.sourceStartUs
    val to = clip.sourceStartUs + (clip.durationUs * clip.speed).toLong()
    val wave = Thumbs.wave(clip.path, vm.path, from, to, quant) ?: return
    val w = r.width / wave.size
    val mid = r.top + r.height / 2
    for (i in wave.indices) {
        val x = r.left + i * w
        if (x < layout.headerW - w || x > layout.width) continue
        val h = (wave[i] * (r.height - 6 * dp) * (clip.volume.toFloat().coerceIn(0f, 2f) / 2f + 0.5f)).coerceAtLeast(1.2f * dp)
        drawRect(Palette.SignalCyan.copy(alpha = 0.82f), Offset(x, mid - h / 2), Size(max(1f, w * 0.58f), h))
    }
}
