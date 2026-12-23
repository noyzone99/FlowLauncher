package dev.noyzone99.flowlauncher.ui.flow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.AppInfo
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.ui.common.AppIcon

/** Recent apps next to the origin, the latest being the closest, then the launcher settings. */
@Composable
fun FlowDock(
    controller: FlowController,
    recents: List<AppInfo>,
    onLaunch: (AppKey) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewport = controller.viewport
    if (!controller.visible || viewport == null) return
    val density = LocalDensity.current.density
    val right = viewport.hand == Hand.Right
    val occupied = 46.dp
    Box(modifier.fillMaxSize()) {
        Row(
            Modifier
                .align(if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                .absoluteOffset(y = viewport.origin.y.dp - 26.dp)
                .padding(
                    end = if (right) (viewport.width - viewport.origin.x).dp + occupied - 20.dp else 0.dp,
                    start = if (right) 0.dp else viewport.origin.x.dp + occupied - 20.dp,
                )
                .height(52.dp)
                .graphicsLayer {
                    val shown = ((controller.state.fold - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    alpha = shown
                    translationX = (1f - shown) * 28.dp.toPx() * if (right) 1 else -1
                },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val settings = @Composable {
                FilledTonalIconButton(onSettings, Modifier.flowControl(controller, "settings")) {
                    Icon(Icons.Rounded.Settings, stringResource(R.string.settings_title))
                }
            }
            val separator = @Composable {
                VerticalDivider(
                    Modifier.padding(horizontal = 6.dp).height(28.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            if (right) {
                settings()
                if (recents.isNotEmpty()) separator()
            }
            for (app in if (right) recents.asReversed() else recents) key(app.key) {
                DisposableEffect(app.key) { onDispose { controller.recentBounds.remove(app.key) } }
                Box(
                    Modifier
                        .width(49.dp)
                        .height(52.dp)
                        .onGloballyPositioned { controller.recentBounds[app.key] = it.boundsInRoot().toDp(density) }
                        .semantics {
                            contentDescription = app.label
                            role = Role.Button
                            onClick { onLaunch(app.key); true }
                        },
                    contentAlignment = Alignment.Center,
                ) { AppIcon(app, 43.dp) }
            }
            if (!right) {
                if (recents.isNotEmpty()) separator()
                settings()
            }
        }
    }
}
