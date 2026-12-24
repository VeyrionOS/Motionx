package io.github.artcraftandroid.capcraft.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.capcraft.core.exportSize
import io.github.artcraftandroid.capcraft.core.suggestedBitrateKbps
import io.github.artcraftandroid.capcraft.ui.Glyph
import io.github.artcraftandroid.capcraft.ui.LucideIcons
import io.github.artcraftandroid.capcraft.ui.Palette
import io.github.artcraftandroid.capcraft.ui.Type
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val RESOLUTIONS = listOf(480, 720, 1080, 1440, 2160)
private val RESOLUTION_LABELS = listOf("480p", "720p", "1080p", "2K", "4K")
private val FRAME_RATES = listOf(24, 25, 30, 50, 60)
private val MBPS = listOf(5, 10, 20, 50, 100)
private val GIF_SIZES = listOf(240, 320, 480)
private val GIF_RATES = listOf(8, 10, 15)

fun exportResolutionOf(vm: EditorViewModel): Int {
    val t = vm.timeline
    val short = t?.let { min(it.width.toInt(), it.height.toInt()) } ?: 1080
    return vm.exportResolution ?: RESOLUTIONS.lastOrNull { it <= max(short, 480) } ?: 1080
}

/** HEVC-aware suggested bitrate (kbps), matching Rust export tuning (`0.72x` for H.265). */
fun suggestedExportKbps(width: Int, height: Int, fps: Int, hevc: Boolean): Int {
    val base = suggestedBitrateKbps(width.toUInt(), height.toUInt(), fps.toUInt()).toInt()
    return if (hevc) (base * 0.72).roundToInt().coerceAtLeast(500) else base
}

fun exportKbps(vm: EditorViewModel, width: Int, height: Int): Int =
    vm.exportMbps?.let { it * 1000 } ?: suggestedExportKbps(width, height, vm.exportFps, vm.exportHevc)

/**
 * Motionx Render Configuration Console: slides cleanly down from the top over the dimmed editor.
 * Includes real resolution + pixel dimensions, FPS, H.264/HEVC codec toggle, quality presets,
 * continuous log-scale bitrate control, and estimated output size.
 */
