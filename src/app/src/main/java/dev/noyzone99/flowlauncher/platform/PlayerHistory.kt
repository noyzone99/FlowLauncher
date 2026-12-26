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

/** Answer of an app to the question whether it can start again without being opened. */
@Serializable
enum class Resumption {
    Unknown,

    /** It answers only to the system: it is worth a try. */
    Refused,
    Yes,

    /** It loads the last track when somebody connects, and then it is ready to play it. */
    Loads,
    No,
}

/** Last track of an app, to show it again when the app is not running. */
@Serializable
data class PlayedTrack(val packageName: String, val title: String, val artist: String, val resumption: Resumption = Resumption.Unknown)

/** The last players that were heard, most recent first. It stays on the device, outside the backups. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerHistory(context: Context, private val scope: CoroutineScope) {
    private val folder = File(context.noBackupFilesDir, "players")
    private val list = File(folder, "tracks.json")
    // One at a time, so that the files are written in the order of the changes.
    private val disk = Dispatchers.IO.limitedParallelism(1)
    private val covers = mutableMapOf<String, Bitmap>()
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val answers = mutableMapOf<String, Resumption>()
    private var loaded = false

    var tracks = emptyList<PlayedTrack>()
        private set

    fun cover(packageName: String): Bitmap? = covers[packageName]

    fun resumption(packageName: String): Resumption =
        answers[packageName] ?: tracks.firstOrNull { it.packageName == packageName }?.resumption ?: Resumption.Unknown

    suspend fun load() {
        if (loaded) return
        val (stored, images) = withContext(disk) {
            val read = try {
                if (list.exists()) json.decodeFromString<List<PlayedTrack>>(list.readText()) else emptyList()
            } catch (error: IOException) {
                emptyList<PlayedTrack>().also { Log.w(TAG, "Players not read", error) }
            } catch (error: SerializationException) {
                emptyList<PlayedTrack>().also { Log.w(TAG, "Players not read", error) }
            }
            read to read.mapNotNull { track -> BitmapFactory.decodeFile(file(track.packageName).path)?.let { track.packageName to it } }
        }
        if (loaded) return
        loaded = true
        tracks = stored
        covers += images
    }

    /** The one that is being heard goes [first], the others keep their place. */
    fun record(packageName: String, title: String, artist: String, cover: Bitmap?, first: Boolean) {
        if (!loaded) return
        val index = tracks.indexOfFirst { it.packageName == packageName }
        val track = PlayedTrack(packageName, title, artist, resumption(packageName))
        val sameCover = covers[packageName] === cover
        if (tracks.getOrNull(index) == track && (index == 0 || !first) && (sameCover || cover == null)) return
        // The cover often arrives after the title: until then the old one would be wrong.
        if (cover != null) covers[track.packageName] = cover else covers.remove(track.packageName)
        val others = tracks.filter { it.packageName != packageName }
        val updated = when {
            first -> listOf(track) + others
            index < 0 -> others + track
            else -> tracks.toMutableList().apply { set(index, track) }
        }.take(LIMIT)
        val dropped = tracks.map { it.packageName } - updated.map { it.packageName }.toSet()
        dropped.forEach(covers::remove)
        tracks = updated
        write {
            save(updated)
            dropped.forEach { file(it).delete() }
            if (cover == null) file(track.packageName).delete() else if (!sameCover) save(cover, file(track.packageName))
        }
    }

    /** The answer can come before the first track. */
    fun mark(packageName: String, resumption: Resumption) {
        answers[packageName] = resumption
        val updated = tracks.map { if (it.packageName == packageName) it.copy(resumption = resumption) else it }
        if (updated == tracks) return
        tracks = updated
        write { save(updated) }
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

    private fun save(updated: List<PlayedTrack>) = list.writeText(json.encodeToString(updated))

    private fun save(cover: Bitmap, target: File) {
        val factor = SIZE.toFloat() / maxOf(cover.width, cover.height)
        val software = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
        val small = if (factor < 1f) software.scale((cover.width * factor).toInt().coerceAtLeast(1), (cover.height * factor).toInt().coerceAtLeast(1)) else software
        target.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun file(packageName: String) = File(folder, "$packageName.jpg")

    private companion object {
        const val TAG = "PlayerHistory"
        const val LIMIT = 8
        const val SIZE = 480
    }
}
