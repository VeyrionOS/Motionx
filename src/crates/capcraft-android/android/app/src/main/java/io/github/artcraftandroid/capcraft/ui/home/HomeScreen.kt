package io.github.artcraftandroid.capcraft.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.capcraft.core.ProjectSummary
import io.github.artcraftandroid.capcraft.core.createProject
import io.github.artcraftandroid.capcraft.core.deleteProject
import io.github.artcraftandroid.capcraft.core.duplicateProject
import io.github.artcraftandroid.capcraft.core.listProjects
import io.github.artcraftandroid.capcraft.core.listTrash
import io.github.artcraftandroid.capcraft.core.renameProject
import io.github.artcraftandroid.capcraft.core.restoreProject
import io.github.artcraftandroid.capcraft.core.trashProject
import io.github.artcraftandroid.capcraft.engine.Threads
import io.github.artcraftandroid.capcraft.engine.clock
import io.github.artcraftandroid.capcraft.engine.userMessage
import io.github.artcraftandroid.capcraft.ui.Glyph
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.common.MediaKinds
import io.github.artcraftandroid.capcraft.ui.common.MediaPick
import io.github.artcraftandroid.capcraft.ui.common.Toast
import io.github.artcraftandroid.capcraft.ui.editor.PHOTO_MARK
import io.github.artcraftandroid.capcraft.ui.editor.RECOVERY_MARK
import io.github.artcraftandroid.capcraft.ui.editor.Thumbs
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Motionx Home workspace colors — carbon-graphite broadcast studio dark theme (primary),
 * with a clean technical slate light theme when system light mode is active.
 */
private class HomeColors(
    val dark: Boolean,
    val Background: Color,
    val Surface: Color,
    val Card: Color,
    val Ink: Color,
    val Muted: Color,
    val Hairline: Color,
    val Rim: Color,
    val Sheet: Color,
    val Field: Color,
    val Chip: Color,
)

private val DarkHome = HomeColors(
    dark = true,
    Background = Palette.Black,
    Surface = Palette.Chrome,
    Card = Palette.Panel,
    Ink = Palette.Text,
    Muted = Palette.TextSecondary,
    Hairline = Palette.Divider,
    Rim = Palette.Rim,
    Sheet = Palette.Panel,
    Field = Palette.Card,
    Chip = Palette.CardPressed,
)

private val LightHome = HomeColors(
    dark = false,
    Background = Color(0xFFF3F5F8),
    Surface = Color(0xFFFFFFFF),
    Card = Color(0xFFFFFFFF),
    Ink = Color(0xFF0E1218),
    Muted = Color(0xFF5D6778),
    Hairline = Color(0xFFDCE1EA),
    Rim = Color(0xFFC5CCD9),
    Sheet = Color(0xFFFFFFFF),
    Field = Color(0xFFECEFF4),
    Chip = Color(0xFFE5E9F0),
)

private val Home: HomeColors
    @Composable @ReadOnlyComposable get() = if (isSystemInDarkTheme()) DarkHome else LightHome

@Composable
@ReadOnlyComposable
private fun ink(size: Float, weight: FontWeight = FontWeight.Normal, color: Color = Home.Ink) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = weight)

private val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")

private data class AspectPreset(val label: String, val w: UInt, val h: UInt, val ratio: Float)

private val ASPECT_PRESETS = listOf(
    AspectPreset("9:16", 1080u, 1920u, 9f / 16f),
    AspectPreset("16:9", 1920u, 1080u, 16f / 9f),
    AspectPreset("1:1", 1080u, 1080u, 1f),
    AspectPreset("4:5", 1080u, 1350u, 4f / 5f),
)

private val FPS_PRESETS = listOf(24u, 30u, 60u)

private fun newProjectName(existing: List<ProjectSummary>): String {
    val day = SimpleDateFormat("MMdd", Locale.US).format(Date())
    val used = existing.mapNotNull { Regex("^$day-(\\d+)$").find(it.name)?.groupValues?.get(1)?.toIntOrNull() }
    return "%s-%02d".format(Locale.US, day, (used.maxOrNull() ?: 0) + 1)
}

private class Shortcut(val id: String, val label: String, val hint: String, val icon: ImageVector, val accent: Color, val videoOnly: Boolean = true)

private val CREATE_TOOLS = listOf(
    Shortcut("autocut", "AutoCut", "Quick assemble", LucideIcons.Clapperboard, Palette.Accent, videoOnly = false),
    Shortcut("camera", "Capture", "Device camera", LucideIcons.Camera, Palette.SignalCyan),
    Shortcut("speed", "Speed", "Retime & curve", LucideIcons.Gauge, Palette.SignalAmber),
    Shortcut("cover", "Cover", "Thumbnail frame", LucideIcons.ImagePlay, Palette.SignalGreen),
)

private val VISUAL_TOOLS = listOf(
    Shortcut("retouch", "Retouch", "Skin & detail", LucideIcons.Smile, Color(0xFFB388FF), videoOnly = false),
    Shortcut("enhance", "Enhance", "Auto clarity", LucideIcons.WandSparkles, Palette.SignalAmber, videoOnly = false),
    Shortcut("removebg", "Cutout", "Remove BG", LucideIcons.UserRoundX, Palette.Accent, videoOnly = false),
    Shortcut("phototools", "Photo suite", "Collage & stills", LucideIcons.Image, Palette.SignalGreen, videoOnly = false),
)

private val AUDIO_CAP_TOOLS = listOf(
    Shortcut("captions", "Captions", "Local speech", LucideIcons.Captions, Palette.SignalAmber),
    Shortcut("audiotools", "Audio suite", "Voice & clean", LucideIcons.AudioLines, Palette.SignalCyan),
)

private val PHOTO_TOOLS = listOf(
    Triple("collage", "Collage", "Lay two to nine photos or videos out together."),
    Triple("lighting", "Smart lighting", "Brighten a dark photo in one tap."),
    Triple("framecapture", "Frame capture", "Keep a still from a video as a photo."),
)

