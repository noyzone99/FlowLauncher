package dev.noyzone99.flowlauncher.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.noyzone99.flowlauncher.MainActivity
import dev.noyzone99.flowlauncher.data.LauncherTree
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.services
import dev.noyzone99.flowlauncher.ui.common.LauncherEnvironment
import dev.noyzone99.flowlauncher.ui.common.SystemBars
import dev.noyzone99.flowlauncher.ui.home.HomeMode
import dev.noyzone99.flowlauncher.ui.setup.SetupWizard
import dev.noyzone99.flowlauncher.ui.setup.WelcomeScreen
import dev.noyzone99.flowlauncher.ui.theme.isDarkTheme
import kotlinx.serialization.Serializable

@Serializable
private data object MainRoute : NavKey

@Serializable
private data class EditorRoute(val tree: LauncherTree) : NavKey

@Serializable
private data object PracticeRoute : NavKey

@Serializable
private data object WizardRoute : NavKey

@Serializable
private data object GuideRoute : NavKey

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val tree = LauncherTree.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_TREE) }
        val start = if (tree != null) EditorRoute(tree) else MainRoute
        setContent {
            LauncherEnvironment(services) { config ->
                SystemBars(darkIcons = !isDarkTheme(config.preferences.themeMode))
                SettingsNavigation(config, start, onExit = ::finish, onEditWidgets = ::editWidgets)
            }
        }
    }

    private fun editWidgets() {
        startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, HomeMode.EditWidgets.name))
        finish()
    }

    companion object {
        private const val EXTRA_TREE = "dev.noyzone99.flowlauncher.TREE"

        /** The settings from their first screen, whatever was left open in them. */
        fun main(context: Context): Intent =
            Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)

        /** Opens the editor of [tree] alone: going back returns to the Home. */
        fun editor(context: Context, tree: LauncherTree): Intent = main(context).putExtra(EXTRA_TREE, tree.name)
    }
}

@Composable
private fun SettingsNavigation(config: LauncherConfig, start: NavKey, onExit: () -> Unit, onEditWidgets: () -> Unit) {
    val stack = rememberNavBackStack(start)
    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else onExit()
    }
    NavDisplay(
        backStack = stack,
        onBack = { back() },
        transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut()) },
        popTransitionSpec = { (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut()) },
        predictivePopTransitionSpec = { (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut()) },
        entryProvider = entryProvider {
            entry<MainRoute> {
                SettingsScreen(
                    config = config,
                    onBack = onExit,
                    onEditor = { stack.add(EditorRoute(it)) },
                    onWidgets = onEditWidgets,
                    onPractice = { stack.add(PracticeRoute) },
                    onWizard = { stack.add(WizardRoute) },
                    onGuide = { stack.add(GuideRoute) },
                )
            }
            entry<EditorRoute> { route -> TreeEditorScreen(route.tree, config, ::back) }
            entry<PracticeRoute> { PracticeScreen(config, ::back) }
            entry<GuideRoute> { WelcomeScreen(config.preferences.hand, firstRun = false, onDone = ::back) }
            entry<WizardRoute> { SetupWizard(config, firstRun = false, onClose = ::back) }
        },
    )
}
