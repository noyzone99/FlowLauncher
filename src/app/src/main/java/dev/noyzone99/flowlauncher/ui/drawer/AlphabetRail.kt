package dev.noyzone99.flowlauncher.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.withShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalPanelShadow
import kotlin.math.abs
import kotlin.math.roundToInt

private val Letters = ('A'..'Z') + '#'

/** Index on the side of the thumb. Letters without apps lead to the closest section. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlphabetRail(sections: List<Char>, right: Boolean, onSection: (Char) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    val available by rememberUpdatedState(sections)
    val select by rememberUpdatedState(onSection)
    var current by remember { mutableStateOf<Char?>(null) }
    var shown by remember { mutableStateOf('A') }
    var finger by remember { mutableFloatStateOf(0f) }
    val description = stringResource(R.string.a11y_alphabet)
    val colors = MaterialTheme.colorScheme
    val shadow = LocalPanelShadow.current

    BoxWithConstraints(modifier.fillMaxHeight().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        val cell = (maxHeight / Letters.size).coerceAtMost(23.dp)
        val fontSize = with(LocalDensity.current) { minOf(11.sp.toPx(), cell.toPx() * 0.72f).toSp() }
        Column(
            Modifier
                .width(40.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        fun update(y: Float) {
                            finger = y
                            val position = (y / size.height * Letters.size).toInt().coerceIn(0, Letters.lastIndex)
                            val section = available.minByOrNull { abs(Letters.indexOf(it) - position) } ?: return
                            if (section == current) return
                            current = section
                            shown = section
                            haptics.tick()
                            select(section)
                        }
                        update(down.position.y)
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                update(change.position.y)
                            }
                        } finally {
                            current = null
                        }
                    }
                }
                .clearAndSetSemantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (letter in Letters) {
                Box(Modifier.height(cell), contentAlignment = Alignment.Center) {
                    val active = letter == current
                    Text(
                        letter.toString(),
                        style = LocalTextStyle.current.withShadow(shadow),
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            active -> colors.primary
                            letter in sections -> colors.onSurfaceVariant
                            else -> colors.onSurfaceVariant.copy(alpha = 0.32f)
                        },
                    )
                }
            }
        }
        val railHeight = cell * Letters.size
        AnimatedVisibility(
            visible = current != null,
            modifier = Modifier
                .align(if (right) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight)
                .absoluteOffset {
                    val top = (constraints.maxHeight - railHeight.toPx()) / 2f
                    IntOffset((if (right) -76.dp else 76.dp).roundToPx(), (top + finger - 32.dp.toPx()).roundToInt())
                },
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            Surface(Modifier.requiredSize(64.dp), shape = CircleShape, color = colors.primaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Text(shown.toString(), style = MaterialTheme.typography.headlineMediumEmphasized, color = colors.onPrimaryContainer)
                }
            }
        }
    }
}
