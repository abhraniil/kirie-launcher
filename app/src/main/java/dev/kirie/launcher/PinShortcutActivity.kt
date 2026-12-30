package dev.kirie.launcher

import android.app.Activity
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.LayoutOps
import dev.kirie.launcher.data.LayoutRepository
import dev.kirie.launcher.data.SettingsRepository
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.common.LocalSettingsTheme
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Handles "Add to home screen" from other apps (for example a website from the browser, or a
 * contact). Android sends the request to the default home app; Kirie asks first, so no app can
 * put icons on the home screen unnoticed, then puts the shortcut in the first free cell.
 */
class PinShortcutActivity : ComponentActivity() {
    private var adding = false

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
        val label = (info.shortLabel ?: info.id).toString()
        val from = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(info.`package`, 0)).toString()
        }.getOrDefault(info.`package`)
        val icon = runCatching {
            val side = (48 * resources.displayMetrics.density).toInt()
            launcherApps.getShortcutIconDrawable(info, resources.displayMetrics.densityDpi)?.toBitmap(side, side)?.asImageBitmap()
        }.getOrNull()
        val settings = SettingsRepository(this).settings
        setResult(Activity.RESULT_CANCELED)

        setContent {
            val theme by produceState<SettingsTheme?>(null) { settings.map { it.settingsTheme }.collect { value = it } }
            val chosen = theme ?: return@setContent
            KirieTheme {
                CompositionLocalProvider(LocalSettingsTheme provides chosen) {
                    val cancel = remember { { finish() } }
                    FormDialog(
                        title = "Add to home screen?",
                        onDismiss = cancel,
                        done = "Add",
                        onDone = {
                            if (!adding) {
                                adding = true
                                add(request, info)
                            }
                        },
                        side = { TextAction("Cancel", cancel) },
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            icon?.let { Image(it, contentDescription = null, Modifier.size(48.dp)) }
                            Column {
                                Text(
                                    label,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = KirieTheme.colors.ink),
                                )
                                Text(
                                    "From $from",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Brand, fontSize = 13.sp, color = KirieTheme.colors.ink),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun add(request: LauncherApps.PinItemRequest, info: ShortcutInfo) {
        lifecycleScope.launch {
            val accepted = try {
                request.isValid && request.accept()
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
                setResult(Activity.RESULT_OK)
            }
            finish()
        }
    }
}
