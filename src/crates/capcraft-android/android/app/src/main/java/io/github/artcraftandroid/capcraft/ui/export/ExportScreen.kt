package io.github.artcraftandroid.capcraft.ui.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import io.github.artcraftandroid.capcraft.core.ExportListener
import io.github.artcraftandroid.capcraft.core.ExportSettings
import io.github.artcraftandroid.capcraft.core.GifSettings
import io.github.artcraftandroid.capcraft.core.Motion
import io.github.artcraftandroid.capcraft.core.cancelExport
import io.github.artcraftandroid.capcraft.core.exportPath
import io.github.artcraftandroid.capcraft.core.exportSize
import io.github.artcraftandroid.capcraft.core.startExport
import io.github.artcraftandroid.capcraft.core.startGifExport
import io.github.artcraftandroid.capcraft.engine.ExportService
import io.github.artcraftandroid.capcraft.engine.Threads
import io.github.artcraftandroid.capcraft.engine.intoBitmap
import io.github.artcraftandroid.capcraft.engine.userMessage
import io.github.artcraftandroid.capcraft.ui.Glyph
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.Type
import io.github.artcraftandroid.capcraft.ui.editor.EditorViewModel
import io.github.artcraftandroid.capcraft.ui.editor.exportKbps
import io.github.artcraftandroid.capcraft.ui.editor.exportResolutionOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Stage {
    data class Running(val fraction: Float) : Stage
    data class Done(val uri: Uri?) : Stage
    data class Failed(val message: String) : Stage
}

/**
 * Motionx Render Console: live preview monitor, elapsed/ETA timing, output specs readout,
 * explicit cancel button, HEVC support, and safe MediaStore publication (cleans up orphans on error).
 */