@Composable
fun ExportSheet(vm: EditorViewModel, onExport: () -> Unit) {
    val t = vm.timeline ?: return
    BackHandler { vm.exportSheet = false }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.exportSheet = false },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Panel)
                .border(0.75.dp, Palette.Rim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .statusBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Palette.Accent))
            // Header with format tabs + render CTA
            Row(
                Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Palette.Card)
                        .border(0.75.dp, Palette.Divider, RoundedCornerShape(5.dp))
                        .clickable { vm.exportSheet = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(LucideIcons.X, Palette.DockText, size = 16.dp, description = "Close export settings")
                }
                val mode = if (vm.exportPhoto) 2 else if (vm.exportGif) 1 else 0
                val labels = if (vm.photoTab) listOf("VIDEO", "GIF", "PHOTO") else listOf("VIDEO", "GIF")
                Row(
                    Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Palette.Black)
                        .border(0.75.dp, Palette.Divider, RoundedCornerShape(5.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    labels.forEachIndexed { idx, label ->
                        val active = idx == mode
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) Palette.Card else Color.Transparent)
                                .clickable {
                                    vm.exportGif = idx == 1
                                    vm.exportPhoto = idx == 2
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = Type.Badge.copy(color = if (active) Palette.Text else Palette.TextTertiary, fontSize = 10.sp),
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Palette.Accent)
                        .clickable {
                            vm.exportSheet = false
                            onExport()
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("RENDER", style = Type.Badge.copy(color = Palette.OnAccent, fontSize = 10.5.sp, letterSpacing = 0.6.sp))
                }
            }
            Box(Modifier.fillMaxWidth().height(0.75.dp).background(Palette.Divider))

            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vm.exportGif) {
                    val size = GIF_SIZES.indexOf(vm.gifSize).coerceAtLeast(0)
                    SettingSlider("Resolution", "${vm.gifSize}p loop", GIF_SIZES.map { "${it}p" }, size.toFloat()) {
                        vm.gifSize = GIF_SIZES[it.roundToInt().coerceIn(0, GIF_SIZES.size - 1)]
                    }
                    val rate = GIF_RATES.indexOf(vm.gifFps).coerceAtLeast(0)
                    SettingSlider("Frame rate", "${vm.gifFps} fps", GIF_RATES.map { "$it" }, rate.toFloat()) {
                        vm.gifFps = GIF_RATES[it.roundToInt().coerceIn(0, GIF_RATES.size - 1)]
                    }
                    SummaryStrip("OUTPUT", "Animated GIF · ${vm.gifSize}p · ${vm.gifFps} FPS · No audio")
                    return@Column
                }

                val res = exportResolutionOf(vm)
                val r = RESOLUTIONS.indexOf(res).coerceAtLeast(0)
                val dims = exportSize(t.width, t.height, res.toUInt())
                SettingSlider("Resolution", "${dims[0]}×${dims[1]}", RESOLUTION_LABELS, r.toFloat()) {
                    vm.exportResolution = RESOLUTIONS[it.roundToInt().coerceIn(0, RESOLUTIONS.size - 1)]
                }

                if (vm.exportPhoto) {
                    SummaryStrip("OUTPUT", "JPEG still · ${dims[0]}×${dims[1]} · Current playhead frame")
                    return@Column
                }

                val f = FRAME_RATES.indexOf(vm.exportFps).coerceAtLeast(2)
                SettingSlider("Frame rate", if (vm.exportFps >= 50) "High motion" else "Standard", FRAME_RATES.map { "$it" }, f.toFloat()) {
                    vm.exportFps = FRAME_RATES[it.roundToInt().coerceIn(0, FRAME_RATES.size - 1)]
                }

                // Codec toggle: H.264 vs H.265 (HEVC)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Codec", style = Type.Body.copy(color = Palette.DockText, fontSize = 13.5.sp), modifier = Modifier.weight(1f))
                    listOf(false to "H.264 (Compat)", true to "H.265 (HEVC)").forEach { (isHevc, label) ->
                        val active = vm.exportHevc == isHevc
                        Box(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Palette.AccentSoft else Palette.Card)
                                .border(0.75.dp, if (active) Palette.Accent else Palette.Divider, RoundedCornerShape(4.dp))
                                .clickable { vm.exportHevc = isHevc }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = Type.Badge.copy(color = if (active) Palette.Accent else Palette.TextSecondary, fontSize = 10.sp))
                        }
                    }
                }

                val suggestedKbps = suggestedExportKbps(dims[0].toInt(), dims[1].toInt(), vm.exportFps, vm.exportHevc)
                val suggested = (suggestedKbps / 1000.0).roundToInt().coerceAtLeast(1)
                val mbps = vm.exportMbps ?: suggested

                // Quality presets
                val presets = listOf(
                    "Balanced" to (suggested * 0.8).roundToInt().coerceAtLeast(2),
                    "High" to suggested,
                    "Master" to (suggested * 1.6).roundToInt().coerceIn(5, 100),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (name, targetMbps) ->
                        val active = abs(mbps - targetMbps) <= max(1, targetMbps / 12)
                        Box(
                            Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Palette.Card else Color.Transparent)
                                .border(0.75.dp, if (active) Palette.Rim else Palette.Divider, RoundedCornerShape(4.dp))
                                .clickable {
                                    vm.exportMbps = if (name == "High") null else targetMbps
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                name.uppercase(),
                                style = Type.Badge.copy(color = if (active) Palette.Text else Palette.TextTertiary, fontSize = 9.5.sp),
                            )
                        }
                    }
                }

                SettingSlider(
                    "Bitrate (Mbps)",
                    if (vm.exportMbps == null) "Auto $suggested Mbps" else "$mbps Mbps",
                    MBPS.map { "$it" },
                    mbpsToPosition(mbps),
                    continuous = true,
                ) {
                    val chosen = positionToMbps(it)
                    vm.exportMbps = if (abs(chosen - suggested) <= max(1, suggested / 10)) null else chosen
                }

                val kbps = exportKbps(vm, dims[0].toInt(), dims[1].toInt())
                val mb = (kbps + 128) / 8.0 / 1000.0 * (t.durationUs / 1e6)
                val sizeLabel = if (mb < 10) "%.1f MB".format(mb) else "${mb.roundToInt()} MB"
                SummaryStrip(
                    "ESTIMATED SIZE",
                    "$sizeLabel · ${dims[0]}×${dims[1]} · ${vm.exportFps} FPS · ${if (vm.exportHevc) "HEVC" else "H.264"}",
                )
            }
        }
    }
}