private val AUDIO_TOOLS = listOf(
    Triple("record", "Record", "Speak over a video as it plays."),
    Triple("noise", "Reduce noise", "Quiet the hiss and hum behind a voice."),
    Triple("enhancevoice", "Enhance voice", "Make a voice clearer and closer."),
    Triple("extract", "Extract audio", "Take a video's sound out as a clip of its own."),
)

private enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    NAME("Name"),
    SIZE("Size"),
}

@Composable
fun HomeScreen(
    shared: List<Uri>,
    consumeShared: () -> Unit,
    open: (path: String, incoming: List<Uri>, then: String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf<List<ProjectSummary>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var menuFor by remember { mutableStateOf<ProjectSummary?>(null) }
    var renaming by remember { mutableStateOf<ProjectSummary?>(null) }
    var deleting by remember { mutableStateOf<ProjectSummary?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var licences by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    /** Top workspace tabs: 0 Studio, 1 Library, 2 System. */
    var tab by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf<Set<String>?>(null) }
    var deletingMany by remember { mutableStateOf(false) }
    var trash by remember { mutableStateOf<List<ProjectSummary>?>(null) }
    var showingTrash by remember { mutableStateOf(false) }
    var trashMenu by remember { mutableStateOf<ProjectSummary?>(null) }
    var purging by remember { mutableStateOf<ProjectSummary?>(null) }

    // Sequence Composer settings for new projects
    var aspectIndex by remember { mutableIntStateOf(0) }
    var fpsIndex by remember { mutableIntStateOf(1) }

    LaunchedEffect(refresh) {
        projects = withContext(Threads.commands) { runCatching { listProjects() }.getOrDefault(emptyList()) }
        trash = withContext(Threads.commands) { runCatching { listTrash() }.getOrDefault(emptyList()) }
    }

    val activity = LocalContext.current as? ComponentActivity
    val dark = Home.dark
    DisposableEffect(activity, dark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.BLACK) else SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
        )
        onDispose {
            activity?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
                navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            )
        }
    }

    var tool by remember { mutableStateOf<String?>(null) }

    fun startProject(uris: List<Uri>, then: String?) {
        if (uris.isEmpty()) return
        val preset = ASPECT_PRESETS[aspectIndex]
        val fps = FPS_PRESETS[fpsIndex]
        scope.launch {
            runCatching {
                withContext(Threads.commands) {
                    val existing = projects ?: runCatching { listProjects() }.getOrDefault(emptyList())
                    createProject(newProjectName(existing), preset.w, preset.h, fps)
                }
            }.onSuccess { open(it.path, uris, then) }
                .onFailure { message = it.userMessage }
        }
    }

    LaunchedEffect(shared) {
        if (shared.isNotEmpty()) {
            val uris = shared
            consumeShared()
            startProject(uris, null)
        }
    }

    fun pick(kinds: MediaKinds) = MediaPick.open(kinds, multiple = true, onCancel = { tool = null }) { uris ->
        val then = tool
        tool = null
        startProject(uris, then)
    }
    fun newVideo() = pick(MediaKinds.BOTH)
    fun shortcut(id: String, videoOnly: Boolean) {
        tool = id
        pick(if (videoOnly) MediaKinds.VIDEO else MediaKinds.BOTH)
    }

    var audioTools by remember { mutableStateOf(false) }
    var photoTools by remember { mutableStateOf(false) }
    val homeContext = LocalContext.current
    var capture by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { recorded ->
        val uri = capture
        capture = null
        if (recorded && uri != null) startProject(listOf(uri), null)
    }
    fun shoot() {
        val folder = File(homeContext.cacheDir, "captures").apply { mkdirs() }
        val file = File(folder, "capture-${System.currentTimeMillis()}.mp4")
        val uri = androidx.core.content.FileProvider.getUriForFile(homeContext, homeContext.packageName + ".files", file)
        capture = uri
        runCatching { camera.launch(uri) }.onFailure {
            capture = null
            message = "There is no camera app to record with"
        }
    }

    BackHandler(enabled = tab != 0 || managing != null || searching) {
        when {
            managing != null -> managing = null
            searching -> searching = false
            else -> tab = 0
        }
    }

    Box(Modifier.fillMaxSize().background(Home.Background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Top Motionx Brand Bar + Segmented Workspace Rail (replaces CapCut bottom tabs)
            MotionxTopShell(
                tab = tab,
                projectCount = projects?.size ?: 0,
                onTab = {
                    tab = it
                    searching = false
                    managing = null
                },
                onSearch = {
                    tab = 1
                    searching = true
                },
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> StudioTab(
                        projects = projects.orEmpty(),
                        aspectIndex = aspectIndex,
                        fpsIndex = fpsIndex,
                        onAspect = { aspectIndex = it },
                        onFps = { fpsIndex = it },
                        onNewSequence = ::newVideo,
                        onPhotoOrCollage = {
                            tool = "photo"
                            MediaPick.open(
                                MediaKinds.IMAGE,
                                multiple = false,
                                onCancel = { tool = null },
                                onCollage = { uris ->
                                    tool = null
                                    startProject(uris, "collage")
                                },
                            ) { uris ->
                                tool = null
                                startProject(uris, "photo")
                            }
                        },
                        onShortcut = {
                            when (it.id) {
                                "camera" -> shoot()
                                "audiotools" -> audioTools = true
                                "phototools" -> photoTools = true
                                else -> shortcut(it.id, it.videoOnly)
                            }
                        },
                        onOpen = { open(it.path, emptyList(), null) },
                        onAllProjects = { tab = 1 },
                    )
                    1 -> LibraryTab(
                        projects = projects,
                        searching = searching,
                        onSearching = { searching = it },
                        managing = managing,
                        onManaging = { managing = it },
                        onOpen = { open(it.path, emptyList(), null) },
                        onMenu = { menuFor = it },
                        onCreate = ::newVideo,
                        trash = trash,
                        showingTrash = showingTrash,
                        onShowTrash = { showingTrash = it; managing = null },
                        onTrashMenu = { trashMenu = it },
                    )
                    else -> SystemTab(
                        onLicences = { licences = true },
                        onAbout = { about = true },
                        onCleared = { message = it },
                    )
                }
            }

            // Contextual multi-select action bar when managing Library items
            val picked = managing
            if (picked != null && tab == 1) {
                SelectBar(
                    all = picked.size == projects.orEmpty().size,
                    count = picked.size,
                    onAll = { managing = if (picked.size == projects.orEmpty().size) emptySet() else projects.orEmpty().map { it.path }.toSet() },
                    onDelete = { deletingMany = true },
                )
            } else {
                Spacer(Modifier.navigationBarsPadding())
            }
        }

        if (audioTools) {
            ToolsSheet("Audio suite", AUDIO_TOOLS, onClose = { audioTools = false }) { id ->
                audioTools = false
                shortcut(id, videoOnly = true)
            }
        }
        if (photoTools) {
            ToolsSheet("Photo suite", PHOTO_TOOLS, onClose = { photoTools = false }) { id ->
                photoTools = false
                val kinds = when (id) {
                    "collage" -> MediaKinds.BOTH
                    "lighting" -> MediaKinds.IMAGE
                    else -> MediaKinds.VIDEO
                }
                MediaPick.open(kinds, multiple = id == "collage", onCancel = {}) { uris ->
                    startProject(uris.take(9), id)
                }
            }
        }

        if (deletingMany) {
            val picked = managing.orEmpty()
            HomeConfirm(
                text = "Move ${picked.size} project${if (picked.size == 1) "" else "s"} to the Trash? They are kept for 30 days.",
                confirm = "Move",
                onDismiss = { deletingMany = false },
            ) {
                deletingMany = false
                managing = null
                scope.launch {
                    withContext(Threads.commands) { picked.forEach { runCatching { trashProject(it) } } }
                    message = "Moved to the Trash"
                    refresh++
                }
            }
        }
        menuFor?.let { p ->
            ProjectSheet(
                p,
                onDismiss = { menuFor = null },
                onRename = { menuFor = null; renaming = p },
                onDuplicate = {
                    menuFor = null
                    scope.launch {
                        runCatching { withContext(Threads.commands) { duplicateProject(p.path, p.name) } }
                            .onFailure { message = it.userMessage }
                        refresh++
                    }
                },
                onDelete = { menuFor = null; deleting = p },
            )
        }
        renaming?.let { p ->
            RenameSheet(p.name, onDismiss = { renaming = null }) { name ->
                renaming = null
                scope.launch {
                    runCatching { withContext(Threads.commands) { renameProject(p.path, name) } }
                        .onFailure { message = it.userMessage }
                    refresh++
                }
            }
        }
        deleting?.let { p ->
            HomeConfirm(
                text = "Move this project to the Trash? It is kept for 30 days.",
                confirm = "Move",
                onDismiss = { deleting = null },
            ) {
                deleting = null
                scope.launch {
                    runCatching { withContext(Threads.commands) { trashProject(p.path) } }
                        .onSuccess { message = "Moved to the Trash" }
                        .onFailure { message = it.userMessage }
                    refresh++
                }
            }
        }
        trashMenu?.let { p ->
            TrashSheet(
                p,
                onDismiss = { trashMenu = null },
                onRestore = {
                    trashMenu = null
                    scope.launch {
                        runCatching { withContext(Threads.commands) { restoreProject(p.path) } }
                            .onSuccess { message = "Restored" }
                            .onFailure { message = it.userMessage }
                        refresh++
                    }
                },
                onDelete = { trashMenu = null; purging = p },
            )
        }
        purging?.let { p ->
            HomeConfirm(
                text = "Delete this project permanently? This cannot be undone.",
                confirm = "Delete",
                onDismiss = { purging = null },
            ) {
                purging = null
                scope.launch {
                    runCatching { withContext(Threads.commands) { deleteProject(p.path) } }
                        .onFailure { message = it.userMessage }
                    refresh++
                }
            }
        }
        if (about) AboutScreen(onBack = { about = false })
        if (licences) LicencesScreen(onBack = { licences = false })
        Toast(message) { message = null }
    }
}

