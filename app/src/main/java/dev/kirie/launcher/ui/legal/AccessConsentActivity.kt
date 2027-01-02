package dev.kirie.launcher.ui.legal

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.MostUsedApps
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Says what Kirie will do with a powerful kind of access, and asks, before Android's settings
 * page for it opens (Google Play's "prominent disclosure and consent"). Only "Agree" goes on;
 * Back, a tap outside and "Not now" do nothing.
 */
class AccessConsentActivity : ComponentActivity() {
    enum class Access(val title: String, val text: String) {
        ACCESSIBILITY(
            "Kirie's accessibility service",
            "Kirie uses Android's AccessibilityService API to feel taps on the camera notch over other apps, " +
                "and to run the action you choose for a notch tap or a home-screen gesture: torch, screenshot, " +
                "lock screen, notifications, quick settings, recent apps or the power menu." +
                "\n\nIt does not read what is on your screen or what you type, " +
                "and it collects and sends nothing.",
        ),
        NOTIFICATIONS(
            "Notification access",
            "Kirie reads your notifications to put dots on app icons, preview them in an icon's menu and " +
                "show what is playing. With the Notifications widget, it also lists them on your home screen " +
                "and sends the replies you type through the app they came from." +
                "\n\nThey stay on your phone. Notifications are held in memory only. The last song Now playing " +
                "showed (title, artist, cover and app) is kept in Kirie's cache, so it stays after the player closes.",
        ),
        USAGE(
            "Usage access",
            "Kirie reads which apps you use and for how long, to show Screen time and pick your most-used " +
                "apps. It stays on your phone.",
        ),
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Clear bars, as on the home screen behind: this window's old theme paints a black strip there.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val access = Access.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_ACCESS) } ?: return finish()
        setContent {
            KirieTheme {
                val cancel = remember { { finish() } }
                FormDialog(
                    title = access.title,
                    onDismiss = cancel,
                    done = "Agree",
                    onDone = {
                        agree(this, access)
                        when (access) {
                            Access.ACCESSIBILITY -> SystemActions.showAccessibilitySettings(this)
                            Access.NOTIFICATIONS -> SystemActions.showNotificationAccess(this)
                            Access.USAGE -> MostUsedApps.showAccessSettings(this)
                        }
                        finish()
                    },
                    side = { TextAction("Not now", cancel) },
                ) {
                    Text(access.text, style = TextStyle(fontFamily = Brand, fontSize = 15.sp, lineHeight = 21.sp, color = KirieTheme.colors.ink))
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ACCESS = "access"

        private fun prefs(context: Context) = context.getSharedPreferences("access_consent", Context.MODE_PRIVATE)

        private fun agree(context: Context, access: Access) = prefs(context).edit().putBoolean(access.name, true).apply()

        /**
         * Whether the person pressed Agree on this disclosure. Accessibility can be turned on straight
         * from Android's settings, so the service waits for this before it does anything.
         */
        fun agreed(context: Context, access: Access): Boolean = prefs(context).getBoolean(access.name, false)

        fun listen(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
            prefs(context).registerOnSharedPreferenceChangeListener(listener)

        fun stopListening(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
            prefs(context).unregisterOnSharedPreferenceChangeListener(listener)

        fun ask(context: Context, access: Access) = context.startActivity(
            Intent(context, AccessConsentActivity::class.java).putExtra(EXTRA_ACCESS, access.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
