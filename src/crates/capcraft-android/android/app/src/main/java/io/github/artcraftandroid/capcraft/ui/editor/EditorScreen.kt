package io.github.artcraftandroid.capcraft.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.artcraftandroid.capcraft.core.Motion
import io.github.artcraftandroid.capcraft.engine.Media
import io.github.artcraftandroid.capcraft.engine.Threads
import io.github.artcraftandroid.capcraft.engine.clock
import io.github.artcraftandroid.capcraft.engine.intoBitmap
import io.github.artcraftandroid.capcraft.ui.Glyph
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.Type
import io.github.artcraftandroid.capcraft.ui.common.Toast
import io.github.artcraftandroid.capcraft.ui.editor.panels.PanelHost
import io.github.artcraftandroid.capcraft.ui.export.ExportScreen
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Motionx original Studio Editor layout:
 * - Studio Header (back, project title + autosave state, tool search, target spec & Render trigger)
 * - Framed Monitor Stage with live tabular timecode HUD, guides toggle, and fullscreen control
 * - Precision Transport Console (step -1/+1 frame, play/pause, split/linkage, keyframe, undo/redo)
 * - Multi-track Precision Timeline with fixed track-header rail
 * - 2-Tier Category Command Deck (distinct from single scrolling bottom icon docks)
 */
@Composable
fun EditorScreen(path: String, incoming: List<Uri>, then: String? = null, close: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm: EditorViewModel = viewModel(key = path, factory = EditorViewModel.Factory(app, path))
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.open(incoming, then) }

    DisposableEffect(path) {
        io.github.artcraftandroid.capcraft.ui.common.MediaPick.project = path
        onDispose { io.github.artcraftandroid.capcraft.ui.common.MediaPick.project = null }
    }

    val hasMedia = (vm.timeline?.durationUs ?: 0L) > 0L
    LaunchedEffect(hasMedia) {
        if (hasMedia && !File(vm.path, "cover.jpg").exists()) saveCover(vm)
    }

    // Flush project state on the application-lifetime scope so background transitions never lose edits.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                vm.stop()
                vm.flushInBackground(onCover = { saveCover(vm) })
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }

    fun leave() {
        scope.launch {
            vm.stop()
            saveCover(vm)
            vm.close()
            close()
        }
    }

    fun export() {
        vm.stop()
        if ((vm.timeline?.durationUs ?: 0L) <= 0L) vm.message = "Add media first" else exporting = true
    }

    BackHandler {
        when {
            exporting -> exporting = false
            vm.editingCover -> vm.editingCover = false
            vm.fullscreen -> vm.fullscreen = false
            vm.panel != null -> vm.panel = null
            vm.selected != null -> vm.select(null)
            vm.dock.size > 1 -> vm.dock = vm.dock.dropLast(1)
            else -> leave()
        }
    }

    // Playback clock driven per display frame.
    LaunchedEffect(vm.playing) {
        if (!vm.playing) return@LaunchedEffect
        withContext(AndroidUiDispatcher.Main) {
            while (isActive && vm.playing) {
                withFrameNanos { }
                vm.tick()
            }
        }
    }

    var belowPreview by remember { mutableStateOf(0f) }
    val density = LocalDensity.current

    Box(Modifier.fillMaxSize().background(Palette.EditorTop)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            StudioHeader(vm = vm, onClose = ::leave, onExport = ::export)
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val free = maxHeight - EditorMetrics.PlayBarHeight
                val timelineHeight = maxOf(EditorMetrics.TimelineHeight, free * 0.41f)
                vm.timelineHeight = timelineHeight
                vm.areaHeight = maxHeight
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { at ->
                                val root = at.findRootCoordinates().size.height
                                belowPreview = root - at.boundsInRoot().bottom
                            },
                    ) {
                        if (!vm.fullscreen) {
                            MonitorStage(vm, Modifier.fillMaxSize())
                        }
                    }
                    TransportConsole(vm)
                    Box(Modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))
                    Box(Modifier.fillMaxWidth().height(timelineHeight)) {
                        Timeline(vm, Modifier.fillMaxSize())
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(Palette.Chrome).navigationBarsPadding()) {
                Dock(vm)
            }
        }
        PanelHost(vm)
        if (vm.recording && vm.prompter.isNotBlank()) Teleprompter(vm.prompter)
        if (vm.toolSearch) ToolSearch(vm) { vm.toolSearch = false }
        if (vm.fullscreen) FullscreenPreview(vm)
        if (vm.exportSheet) ExportSheet(vm, onExport = ::export)
        if (vm.editingCover) CoverEditor(vm, onClose = { vm.editingCover = false })
        vm.busy?.let { Busy(it) }
        if (exporting) {
            ExportScreen(vm, onClose = { exporting = false }, onHome = { exporting = false; leave() })
        }
        Toast(vm.message, bottom = with(density) { belowPreview.toDp() } + 24.dp) { vm.message = null }
    }
}