@Composable
private fun MotionxMark(sizeDp: Dp = 26.dp) {
    val corner = sizeDp * 0.24f
    Box(
        Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Color(0xFF1A1E28), Color(0xFF0A0C10))))
            .border(0.75.dp, Palette.Rim, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(sizeDp * 0.64f)) {
            val w = size.width
            val h = size.height
            val mLeft = Path().apply {
                moveTo(w * 0.04f, h * 0.12f)
                lineTo(w * 0.28f, h * 0.12f)
                lineTo(w * 0.50f, h * 0.42f)
                lineTo(w * 0.36f, h * 0.56f)
                lineTo(w * 0.22f, h * 0.38f)
                lineTo(w * 0.22f, h * 0.90f)
                lineTo(w * 0.04f, h * 0.90f)
                close()
            }
            val mRight = Path().apply {
                moveTo(w * 0.96f, h * 0.12f)
                lineTo(w * 0.72f, h * 0.12f)
                lineTo(w * 0.55f, h * 0.36f)
                lineTo(w * 0.68f, h * 0.50f)
                lineTo(w * 0.78f, h * 0.38f)
                lineTo(w * 0.78f, h * 0.90f)
                lineTo(w * 0.96f, h * 0.90f)
                close()
            }
            val playBlade = Path().apply {
                moveTo(w * 0.42f, h * 0.33f)
                lineTo(w * 0.80f, h * 0.54f)
                lineTo(w * 0.42f, h * 0.75f)
                close()
            }
            drawPath(mLeft, Color(0xFFF4F6FA))
            drawPath(mRight, Color(0xFFBFC7D6))
            drawPath(playBlade, Palette.Accent)
        }
    }
}

