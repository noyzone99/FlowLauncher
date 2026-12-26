package dev.noyzone99.flowlauncher.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Last track of an app, to show it again when the app is not running. */
@Serializable
data class PlayedTrack(val packageName: String, val title: String, val artist: String)

/** The last players, most recent first. It stays on the device, outside the backups. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerHistory(context: Context, private val scope: CoroutineScope) {
    private val folder = File(context.noBackupFilesDir, "players")
    private val index = File(folder, "tracks.json")
    // One at a time, so that the files are written in the order of the changes.
    private val disk = Dispatchers.IO.limitedParallelism(1)
    private val covers = mutableMapOf<String, Bitmap>()
    private var loaded = false

    var tracks = emptyList<PlayedTrack>()
        private set

    fun cover(packageName: String): Bitmap? = covers[packageName]

    suspend fun load() {
        if (loaded) return
        val (stored, images) = withContext(disk) {
            val list = try {
                if (index.exists()) Json.decodeFromString<List<PlayedTrack>>(index.readText()) else emptyList()
            } catch (error: IOException) {
                emptyList<PlayedTrack>().also { Log.w(TAG, "Players not read", error) }
            } catch (error: SerializationException) {
                emptyList<PlayedTrack>().also { Log.w(TAG, "Players not read", error) }
            }
            list to list.mapNotNull { track -> BitmapFactory.decodeFile(file(track.packageName).path)?.let { track.packageName to it } }
        }
        if (loaded) return
        loaded = true
        tracks = stored
        covers += images
    }

    fun record(track: PlayedTrack, cover: Bitmap?) {
        if (!loaded) return
        val known = tracks.firstOrNull() == track
        val sameCover = covers[track.packageName] === cover
        if (known && (sameCover || cover == null)) return
        // The cover often arrives after the title: until then the old one would be wrong.
        if (cover != null) covers[track.packageName] = cover else covers.remove(track.packageName)
        val updated = (listOf(track) + tracks.filter { it.packageName != track.packageName }).take(LIMIT)
        val dropped = tracks.map { it.packageName } - updated.map { it.packageName }.toSet()
        dropped.forEach(covers::remove)
        tracks = updated
        write {
            index.writeText(Json.encodeToString(updated))
            dropped.forEach { file(it).delete() }
            if (cover == null) file(track.packageName).delete() else if (!sameCover) save(cover, file(track.packageName))
        }
    }

    fun clear() {
        tracks = emptyList()
        covers.clear()
        write { folder.deleteRecursively() }
    }

    private fun write(action: () -> Unit) {
        scope.launch(disk) {
            try {
                folder.mkdirs()
                action()
            } catch (error: IOException) {
                Log.w(TAG, "Players not saved", error)
            }
        }
    }

    private fun save(cover: Bitmap, target: File) {
        val factor = SIZE.toFloat() / maxOf(cover.width, cover.height)
        val software = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
        val small = if (factor < 1f) software.scale((cover.width * factor).toInt().coerceAtLeast(1), (cover.height * factor).toInt().coerceAtLeast(1)) else software
        target.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun file(packageName: String) = File(folder, "$packageName.jpg")

    private companion object {
        const val TAG = "PlayerHistory"
        const val LIMIT = 5
        const val SIZE = 480
    }
}
