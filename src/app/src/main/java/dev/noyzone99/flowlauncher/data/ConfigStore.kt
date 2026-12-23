package dev.noyzone99.flowlauncher.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

/**
 * Local configuration. Memory holds the truth, so an edit is visible in the same frame it is
 * confirmed; every version is then written atomically to disk.
 */
class ConfigStore(context: Context, private val scope: CoroutineScope) {
    private val store = DataStoreFactory.create(
        serializer = ConfigSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
            Log.w(TAG, "Unreadable configuration, starting from defaults", it)
            LauncherConfig()
        },
        produceFile = { context.dataStoreFile("launcher.json") },
    )
    private val state = MutableStateFlow<LauncherConfig?>(null)

    /** Null until the stored configuration has been read. */
    val config: StateFlow<LauncherConfig?> = state.asStateFlow()

    init {
        scope.launch {
            val stored = store.data.catch { if (it is IOException) emit(LauncherConfig()) else throw it }.first()
            state.value = stored.sanitized()
            state.filterNotNull().collect { latest ->
                try {
                    store.updateData { latest }
                } catch (error: IOException) {
                    Log.e(TAG, "Configuration not saved", error)
                }
            }
        }
    }

    /** Ignored while the stored configuration is still loading. */
    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        state.update { current -> current?.let(transform) }
    }

    private companion object {
        const val TAG = "ConfigStore"
    }
}

@OptIn(ExperimentalSerializationApi::class)
private object ConfigSerializer : Serializer<LauncherConfig> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    override val defaultValue = LauncherConfig()

    override suspend fun readFrom(input: InputStream): LauncherConfig = try {
        json.decodeFromStream(input)
    } catch (error: SerializationException) {
        throw CorruptionException("Invalid launcher configuration", error)
    }

    override suspend fun writeTo(t: LauncherConfig, output: OutputStream) = json.encodeToStream(t, output)
}