@Composable
private fun SummaryStrip(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(Palette.Black)
            .border(0.75.dp, Palette.Divider, RoundedCornerShape(5.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Type.Badge.copy(color = Palette.TextTertiary, fontSize = 9.sp))
        Spacer(Modifier.weight(1f))
        Text(value, style = Type.Timecode.copy(color = Palette.Text, fontSize = 11.sp))
    }
}

private fun mbpsToPosition(mbps: Int): Float {
    val v = mbps.coerceIn(MBPS.first(), MBPS.last()).toDouble()
    val i = MBPS.indexOfLast { it <= v }.coerceIn(0, MBPS.size - 2)
    val a = MBPS[i].toDouble()
    val b = MBPS[i + 1].toDouble()
    return (i + (ln(v) - ln(a)) / (ln(b) - ln(a))).toFloat()
}

private fun positionToMbps(position: Float): Int {
    val p = position.coerceIn(0f, (MBPS.size - 1).toFloat())
    val i = p.toInt().coerceIn(0, MBPS.size - 2)
    val f = p - i
    return exp(ln(MBPS[i].toDouble()) + f * (ln(MBPS[i + 1].toDouble()) - ln(MBPS[i].toDouble()))).roundToInt()
}

@Composable
private fun SettingSlider(
    title: String,
    hint: String,
    labels: List<String>,
    position: Float,
    continuous: Boolean = false,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Type.Body.copy(fontSize = 13.5.sp, color = Palette.DockText), modifier = Modifier.weight(1f))
            Text(hint, style = Type.Timecode.copy(fontSize = 11.sp, color = Palette.Accent))
        }
        Spacer(Modifier.height(6.dp))
        val last = (labels.size - 1).toFloat()
        BoxWithConstraints(Modifier.fillMaxWidth().height(24.dp)) {
            val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            fun at(x: Float): Float {
                val p = (x / widthPx * last).coerceIn(0f, last)
                return if (continuous) p else p.roundToInt().toFloat()
            }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(labels, continuous) { detectTapGestures { onChange(at(it.x)) } }
                    .pointerInput(labels, continuous) { detectDragGestures { change, _ -> onChange(at(change.position.x)) } },
            ) {
                val y = size.height / 2
                val x = size.width * (position / last)
                drawLine(Palette.Rim, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
                for (i in 1 until labels.size - 1) {
                    val tx = size.width * i / last
                    drawLine(if (tx <= x) Palette.Accent else Palette.Rim, Offset(tx, y - 4.dp.toPx()), Offset(tx, y + 4.dp.toPx()), 1.5.dp.toPx())
                }
                drawLine(Palette.Accent, Offset(0f, y), Offset(x, y), 2.dp.toPx(), StrokeCap.Round)
                val cx = x.coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
                drawCircle(Palette.Panel, 8.dp.toPx(), Offset(cx, y))
                drawCircle(Palette.Accent, 7.dp.toPx(), Offset(cx, y))
                drawCircle(Color.White, 2.5.dp.toPx(), Offset(cx, y))
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Text(
                    l,
                    style = Type.Timecode.copy(fontSize = 10.sp, color = Palette.TextTertiary),
                    textAlign = when (i) {
                        0 -> TextAlign.Start
                        labels.size - 1 -> TextAlign.End
                        else -> TextAlign.Center
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
