package dev.noyzone99.flowlauncher.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.layout.FavoritesLayout
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.dominantEdgeExclusion
import dev.noyzone99.flowlauncher.ui.home.HomeGeometry
import kotlin.math.roundToInt

/** A full Home of blank apps: touching some of them is enough to judge whether the arcs are within reach. */
@Composable
fun ArcsStep(
    geometry: HomeGeometry,
    arcs: HomeArcs,
    manual: Boolean,
    forward: String,
    header: @Composable () -> Unit,
    onArcs: (HomeArcs) -> Unit,
    onManual: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val layout = remember(geometry, arcs) { geometry.favorites(MAX_FAVORITES, arcs) }
    var reached by remember { mutableStateOf(emptySet<Int>()) }
    val all = reached.size == MAX_FAVORITES
    val closest = arcs.outer <= geometry.area.outerRange.start + 0.001f

    Box(Modifier.fillMaxSize().dominantEdgeExclusion(geometry.hand, geometry.bottom)) {
        Guides(layout, geometry.origin)
        layout.centers.forEachIndexed { index, center ->
            BlankApp(index, center, layout, checked = index in reached && !manual) {
                if (index !in reached) haptics.tick()
                reached = reached + index
            }
        }
        Column {
            header()
            // On the side opposite to the hand, where the arcs are lower.
            val side = if (geometry.hand == Hand.Right) AbsoluteAlignment.Left else AbsoluteAlignment.Right
            if (manual) {
                ArcSlider(R.string.arcs_outer, arcs.outer, geometry.area.outerRange) {
                    onArcs(geometry.area.nearest(arcs.copy(outer = it)))
                }
                val range = remember(geometry, arcs.outer) { geometry.area.innerRange(arcs.outer) }
                if (range != null) ArcSlider(R.string.arcs_inner, arcs.inner, range) { onArcs(arcs.copy(inner = it)) }
                WizardButtons(side) {
                    OutlinedButton({ reached = emptySet(); onManual(false) }) { Text(stringResource(R.string.arcs_try)) }
                    Button(onDone) { Text(forward) }
                }
            } else {
                StatusRow(
                    text = when {
                        all -> stringResource(R.string.arcs_reached_all)
                        closest -> stringResource(R.string.arcs_closest)
                        reached.isEmpty() -> stringResource(R.string.arcs_waiting)
                        else -> stringResource(R.string.arcs_reached, reached.size, MAX_FAVORITES)
                    },
                    error = false,
                    modifier = Modifier.padding(horizontal = 24.dp),
                    icon = all,
                )
                WizardButtons(side) {
                    OutlinedButton({ onManual(true) }) { Text(stringResource(R.string.arcs_manual)) }
                    if (!all && !closest) {
                        FilledTonalButton({
                            // Both arcs come closer together and the test starts again.
                            reached = emptySet()
                            onArcs(geometry.area.nearest(HomeArcs(arcs.inner * CLOSER, arcs.outer * CLOSER)))
                        }) { Text(stringResource(R.string.arcs_too_far)) }
                    }
                    Button(onDone, enabled = reached.isNotEmpty() || closest) { Text(forward) }
                }
            }
        }
    }
}

private const val CLOSER = 0.92f

@Composable
private fun Guides(layout: FavoritesLayout, origin: Offset) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        val center = origin * density
        val dashes = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 11.dp.toPx())))
        for (arc in layout.arcs) {
            val half = Offset(arc.width, arc.height) * density
            drawOval(colors.outlineVariant, center - half, Size(half.x * 2, half.y * 2), style = dashes)
        }
        drawCircle(colors.primary, 14.dp.toPx(), center)
    }
}

/** Without a glyph or a name, so that it does not look like any real app. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlankApp(index: Int, center: Offset, layout: FavoritesLayout, checked: Boolean, onReach: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val position by animateOffsetAsState(center, MaterialTheme.motionScheme.fastSpatialSpec(), label = "position")
    val color by animateColorAsState(if (checked) colors.primary else colors.secondaryContainer, label = "color")
    val name = stringResource(if (checked) R.string.arcs_app_reached else R.string.arcs_app, index + 1)
    val item = layout.itemSize
    Column(
        Modifier
            .absoluteOffset { IntOffset((position.x - item.width / 2).dp.roundToPx(), (position.y - item.height / 2).dp.roundToPx()) }
            .size(item.width.dp, item.height.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            Modifier.size(layout.iconSize.dp).clip(CircleShape).background(color).clickable(onClick = onReach).semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(Icons.Rounded.Check, null, tint = colors.onPrimary)
            } else {
                Box(Modifier.size((layout.iconSize * 0.36f).dp).background(colors.onSecondaryContainer.copy(alpha = 0.22f), RoundedCornerShape(30)))
            }
        }
        Box(Modifier.size((layout.iconSize * 0.7f).dp, 6.dp).background(colors.outlineVariant, CircleShape))
    }
}

/** Compact, to leave the arcs in sight while they move. */
@Composable
private fun ArcSlider(title: Int, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val name = stringResource(title)
    // Far enough from the edges, where a drag would go back.
    Column(Modifier.padding(horizontal = 40.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.percent, (value * 100).roundToInt()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val state = remember(range) { SliderState(value.coerceIn(range), trackRange = range) }
        SideEffect { state.value = value.coerceIn(range) }
        Slider(state, onChange, Modifier.semantics { contentDescription = name })
    }
}
