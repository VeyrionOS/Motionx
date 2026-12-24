package io.github.artcraftandroid.capcraft

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.system.Os
import io.github.artcraftandroid.capcraft.core.init
import io.github.artcraftandroid.capcraft.core.trimMemory
import io.github.artcraftandroid.capcraft.ui.editor.Thumbs
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class CapCraftApplication : Application() {
    /** App-lifetime IO scope so project saves triggered on ON_STOP/onCleared are never cancelled mid-write. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The engine, started once per process on a background thread. */
    val engine: Deferred<Result<Unit>> by lazy {
        appScope.async {
            runCatching {
                val am = getSystemService(ActivityManager::class.java)
                Thumbs.configureForMemoryClass(am?.memoryClass ?: 192)
                // Rust's temporary folder and home on Android are not the app's own: point them at
                // it before the library first reads them.
                Os.setenv("TMPDIR", cacheDir.absolutePath, true)
                Os.setenv("HOME", filesDir.absolutePath, true)
                File(cacheDir, "exports").mkdirs()
                init(filesDir.absolutePath, cacheDir.absolutePath)
                NativeContext.start(this@CapCraftApplication)
                engineLoaded = true
            }
        }
    }

    @Volatile
    private var engineLoaded = false

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Thumbs.trim(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && engineLoaded) {
            appScope.launch { runCatching { trimMemory() } }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        Thumbs.clear()
        if (engineLoaded) {
            appScope.launch { runCatching { trimMemory() } }
        }
    }
}
