package dev.noyzone99.flowlauncher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import dev.noyzone99.flowlauncher.ui.common.LauncherEnvironment
import dev.noyzone99.flowlauncher.ui.home.HomeMode
import dev.noyzone99.flowlauncher.ui.home.HomeRequest
import dev.noyzone99.flowlauncher.ui.home.LauncherScreen
import dev.noyzone99.flowlauncher.ui.setup.SetupWizard
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** The Home of the device. */
class MainActivity : ComponentActivity() {
    private val requests = Channel<HomeRequest>(Channel.CONFLATED)
    private val pendingRequests = requests.receiveAsFlow()

    /** Receives the outcome of the configuration activity of a widget. */
    var onWidgetConfigured: ((Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        handle(intent)
        setContent {
            LauncherEnvironment(services) { config ->
                Crossfade(config.preferences.setupCompleted, label = "setup") { ready ->
                    if (ready) LauncherScreen(config, pendingRequests) else SetupWizard(config, firstRun = true, onClose = {})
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
        val mode = intent.getStringExtra(EXTRA_EDIT)?.let { name -> HomeMode.entries.firstOrNull { it.name == name } }
        requests.trySend(if (mode == null) HomeRequest.Reset else HomeRequest.Edit(mode))
    }

    companion object {
        const val REQUEST_CONFIGURE_WIDGET = 4107

        /** Name of the [HomeMode] to open. */
        const val EXTRA_EDIT = "dev.noyzone99.flowlauncher.EDIT"
    }
}
