package dev.noyzone99.flowlauncher.domain.widget

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** Widgets drawn by the launcher itself. Each one can be placed once. */
enum class BuiltInWidget(val initial: WidgetPlacement) {
    Clock(WidgetGrid.clock),
    Player(WidgetGrid.player),
}

val WidgetPlacement.builtIn: BuiltInWidget?
    get() = if (appWidgetId != null) null else BuiltInWidget.entries.firstOrNull { it.initial.id == id }

/** [weights] are the ones that really look different: the typeface chosen on the phone has only two. */
@Serializable
enum class ClockFont(val weights: List<Int>) {
    Flex(ClockStyle.WEIGHTS),
    System(listOf(400, 700)),
    Geometric(ClockStyle.WEIGHTS),
    Grotesque(ClockStyle.WEIGHTS),
    Condensed(listOf(300, 400, 600, 700)),
    Serif(listOf(400, 600, 700)),
    Slab(ClockStyle.WEIGHTS),
    Mono(listOf(300, 400, 600, 700)),
    Typewriter(listOf(400)),
    Script(listOf(400, 600, 700)),
    Casual(listOf(400)),
}

@Serializable
enum class ClockLayout { Line, Stacked }

@Serializable
enum class ClockAlign { Start, Center, End }

/** [Duo] draws the hours like the wallpaper texts and the minutes with the accent. */
@Serializable
enum class ClockColor { Wallpaper, Accent, Duo }

@Serializable
data class ClockStyle(
    val font: ClockFont = ClockFont.Flex,
    val weight: Int = 400,
    /** Width axis of the variable font, used when [fill] is off. */
    val width: Int = 100,
    /** Stretches the digits, not their height, over the whole widget. */
    val fill: Boolean = true,
    /** Space between the characters, in em. */
    val spacing: Float = 0f,
    /** Share of the largest size allowed by the widget. */
    val size: Float = 1f,
    val layout: ClockLayout = ClockLayout.Line,
    val align: ClockAlign = ClockAlign.Start,
    val color: ClockColor = ClockColor.Wallpaper,
    val showSeconds: Boolean = false,
    val showDate: Boolean = true,
    val showAlarm: Boolean = true,
    val showTimers: Boolean = true,
    val showCharge: Boolean = false,
) {
    /** The weight closest to the chosen one among those of the font. */
    val shownWeight: Int get() = font.weights.minBy { abs(it - weight) }

    fun sanitized() = copy(
        weight = WEIGHTS.minBy { abs(it - weight) },
        width = width.coerceIn(WIDTHS),
        spacing = if (spacing.isFinite()) spacing.coerceIn(SPACINGS) else 0f,
        size = if (size.isFinite()) size.coerceIn(SIZES) else 1f,
    )

    companion object {
        /** Light, regular, semibold, bold and extra bold. */
        val WEIGHTS = listOf(300, 400, 600, 700, 800)
        val WIDTHS = 25..151
        val SPACINGS = -0.08f..0.2f
        val SIZES = 0.4f..1f
    }
}

/** What fills the card of the player. */
@Serializable
enum class PlayerBackdrop { Colors, Artwork, Theme, Clear }

@Serializable
enum class ArtworkShape { Rounded, Circle, Cookie, Clover }

@Serializable
data class PlayerStyle(
    val backdrop: PlayerBackdrop = PlayerBackdrop.Colors,
    val shape: ArtworkShape = ArtworkShape.Rounded,
    val showTimes: Boolean = true,
    /** Buttons offered by the app that is playing, like shuffle, repeat or favorite. */
    val showExtras: Boolean = true,
    /** One player for each app, side by side, instead of a single one that follows the last. */
    val separate: Boolean = false,
)