/** Motionx top bar + segmented workspace rail replacing any bottom tab bar. */
@Composable
private fun MotionxTopShell(
    tab: Int,
    projectCount: Int,
    onTab: (Int) -> Unit,
    onSearch: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Home.Surface)) {
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MotionxMark(28.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "Motionx",
                style = ink(19f, FontWeight.Bold).copy(letterSpacing = (-0.4).sp),
            )
            Spacer(Modifier.width(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(Palette.SignalGreen.copy(alpha = 0.14f))
                    .border(0.75.dp, Palette.SignalGreen.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(Palette.SignalGreen))
                Spacer(Modifier.width(4.dp))
                Text(
                    "OFFLINE",
                    style = MonoStyle.copy(color = Palette.SignalGreen, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Home.Field)
                    .border(0.75.dp, Home.Hairline, RoundedCornerShape(6.dp))
                    .clickable(onClick = onSearch),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(LucideIcons.Search, Home.Ink, size = 17.dp, description = "Search library")
            }
        }
        // Top segmented workspace rail
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Home.Field)
                .border(0.75.dp, Home.Hairline, RoundedCornerShape(6.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf(
                "STUDIO",
                if (projectCount > 0) "LIBRARY ($projectCount)" else "LIBRARY",
                "SYSTEM",
            ).forEachIndexed { index, label ->
                val active = tab == index
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) Home.Card else Color.Transparent)
                        .then(if (active) Modifier.border(0.75.dp, Palette.Accent.copy(alpha = 0.6f), RoundedCornerShape(4.dp)) else Modifier)
                        .clickable { onTab(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = TextStyle(
                            color = if (active) Home.Ink else Home.Muted,
                            fontSize = 10.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Home.Hairline))
    }
}

// ── Studio Tab ──

@Composable
private fun StudioTab(
    projects: List<ProjectSummary>,
    aspectIndex: Int,
    fpsIndex: Int,
    onAspect: (Int) -> Unit,
    onFps: (Int) -> Unit,
    onNewSequence: () -> Unit,
    onPhotoOrCollage: () -> Unit,
    onShortcut: (Shortcut) -> Unit,
    onOpen: (ProjectSummary) -> Unit,
    onAllProjects: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Sequence Composer Card: real canvas aspect + FPS selection before creating
        SequenceComposerCard(
            aspectIndex = aspectIndex,
            fpsIndex = fpsIndex,
            onAspect = onAspect,
            onFps = onFps,
            onNewSequence = onNewSequence,
            onPhotoOrCollage = onPhotoOrCollage,
        )

        // Recent sequences filmstrip
        if (projects.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("RECENT SEQUENCES")
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clickable(onClick = onAllProjects).padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("LIBRARY", style = TextStyle(color = Palette.Accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp))
                        Glyph(LucideIcons.ChevronRight, Palette.Accent, size = 14.dp)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(projects.take(10), key = { it.path }) { p ->
                        ReelTile(p) { onOpen(p) }
                    }
                }
            }
        }

        // Categorized tool launcher groups (all 10 shortcuts preserved)
        ToolGroup("CREATE & CUT", CREATE_TOOLS, onShortcut)
        ToolGroup("PICTURE & CUTOUT", VISUAL_TOOLS, onShortcut)
        ToolGroup("AUDIO & CAPTIONS", AUDIO_CAP_TOOLS, onShortcut)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SequenceComposerCard(
    aspectIndex: Int,
    fpsIndex: Int,
    onAspect: (Int) -> Unit,
    onFps: (Int) -> Unit,
    onNewSequence: () -> Unit,
    onPhotoOrCollage: () -> Unit,
) {
    val preset = ASPECT_PRESETS[aspectIndex]
    val fps = FPS_PRESETS[fpsIndex]
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Home.Card)
            .border(1.dp, Home.Rim, RoundedCornerShape(10.dp)),
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "NEW SEQUENCE",
                        style = TextStyle(color = Palette.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Configure canvas & start cutting",
                        style = ink(16.5f, FontWeight.Bold),
                    )
                }
                Text(
                    "${preset.w}×${preset.h}\n${fps} FPS",
                    style = MonoStyle.copy(color = Home.Muted, fontSize = 9.5.sp, lineHeight = 12.sp, textAlign = TextAlign.End),
                )
            }

            // Aspect ratio selector
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ASPECT_PRESETS.forEachIndexed { i, item ->
                    val active = i == aspectIndex
                    Row(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (active) Palette.AccentSoft else Home.Field)
                            .border(1.dp, if (active) Palette.Accent else Home.Hairline, RoundedCornerShape(5.dp))
                            .clickable { onAspect(i) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val w = (10f * item.ratio).coerceIn(6f, 13f)
                        val h = (10f / item.ratio).coerceIn(6f, 13f)
                        Box(
                            Modifier
                                .size(w.dp, h.dp)
                                .border(1.2.dp, if (active) Palette.Accent else Home.Muted, RoundedCornerShape(1.5.dp)),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            item.label,
                            style = MonoStyle.copy(color = if (active) Home.Ink else Home.Muted, fontSize = 10.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                        )
                    }
                }
            }

            // Frame rate selector
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("FPS", style = TextStyle(color = Home.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp), modifier = Modifier.padding(end = 2.dp))
                FPS_PRESETS.forEachIndexed { i, rate ->
                    val active = i == fpsIndex
                    Box(
                        Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (active) Home.Ink else Home.Field)
                            .border(0.75.dp, if (active) Home.Ink else Home.Hairline, RoundedCornerShape(5.dp))
                            .clickable { onFps(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${rate} fps",
                            style = MonoStyle.copy(
                                color = if (active) (if (Home.dark) Palette.Black else Color.White) else Home.Muted,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            // Primary creation actions
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier
                        .weight(1.45f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Palette.Accent)
                        .clickable(onClick = onNewSequence),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(LucideIcons.Plus, Palette.OnAccent, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("New sequence", style = ink(14f, FontWeight.Bold, Palette.OnAccent))
                }
                Row(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Home.Field)
                        .border(1.dp, Home.Rim, RoundedCornerShape(6.dp))
                        .clickable(onClick = onPhotoOrCollage),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Glyph(LucideIcons.Image, Home.Ink, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Photo", style = ink(13.5f, FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(3.dp, 11.dp).background(Palette.Accent))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = TextStyle(color = Home.Muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
        )
    }
}

@Composable
private fun ToolGroup(title: String, tools: List<Shortcut>, onShortcut: (Shortcut) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(title)
        tools.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { s ->
                    Row(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Home.Card)
                            .border(0.75.dp, Home.Hairline, RoundedCornerShape(8.dp))
                            .clickable { onShortcut(s) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(s.accent.copy(alpha = 0.14f))
                                .border(0.75.dp, s.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Glyph(s.icon, s.accent, size = 17.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.label, style = ink(13f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.hint, style = ink(10.5f, color = Home.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReelTile(p: ProjectSummary, onClick: () -> Unit) {
    val cover = rememberCover(p)
    val needsRecovery = remember(p.path) { File(p.path, RECOVERY_MARK).exists() }
    val photo = remember(p.path) { isPhoto(p) }
    Column(
        Modifier
            .width(112.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Home.Card)
            .border(0.75.dp, Home.Hairline, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(68.dp).background(Home.Field), contentAlignment = Alignment.Center) {
            if (cover != null) {
                Image(cover.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Glyph(LucideIcons.Film, Home.Muted, size = 20.dp)
            }
            if (needsRecovery) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Palette.SignalAmber)
                        .border(1.dp, Color.Black, CircleShape),
                )
            }
            if (!photo) {
                Text(
                    clock(p.durationUs),
                    style = MonoStyle.copy(color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xCC07080A))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            Text(p.name.ifBlank { "Untitled" }, style = ink(11.5f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ago(p.modifiedMs), style = ink(10f, color = Home.Muted), maxLines = 1)
        }
    }
}

@Composable
private fun rememberCover(p: ProjectSummary): Bitmap? {
    val cover by produceState<Bitmap?>(null, p.cover, p.modifiedMs) {
        value = p.cover?.let { path ->
            withContext(Threads.thumbnails) {
                runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 2 }) }.getOrNull()
            }
        }
    }
    return cover
}

// ── Library Tab ──

@Composable
private fun LibraryTab(
    projects: List<ProjectSummary>?,
    searching: Boolean,
    onSearching: (Boolean) -> Unit,
    managing: Set<String>?,
    onManaging: (Set<String>?) -> Unit,
    onOpen: (ProjectSummary) -> Unit,
    onMenu: (ProjectSummary) -> Unit,
    onCreate: () -> Unit,
    trash: List<ProjectSummary>?,
    showingTrash: Boolean,
    onShowTrash: (Boolean) -> Unit,
    onTrashMenu: (ProjectSummary) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var kind by remember { mutableIntStateOf(0) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }

    val shown = remember(projects, kind, sort, searching, query) {
        projects?.let { list ->
            val filtered = when (kind) {
                1 -> list.filter { !isPhoto(it) }
                2 -> list.filter { isPhoto(it) }
                else -> list
            }
            val searched = if (searching && query.isNotBlank()) filtered.filter { it.name.contains(query.trim(), ignoreCase = true) } else filtered
            when (sort) {
                LibrarySort.RECENT -> searched.sortedByDescending { it.modifiedMs }
                LibrarySort.NAME -> searched.sortedBy { it.name.lowercase(Locale.ROOT) }
                LibrarySort.SIZE -> searched.sortedByDescending { it.sizeBytes }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Search or Local/Trash strip
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                Row(
                    Modifier.fillMaxWidth().background(Home.Surface).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(6.dp)).background(Home.Field)
                            .border(0.75.dp, Home.Rim, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(LucideIcons.Search, Home.Muted, size = 16.dp)
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Filter by sequence name", style = ink(13.5f, color = Home.Muted))
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = ink(13.5f),
                                cursorBrush = SolidColor(Palette.Accent),
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            )
                        }
                    }
                    Text(
                        "DONE",
                        style = TextStyle(color = Palette.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        modifier = Modifier.clickable { query = ""; onSearching(false) }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("LOCAL" to false, "TRASH (${trash?.size ?: 0})" to true).forEach { (label, isTrash) ->
                        val on = showingTrash == isTrash
                        Box(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (on) Palette.AccentSoft else Home.Field)
                                .border(0.75.dp, if (on) Palette.Accent else Home.Hairline, RoundedCornerShape(4.dp))
                                .clickable { onShowTrash(isTrash) }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = TextStyle(color = if (on) Palette.Accent else Home.Muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (!showingTrash && !projects.isNullOrEmpty()) {
                        Text(
                            if (managing == null) "SELECT" else "DONE",
                            style = TextStyle(color = Home.Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Home.Field)
                                .border(0.75.dp, Home.Hairline, RoundedCornerShape(4.dp))
                                .clickable { onManaging(if (managing == null) emptySet() else null) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (showingTrash) {
                Text(
                    "Deleted sequences are kept locally for 30 days.",
                    style = ink(12f, color = Home.Muted),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                val bin = trash
                when {
                    bin == null -> Unit
                    bin.isEmpty() -> Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                        Text("Trash is empty", style = ink(13.5f, color = Home.Muted))
                    }
                    else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(bin, key = { it.path }) { p -> ProjectRow(p, ticked = null, onOpen = { onTrashMenu(p) }, onMenu = { onTrashMenu(p) }) }
                    }
                }
                return@Column
            }

            // Type filter chips + Sort cycle
            if (!projects.isNullOrEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("All", "Video", "Photo").forEachIndexed { i, name ->
                        val active = i == kind
                        Box(
                            Modifier
                                .height(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Home.Ink else Color.Transparent)
                                .border(0.75.dp, if (active) Home.Ink else Home.Hairline, RoundedCornerShape(4.dp))
                                .clickable { kind = i }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                name,
                                style = ink(11.5f, FontWeight.SemiBold, if (active) (if (Home.dark) Palette.Black else Color.White) else Home.Muted),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Sort cycle button
                    Row(
                        Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Home.Field)
                            .border(0.75.dp, Home.Hairline, RoundedCornerShape(4.dp))
                            .clickable {
                                val next = (sort.ordinal + 1) % LibrarySort.entries.size
                                sort = LibrarySort.entries[next]
                            }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(LucideIcons.ArrowUpDown, Home.Muted, size = 12.dp)
                        Spacer(Modifier.width(4.dp))
                        Text(sort.label, style = ink(11f, FontWeight.Medium, Home.Ink))
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            when {
                shown == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Palette.Accent, modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                }
                shown.isEmpty() -> Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                    Text(if (searching && query.isNotBlank()) "No matching sequences" else "No sequences saved yet", style = ink(13.5f, color = Home.Muted))
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(shown, key = { it.path }) { p ->
                        ProjectRow(
                            p,
                            ticked = managing?.contains(p.path),
                            onOpen = {
                                val m = managing
                                if (m != null) onManaging(if (p.path in m) m - p.path else m + p.path) else onOpen(p)
                            },
                            onMenu = { onMenu(p) },
                        )
                    }
                }
            }
        }
        if (managing == null && !showingTrash) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Accent)
                    .clickable(onClick = onCreate)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(LucideIcons.Plus, Palette.OnAccent, size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("New", style = ink(14f, FontWeight.Bold, Palette.OnAccent))
            }
        }
    }
}

private fun isPhoto(p: ProjectSummary) = File(p.path, PHOTO_MARK).exists()

@Composable
private fun ProjectRow(p: ProjectSummary, ticked: Boolean?, onOpen: () -> Unit, onMenu: () -> Unit) {
    val cover = rememberCover(p)
    val photo = remember(p.path) { isPhoto(p) }
    val needsRecovery = remember(p.path) { File(p.path, RECOVERY_MARK).exists() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Home.Card)
            .border(0.75.dp, if (ticked == true) Palette.Accent else Home.Hairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(84.dp, 56.dp).clip(RoundedCornerShape(5.dp)).background(Home.Field)
                .border(0.75.dp, Home.Hairline, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                Image(cover.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Glyph(LucideIcons.Film, Home.Muted, size = 20.dp)
            }
            if (!photo) {
                Text(
                    clock(p.durationUs),
                    style = MonoStyle.copy(color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xCC07080A))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.name.ifBlank { "Untitled" }, style = ink(14f, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (needsRecovery) {
                    Text(
                        "RECOVER",
                        style = MonoStyle.copy(color = Palette.SignalAmber, fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .background(Palette.SignalAmber.copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Text(stamp(p.modifiedMs), style = ink(11.5f, color = Home.Muted))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (photo) "PHOTO" else "VIDEO", style = MonoStyle.copy(color = if (photo) Palette.SignalGreen else Palette.Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                Box(Modifier.padding(horizontal = 6.dp).size(1.dp, 9.dp).background(Home.Rim))
                Text(size(p.sizeBytes), style = MonoStyle.copy(color = Home.Muted, fontSize = 10.5.sp))
            }
        }
        if (ticked == null) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onMenu), contentAlignment = Alignment.Center) {
                Glyph(LucideIcons.Ellipsis, Home.Muted, size = 18.dp, description = "More")
            }
        } else {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (ticked) Palette.Accent else Color.Transparent)
                    .border(1.5.dp, if (ticked) Palette.Accent else Home.Rim, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (ticked) Glyph(LucideIcons.Check, Palette.OnAccent, size = 14.dp)
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

private fun stamp(ms: Long): String {
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMddyyyyHHmm").replace(", ", " ")
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ms))
}

private fun size(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
    else -> "%.0f KB".format(bytes / 1024.0)
}

@Composable
private fun SelectBar(all: Boolean, count: Int, onAll: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Home.Surface).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Home.Hairline))
        Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (all) "DESELECT ALL" else "SELECT ALL",
                style = TextStyle(color = Home.Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                modifier = Modifier.clickable(onClick = onAll).padding(8.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "TRASH ($count)",
                style = TextStyle(color = if (count == 0) Home.Muted else Palette.Danger, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                modifier = Modifier.clickable(enabled = count > 0, onClick = onDelete).padding(8.dp),
            )
        }
    }
}

// ── System Tab ──

@Composable
private fun SystemTab(onLicences: () -> Unit, onAbout: () -> Unit, onCleared: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember { appVersion(context) }
    var cache by remember { mutableStateOf<Long?>(null) }
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cache = withContext(Threads.commands) { cacheSize(context) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Offline & Autosave status card
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Home.Card)
                .border(0.75.dp, Home.Hairline, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.SignalGreen))
                Spacer(Modifier.width(8.dp))
                Text("100% LOCAL ENGINE", style = TextStyle(color = Palette.SignalGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp))
            }
            Text(
                "No INTERNET permission is declared. Projects, previews, exports, autosave and crash recovery stay strictly on your device.",
                style = ink(12.5f, color = Home.Muted),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Home.Card)
                .border(0.75.dp, Home.Hairline, RoundedCornerShape(8.dp)),
        ) {
            SettingRow("Clear cache & thumbnails", cache?.let(::size) ?: "…", LucideIcons.Trash2) { clearing = true }
            SettingRow("Licences & attributions", null, LucideIcons.FileText, onClick = onLicences)
            SettingRow("About Motionx", "Veyrion", LucideIcons.Info, onClick = onAbout)
            SettingRow("Version", version, LucideIcons.Settings, showDivider = false, onClick = null)
        }
    }

    if (clearing) {
        HomeConfirm(
            text = "Clear cached previews, waveforms and memory thumbnails? Your saved projects are kept safe.",
            confirm = "Clear",
            onDismiss = { clearing = false },
        ) {
            clearing = false
            scope.launch {
                val freed = withContext(Threads.commands) { clearCaches(context) }
                cache = withContext(Threads.commands) { cacheSize(context) }
                onCleared("Cleared ${size(freed)}")
            }
        }
    }
}

private fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

@Composable
private fun SettingRow(
    label: String,
    value: String?,
    icon: ImageVector,
    showDivider: Boolean = true,
    onClick: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(icon, Home.Muted, size = 18.dp)
            Spacer(Modifier.width(12.dp))
            Text(label, style = ink(14.5f, FontWeight.Medium), modifier = Modifier.weight(1f))
            if (!value.isNullOrEmpty()) Text(value, style = MonoStyle.copy(color = Home.Muted, fontSize = 12.sp))
            if (onClick != null && value == null) Glyph(LucideIcons.ChevronRight, Home.Muted, size = 18.dp)
        }
        if (showDivider) Box(Modifier.fillMaxWidth().padding(start = 44.dp).height(0.75.dp).background(Home.Hairline))
    }
}

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Home.Background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).background(Home.Surface).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Glyph(LucideIcons.ChevronLeft, Home.Ink, size = 22.dp, description = "Back")
            }
            Text(title, style = ink(16.5f, FontWeight.Bold))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Home.Hairline))
        content()
    }
}