/** Shared structural dimensions for Motionx Studio. */
object EditorMetrics {
    val TopBarHeight = 52.dp
    val PlayBarHeight = 48.dp
    val TimelineHeight = 236.dp
    val DockHeight = 104.dp
    val TrackHeaderWidth = 46.dp
}

@Composable
private fun StudioHeader(vm: EditorViewModel, onClose: () -> Unit, onExport: () -> Unit) {
    val t = vm.timeline
    val short = t?.let { min(it.width.toInt(), it.height.toInt()) } ?: 1080
    val targetLabel = when {
        vm.exportPhoto -> "IMG"
        vm.exportGif -> "GIF"
        else -> "${resolutionLabel(vm.exportResolution ?: short)}·${vm.exportFps}"
    }
    val saveLabel = when (vm.saveState) {
        SaveState.SAVING -> "Saving…"
        SaveState.DIRTY -> "Unsaved"
        SaveState.ERROR -> "Save error"
        SaveState.SAVED -> if (vm.recoveredFromCrash) "Recovered" else "Saved"
        SaveState.IDLE -> "Offline"
    }
    val saveColor = when (vm.saveState) {
        SaveState.SAVING -> Palette.SignalAmber
        SaveState.DIRTY -> Palette.SignalAmber
        SaveState.ERROR -> Palette.Danger
        SaveState.SAVED -> Palette.SignalGreen
        SaveState.IDLE -> Palette.TextTertiary
    }

    Row(
        Modifier
            .fillMaxWidth()
            .height(EditorMetrics.TopBarHeight)
            .background(Palette.Chrome)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Palette.Card)
                .border(0.75.dp, Palette.Divider, RoundedCornerShape(8.dp))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(LucideIcons.ChevronLeft, Palette.Text, size = 20.dp, description = "Back to library")
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t?.name?.ifBlank { "Untitled Sequence" } ?: "Loading…",
                style = Type.BodyStrong.copy(fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(saveColor))
                Spacer(Modifier.width(5.dp))
                Text(
                    saveLabel,
                    style = Type.Tiny.copy(color = Palette.TextSecondary, fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { vm.stop(); vm.toolSearch = true },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(LucideIcons.Search, Palette.DockText, size = 19.dp, description = "Find tool")
        }
        Spacer(Modifier.width(6.dp))
        // Combined output spec selector + Render trigger unique to Motionx
        Row(
            Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Palette.Card)
                .border(0.75.dp, Palette.Rim, RoundedCornerShape(7.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .fillMaxHeight()
                    .clickable { vm.panel = null; vm.exportSheet = true }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    targetLabel,
                    style = Type.Timecode.copy(fontSize = 11.sp, color = Palette.DockText),
                )
            }
            Box(Modifier.width(0.75.dp).fillMaxHeight().background(Palette.Rim))
            Row(
                Modifier
                    .fillMaxHeight()
                    .background(Palette.Accent)
                    .clickable(onClick = onExport)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Render",
                    style = Type.BodyStrong.copy(color = Palette.OnAccent, fontSize = 12.5.sp),
                )
            }
        }
    }
}

