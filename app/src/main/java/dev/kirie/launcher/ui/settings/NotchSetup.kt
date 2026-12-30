package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * How to turn on Kirie's accessibility service, which notch taps need, right on their page, with
 * Android 13+'s "restricted setting" unlock for apps installed from an APK behind a second row.
 */
@Composable
internal fun NotchSetup(onOpenAccessibility: () -> Unit, onOpenAppInfo: () -> Unit) {
    val colors = KirieTheme.colors
    var blocked by rememberSaveable { mutableStateOf(false) }
    // The unlock is for APKs installed by hand, so an install from Play doesn't mention it.
    val context = LocalContext.current
    val sideloaded = remember {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || runCatching {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        }.getOrNull() != "com.android.vending"
    }
    Column(Modifier.padding(horizontal = 4.dp).padding(top = 12.dp, bottom = 8.dp)) {
        Text("One step left", style = titleStyle().copy(fontWeight = FontWeight.Bold))
        Text(
            "Turn on Kirie Launcher gestures in Accessibility. Kirie uses it for taps on the notch and for the actions you choose for them or for home-screen gestures; it doesn't read your screen or what you type.",
            style = supportingStyle(),
            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PillButton("Open Accessibility", onOpenAccessibility)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && sideloaded && !blocked) TextAction("Android blocks it") { blocked = true }
        }
        if (blocked) {
            Text(
                "Android does that for apps installed outside a store. Open App info, then ⋮ at the top right, and choose Allow restricted settings. It only shows after you have tried to turn the service on once.",
                style = supportingStyle().copy(color = colors.ink),
                modifier = Modifier.padding(top = 14.dp, bottom = 12.dp),
            )
            PillButton("Open App info", onOpenAppInfo, primary = false)
        }
    }
}
