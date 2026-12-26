package dev.noyzone99.flowlauncher

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import dev.noyzone99.flowlauncher.data.AppCatalog
import dev.noyzone99.flowlauncher.data.ConfigStore
import dev.noyzone99.flowlauncher.data.IconRepository
import dev.noyzone99.flowlauncher.data.SuggestedContent
import dev.noyzone99.flowlauncher.data.TreeRepository
import dev.noyzone99.flowlauncher.domain.model.HomeConfiguration
import dev.noyzone99.flowlauncher.domain.model.LauncherPreferences
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.platform.AppLauncher
import dev.noyzone99.flowlauncher.platform.NotificationAccess
import dev.noyzone99.flowlauncher.platform.NowPlayingMonitor
import dev.noyzone99.flowlauncher.platform.WidgetHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FlowLauncherApp : Application() {
    lateinit var services: LauncherServices
        private set

    override fun onCreate() {
        super.onCreate()
        services = LauncherServices(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Labels and ordering depend on the language.
        services.catalog.refresh()
    }
}

/** Process-wide dependencies shared by the Home and the settings. */
class LauncherServices(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val store = ConfigStore(context, scope)
    val catalog = AppCatalog(context, scope, IconRepository(context))
    val launcher = AppLauncher(context, catalog, store)
    val trees = TreeRepository(context, store, catalog)
    val widgets = WidgetHost(context)
    val notifications = NotificationAccess(context)
    val nowPlaying = NowPlayingMonitor(context, scope, notifications)

    init {
        scope.launch {
            val (config, apps) = combine(
                store.config.filterNotNull(),
                catalog.catalog.filterNotNull(),
                ::Pair,
            ).first()
            if (!config.seeded) {
                val suggested = SuggestedContent(context, apps)
                store.update {
                    it.copy(seeded = true, home = HomeConfiguration(suggested.favorites()), flow = suggested.flow())
                }
            }
            widgets.deleteOrphans(config.widgets)
        }
    }

    /** Brings only the selected parts back to their initial state. */
    fun reset(scopes: Set<ResetScope>) {
        val suggested = catalog.catalog.value?.let { SuggestedContent(context, it) } ?: return
        store.update { config ->
            scopes.fold(config) { current, scope ->
                when (scope) {
                    ResetScope.Home -> current.copy(home = HomeConfiguration(suggested.favorites()))
                    ResetScope.Flow -> current.copy(flow = suggested.flow())
                    ResetScope.Widgets -> current.copy(widgets = WidgetGrid.default, clock = ClockStyle(), player = PlayerStyle())
                    ResetScope.Gestures -> current.copy(gestureProfile = null, arcs = null)
                    ResetScope.Preferences -> current.copy(
                        preferences = LauncherPreferences(hand = current.preferences.hand, setupCompleted = true),
                    )
                    ResetScope.Recents -> current.copy(recents = emptyList())
                }
            }
        }
        if (ResetScope.Recents in scopes) nowPlaying.forget()
        if (ResetScope.Widgets in scopes) widgets.deleteOrphans(WidgetGrid.default)
    }
}

enum class ResetScope { Home, Flow, Widgets, Gestures, Preferences, Recents }

val Context.services: LauncherServices get() = (applicationContext as FlowLauncherApp).services
