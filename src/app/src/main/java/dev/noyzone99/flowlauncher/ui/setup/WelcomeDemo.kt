package dev.noyzone99.flowlauncher.ui.setup

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import dev.noyzone99.flowlauncher.domain.gesture.toRad
import dev.noyzone99.flowlauncher.domain.layout.Arcs
import dev.noyzone99.flowlauncher.domain.layout.FavoritesLayout
import dev.noyzone99.flowlauncher.domain.layout.FlowCurve
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.cos
import kotlin.math.sin

/**
 * Small phone that repeats the gesture described by a page. It is drawn on a screen of
 * [SCREEN] with the layouts of the real launcher, then scaled, and mirrored for the left hand.
 */
@Composable
fun WelcomeDemo(page: WelcomePage, hand: Hand, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val loop = rememberInfiniteTransition(label = "demo")
    val part by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(LOOP_MILLIS, easing = LinearEasing)), label = "part")
    val drawing = remember(colors) { DemoDrawing(colors) }
    Canvas(modifier) {
        val scale = minOf(size.height / SCREEN.height, size.width / SCREEN.width)
        withTransform({
            translate((size.width - SCREEN.width * scale) / 2f, (size.height - SCREEN.height * scale) / 2f)
            scale(scale, scale, Offset.Zero)
            if (hand == Hand.Left) scale(-1f, 1f, Offset(SCREEN.width / 2f, 0f))
        }) {
            with(drawing) {
                phone {
                    when (page) {
                        WelcomePage.Home -> home(part)
                        WelcomePage.Flow -> flow(part)
                        WelcomePage.Apps -> apps(part)
                        WelcomePage.Edit -> edit(part)
                    }
                }
            }
        }
    }
}

