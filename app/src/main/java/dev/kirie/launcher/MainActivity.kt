package dev.kirie.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dev.kirie.launcher.ui.LauncherRoot

/**
 * The home screen. Registered for the HOME intent in AndroidManifest.xml, so Android
 * offers Kirie as a home app and brings this activity back whenever Home is pressed.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw under the status and navigation bars, with light icons over the wallpaper.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // Back on the bare home screen does nothing (a launcher must never close itself).
        // Compose BackHandlers registered later (drawer, settings) take priority over this.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent { LauncherRoot(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        // Window focus tells us whether Kirie was already in front when Home was pressed.
        val alreadyInFront = hasWindowFocus()
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed(alreadyInFront)
        }
    }
}
