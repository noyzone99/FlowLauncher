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
        ClockFont.Serif -> R.string.font_serif
        ClockFont.Mono -> R.string.font_mono
        ClockFont.Script -> R.string.font_script
        ClockFont.Casual -> R.string.font_casual
    }

/** The others come with a single weight. */
val ClockFont.hasWeights: Boolean get() = this == ClockFont.Flex || this == ClockFont.System || this == ClockFont.Serif

@OptIn(ExperimentalTextApi::class)
fun ClockFont.family(weight: Int, width: Int): FontFamily = when (this) {
    ClockFont.Flex -> FontFamily(
        Font(
            R.font.roboto_flex,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width.toFloat())),
        ),
    )
    ClockFont.System -> FontFamily.SansSerif
    ClockFont.Serif -> FontFamily.Serif
    ClockFont.Mono -> FontFamily.Monospace
    ClockFont.Script -> FontFamily.Cursive
    ClockFont.Casual -> FontFamily(android.graphics.Typeface.create("casual", android.graphics.Typeface.NORMAL))
}

/** Height of a line of digits, in em. */
private const val LINE_HEIGHT = 0.86f
private const val DIGIT_HEIGHT = 0.715f

/** Digits have no descenders, and every font reserves a different room above them: only their own height counts. */
fun Modifier.digitLine(style: TextStyle) = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val size = style.fontSize.toPx()
    val height = (size * LINE_HEIGHT).roundToInt()
    layout(text.width, height) { text.place(0, ((height + size * DIGIT_HEIGHT) / 2).roundToInt() - text[FirstBaseline]) }
}

/** Finds the text style that makes the digits fit an area, or fill its width when asked to. */
class ClockFitter(private val measurer: TextMeasurer, private val density: Density) {

    /** [sample] has the shape of the time, with the digits replaced by zeros. Sizes are in px. */
    fun fit(style: ClockStyle, sample: String, width: Float, height: Float, largest: Float): TextStyle {
        val lines = if (style.layout == ClockLayout.Stacked) 2 else 1
        val text = if (lines == 2) "00" else sample
        var size = minOf(height / lines / LINE_HEIGHT, largest) * style.size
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
            fontFamily = style.font.family(style.weight, axis),
            fontWeight = if (style.font.hasWeights) FontWeight(style.weight) else FontWeight.Normal,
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
