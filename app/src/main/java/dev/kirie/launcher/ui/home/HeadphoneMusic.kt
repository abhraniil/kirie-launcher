package dev.kirie.launcher.ui.home

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.LiveBounds
import dev.kirie.launcher.ui.common.liveBounds
import dev.kirie.launcher.ui.common.rememberLiveBounds
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Whether something to listen on is connected: wired, USB or Bluetooth headphones (Android counts a
 * Bluetooth speaker the same way). Needs no permission.
 */
@Composable
fun rememberHeadphones(): Boolean {
    val context = LocalContext.current
    var connected by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun look() {
            connected = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = look()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = look()
        }
        look()
        audio.registerAudioDeviceCallback(callback, null)
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }
    return connected
}

/** The music apps that come up over the dock while headphones are on (Ultimate). */
@Composable
fun HeadphoneBar(apps: List<AppInfo>, onOpen: (AppInfo, Rect) -> Unit, onEdit: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    KirieSheet(modifier = modifier, shape = RoundedCornerShape(28.dp), opacity = 0.96f) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Headphones, contentDescription = "Headphones connected", tint = colors.accent, modifier = Modifier.size(22.dp))
            apps.forEach { app ->
                val here: LiveBounds = rememberLiveBounds()
                Image(
                    app.homeIcon,
                    contentDescription = app.label,
                    modifier = Modifier.size(44.dp).liveBounds(here).clickable(onClickLabel = "Open ${app.label}") { onOpen(app, here.current()) },
                )
            }
            KirieIconButton(Icons.Rounded.Edit, "Choose music apps", onEdit)
            KirieIconButton(Icons.Rounded.Close, "Hide", onClose)
        }
    }
}