private const val SOURCE_URL = "https://github.com/VeyrionOS/Motionx-apk"

@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }
    Page("About Motionx", onBack) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(20.dp))
            MotionxMark(64.dp)
            Spacer(Modifier.height(14.dp))
            Text("Motionx", style = ink(26f, FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            Text("Created by Veyrion", style = ink(13.5f, FontWeight.SemiBold, Palette.Accent))
            Spacer(Modifier.height(4.dp))
            Text("Version $version", style = MonoStyle.copy(color = Home.Muted, fontSize = 12.sp))
            Spacer(Modifier.height(24.dp))
            Text(
                "A free, 100% offline video and photo editor designed by Veyrion on top of the open-source Concat engine. " +
                    "Free software under the GNU Affero General Public License, version 3 or later.",
                style = ink(13f, color = Home.Muted).copy(textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "No internet permission. No accounts. No tracking.",
                style = ink(13f, FontWeight.SemiBold, Home.Ink).copy(textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Original Motionx interface — not affiliated with or endorsed by ByteDance or CapCut.",
                style = ink(12f, color = Home.Muted).copy(textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(26.dp))
            Text("Source code", style = ink(12f, color = Home.Muted))
            Spacer(Modifier.height(4.dp))
            Text(
                SOURCE_URL.removePrefix("https://"),
                style = ink(13.5f, FontWeight.SemiBold, Palette.Accent).copy(textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable {
                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(SOURCE_URL))) }
                }.padding(8.dp),
            )
        }
    }
}