/** "1080P" for a 1080-pixel short side, "2K"/"4K" above. */
fun resolutionLabel(short: Int): String = when {
    short >= 2160 -> "4K"
    short >= 1440 -> "2K"
    else -> "${short}P"
}

/** Calibrated framed monitor stage with live corner timecode HUD and optional safe-frame guides. */
@Composable
private fun MonitorStage(vm: EditorViewModel, modifier: Modifier) {
    val t = vm.timeline
    Box(modifier.background(Palette.EditorTop).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF040507))
                .border(0.75.dp, Palette.Divider, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Preview(vm, Modifier.fillMaxSize())
            if (t != null) {
                // Top-left live timecode readout
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xCC0A0C10))
                        .border(0.5.dp, Palette.Rim.copy(alpha = 0.8f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val fps = if (t.fpsDen > 0L) (t.fpsNum.toFloat() / t.fpsDen.toFloat()).roundToInt() else 30
                    Text(
                        timecodeExact(vm.playhead, fps),
                        style = Type.Timecode.copy(fontSize = 11.sp, color = if (vm.playing) Palette.Accent else Palette.Text),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${fps}fps", style = Type.Tiny.copy(fontSize = 9.5.sp, color = Palette.TextTertiary))
                }
                // Top-right quick stage switches: guides & fullscreen
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (vm.showGuides) Palette.AccentSoft else Color(0xCC0A0C10))
                            .border(
                                0.5.dp,
                                if (vm.showGuides) Palette.Accent else Palette.Rim.copy(alpha = 0.8f),
                                RoundedCornerShape(5.dp),
                            )
                            .clickable { vm.showGuides = !vm.showGuides },
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(
                            LucideIcons.Grid3x3,
                            if (vm.showGuides) Palette.Accent else Palette.DockText,
                            size = 15.dp,
                            description = "Safe guides",
                        )
                    }
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC0A0C10))
                            .border(0.5.dp, Palette.Rim.copy(alpha = 0.8f), RoundedCornerShape(5.dp))
                            .clickable { vm.fullscreen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Glyph(LucideIcons.Expand, Palette.DockText, size = 15.dp, description = "Full screen")
                    }
                }
            }
        }
    }
}

private fun timecodeExact(us: Long, fps: Int): String {
    val safeFps = fps.coerceAtLeast(1)
    val safeUs = us.coerceAtLeast(0L)
    val totalSeconds = safeUs / 1_000_000L
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    val frames = ((safeUs % 1_000_000L) * safeFps / 1_000_000L).coerceIn(0L, (safeFps - 1).toLong())
    return "%02d:%02d:%02d".format(mins, secs, frames)
}

/**
 * The composited frame at the playhead. While paused, every playhead or edit change asks for a new
 * frame (the newest wins); while playing, each frame of the timeline is drawn once, when the display reaches it.
 */
