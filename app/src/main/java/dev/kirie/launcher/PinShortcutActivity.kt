package dev.kirie.launcher

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.activity.ComponentActivity
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.LayoutRepository
import dev.kirie.launcher.data.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles "Add to home screen" from other apps (for example a website from the browser, or a
 * contact). Android sends the request to the default home app; Kirie accepts it and puts the
 * shortcut in the first free cell. There is no screen: it closes straight away.
 */
class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = try {
            launcherApps.getPinItemRequest(intent)
        } catch (e: Exception) {
            null
        }
        val info = request?.shortcutInfo
        if (request == null || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT || info == null || !request.isValid) {
            finish()
            return
        }
        lifecycleScope.launch {
            val accepted = try {
                request.accept()
            } catch (e: Exception) {
                false
            }
            if (accepted) {
                val settings = SettingsRepository(this@PinShortcutActivity).settings.first()
                val serial = getSystemService(UserManager::class.java).getSerialNumberForUser(info.userHandle)
                LayoutRepository(this@PinShortcutActivity).update { layout ->
                    // Every stored app counts as installed here; the home screen tidies stale ones later.
                    val live = layout.items.filterIsInstance<HomeItem.App>().map { it.appKey }.toSet()
                    val slot = LayoutOps.firstFreeHomeSlot(layout, settings.gridColumns, settings.gridRows, live)
                    val item = HomeItem.Shortcut(info.`package`, info.id, serial, (info.shortLabel ?: info.id).toString(), slot)
                    LayoutOps.add(layout, item, slot, settings.gridColumns, settings.gridRows, live)
                }
                Toast.makeText(this@PinShortcutActivity, "Added to home screen", Toast.LENGTH_SHORT).show()
            }
            setResult(if (accepted) Activity.RESULT_OK else Activity.RESULT_CANCELED)
            finish()
        }
    }
}