private class DemoDrawing(private val colors: ColorScheme) {
    private val tints = listOf(colors.primary, colors.tertiary, colors.secondary, colors.inversePrimary).let { strong ->
        strong + strong.take(2).map { lerp(it, colors.surface, 0.45f) }
    }
    private val screen = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, SCREEN), CornerRadius(44f))) }
    private val origin = Offset(SCREEN.width - 36f, SCREEN.height - 34f)
    private val favorites = FavoritesLayout.compute(7, SCREEN.width, origin, SCREEN.height * 0.48f, 0f, Hand.Right).centers
    private val fan = Arcs.fan(5, SCREEN.width, 170f, 430f, Hand.Right, 42f)
    private val line = Path()

    fun DrawScope.phone(content: DrawScope.() -> Unit) {
        clipPath(screen) {
            drawRect(Brush.verticalGradient(listOf(colors.surfaceContainerHighest, colors.primaryContainer), endY = SCREEN.height), size = SCREEN)
            content()
        }
        drawPath(screen, colors.outlineVariant, style = Stroke(6f))
    }

    /** The favorites come out of the corner one after the other, then a wave shows where the thumb rests. */
    fun DrawScope.home(part: Float) {
        widget()
        favorites.forEachIndexed { index, center ->
            val out = step(part, 0.04f + index * 0.035f, 0.26f + index * 0.035f) * (1f - step(part, 0.94f, 1f))
            icon(index, lerp(origin, center, out), scale = 0.4f + 0.6f * out, alpha = out)
        }
        for (delay in listOf(0f, 0.13f)) {
            val wave = step(part, 0.45f + delay, 0.85f + delay)
            if (wave > 0f) drawCircle(colors.primary, 40f + 300f * wave, origin, alpha = 0.22f * (1f - wave))
        }
        seed(1f)
    }

    /** Slide from the corner, turn of the thumb, release on an app. */
    fun DrawScope.flow(part: Float) {
        val open = step(part, 0.12f, 0.32f) * (1f - step(part, 0.90f, 0.98f))
        val turn = step(part, 0.38f, 0.68f)
        val release = step(part, 0.76f, 0.86f)
        widget(alpha = 1f - open)
        favorites.forEachIndexed { index, center -> icon(index, center, alpha = 1f - open) }
        drawRect(colors.surfaceContainer, size = SCREEN, alpha = open * 0.9f)

        // The thumb stays on a short arc, while the choice goes along the whole fan.
        val chosen = if (part < 0.32f) -1 else (3 - (turn * 2.4f).toInt()).coerceAtLeast(1)
        fan.forEachIndexed { index, center ->
            val end = lerp(origin, center, open)
            val active = index == chosen && open > 0.9f
            branch(end + Offset(0f, 34f * open), if (active) colors.primary else colors.outlineVariant, open, if (active) 7f else 4f)
            if (active) plate(end, 78f + 8f * release, lerp(colors.primaryContainer, colors.primary, release))
            icon(index, end, scale = (0.3f + 0.7f * open) * if (active) 1f + 0.1f * release else 1f, alpha = open)
        }
        seed(1f - open)
        val angle = (45f + 27f * step(part, 0.32f, 0.38f) - 54f * turn).toRad()
        val radius = 40f + 150f * step(part, 0.12f, 0.32f)
        finger(origin - Offset(cos(angle), sin(angle)) * radius, appear = step(part, 0.04f, 0.10f) * (1f - release))
    }

    /** The list follows a swipe upwards. */
    fun DrawScope.apps(part: Float) {
        val swipe = step(part, 0.14f, 0.42f)
        val open = swipe * (1f - step(part, 0.86f, 0.97f))
        widget(alpha = 1f - open)
        favorites.forEachIndexed { index, center -> icon(index, center, alpha = 1f - open) }
        seed(1f - open)
        val top = SCREEN.height * (1f - open)
        drawRoundRect(colors.surfaceContainer, Offset(0f, top), SCREEN, CornerRadius(44f * (1f - open)))
        repeat(7) { row ->
            val y = top + 78f + row * 78f
            icon(row, Offset(58f, y), scale = 0.86f)
            bar(Offset(104f, y - 8f), 90f + (row * 37 % 80), colors.onSurfaceVariant.copy(alpha = 0.35f))
        }
        drawRoundRect(colors.surfaceContainerHighest, Offset(24f, top + SCREEN.height - 84f), Size(SCREEN.width - 48f, 56f), CornerRadius(28f))
        bar(Offset(56f, top + SCREEN.height - 64f), 110f, colors.onSurfaceVariant.copy(alpha = 0.35f))
        finger(Offset(SCREEN.width * 0.5f, SCREEN.height * (0.86f - 0.5f * swipe)), appear = step(part, 0.05f, 0.12f) * (1f - step(part, 0.42f, 0.50f)))
    }

    /** An app held and dropped onto another one becomes a folder. */
    fun DrawScope.edit(part: Float) {
        val held = step(part, 0.16f, 0.24f)
        val moved = step(part, 0.30f, 0.54f)
        val merged = step(part, 0.60f, 0.70f) * (1f - step(part, 0.95f, 1f))
        val back = step(part, 0.95f, 1f)
        val from = favorites[DRAGGED]
        val to = favorites[TARGET]
        val spot = lerp(from, to, moved)
        widget(ring = held * (1f - back))
        favorites.forEachIndexed { index, center -> if (index != DRAGGED && index != TARGET) icon(index, center) }
        if (moved > 0.8f) plate(to, 58f + 16f * step(part, 0.50f, 0.58f), colors.surfaceBright, alpha = 1f - back)
        // Both shrink into the plate of the folder.
        icon(TARGET, to + Offset(-12f, -12f) * merged, scale = 1f - 0.62f * merged)
        val lifted = 1f + 0.14f * held * (1f - merged)
        if (back == 0f) icon(DRAGGED, spot + Offset(12f, -12f) * merged, scale = lifted * (1f - 0.62f * merged)) else icon(DRAGGED, from, alpha = back)
        seed(1f)
        val hold = step(part, 0.08f, 0.24f)
        if (hold < 1f) drawCircle(colors.primary, 30f + 26f * hold, from, alpha = 0.5f * hold, style = Stroke(5f))
        finger(spot + Offset(6f, 10f), appear = step(part, 0.04f, 0.12f) * (1f - step(part, 0.60f, 0.68f)))
    }

    private fun DrawScope.icon(index: Int, center: Offset, scale: Float = 1f, alpha: Float = 1f) =
        plate(center, 52f * scale, tints[index % tints.size], alpha)

    private fun DrawScope.plate(center: Offset, side: Float, color: Color, alpha: Float = 1f) =
        drawRoundRect(color, center - Offset(side / 2, side / 2), Size(side, side), CornerRadius(side * 0.34f), alpha = alpha.coerceIn(0f, 1f))

    private fun DrawScope.bar(at: Offset, width: Float, color: Color) = drawRoundRect(color, at, Size(width, 16f), CornerRadius(8f))

    /** Clock and date, or whatever is at the top of the Home. */
    private fun DrawScope.widget(alpha: Float = 1f, ring: Float = 0f) {
        val color = colors.onSurface.copy(alpha = 0.7f * alpha.coerceIn(0f, 1f))
        listOf(40f, 88f, 156f, 204f).forEach { drawRoundRect(color, Offset(it, 72f), Size(38f, 66f), CornerRadius(19f), style = Stroke(9f)) }
        listOf(92f, 116f).forEach { drawCircle(color, 5f, Offset(141f, it)) }
        bar(Offset(40f, 162f), 120f, color.copy(alpha = color.alpha * 0.6f))
        if (ring > 0f) drawRoundRect(colors.primary, Offset(20f, 48f), Size(SCREEN.width - 40f, 156f), CornerRadius(32f), alpha = ring, style = Stroke(5f))
    }

    private fun DrawScope.seed(alpha: Float) {
        for (angle in listOf(182f, 225f, 268f)) {
            val end = origin + Offset(cos(angle.toRad()), sin(angle.toRad())) * 30f
            branch(end, colors.primary, alpha, 5f)
            drawCircle(colors.primary, 6f, end, alpha = alpha.coerceIn(0f, 1f))
        }
        drawCircle(colors.primary, 11f, origin)
    }

    private fun DrawScope.branch(end: Offset, color: Color, alpha: Float, width: Float) {
        val curve = FlowCurve.between(origin, end)
        line.rewind()
        line.moveTo(curve.start.x, curve.start.y)
        line.cubicTo(curve.control1.x, curve.control1.y, curve.control2.x, curve.control2.y, curve.end.x, curve.end.y)
        drawPath(line, color, alpha.coerceIn(0f, 1f), Stroke(width, cap = StrokeCap.Round))
    }

    private fun DrawScope.finger(at: Offset, appear: Float) {
        if (appear <= 0f) return
        val radius = 26f + 14f * (1f - appear)
        drawCircle(colors.onSurface, radius, at, alpha = 0.28f * appear)
        drawCircle(colors.surface, radius, at, alpha = 0.9f * appear, style = Stroke(4f))
    }

    /** Eased progress of a phase of the loop. */
    private fun step(part: Float, from: Float, to: Float) = FastOutSlowInEasing.transform(((part - from) / (to - from)).coerceIn(0f, 1f))

    private companion object {
        const val DRAGGED = 5
        const val TARGET = 4
    }
}

private val SCREEN = Size(360f, 720f)
private const val LOOP_MILLIS = 4600