@Composable
fun Preview(vm: EditorViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier.background(Color(0xFF040507)), contentAlignment = Alignment.Center) {
        val t = vm.timeline
        if (t == null) {
            CircularProgressIndicator(color = Palette.Accent, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            return@BoxWithConstraints
        }
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }
        val aspect = t.width.toFloat() / t.height.toFloat().coerceAtLeast(1f)
        val (shownW, shownH) = if (boxW / boxH > aspect) (boxH * aspect) to boxH else boxW to (boxW / aspect)
        val cap = min(1f, 1080f / min(shownW, shownH).coerceAtLeast(1f))
        val frameW = ((shownW * cap).roundToInt() / 2 * 2).coerceAtLeast(2)
        val frameH = ((shownH * cap).roundToInt() / 2 * 2).coerceAtLeast(2)
        val image = rememberFrames(vm, frameW, frameH)
        Box(
            Modifier
                .size(with(density) { shownW.toDp() }, with(density) { shownH.toDp() })
                .background(Color.Black),
        ) {
            image?.let {
                Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            }
            if (vm.showGuides && !vm.fullscreen) {
                CompositionGuides(Modifier.fillMaxSize())
            }
            if (vm.panel == Panel.Draw && vm.pickColor == null) {
                io.github.artcraftandroid.capcraft.ui.editor.panels.DrawSurface(Modifier.fillMaxSize())
            } else if (vm.panel == Panel.Tracking || vm.panel == Panel.CameraTracking) {
                io.github.artcraftandroid.capcraft.ui.editor.panels.TrackSurface(Modifier.fillMaxSize())
            } else if (vm.panel == Panel.Chroma && io.github.artcraftandroid.capcraft.ui.editor.panels.ChromaPick.at != null) {
                io.github.artcraftandroid.capcraft.ui.editor.panels.ChromaSurface(vm, Modifier.fillMaxSize())
            } else if (vm.panel == Panel.Mask) {
                io.github.artcraftandroid.capcraft.ui.editor.panels.MaskSurface(vm, Modifier.fillMaxSize())
            } else if (vm.panel == Panel.CustomCutout) {
                io.github.artcraftandroid.capcraft.ui.editor.panels.CutoutSurface(vm, Modifier.fillMaxSize())
            } else if (!vm.fullscreen) {
                PreviewOverlay(vm, Modifier.fillMaxSize())
            }
        }
        if (t.rows.all { it.clips.isEmpty() }) {
            Text("Import media to start cutting", style = Type.Small)
        }
    }
}

/** Rule-of-thirds and safe-title frame guides drawn cleanly over the monitor. */
@Composable
private fun CompositionGuides(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val line = Color.White.copy(alpha = 0.24f)
        val safe = Palette.Accent.copy(alpha = 0.38f)
        // Rule of thirds
        drawLine(line, Offset(w / 3f, 0f), Offset(w / 3f, h), 1f)
        drawLine(line, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), 1f)
        drawLine(line, Offset(0f, h / 3f), Offset(w, h / 3f), 1f)
        drawLine(line, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), 1f)
        // Safe action inset (5%)
        drawRect(
            safe,
            topLeft = Offset(w * 0.05f, h * 0.05f),
            size = Size(w * 0.90f, h * 0.90f),
            style = Stroke(1f),
        )
        // Center crosshair
        val cx = w / 2f
        val cy = h / 2f
        val arm = 8.dp.toPx()
        drawLine(line, Offset(cx - arm, cy), Offset(cx + arm, cy), 1f)
        drawLine(line, Offset(cx, cy - arm), Offset(cx, cy + arm), 1f)
    }
}

/** How long the playhead rests after a scrub before the monitor shows the exact frame, milliseconds. */
private const val SCRUB_REST_MS = 150L

private class ScrubMeter {
    private var frames = 0
    private var busy = 0L
    private var first = 0L
    private var last = 0L
    fun add(started: Long) {
        val now = System.nanoTime()
        if (frames == 0) first = started
        frames++
        busy += now - started
        last = now
    }
    fun rest(width: Int, height: Int) {
        if (frames == 0) return
        val span = (last - first).coerceAtLeast(1L)
        android.util.Log.d("Motionx", "scrub %d frames, %.1f fps, %.1f ms a frame at %dx%d".format(frames, frames * 1e9 / span, busy / 1e6 / frames, width, height))
        frames = 0
        busy = 0L
    }
}

/** Triple-buffered bitmaps so the displayed frame is never written mid-render. */
private class FrameBuffers {
    private val bitmaps = arrayOfNulls<Bitmap>(3)
    private var next = 0
    fun take(): Bitmap? = bitmaps[next]
    fun put(b: Bitmap) {
        bitmaps[next] = b
        next = (next + 1) % bitmaps.size
    }
    /** Drops references cleanly so GC reclaims memory without risking recycled-bitmap draws on HWUI. */
    fun release() {
        bitmaps.fill(null)
        next = 0
    }
}

