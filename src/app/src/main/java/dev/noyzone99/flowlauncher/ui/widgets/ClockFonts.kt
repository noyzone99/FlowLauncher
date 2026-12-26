package dev.noyzone99.flowlauncher.ui.widgets

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.widget.ClockFont
import dev.noyzone99.flowlauncher.domain.widget.ClockLayout
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import kotlin.math.roundToInt

val ClockFont.label: Int
    get() = when (this) {
        ClockFont.Flex -> R.string.font_flex
        ClockFont.System -> R.string.font_system
        ClockFont.Geometric -> R.string.font_geometric
        ClockFont.Grotesque -> R.string.font_grotesque
        ClockFont.Condensed -> R.string.font_condensed
        ClockFont.Serif -> R.string.font_serif
        ClockFont.Slab -> R.string.font_slab
        ClockFont.Mono -> R.string.font_mono
        ClockFont.Typewriter -> R.string.font_typewriter
        ClockFont.Script -> R.string.font_script
        ClockFont.Casual -> R.string.font_casual
    }

/**
 * The typefaces come with the app: phones that let the user choose the font replace the system
 * families too, and serif, monospace or cursive would all look the same.
 */
private val ClockFont.resource: Int?
    get() = when (this) {
        ClockFont.Flex -> R.font.roboto_flex
        ClockFont.System -> null
        ClockFont.Geometric -> R.font.montserrat
        ClockFont.Grotesque -> R.font.bricolage_grotesque
        ClockFont.Condensed -> R.font.oswald
        ClockFont.Serif -> R.font.lora
        ClockFont.Slab -> R.font.roboto_slab
        ClockFont.Mono -> R.font.roboto_mono
        ClockFont.Typewriter -> R.font.cutive_mono
        ClockFont.Script -> R.font.dancing_script
        ClockFont.Casual -> R.font.coming_soon
    }

/** Height of the digits, in em. */
private val ClockFont.digitHeight: Float
    get() = when (this) {
        ClockFont.Condensed -> 0.82f
        ClockFont.Grotesque -> 0.675f
        ClockFont.Typewriter -> 0.58f
        ClockFont.Casual -> 0.75f
        else -> 0.715f
    }

/** Height of a line of digits, in em. */
private val ClockFont.lineHeight: Float get() = digitHeight + 0.145f

@OptIn(ExperimentalTextApi::class)
fun ClockFont.family(weight: Int, width: Int): FontFamily {
    val file = resource ?: return FontFamily.SansSerif
    val axes = if (this == ClockFont.Flex) {
        FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width.toFloat()))
    } else {
        FontVariation.Settings(FontVariation.weight(weight))
    }
    return FontFamily(Font(file, FontWeight(weight), variationSettings = axes))
}

/** Digits have no descenders, and every font reserves a different room above them: only their own height counts. */
fun Modifier.digitLine(font: ClockFont, style: TextStyle) = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val size = style.fontSize.toPx()
    val height = (size * font.lineHeight).roundToInt()
    layout(text.width, height) { text.place(0, ((height + size * font.digitHeight) / 2).roundToInt() - text[FirstBaseline]) }
}

/** Finds the text style that makes the digits fit an area, or fill its width when asked to. */
class ClockFitter(private val measurer: TextMeasurer, private val density: Density) {

    /** [sample] has the shape of the time, with the digits replaced by zeros. Sizes are in px. */
    fun fit(style: ClockStyle, sample: String, width: Float, height: Float, largest: Float): TextStyle {
        val lines = if (style.layout != ClockLayout.Stacked) 1 else if (style.showSeconds) 3 else 2
        val text = if (lines > 1) "00" else sample
        var size = minOf(height / lines / style.font.lineHeight, largest) * style.size
        var axis = style.width
        var spacing = style.spacing
        val stretch = style.fill && size > 0f
        if (style.font == ClockFont.Flex && stretch) {
            val wanted = width / size
            val stops = STOPS.map { it to widthOf(text, style, it, spacing) }
            axis = when {
                wanted <= stops.first().second -> stops.first().first
                wanted >= stops.last().second -> stops.last().first
                else -> {
                    val (low, high) = stops.zipWithNext().first { (_, high) -> wanted <= high.second }
                    (low.first + (high.first - low.first) * (wanted - low.second) / (high.second - low.second)).toInt()
                }
            }
        }
        val measured = widthOf(text, style, axis, spacing)
        size = minOf(size, width / measured)
        if (stretch) spacing += ((width / size - measured) / text.length).coerceIn(0f, MAX_STRETCH)
        return style(style, axis, spacing, size)
    }

    private fun widthOf(text: String, style: ClockStyle, axis: Int, spacing: Float): Float =
        measurer.measure(text, style(style, axis, spacing, REFERENCE), softWrap = false).size.width / REFERENCE

    private fun style(style: ClockStyle, axis: Int, spacing: Float, size: Float) = with(density) {
        TextStyle(
            fontFamily = style.font.family(style.shownWeight, axis),
            fontWeight = FontWeight(style.shownWeight),
            fontFeatureSettings = "tnum",
            fontSize = size.toSp(),
            letterSpacing = spacing.em,
        )
    }

    private companion object {
        const val REFERENCE = 100f
        const val MAX_STRETCH = 0.12f
        val STOPS = listOf(25, 60, 100, 151)
    }
}
