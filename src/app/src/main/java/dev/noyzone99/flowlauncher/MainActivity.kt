package dev.noyzone99.flowlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.noyzone99.flowlauncher.ui.common.LauncherEnvironment
import dev.noyzone99.flowlauncher.ui.common.SystemBars
import dev.noyzone99.flowlauncher.ui.home.HomeMode
import dev.noyzone99.flowlauncher.ui.home.HomeRequest
import dev.noyzone99.flowlauncher.ui.home.LauncherScreen
import dev.noyzone99.flowlauncher.ui.setup.SetupWizard
import dev.noyzone99.flowlauncher.ui.setup.WelcomeScreen
import dev.noyzone99.flowlauncher.ui.theme.isDarkTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** The Home of the device. */
class MainActivity : ComponentActivity() {
    private val requests = Channel<HomeRequest>(Channel.CONFLATED)
    private val pendingRequests = requests.receiveAsFlow()

    /** Receives the outcome of the configuration activity of a widget. */
    var onWidgetConfigured: ((Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent {
            LauncherEnvironment(services) { config ->
                Crossfade(config.preferences.setupCompleted, label = "setup") { ready ->
                    if (ready) {
                        LauncherScreen(config, pendingRequests)
                    } else {
                        SystemBars(darkIcons = !isDarkTheme(config.preferences.themeMode))
                        var welcomed by rememberSaveable { mutableStateOf(false) }
                        AnimatedContent(welcomed, label = "first run") { ready ->
                            if (ready) {
                                SetupWizard(config, firstRun = true, onClose = {})
                            } else {
                                WelcomeScreen(config.preferences.hand, firstRun = true, onDone = { welcomed = true })
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        services.widgets.startListening()
        services.notifications.refresh()
    }

    override fun onStop() {
        services.widgets.stopListening()
        super.onStop()
    }

    @Deprecated("Required by AppWidgetHost, which has no activity result contract")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) onWidgetConfigured?.invoke(resultCode == RESULT_OK)
    }

    private fun handle(intent: Intent) {
        val name = intent.getStringExtra(EXTRA_EDIT)
        val mode = HomeMode.entries.firstOrNull { it.name == name }
        requests.trySend(if (name == EDIT_FLOW) HomeRequest.EditFlow else if (mode == null) HomeRequest.Reset else HomeRequest.Edit(mode))
    }

    companion object {
        const val REQUEST_CONFIGURE_WIDGET = 4107

        /** Settings of a widget already placed: whatever the result, it stays where it is. */
        const val REQUEST_WIDGET_SETTINGS = 4108

        /** Name of the [HomeMode] to open, or [EDIT_FLOW]. */
        const val EXTRA_EDIT = "dev.noyzone99.flowlauncher.EDIT"
        const val EDIT_FLOW = "Flow"
    }
}