private fun cacheSize(context: android.content.Context): Long {
    fun sizeOf(f: File): Long = if (f.isDirectory) f.listFiles().orEmpty().sumOf { sizeOf(it) } else f.length()
    val app = context.cacheDir.listFiles().orEmpty().filter { it.name != "exports" }.sumOf { sizeOf(it) }
    val projects = File(context.filesDir, "projects").listFiles().orEmpty().sumOf { p ->
        File(p, "cache").listFiles().orEmpty().filterNot(::kept).sumOf(::sizeOf)
    }
    return app + projects
}

private fun kept(f: File): Boolean = listOf("reverse-", "enhance-", "stabilize-").any { f.name.startsWith(it) } && !f.name.contains(".part.")

/** Clears disk caches AND flushes in-memory thumbnails immediately. */
private fun clearCaches(context: android.content.Context): Long {
    fun sizeOf(f: File): Long = if (f.isDirectory) f.listFiles().orEmpty().sumOf { sizeOf(it) } else f.length()
    var freed = 0L
    context.cacheDir.listFiles().orEmpty().filter { it.name != "exports" }.forEach { freed += sizeOf(it); it.deleteRecursively() }
    File(context.filesDir, "projects").listFiles().orEmpty().forEach { p ->
        File(p, "cache").listFiles().orEmpty().filterNot(::kept).forEach { freed += sizeOf(it); it.deleteRecursively() }
    }
    Thumbs.clear()
    return freed
}

