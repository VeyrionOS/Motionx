package io.github.artcraftandroid.capcraft.ui.editor

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import io.github.artcraftandroid.capcraft.core.filmstrip
import io.github.artcraftandroid.capcraft.core.still
import io.github.artcraftandroid.capcraft.core.waveform
import io.github.artcraftandroid.capcraft.engine.Threads
import io.github.artcraftandroid.capcraft.engine.toBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The timeline's filmstrips, stills and waveforms, generated off the main thread and cached with
 * memory-aware bounds. [version] increments when new data arrives so the timeline redraws.
 */
object Thumbs {
    val version = mutableIntStateOf(0)
    private val scope = CoroutineScope(SupervisorJob() + Threads.thumbnails)
    private const val DEFAULT_STRIP_BYTES = 48 * 1024 * 1024

    @Volatile
    private var maxStripBytes = DEFAULT_STRIP_BYTES

    private val strips = object : LruCache<String, Bitmap>(DEFAULT_STRIP_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }
    private val waves = LruCache<String, FloatArray>(256)
    private val pending = ConcurrentHashMap.newKeySet<String>()

    /** Tunes the in-memory strip cache based on the device's heap budget (MB). */
    fun configureForMemoryClass(memoryClassMb: Int) {
        val targetMb = (memoryClassMb / 6).coerceIn(16, 64)
        maxStripBytes = targetMb * 1024 * 1024
        strips.resize(maxStripBytes)
    }

    /** Releases cached bitmaps/waveforms in response to system memory pressure. */
    fun trim(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                strips.evictAll()
                waves.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                strips.trimToSize(maxStripBytes / 3)
                waves.trimToSize(64)
            }
        }
    }

    /** Clears all cached thumbnails and waveforms immediately. */
    fun clear() {
        strips.evictAll()
        waves.evictAll()
        version.intValue++
    }

    /** A strip of [count] frames of [path] between two source times, [height] pixels tall. */
    fun strip(path: String, fromUs: Long, toUs: Long, count: Int, height: Int): Bitmap? {
        if (path.isBlank() || count <= 0 || height <= 0) return null
        val safeFrom = fromUs.coerceAtLeast(0L)
        val safeTo = toUs.coerceAtLeast(safeFrom)
        val key = "s|$path|$safeFrom|$safeTo|$count|$height"
        strips.get(key)?.let { if (!it.isRecycled) return it else strips.remove(key) }
        if (pending.add(key)) {
            scope.launch {
                try {
                    runCatching {
                        filmstrip(path, safeFrom, safeTo, count.toUInt(), height.toUInt()).toBitmap()
                    }.getOrNull()?.let { strips.put(key, it) }
                } finally {
                    pending.remove(key)
                    version.intValue++
                }
            }
        }
        return null
    }

    /** A still (a photo, or a frame of a video at [atUs]) [width] pixels across. */
    fun still(path: String, atUs: Long, width: Int): Bitmap? {
        if (path.isBlank() || width <= 0) return null
        val safeAt = atUs.coerceAtLeast(0L)
        val key = "p|$path|$safeAt|$width"
        strips.get(key)?.let { if (!it.isRecycled) return it else strips.remove(key) }
        if (pending.add(key)) {
            scope.launch {
                try {
                    runCatching {
                        still(path, safeAt, width.toUInt()).toBitmap()
                    }.getOrNull()?.let { strips.put(key, it) }
                } finally {
                    pending.remove(key)
                    version.intValue++
                }
            }
        }
        return null
    }

    /** [buckets] peaks of [path] between two source times, 0..1. */
    fun wave(path: String, project: String, fromUs: Long, toUs: Long, buckets: Int): FloatArray? {
        if (path.isBlank() || buckets <= 0) return null
        val safeFrom = fromUs.coerceAtLeast(0L)
        val safeTo = toUs.coerceAtLeast(safeFrom)
        val key = "w|$path|$safeFrom|$safeTo|$buckets"
        waves.get(key)?.let { return it }
        if (pending.add(key)) {
            scope.launch {
                try {
                    runCatching {
                        waveform(path, project, safeFrom, safeTo, buckets.toUInt()).toFloatArray()
                    }.getOrNull()?.let { waves.put(key, it) }
                } finally {
                    pending.remove(key)
                    version.intValue++
                }
            }
        }
        return null
    }
}
