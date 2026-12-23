package dev.noyzone99.flowlauncher.ui.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import dev.noyzone99.flowlauncher.data.AppInfo
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.dominantEdgeExclusion
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import dev.noyzone99.flowlauncher.ui.home.HomeGeometry
import dev.noyzone99.flowlauncher.ui.home.SeedButton
import dev.noyzone99.flowlauncher.ui.home.launcherGestures
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import dev.noyzone99.flowlauncher.ui.theme.WallpaperPalette

/** Real Flow on a plain background, where opening an app only reports it. */
@Composable
fun FlowPractice(
    roots: List<LauncherNode>,
    profile: GestureProfile?,
    hand: Hand,
    title: String,
    onOpened: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
    closedContent: @Composable () -> Unit,
) {
    val catalog = LocalCatalog.current
    val holder = remember { arrayOfNulls<FlowController>(1) }
    val flow = rememberFlowController { app ->
        holder[0]?.close()
        catalog[app]?.let(onOpened)
    }
    holder[0] = flow
    val density = LocalDensity.current.density
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val labelHeight = rememberLabelHeight()
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalWallpaperPalette provides WallpaperPalette(colors.primary, colors.primary, Color.Transparent)) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            val geometry = remember(maxWidth, maxHeight, status, navigation, labelHeight, hand) {
                HomeGeometry(maxWidth.value, maxHeight.value, status.value, navigation.value, labelHeight.value, hand)
            }
            DisposableEffect(geometry, roots, profile, density) {
                flow.configure(roots, geometry.profile(profile, density), geometry.corner, geometry.viewport())
                onDispose { }
            }
            Box(
                Modifier.fillMaxSize()
                    .launcherGestures(flow, drawer = null, zones = null, enabled = true)
                    .dominantEdgeExclusion(hand, geometry.bottom),
            ) {
                closedContent()
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = (flow.state.fold * 1.6f).coerceIn(0f, 1f) }.background(colors.surfaceContainer))
                FlowGraph(flow)
                if (!flow.visible) SeedButton(geometry, flow::open)
                FlowContent(flow, status, title)
            }
            BackHandler(flow.open) { flow.back() }
        }
    }
}
