package dev.kirie.launcher.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * Walks the person through turning on Kirie's accessibility service, which notch taps need,
 * including Android 13+'s "restricted setting" unlock for apps installed from an APK. The page
 * closes it once the service is on.
 */
@Composable
internal fun NotchSetupDialog(
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetDialog(
        "Allow notch taps",
        "They work over every app, so Android asks you first. Kirie only feels taps on the notch; it doesn't read your screen or what you type.",
        onDismiss = onDismiss,
    ) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            Step(1, "Open Accessibility below.")
            Step(2, "Find Kirie Launcher gestures, often under Downloaded apps.")
            Step(3, "Turn it on, allow it, and come back.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text("Android blocked it?", style = titleStyle(), modifier = Modifier.padding(top = 24.dp))
                Text(
                    "It does that for apps installed outside a store. Unlock it once:",
                    style = supportingStyle(),
                    modifier = Modifier.padding(top = 2.dp),
                )
                Step(1, "Try to turn it on and close the warning. The unlock only appears after that.")
                Step(2, "Open App info below, then ⋮ at the top right.")
                Step(3, "Choose Allow restricted settings.")
                Step(4, "Turn on Kirie Launcher gestures in Accessibility.")
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp)) {
            PillButton("Open Accessibility", onOpenAccessibility, Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("App info", onOpenAppInfo, Modifier.weight(1f), primary = false)
                PillButton("Not now", onDismiss, Modifier.weight(1f), primary = false)
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String) {
    val colors = KirieTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
        Box(Modifier.size(32.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Text("$number", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.onAccentSoft))
        }
        Text(text, style = titleStyle().copy(fontWeight = FontWeight.Normal, fontSize = 15.sp), modifier = Modifier.padding(start = 14.dp))
    }
}
