package io.github.artcraftandroid.capcraft.engine

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import io.github.artcraftandroid.capcraft.core.mediaFolder
import java.io.File
import java.io.FileOutputStream

/** Picked files copied into a project, so the project keeps working whatever happens to the originals. */
object Media {
    /** Copies [uri] into the project's media folder and returns the copy. */
    fun importUri(context: Context, projectPath: String, uri: Uri): File {
        val resolver = context.contentResolver
        val dir = File(mediaFolder(projectPath))
        val name = safeName(displayName(resolver, uri))
        val out = uniqueFile(dir, name)
        resolver.openInputStream(uri)?.use { input -> FileOutputStream(out).use { input.copyTo(it, 1 shl 16) } }
            ?: throw IllegalStateException("Could not read the file.")
        // kept so the picker can mark what is in this project already
        runCatching { File(projectPath, IMPORTED).appendText(uri.toString() + "\n") }
        return out
    }

    /** The file in a project's folder listing the phone's media brought into it, a URI a line. */
    const val IMPORTED = "imported.txt"

    /** The media brought into the project at [projectPath], by URI. */
    fun imported(projectPath: String): Set<String> =
        runCatching { File(projectPath, IMPORTED).readLines().filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    /** Saves a project's cover picture (a JPEG beside its document). */
    fun saveCover(projectPath: String, bitmap: Bitmap) {
        runCatching {
            val file = File(projectPath, "cover.jpg")
            val tmp = File(projectPath, "cover.jpg.tmp")
            FileOutputStream(tmp).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            tmp.renameTo(file)
        }
    }

    fun displayName(resolver: ContentResolver, uri: Uri): String {
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "media"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "media"
    }

    fun safeName(name: String): String {
        val cleaned = name
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .trim()
            .trimStart('.')
            .replace("..", "_")
            .trim()
        return cleaned.ifBlank { "media" }.take(80)
    }

    fun uniqueFile(dir: File, name: String): File {
        dir.mkdirs()
        val base = dir.canonicalFile
        val safe = safeName(name)
        var f = File(base, safe)
        var i = 1
        val stem = safe.substringBeforeLast('.')
        val ext = safe.substringAfterLast('.', "")
        while (f.exists()) {
            f = File(base, if (ext.isEmpty()) "$stem ($i)" else "$stem ($i).$ext")
            i++
        }
        check(f.canonicalFile.parentFile == base) { "Invalid destination path." }
        return f
    }
}
