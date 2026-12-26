package dev.noyzone99.flowlauncher.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.ui.common.PageDots
import kotlinx.coroutines.launch

enum class WelcomePage(val title: Int, val text: Int) {
    Home(R.string.welcome_title, R.string.welcome_text),
    Flow(R.string.welcome_flow_title, R.string.welcome_flow_text),
    Apps(R.string.welcome_apps_title, R.string.welcome_apps_text),
    Edit(R.string.welcome_edit_title, R.string.welcome_edit_text),
}

/** Explains the launcher before the first configuration, and again from the settings. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WelcomeScreen(hand: Hand, firstRun: Boolean, onDone: () -> Unit) {
    val pager = rememberPagerState { WelcomePage.entries.size }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val last = pager.currentPage == pager.pageCount - 1
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page) } }

    Column(Modifier.fillMaxSize().background(colors.surfaceContainer).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
            if (!last || !firstRun) TextButton(onDone) { Text(stringResource(if (firstRun) R.string.skip else R.string.close)) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val page = WelcomePage.entries[index]
            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                WelcomeDemo(page, hand, Modifier.fillMaxWidth().weight(1f))
                Column(
                    // The same height on every page, unless a large font needs more.
                    Modifier.weight(0.62f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(page.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLargeEmphasized, color = colors.onSurface)
                    Text(stringResource(page.text), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageDots(pager.pageCount, { pager.currentPage + pager.currentPageOffsetFraction }, colors.primary, height = 8.dp)
            Button({ if (last) onDone() else go(pager.currentPage + 1) }) {
                Text(stringResource(if (!last) R.string.next else if (firstRun) R.string.welcome_start else R.string.done))
            }
        }
    }
    BackHandler(pager.currentPage > 0) { go(pager.currentPage - 1) }
}