@Composable
private fun rememberFrames(vm: EditorViewModel, width: Int, height: Int): ImageBitmap? {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    val buffers = remember { FrameBuffers() }
    val meter = remember { ScrubMeter() }
    val session = vm.session
    val revision = vm.timeline?.revision

    DisposableEffect(Unit) {
        onDispose {
            image = null
            vm.lastFrame = null
            buffers.release()
        }
    }

    LaunchedEffect(session, revision, width, height, vm.playing) {
        val s = session ?: return@LaunchedEffect
        if (vm.playing) {
            val num = (vm.timeline?.fpsNum ?: 30L).coerceAtLeast(1L)
            val den = (vm.timeline?.fpsDen ?: 1L).coerceAtLeast(1L)
            fun frameAt(us: Long) = us * num / (den * 1_000_000L)
            fun timeOf(frame: Long) = (4 * frame + 1) * den * 1_000_000L / (4 * num)
            suspend fun make(frame: Long): Bitmap? {
                val pic = withContext(Threads.preview) {
                    runCatching { s.frame(timeOf(frame), width.toUInt(), height.toUInt(), Motion.PLAYING) }.getOrNull()
                } ?: return null
                val b = pic.intoBitmap(buffers.take()) ?: return null
                buffers.put(b)
                return b
            }
            var shown = -1L
            var ready: Bitmap? = null
            var readyFrame = -1L
            var frames = 0
            var skipped = 0L
            var since = System.nanoTime()
            withContext(AndroidUiDispatcher.Main) {
                while (isActive && vm.playing) {
                    withFrameNanos { }
                    val frame = frameAt(vm.playhead)
                    if (frame == shown) continue
                    if (shown >= 0 && frame > shown + 1) skipped += frame - shown - 1
                    val b = (if (frame == readyFrame) ready else null) ?: make(frame) ?: break
                    image = b.asImageBitmap()
                    shown = frame
                    frames++
                    val now = System.nanoTime()
                    if (now - since >= 2_000_000_000L) {
                        android.util.Log.d("Motionx", "preview %.1f fps at %dx%d, %d frames skipped".format(frames * 1e9 / (now - since), width, height, skipped))
                        frames = 0
                        skipped = 0
                        since = now
                    }
                    readyFrame = frame + 1
                    ready = make(readyFrame) ?: break
                }
            }
        } else {
            suspend fun show(at: Long, motion: Motion) {
                val started = System.nanoTime()
                val pic = withContext(Threads.preview) {
                    runCatching { s.frame(at, width.toUInt(), height.toUInt(), motion) }.getOrNull()
                } ?: return
                if (motion == Motion.SCRUBBING) meter.add(started)
                val b = pic.intoBitmap(buffers.take()) ?: return
                buffers.put(b)
                vm.lastFrame = b
                image = b.asImageBitmap()
            }
            var rest: Job? = null
            snapshotFlow { vm.playhead }.conflate().collect { playhead ->
                rest?.cancel()
                val end = vm.timeline?.durationUs ?: 0L
                val at = if (end > 0 && playhead >= end) (end - 34_000).coerceAtLeast(0) else playhead
                if (SystemClock.uptimeMillis() - vm.scrubbedAt < SCRUB_REST_MS) {
                    show(at, Motion.SCRUBBING)
                    rest = launch {
                        delay(SCRUB_REST_MS)
                        meter.rest(width, height)
                        show(at, Motion.STILL)
                    }
                } else {
                    show(at, Motion.STILL)
                }
            }
        }
    }
    return image
}

/**
 * Motionx original Transport Console: left-aligned precision playback & frame-step controls,
 * centered tabular duration / contextual split trigger, and right-aligned history & keyframe wells.
 */
