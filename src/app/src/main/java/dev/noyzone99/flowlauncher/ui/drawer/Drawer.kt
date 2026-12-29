package dev.noyzone99.flowlauncher.ui.drawer

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AddHome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.AppInfo
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.LauncherPreferences
import dev.noyzone99.flowlauncher.ui.common.AppIcon
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.SearchField
import dev.noyzone99.flowlauncher.ui.common.withShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalPanelShadow
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Complete list of the installed apps, with an alphabetical index and the search and its results at the bottom. */
@Composable
fun Drawer(
    state: DrawerState,
    preferences: LauncherPreferences,
    alpha: Float,
    onLaunch: (AppKey, Rect?) -> Unit,
    onInfo: (AppKey) -> Unit,
    onAddToHome: ((AppKey) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val catalog = LocalCatalog.current
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val apps = remember(catalog, query) { catalog.search(query) }
    val sections = remember(apps) { apps.map { it.section }.distinct() }

    LaunchedEffect(state.open) {
        if (state.open) {
            if (state.openedBySwipe && preferences.keyboardOnSwipe) {
                focus.requestFocus()
                keyboard?.show()
            }
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    // Every ordinary opening starts from the beginning.
    LaunchedEffect(state.visible) {
        if (!state.visible) {
            search.clearText()
            list.scrollToItem(0)
        }
    }
    LaunchedEffect(query) { list.scrollToItem(0) }

    val pull = remember(state) { PullToClose(state) }
    Surface(
        modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                // Always composed, so the first swipe is fluid, but absent from the screen while closed.
                val placeable = measurable.measure(constraints)
                state.travel = placeable.height * 0.9f
                layout(placeable.width, placeable.height) {
                    if (state.visible) placeable.placeWithLayer(0, ((1f - state.progress) * placeable.height).roundToInt())
                }
            }
            .graphicsLayer {
                val corner = 36.dp * ((1f - state.progress) * 8f).coerceIn(0f, 1f)
                shape = RoundedCornerShape(topStart = corner, topEnd = corner)
                clip = true
            },
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = alpha),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        val bottom = WindowInsets.navigationBars.union(WindowInsets.ime)
        Column(Modifier.nestedScroll(pull).windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(bottom)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val right = preferences.hand == Hand.Right
                val indexed = preferences.alphabetIndex && query.isBlank() && sections.size > 1
                val rail = if (indexed) 34.dp else 0.dp
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    // The best result is the closest to the thumb, right above the search.
                    reverseLayout = query.isNotBlank(),
                    contentPadding = PaddingValues(
                        start = if (right) 12.dp else 12.dp + rail,
                        end = if (right) 12.dp + rail else 12.dp,
                        top = 12.dp,
                        bottom = 12.dp,
                    ),
                ) {
                    apps.forEachIndexed { index, app ->
                        if (query.isBlank() && (index == 0 || apps[index - 1].section != app.section)) {
                            item(key = "section-${app.section}", contentType = "section") { SectionHeader(app.section) }
                        }
                        item(key = app.key.value, contentType = "app") { AppRow(app, onLaunch, onInfo, onAddToHome) }
                    }
                }
                if (apps.isEmpty()) EmptySearch(query, Modifier.align(Alignment.Center))
                if (indexed) {
                    AlphabetRail(
                        sections = sections,
                        right = right,
                        onSection = { section ->
                            // Headers precede each section, so they count as items.
                            val position = apps.indexOfFirst { it.section == section }
                            scope.launch { list.scrollToItem(position + sections.indexOf(section)) }
                        },
                        modifier = Modifier.align(if (right) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft),
                    )
                }
            }
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp).pointerInput(Unit) {},
                horizontalArrangement = Arrangement.Absolute.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Closes the list from any position, under the thumb of the chosen hand.
                val close = @Composable {
                    FilledTonalIconButton(state::close, Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.close_apps), Modifier.size(28.dp))
                    }
                }
                val right = preferences.hand == Hand.Right
                if (!right) close()
                SearchField(
                    state = search,
                    placeholder = stringResource(R.string.search_apps),
                    modifier = Modifier.weight(1f),
                    fieldModifier = Modifier.focusRequester(focus),
                    onSearch = { apps.firstOrNull()?.takeIf { query.isNotBlank() }?.let { onLaunch(it.key, null) } },
                )
                if (right) close()
            }
        }
    }
}

/** Hands the gesture over to the panel when the list is at its beginning, and back again. */
private class PullToClose(private val state: DrawerState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || state.progress >= 1f || available.y >= 0f) return Offset.Zero
        state.dragBy(available.y)
        return available.copy(x = 0f)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        state.dragBy(available.y)
        return available.copy(x = 0f)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (state.progress >= 1f || !state.open) return Velocity.Zero
        state.release(available.y)
        return available
    }
}

@Composable
private fun SectionHeader(section: Char) = Text(
    section.toString(),
    Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
    style = MaterialTheme.typography.titleSmall.withShadow(LocalPanelShadow.current),
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun AppRow(
    app: AppInfo,
    onLaunch: (AppKey, Rect?) -> Unit,
    onInfo: (AppKey) -> Unit,
    onAddToHome: ((AppKey) -> Unit)?,
) {
    var icon by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.a11y_options),
                    onLongClick = { menu = true },
                ) { onLaunch(app.key, icon?.takeIf { it.isAttached }?.boundsInWindow()) }
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AppIcon(app, 46.dp, Modifier.onGloballyPositioned { icon = it })
            Text(app.label, style = MaterialTheme.typography.bodyLarge.withShadow(LocalPanelShadow.current), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AppMenu(menu, { menu = false }, { onInfo(app.key) }, onAddToHome?.let { add -> { add(app.key) } })
    }
}

@Composable
private fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, onInfo: () -> Unit, onAddToHome: (() -> Unit)?) {
    DropdownMenu(expanded, onDismiss, shape = RoundedCornerShape(20.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, offset = DpOffset(72.dp, 0.dp)) {
        if (onAddToHome != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_to_home)) },
                onClick = { onDismiss(); onAddToHome() },
                leadingIcon = { Icon(Icons.Rounded.AddHome, null) },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.app_info)) },
            onClick = { onDismiss(); onInfo() },
            leadingIcon = { Icon(Icons.Outlined.Info, null) },
        )
    }
}

@Composable
private fun EmptySearch(query: String, modifier: Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.search_empty, query),
            style = MaterialTheme.typography.bodyLarge.withShadow(LocalPanelShadow.current),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
