package dev.kirie.launcher

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.kirie.launcher.billing.Ultimate
import dev.kirie.launcher.system.DefaultHome
import dev.kirie.launcher.system.WallpaperSetter
import dev.kirie.launcher.ui.DefaultHomePrompt
import dev.kirie.launcher.ui.LauncherRoot
import dev.kirie.launcher.widgets.KirieWidgetHost
import dev.kirie.launcher.widgets.WidgetBinder

/**
 * The home screen. Registered for the HOME intent in AndroidManifest.xml, so Android
 * offers Kirie as a home app and brings this activity back whenever Home is pressed.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val widgetHost by lazy { KirieWidgetHost.get(this) }
    private val widgetBinder by lazy { WidgetBinder(this, widgetHost) }

    /** Whether the "Make Kirie your home screen" card is showing. */
    private var showDefaultCard by mutableStateOf(false)
    private var defaultAskedAt = 0L
    private val askDefault = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Android answers at once, without showing anything, after the dialog was declined
        // twice: then open the home app settings page instead.
        if (!DefaultHome.isDefault(this) && SystemClock.elapsedRealtime() - defaultAskedAt < 700) {
            runCatching { startActivity(DefaultHome.settingsIntent()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw under the status and navigation bars, with light icons over the wallpaper.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        widgetBinder.restoreState(savedInstanceState?.getBundle("kirie.widgetBinding"))
        keepPhonesUpright(resources.configuration)

        // Back on the bare home screen does nothing (a launcher must never close itself).
        // Compose BackHandlers registered later (drawer, settings) take priority over this.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        if (savedInstanceState == null) handleSettingsShortcut(intent)
        // New wallpaper colours start this screen again, while the view model lives on with the old ones.
        viewModel.onColoursChanged(
            this,
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES,
        )

        setContent {
            LauncherRoot(
                viewModel,
                widgetBinder,
                DefaultHomePrompt(
                    show = showDefaultCard,
                    onSet = {
                        showDefaultCard = false
                        defaultAskedAt = SystemClock.elapsedRealtime()
                        val request = DefaultHome.requestIntent(this)
                        // The settings page (Android 8 and 9) answers a launch for a result at once, which
                        // would open it a second time: it is simply opened.
                        if (request.action == android.provider.Settings.ACTION_HOME_SETTINGS) {
                            runCatching { startActivity(request) }
                        } else {
                            runCatching { askDefault.launch(request) }
                                .onFailure { runCatching { startActivity(DefaultHome.settingsIntent()) } }
                        }
                    },
                    onLater = {
                        showDefaultCard = false
                        DefaultHome.snooze(this)
                    },
                ),
            )
        }
    }

    /**
     * The home grid is laid out for an upright phone; on its side the rows are too low for icons.
     * Tablets and unfolded phones (600dp or wider on their short side) turn freely.
     */
    private fun keepPhonesUpright(config: android.content.res.Configuration) {
        val wanted = if (config.smallestScreenWidthDp < 600) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (requestedOrientation != wanted) requestedOrientation = wanted
    }

    override fun onResume() {
        super.onResume()
        // Checked every time Kirie comes to the front, so it also clears once Kirie is chosen.
        showDefaultCard = DefaultHome.shouldPrompt(this)
        // A purchase made elsewhere, or a refund, is picked up here.
        Ultimate.get(this).refresh()
        WallpaperSetter.holdCentred(this, window.decorView.windowToken)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        WallpaperSetter.holdCentred(this, window.decorView.windowToken)
    }

    /** The "Kirie Settings" icon in app lists opens Kirie with its settings showing. */
    private fun handleSettingsShortcut(intent: Intent?) {
        // Match on the class name only: debug builds add ".debug" to the package name.
        if (intent?.component?.className?.endsWith(".SettingsShortcut") == true) viewModel.requestSettings()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        keepPhonesUpright(newConfig)
        viewModel.onColoursChanged(
            this,
            (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES,
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle("kirie.widgetBinding", widgetBinder.saveState())
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        // Widgets only update while their host listens.
        widgetHost.startListening()
    }

    override fun onStop() {
        super.onStop()
        widgetHost.stopListening()
    }

    @Deprecated("Widget binding and setup screens report back through the classic request-code results")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        widgetBinder.onActivityResult(requestCode, resultCode)
    }

    override fun onNewIntent(intent: Intent) {
        // Window focus tells us whether Kirie was already in front when Home was pressed.
        val alreadyInFront = hasWindowFocus()
        super.onNewIntent(intent)
        handleSettingsShortcut(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed(alreadyInFront)
        }
    }
}