@Composable
fun ExportScreen(vm: EditorViewModel, onClose: () -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf<Stage>(Stage.Running(0f)) }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var startedAtMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var specSummary by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }

    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    BackHandler {
        if (stage is Stage.Running) runCatching { cancelExport() }
        onClose()
    }

    LaunchedEffect(attempt) {
        startedAtMs = System.currentTimeMillis()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notify.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        }
        val s = vm.session ?: return@LaunchedEffect
        val t = vm.timeline ?: return@LaunchedEffect

        if (vm.exportPhoto) {
            val size = exportSize(t.width, t.height, exportResolutionOf(vm).toUInt())
            specSummary = "${size[0]}×${size[1]} · JPEG STILL"
            val at = vm.playhead.coerceIn(0, (t.durationUs - 1).coerceAtLeast(0))
            val picture = withContext(Threads.preview) {
                runCatching { s.frame(at, size[0], size[1], Motion.STILL).intoBitmap(null) }.getOrNull()
            }
            cover = picture
            val uri = picture?.let { withContext(Dispatchers.IO) { publishPhoto(context, it) } }
            stage = if (uri != null) Stage.Done(uri) else Stage.Failed("The photo could not be saved.")
            return@LaunchedEffect
        }

        cover = withContext(Threads.preview) {
            runCatching {
                val w = 360
                val h = (w * t.height.toFloat() / t.width.toFloat().coerceAtLeast(1f)).roundToInt() / 2 * 2
                s.frame(0, w.toUInt(), h.coerceAtLeast(2).toUInt(), Motion.STILL).intoBitmap(null)
            }.getOrNull()
        }

        val res = exportResolutionOf(vm)
        val size = exportSize(t.width, t.height, res.toUInt())
        val kbps = exportKbps(vm, size[0].toInt(), size[1].toInt())
        val gif = vm.exportGif
        specSummary = if (gif) {
            "GIF · ${vm.gifSize}p · ${vm.gifFps} FPS"
        } else {
            val codec = if (vm.exportHevc) "HEVC" else "H.264"
            "${size[0]}×${size[1]} · ${vm.exportFps} FPS · $codec · ${(kbps / 1000.0).roundToInt()} Mbps"
        }

        val name = "Motionx_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + if (gif) ".gif" else ".mp4"
        val out = withContext(Threads.commands) { exportPath(name) }
        val appContext = context.applicationContext
        val listener = object : ExportListener {
            override fun onProgress(fraction: Float) {
                ExportService.progress(appContext, fraction)
                scope.launch(Dispatchers.Main) { progress = fraction.coerceIn(0f, 1f) }
            }

            override fun onDone(path: String) {
                scope.launch {
                    val file = File(path)
                    val uri = withContext(Dispatchers.IO) { if (gif) publishGif(appContext, file) else publish(appContext, file) }
                    ExportService.finish(appContext, if (uri != null) { if (gif) "Saved to Pictures" else "Saved to Movies/Motionx" } else "Export failed")
                    stage = if (uri != null) Stage.Done(uri) else Stage.Failed("Could not save output to device storage.")
                }
            }

            override fun onFailed(message: String, cancelled: Boolean) {
                runCatching { File(out).delete() }
                ExportService.finish(appContext, if (cancelled) null else "Export failed")
                scope.launch(Dispatchers.Main) {
                    if (cancelled) onClose() else stage = Stage.Failed(message)
                }
            }
        }
        ExportService.start(appContext)
        val started = withContext(Threads.commands) {
            runCatching {
                if (gif) {
                    startGifExport(s, GifSettings(out, vm.gifSize.toUInt(), vm.gifFps.toUInt()), listener)
                } else {
                    startExport(
                        s,
                        ExportSettings(res.toUInt(), vm.exportFps.toUInt(), kbps.toUInt(), vm.exportHevc, out),
                        listener,
                    )
                }
            }
        }
        started.onFailure {
            runCatching { File(out).delete() }
            ExportService.finish(appContext, null)
            stage = Stage.Failed(it.userMessage)
        }
    }

    val view = LocalView.current
    DisposableEffect(stage is Stage.Running) {
        view.keepScreenOn = stage is Stage.Running
        onDispose { view.keepScreenOn = false }
    }

    // Properly recycle temporary 1x1 scaled bitmap to avoid leaking native memory
    val tone = remember(cover) {
        cover?.let { c ->
            val one = Bitmap.createScaledBitmap(c, 1, 1, true)
            val px = one.getPixel(0, 0)
            if (one !== c && !one.isRecycled) one.recycle()
            Color(
                android.graphics.Color.red(px) / 255f * 0.28f,
                android.graphics.Color.green(px) / 255f * 0.28f,
                android.graphics.Color.blue(px) / 255f * 0.28f,
            )
        } ?: Palette.Panel
    }

    val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
    val etaSec = if (progress > 0.03f && progress < 1f) {
        ((elapsedSec / progress) * (1f - progress)).roundToInt().coerceAtLeast(0)
    } else null

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(tone, Palette.Black)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(enabled = false) {},
    ) {
        // Console top bar
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .border(0.75.dp, Palette.Divider, RoundedCornerShape(6.dp))
                    .clickable {
                        if (stage is Stage.Running) runCatching { cancelExport() }
                        onClose()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Glyph(if (stage is Stage.Done) LucideIcons.ChevronLeft else LucideIcons.X, Palette.Text, size = 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                when (stage) {
                    is Stage.Running -> "RENDERING"
                    is Stage.Done -> "RENDER COMPLETE"
                    is Stage.Failed -> "RENDER FAILED"
                },
                style = Type.Badge.copy(
                    color = when (stage) {
                        is Stage.Running -> Palette.Accent
                        is Stage.Done -> Palette.SignalGreen
                        is Stage.Failed -> Palette.Danger
                    },
                    fontSize = 11.sp,
                    letterSpacing = 0.9.sp,
                ),
                modifier = Modifier.weight(1f),
            )
            if (stage is Stage.Done) {
                Text(
                    "HOME",
                    style = Type.Badge.copy(color = Palette.Text, fontSize = 11.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Palette.Card)
                        .border(0.75.dp, Palette.Rim, RoundedCornerShape(5.dp))
                        .clickable(onClick = onHome)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            val b = cover
            val t = vm.timeline
            val aspect = if (t != null && t.height > 0u) t.width.toFloat() / t.height.toFloat() else 9f / 16f
            Box(
                Modifier
                    .height(276.dp)
                    .aspectRatio(aspect.coerceIn(0.42f, 2.1f))
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black)
                    .border(1.dp, Palette.Rim, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val st = stage
                if (st is Stage.Done && st.uri != null && !vm.exportGif && !vm.exportPhoto) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
                                    start()
                                }
                                setVideoURI(st.uri)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (b != null && !b.isRecycled) {
                    Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (stage is Stage.Running) {
                    Box(Modifier.fillMaxSize().background(Color(0x9907080A)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${(progress * 100).roundToInt()}%",
                                style = Type.Timecode.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(Palette.Accent),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            if (specSummary.isNotEmpty()) {
                Text(
                    specSummary,
                    style = Type.Timecode.copy(color = Palette.TextSecondary, fontSize = 11.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Palette.Card)
                        .border(0.75.dp, Palette.Divider, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.height(20.dp))

            when (val st = stage) {
                is Stage.Running -> {
                    // Console telemetry strip: elapsed / ETA + crisp progress rail
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("ELAPSED", style = Type.Badge.copy(color = Palette.TextTertiary, fontSize = 9.sp))
                            Text(formatSec(elapsedSec), style = Type.Timecode.copy(color = Palette.Text, fontSize = 14.sp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("ETA", style = Type.Badge.copy(color = Palette.TextTertiary, fontSize = 9.sp))
                            Text(etaSec?.let { formatSec(it.toLong()) } ?: "Calculating…", style = Type.Timecode.copy(color = Palette.Text, fontSize = 14.sp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Card)) {
                        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(5.dp).background(Palette.Accent))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Rendering offline on device — you can switch apps safely.",
                        style = Type.Small.copy(color = Palette.TextTertiary, textAlign = TextAlign.Center),
                    )
                    Spacer(Modifier.height(24.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Palette.Card)
                            .border(0.75.dp, Palette.Danger.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .clickable {
                                runCatching { cancelExport() }
                                onClose()
                            }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text("CANCEL RENDER", style = Type.Badge.copy(color = Palette.Danger, fontSize = 11.sp))
                    }
                }
                is Stage.Done -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(LucideIcons.CircleCheck, Palette.SignalGreen, size = 19.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (vm.exportGif || vm.exportPhoto) "Saved to Pictures/Motionx" else "Saved to Movies/Motionx",
                            style = Type.BodyStrong.copy(fontSize = 15.sp),
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ShareTarget(LucideIcons.Share2, "Share") { st.uri?.let { share(context, it) } }
                        ShareTarget(LucideIcons.ExternalLink, "Open") { st.uri?.let { open(context, it, vm.exportGif, vm.exportPhoto) } }
                    }
                }
                is Stage.Failed -> {
                    Text("Export failed", style = Type.Title.copy(color = Palette.Danger))
                    Spacer(Modifier.height(8.dp))
                    Text(st.message, style = Type.Small.copy(textAlign = TextAlign.Center, color = Palette.TextSecondary))
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Palette.Accent)
                            .clickable {
                                progress = 0f
                                stage = Stage.Running(0f)
                                attempt++
                            }
                            .padding(horizontal = 24.dp, vertical = 11.dp),
                    ) {
                        Text("RETRY RENDER", style = Type.Badge.copy(color = Palette.OnAccent, fontSize = 11.sp))
                    }
                }
            }
        }

        if (stage is Stage.Done) {
            Box(
                Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Palette.Card)
                    .border(0.75.dp, Palette.Rim, RoundedCornerShape(6.dp))
                    .clickable(onClick = onHome),
                contentAlignment = Alignment.Center,
            ) {
                Text("Back to Studio", style = Type.BodyStrong)
            }
        }
    }
}

private fun formatSec(total: Long): String {
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}

@Composable
private fun ShareTarget(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Palette.Card)
            .border(0.75.dp, Palette.Rim, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Glyph(icon, Palette.Text, size = 17.dp)
        Text(label, style = Type.BodyStrong.copy(fontSize = 13.5.sp))
    }
}

private fun open(context: Context, uri: Uri, gif: Boolean, photo: Boolean = false) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, if (photo) "image/jpeg" else if (gif) "image/gif" else "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** Saves a still as JPEG in Pictures/Motionx; removes pending row if writing fails. */
private fun publishPhoto(context: Context, picture: Bitmap): Uri? {
    val resolver = context.contentResolver
    val name = "Motionx_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".jpg"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Motionx")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = runCatching {
        resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
    }.getOrNull() ?: return null
    return try {
        val stream = resolver.openOutputStream(uri) ?: error("Unable to open image stream")
        stream.use { out ->
            check(picture.compress(Bitmap.CompressFormat.JPEG, 95, out)) { "JPEG compression failed" }
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    } catch (_: Throwable) {
        runCatching { resolver.delete(uri, null, null) }
        null
    }
}

/** Copies GIF into Pictures/Motionx; deletes temp cache and cleans pending row on failure. */
private fun publishGif(context: Context, file: File): Uri? {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Motionx")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = runCatching {
        resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
    }.getOrNull() ?: run {
        file.delete()
        return null
    }
    return try {
        val stream = resolver.openOutputStream(uri) ?: error("Unable to open GIF stream")
        stream.use { out -> file.inputStream().use { it.copyTo(out, 1 shl 16) } }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    } catch (_: Throwable) {
        runCatching { resolver.delete(uri, null, null) }
        null
    } finally {
        file.delete()
    }
}

/** Copies MP4 into Movies/Motionx; deletes temp cache and cleans pending row on failure. */
private fun publish(context: Context, file: File): Uri? {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Motionx")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = runCatching {
        resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
    }.getOrNull() ?: run {
        file.delete()
        return null
    }
    return try {
        val stream = resolver.openOutputStream(uri) ?: error("Unable to open video stream")
        stream.use { out -> file.inputStream().use { it.copyTo(out, 1 shl 16) } }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    } catch (_: Throwable) {
        runCatching { resolver.delete(uri, null, null) }
        null
    } finally {
        file.delete()
    }
}

private fun share(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = context.contentResolver.getType(uri) ?: "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}
