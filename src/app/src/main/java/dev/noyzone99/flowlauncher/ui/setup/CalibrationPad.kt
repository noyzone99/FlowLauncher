package dev.noyzone99.flowlauncher.ui.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.domain.gesture.CalibrationGesture
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.TracePoint
import dev.noyzone99.flowlauncher.ui.common.dominantEdgeExclusion
import kotlinx.coroutines.launch

/** Records one gesture at a time and shows how it is meant to be. All positions are in dp. */
@Composable
fun CalibrationPad(
    gesture: CalibrationGesture,
    corner: GestureCorner,
    enabled: Boolean,
    onGesture: (List<TracePoint>) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val record by rememberUpdatedState(onGesture)
    val scope = rememberCoroutineScope()
    val trace = remember { mutableStateListOf<TracePoint>() }
    val fade = remember { Animatable(0f) }
    var accepted by remember { mutableStateOf(true) }
    val loop = rememberInfiniteTransition(label = "guide")
    val part by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2100, easing = LinearEasing)), label = "part")
    val colors = MaterialTheme.colorScheme

    Canvas(
        modifier
            .fillMaxSize()
            .dominantEdgeExclusion(corner.hand, corner.origin.y)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    trace.clear()
                    accepted = true
                    scope.launch { fade.snapTo(1f) }
                    trace += TracePoint(down.position / density, down.uptimeMillis)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        change.historical.forEach { trace += TracePoint(it.position / density, it.uptimeMillis) }
                        trace += TracePoint(change.position / density, change.uptimeMillis)
                        change.consume()
                        if (!change.pressed) {
                            accepted = record(trace.toList())
                            break
                        }
                    }
                    scope.launch { fade.animateTo(0f, tween(700)) }
                }
            },
    ) {
        drawGuide(gesture, corner, part, colors.primary, colors.outlineVariant)
        if (fade.value > 0f && trace.isNotEmpty()) {
            val color = if (accepted) colors.primary else colors.error
            val path = Path()
            trace.forEachIndexed { index, point ->
                val position = point.position * density
                if (index == 0) path.moveTo(position.x, position.y) else path.lineTo(position.x, position.y)
            }
            drawPath(path, color, fade.value * 0.8f, Stroke(10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(color, 14.dp.toPx(), trace.last().position * density, alpha = fade.value)
        }
    }
}

private fun DrawScope.drawGuide(gesture: CalibrationGesture, corner: GestureCorner, part: Float, color: Color, track: Color) {
    val middle = (corner.minAngle + corner.maxAngle) / 2f
    val dashes = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 11.dp.toPx())))
    // The gesture takes two thirds of the loop, the rest is a pause.
    val progress = FastOutSlowInEasing.transform((part / 0.66f).coerceIn(0f, 1f))
    val alpha = minOf(part / 0.08f, (1f - part) / 0.25f, 1f).coerceIn(0f, 1f)

    fun at(radius: Float, angle: Float): Offset = corner.point(radius, angle) * density

    when (gesture) {
        CalibrationGesture.Outward, CalibrationGesture.Inward -> {
            drawLine(track, at(NEAR, middle), at(FAR, middle), dashes.width, StrokeCap.Round, dashes.pathEffect)
            val radius = if (gesture == CalibrationGesture.Outward) NEAR + (FAR - NEAR) * progress else FAR - (FAR - NEAR) * progress
            drawCircle(color, 13.dp.toPx(), at(radius, middle), alpha = alpha * 0.55f)
        }
        CalibrationGesture.Turn, CalibrationGesture.Reach -> {
            // As far as the display allows, to invite the thumb to stretch.
            val reach = if (gesture == CalibrationGesture.Turn) ARC else minOf(size.width / density - 48f, 340f)
            val radius = reach * density
            val origin = corner.origin * density
            drawArc(
                track,
                startAngle = corner.minAngle - 90f + 12f,
                sweepAngle = 66f,
                useCenter = false,
                topLeft = origin - Offset(radius, radius),
                size = Size(radius * 2f, radius * 2f),
                style = dashes,
            )
            // Back and forth, because both directions are part of the gesture.
            val swing = if (part < 0.5f) FastOutSlowInEasing.transform(part * 2f) else FastOutSlowInEasing.transform(2f - part * 2f)
            drawCircle(color, 13.dp.toPx(), at(reach, corner.minAngle + 12f + 66f * swing), alpha = 0.55f)
        }
        CalibrationGesture.Tap -> {
            val center = at(ARC * 0.8f, middle)
            drawCircle(track, 26.dp.toPx(), center, style = dashes)
            drawCircle(color, 13.dp.toPx() * (1f + 1.1f * progress), center, alpha = (1f - progress) * 0.55f)
            drawCircle(color, 9.dp.toPx(), center, alpha = 0.55f)
        }
    }
}

private const val NEAR = 46f
private const val FAR = 236f
private const val ARC = 200f
