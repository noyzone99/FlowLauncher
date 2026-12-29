package dev.noyzone99.flowlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.search.Relevance
import java.text.Collator
import java.text.Normalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppInfo(
    val key: AppKey,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** Belongs to another profile, such as the work one. */
    val otherProfile: Boolean,
    val icon: AppIconArt,
    val category: Int = ApplicationInfo.CATEGORY_UNDEFINED,
) {
    private val searchText = label.normalizedForSearch()

    /** Section of the app list: a letter without accents, or # for anything else. */
    val section: Char = searchText.firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'

    fun matches(query: String): Boolean = query.isBlank() || query.normalizedForSearch().trim() in searchText

    /** [query] is already normalized. */
    internal fun relevance(query: String): Relevance? = Relevance.of(searchText, query)
}

/** Immutable snapshot: a new instance is published at every change, even when only an icon differs. */
class Catalog(val apps: List<AppInfo>) {
    private val byKey = apps.associateBy { it.key }
    operator fun get(key: AppKey): AppInfo? = byKey[key]
    operator fun contains(key: AppKey): Boolean = key in byKey

    /** Matching apps from the most relevant, alphabetical at equal relevance; all of them without a query. */
    fun search(query: String): List<AppInfo> {
        val text = query.normalizedForSearch().trim()
        if (text.isEmpty()) return apps
        return apps.mapNotNull { app -> app.relevance(text)?.let { app to it } }.sortedBy { it.second }.map { it.first }
    }
}

/** Launchable activities of every accessible profile, kept up to date with package changes. */
class AppCatalog(private val context: Context, scope: CoroutineScope, private val icons: IconRepository) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val refreshes = Channel<Unit>(Channel.CONFLATED)
    private val state = MutableStateFlow<Catalog?>(null)

    /** Null until the first enumeration ends. */
    val catalog: StateFlow<Catalog?> = state.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) = changed(*names)
        override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) = changed(*names)
        override fun onPackagesSuspended(names: Array<String>, user: UserHandle) = changed(*names)
        override fun onPackagesUnsuspended(names: Array<String>, user: UserHandle) = changed(*names)
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        scope.launch {
            refreshes.trySend(Unit)
            for (request in refreshes) state.value = withContext(Dispatchers.IO) { load() }
        }
    }

    /** Also needed when the language or the available profiles change. */
    fun refresh() {
        refreshes.trySend(Unit)
    }

    private fun changed(vararg packages: String) {
        packages.forEach(icons::invalidate)
        refresh()
    }

    private suspend fun load(): Catalog {
        val collator = Collator.getInstance(context.resources.configuration.locales[0])
        val activities = launcherApps.profiles.flatMap { user ->
            runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
        }.filter { it.applicationInfo.packageName != context.packageName }
        // Icons are decoded in parallel and published with the list, so no surface flickers.
        val apps = coroutineScope { activities.map { async { it.toAppInfo() } }.awaitAll() }
            .distinctBy { it.key }
            .sortedWith(compareBy<AppInfo> { it.section == '#' }.thenBy(collator) { it.label })
        return Catalog(apps)
    }

    private fun LauncherActivityInfo.toAppInfo(): AppInfo {
        val key = AppKey.of(componentName.packageName, componentName.className, userManager.getSerialNumberForUser(user))
        return AppInfo(
            key = key,
            label = label?.toString()?.trim().orEmpty().ifEmpty { componentName.packageName },
            component = componentName,
            user = user,
            otherProfile = user != Process.myUserHandle(),
            icon = icons.load(key, this),
            category = applicationInfo.category,
        )
    }
}

private val diacritics = Regex("\\p{Mn}+")

internal fun String.normalizedForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(diacritics, "").lowercase()
