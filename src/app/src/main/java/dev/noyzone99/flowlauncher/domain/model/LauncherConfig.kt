package dev.noyzone99.flowlauncher.domain.model

import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.WidgetPlacement
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val CONFIG_SCHEMA_VERSION = 1

@Serializable
enum class Hand { Left, Right }

@Serializable
enum class ThemeMode { System, Light, Dark }

/** Color source. [Dynamic] follows the wallpaper, the others are fixed seeds. */
@Serializable
enum class Accent { Dynamic, Sage, Ocean, Lagoon, Lavender, Orchid, Coral, Amber, Graphite }

/** How the folders of the Home open: a panel with a grid, or a wedge in the corner of the hand. */
@Serializable
enum class FolderView {
    Panel,

    // Name of the first version, still in the stored configurations.
    @SerialName("Fan")
    Wedge,
}

/** Choice of the first version, replaced by an opacity. */
@Serializable
enum class Backdrop { Solid, Translucent }

/** Below this the texts over the wallpaper could not be read any more. */
val BACKDROP_OPACITIES = 0.2f..1f

@Serializable
data class HomeConfiguration(
    val favorites: List<LauncherNode> = emptyList(),
    /** Folders removed from the Home that can still be added back. */
    val parkedFolders: List<Folder> = emptyList(),
)

@Serializable
data class LauncherPreferences(
    val hand: Hand = Hand.Right,
    val themeMode: ThemeMode = ThemeMode.System,
    val accent: Accent = Accent.Dynamic,
    val themedIcons: Boolean = false,
    val folderView: FolderView = FolderView.Panel,
    /** Only read, to be translated into [backdropOpacity]. */
    val backdrop: Backdrop? = null,
    /** How much the color of the theme covers the wallpaper behind the Flow and the app list. */
    val backdropOpacity: Float = 1f,
    val alphabetIndex: Boolean = true,
    val keyboardOnSwipe: Boolean = false,
    /** A swipe down on the Home opens the notifications. */
    val swipeDownShade: Boolean = true,
    val haptics: Boolean = true,
    /** Experimental: more elements on every level of the Flow, edited in place like the favorites. */
    val wideFlow: Boolean = false,
    val setupCompleted: Boolean = false,
) {
    fun sanitized() = copy(
        backdrop = null,
        backdropOpacity = if (backdrop == Backdrop.Translucent) 0.72f else backdropOpacity.coerceIn(BACKDROP_OPACITIES),
    )
}

@Serializable
data class LauncherConfig(
    val schemaVersion: Int = CONFIG_SCHEMA_VERSION,
    /** True once the suggested contents have been generated from the installed apps. */
    val seeded: Boolean = false,
    val home: HomeConfiguration = HomeConfiguration(),
    val flow: List<LauncherNode> = emptyList(),
    val widgets: List<WidgetPlacement> = WidgetGrid.default,
    /** Styles survive the removal of their widget. */
    val clock: ClockStyle = ClockStyle(),
    val player: PlayerStyle = PlayerStyle(),
    val recents: List<AppKey> = emptyList(),
    /** Null until the wizard is completed: a device-sized default is used instead. */
    val gestureProfile: GestureProfile? = null,
    /** Null until they are calibrated. */
    val arcs: HomeArcs? = null,
    val preferences: LauncherPreferences = LauncherPreferences(),
) {
    /** Restores every invariant after reading a configuration from disk. */
    fun sanitized(): LauncherConfig = copy(
        schemaVersion = CONFIG_SCHEMA_VERSION,
        home = home.copy(
            favorites = NodeTree.sanitize(home.favorites, TreeLimits.Home),
            parkedFolders = NodeTree.sanitize(
                home.parkedFolders,
                TreeLimits.Home.copy(root = Int.MAX_VALUE),
            ).filterIsInstance<Folder>().filter { parked -> home.favorites.none { it.key == parked.key } },
        ),
        // Always the widest: turning the experiment off must not lose anything.
        flow = NodeTree.sanitize(flow, TreeLimits.WideFlow),
        widgets = WidgetGrid.sanitize(widgets),
        clock = clock.sanitized(),
        recents = recents.distinct().take(MAX_RECENTS),
        gestureProfile = gestureProfile?.takeIf { it.isValid },
        arcs = arcs?.takeIf { it.isValid },
        preferences = preferences.sanitized(),
    )

    fun withRecent(app: AppKey): LauncherConfig =
        copy(recents = (listOf(app) + (recents - app)).take(MAX_RECENTS))
}