@Composable
private fun LicencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val files = listOf(
        "NOTICE.md" to "Motionx",
        "LICENSE.txt" to "GNU Affero General Public License",
        "THIRD_PARTY_NOTICES.md" to "Engine third-party notices",
        "LICENSE-lucide.txt" to "Lucide icons",
        "LICENSE-material-symbols.txt" to "Material Symbols",
    )
    var open by remember { mutableStateOf<String?>(null) }
    Page(files.firstOrNull { it.first == open }?.second ?: "Licences", onBack = { if (open != null) open = null else onBack() }) {
        val file = open
        if (file == null) {
            files.forEach { (name, title) ->
                SettingRow(title, null, LucideIcons.FileText) { open = name }
            }
        } else {
            val text = remember(file) {
                runCatching { context.assets.open("licences/$file").bufferedReader().readText() }.getOrDefault("")
            }
            SelectionContainer {
                Text(
                    text,
                    style = MonoStyle.copy(color = Home.Ink, fontSize = 11.5.sp),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                )
            }
        }
    }
}

// ── Sheets & Dialogs ──

@Composable
private fun ToolsSheet(title: String, tools: List<Triple<String, String, String>>, onClose: () -> Unit, onTool: (String) -> Unit) {
    Scrim(onClose, Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Home.Sheet)
                .border(1.dp, Home.Rim, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = ink(18f, FontWeight.Bold), modifier = Modifier.weight(1f))
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(Home.Field).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Glyph(LucideIcons.X, Home.Ink, size = 18.dp, description = "Close")
                    }
                }
                tools.forEach { (id, name, line) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Home.Field)
                            .border(0.75.dp, Home.Hairline, RoundedCornerShape(8.dp))
                            .clickable { onTool(id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(Palette.AccentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Glyph(
                                when (id) {
                                    "record" -> LucideIcons.Mic
                                    "noise" -> LucideIcons.AudioWaveform
                                    "enhancevoice" -> LucideIcons.MicVocal
                                    "collage" -> LucideIcons.LayoutTemplate
                                    "lighting" -> LucideIcons.Lightbulb
                                    "framecapture" -> LucideIcons.ImagePlay
                                    else -> LucideIcons.AudioLines
                                },
                                Palette.Accent,
                                size = 19.dp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = ink(14.5f, FontWeight.SemiBold))
                            Text(line, style = ink(11.5f, color = Home.Muted))
                        }
                        Glyph(LucideIcons.ChevronRight, Home.Muted, size = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Scrim(onDismiss: () -> Unit, alignment: Alignment, content: @Composable () -> Unit) {
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
        ),
        contentAlignment = alignment,
    ) {
        Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
            content()
        }
    }
}