@Composable
private fun TransportConsole(vm: EditorViewModel) {
    val t = vm.timeline
    val canUndo = t?.canUndo == true
    val canRedo = t?.canRedo == true
    val sel = vm.selectedClip
    val mainAt = vm.mainClipAtPlayhead()
    val splittable = (sel ?: mainAt)?.let { c ->
        vm.playhead > c.startUs + 30_000 && vm.playhead < c.startUs + c.durationUs - 30_000
    } == true

    Row(
        Modifier
            .fillMaxWidth()
            .height(EditorMetrics.PlayBarHeight)
            .background(Palette.Chrome)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: precision transport deck
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .clickable { vm.stepFrame(-1) },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.ChevronLeft, Palette.DockText, size = 16.dp, description = "Previous frame")
            }
            Box(
                Modifier
                    .size(38.dp, 32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (vm.playing) Palette.Accent else Palette.CardPressed)
                    .border(
                        1.dp,
                        if (vm.playing) Palette.Accent else Palette.Rim,
                        RoundedCornerShape(6.dp),
                    )
                    .clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(
                    if (vm.playing) LucideIcons.Pause else LucideIcons.Play,
                    Color.White,
                    size = 16.dp,
                    description = if (vm.playing) "Pause" else "Play",
                )
            }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .clickable { vm.stepFrame(1) },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.ChevronRight, Palette.DockText, size = 16.dp, description = "Next frame")
            }
        }

        Spacer(Modifier.weight(1f))

        // Center: live duration / quick split trigger
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                clock(vm.timeline?.durationUs ?: 0L),
                style = Type.Timecode.copy(fontSize = 11.sp, color = Palette.TextSecondary),
            )
            if (splittable) {
                val target = sel ?: mainAt
                Row(
                    Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Palette.AccentSoft)
                        .border(0.75.dp, Palette.Accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                        .clickable {
                            target?.let { c -> vm.edit { split(listOf(c.id), vm.playhead) } }
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(LucideIcons.Scissors, Palette.Accent, size = 13.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("Cut", style = Type.Tiny.copy(color = Palette.Accent, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp))
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Right: keyframe / linkage + Undo / Redo
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (sel == null) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (vm.linkageOn) Palette.CardPressed else Palette.Card)
                        .clickable { vm.toggleLinkage() },
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(
                        if (vm.linkageOn) LucideIcons.Link2 else LucideIcons.Unlink2,
                        if (vm.linkageOn) Palette.SignalCyan else Palette.TextTertiary,
                        size = 16.dp,
                        description = if (vm.linkageOn) "Track sync on" else "Track sync off",
                    )
                }
            } else if (sel.kind != "layer") {
                val onKey = sel.keysUs.any { abs(sel.startUs + it - vm.playhead) <= 34_000 }
                val inside = vm.playhead >= sel.startUs && vm.playhead <= sel.startUs + sel.durationUs
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (onKey) Palette.AccentSoft else Palette.Card)
                        .clickable(enabled = inside) { vm.stop(); vm.edit { toggleKeyframe(sel.id, vm.playhead) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(
                        if (onKey) LucideIcons.DiamondMinus else LucideIcons.DiamondPlus,
                        if (!inside) Palette.Disabled else if (onKey) Palette.SignalAmber else Palette.DockText,
                        size = 17.dp,
                        description = if (onKey) "Remove keyframe" else "Add keyframe",
                    )
                }
            }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .clickable(enabled = canUndo) { vm.stop(); vm.step(back = true) },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.Undo2, if (canUndo) Palette.DockText else Palette.Disabled, size = 16.dp, description = "Undo")
            }
            Box(
                Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .clickable(enabled = canRedo) { vm.stop(); vm.step(back = false) },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.Redo2, if (canRedo) Palette.DockText else Palette.Disabled, size = 16.dp, description = "Redo")
            }
        }
    }
}