private fun ago(ms: Long): String {
    val minutes = (System.currentTimeMillis() - ms) / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        minutes < 60 * 24 * 30 -> "${minutes / (60 * 24)}d ago"
        else -> stamp(ms).substringBefore(' ')
    }
}

@Composable
private fun TrashSheet(p: ProjectSummary, onDismiss: () -> Unit, onRestore: () -> Unit, onDelete: () -> Unit) {
    val cover = rememberCover(p)
    Scrim(onDismiss, Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Home.Sheet)
                .border(1.dp, Home.Rim, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .navigationBarsPadding().padding(bottom = 12.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Danger))
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp, 38.dp).clip(RoundedCornerShape(4.dp)).background(Home.Field)) {
                    cover?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(p.name.ifBlank { "Untitled" }, style = ink(15f, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(size(p.sizeBytes), style = MonoStyle.copy(color = Home.Muted, fontSize = 11.sp))
                }
            }
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(Home.Hairline))
            SheetRow(LucideIcons.RotateCcw, "Restore sequence", onRestore)
            SheetRow(LucideIcons.Trash2, "Delete permanently", onDelete, tint = Palette.Danger)
        }
    }
}

@Composable
private fun ProjectSheet(p: ProjectSummary, onDismiss: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    val cover = rememberCover(p)
    Scrim(onDismiss, Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Home.Sheet)
                .border(1.dp, Home.Rim, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .navigationBarsPadding().padding(bottom = 12.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp, 38.dp).clip(RoundedCornerShape(4.dp)).background(Home.Field)) {
                    cover?.let { Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(p.name.ifBlank { "Untitled" }, style = ink(15f, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${size(p.sizeBytes)} · Updated ${ago(p.modifiedMs)}", style = ink(11.5f, color = Home.Muted))
                }
            }
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(Home.Hairline))
            SheetRow(LucideIcons.Pencil, "Rename", onRename)
            SheetRow(LucideIcons.Copy, "Duplicate", onDuplicate)
            SheetRow(LucideIcons.Trash2, "Move to Trash", onDelete, tint = Palette.Danger)
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = Home.Ink) {
    Row(Modifier.fillMaxWidth().height(50.dp).clickable(onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, tint, size = 18.dp)
        Spacer(Modifier.width(14.dp))
        Text(label, style = ink(14.5f, FontWeight.Medium, tint))
    }
}

@Composable
private fun RenameSheet(current: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(current, TextRange(current.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Scrim(onDismiss, Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Home.Sheet)
                .border(1.dp, Home.Rim, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .navigationBarsPadding().imePadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Rename sequence", style = ink(16f, FontWeight.Bold), modifier = Modifier.weight(1f))
                    Box(Modifier.size(34.dp).clickable(onClick = onDismiss), contentAlignment = Alignment.CenterEnd) {
                        Glyph(LucideIcons.X, Home.Ink, size = 19.dp, description = "Close")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(6.dp)).background(Home.Field)
                        .border(0.75.dp, Home.Rim, RoundedCornerShape(6.dp)).padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it.copy(text = it.text.take(50)) },
                        singleLine = true,
                        textStyle = ink(14.5f),
                        cursorBrush = SolidColor(Palette.Accent),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                    )
                    if (text.text.isNotEmpty()) {
                        Box(Modifier.size(32.dp).clickable { text = TextFieldValue("") }, contentAlignment = Alignment.Center) {
                            Glyph(LucideIcons.X, Home.Muted, size = 15.dp)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                val ok = text.text.isNotBlank()
                Box(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (ok) Palette.Accent else Palette.Accent.copy(alpha = 0.4f))
                        .clickable(enabled = ok) { onDone(text.text.trim()) },
                    contentAlignment = Alignment.Center,
                ) { Text("Save name", style = ink(14f, FontWeight.Bold, Palette.OnAccent)) }
            }
        }
    }
}

@Composable
private fun HomeConfirm(text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Scrim(onDismiss, Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 32.dp).fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Home.Sheet)
                .border(1.dp, Home.Rim, RoundedCornerShape(10.dp)),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, style = ink(14.5f).copy(textAlign = TextAlign.Center))
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(6.dp)).background(Home.Field)
                            .border(0.75.dp, Home.Rim, RoundedCornerShape(6.dp)).clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) { Text("Cancel", style = ink(14f, FontWeight.Medium)) }
                    Box(
                        Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(6.dp)).background(Palette.Accent).clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) { Text(confirm, style = ink(14f, FontWeight.Bold, Palette.OnAccent)) }
                }
            }
        }
    }
}