@Composable
private fun FullscreenPreview(vm: EditorViewModel) {
    Column(Modifier.fillMaxSize().background(Palette.Black).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { Preview(vm, Modifier.fillMaxSize()) }
        Row(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .background(Palette.Chrome)
                .border(0.75.dp, Palette.Divider)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Palette.Card)
                    .clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(if (vm.playing) LucideIcons.Pause else LucideIcons.Play, Palette.Text, size = 20.dp)
            }
            Spacer(Modifier.width(10.dp))
            Text(clock(vm.playhead), style = Type.Timecode.copy(color = Palette.Text))
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) { Scrubber(vm) }
            Text(clock(vm.timeline?.durationUs ?: 0), style = Type.Timecode.copy(color = Palette.TextSecondary))
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Palette.Card)
                    .clickable { vm.fullscreen = false },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.Minimize, Palette.Text, size = 18.dp, description = "Exit full screen")
            }
        }
    }
}

@Composable
private fun Scrubber(vm: EditorViewModel) {
    val end = (vm.timeline?.durationUs ?: 0L).coerceAtLeast(1L)
    val fraction = (vm.playhead.toFloat() / end).coerceIn(0f, 1f)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(end) {
                val r = 8.dp.toPx()
                fun at(x: Float) = ((x - r) / (size.width - 2 * r)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    vm.scrub((at(down.position.x) * end).toLong())
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        vm.scrub((at(c.position.x) * end).toLong())
                        c.consume()
                    }
                }
            },
    ) {
        val r = 7.dp.toPx()
        val cy = size.height / 2
        val x = r + (size.width - 2 * r) * fraction
        drawLine(Palette.Rim, Offset(r, cy), Offset(size.width - r, cy), 3.dp.toPx())
        drawLine(Palette.Accent, Offset(r, cy), Offset(x, cy), 3.dp.toPx())
        drawRect(
            Palette.Text,
            topLeft = Offset(x - 3.dp.toPx(), cy - r),
            size = Size(6.dp.toPx(), r * 2),
        )
    }
}

@Composable
private fun Busy(label: String) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.Panel)
                .border(1.dp, Palette.Rim, RoundedCornerShape(10.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = Palette.Accent, modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp)
            Spacer(Modifier.height(12.dp))
            Text(label, style = Type.BodyStrong)
        }
    }
}

/** Saves the project's cover frame beside the document for the Library screen. */
private suspend fun saveCover(vm: EditorViewModel) {
    if (vm.coverAt < 0) return
    val s = vm.session ?: return
    val t = vm.timeline ?: return
    if (t.durationUs <= 0) return
    withContext(Threads.preview) {
        runCatching {
            val w = 240
            val h = (w * t.height.toFloat() / t.width.toFloat()).roundToInt() / 2 * 2
            val at = vm.coverAt.coerceIn(0, (t.durationUs - 1).coerceAtLeast(0))
            val pic = s.frame(at, w.toUInt(), h.coerceAtLeast(2).toUInt(), Motion.STILL)
            pic.intoBitmap(null)?.let { Media.saveCover(vm.path, it) }
        }
    }
}

@Suppress("unused")
private fun Modifier.fullHeight() = this.fillMaxHeight()

@Composable
private fun Teleprompter(script: String) {
    val scroll = androidx.compose.foundation.rememberScrollState()
    LaunchedEffect(script) {
        val words = script.split(Regex("\\s+")).size.coerceAtLeast(1)
        delay(800)
        scroll.animateScrollTo(
            scroll.maxValue,
            androidx.compose.animation.core.tween(durationMillis = words * 250, easing = androidx.compose.animation.core.LinearEasing),
        )
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = EditorMetrics.TopBarHeight + 8.dp, start = 16.dp, end = 16.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xD90A0C10))
                .border(1.dp, Palette.Rim, RoundedCornerShape(8.dp))
                .verticalScroll(scroll, enabled = false)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(script, style = Type.Title.copy(fontSize = 21.sp, lineHeight = 29.sp, color = Color.White))
        }
    }
}
