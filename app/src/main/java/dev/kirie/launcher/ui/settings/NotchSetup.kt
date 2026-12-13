package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/**
 * Walks the person through turning on Kirie's accessibility service, which the notch
 * screenshot gesture needs. Closes by itself once the service is on (see LookTab).
 */
@Composable
internal fun NotchSetupDialog(
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                Text(
                    "Finish setup",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = colors.ink),
                )
                Text(
                    "To catch a double-tap on the notch over any app, Kirie needs Android's accessibility " +
                        "permission. Kirie uses it only for this gesture: it doesn't read your screen or what you type.",
                    style = body(colors.muted),
                    modifier = Modifier.padding(top = 10.dp),
                )
                Step("一", "Tap Open Accessibility below.")
                Step("二", "Find Kirie notch gesture. It may be under Downloaded apps or Installed apps.")
                Step("三", "Turn it on and allow it. Then come back here.")
                Text(
                    "Switch greyed out, or a \"Restricted setting\" message? Android blocks this for apps " +
                        "installed from an APK. Tap App info, open the ⋮ menu, choose Allow restricted settings, then try again.",
                    style = body(colors.muted),
                    modifier = Modifier.padding(top = 14.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 20.dp),
                ) {
                    DialogButton("Open Accessibility", primary = true, onClick = onOpenAccessibility)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { DialogButton("App info", onClick = onOpenAppInfo) }
                        Box(Modifier.weight(1f)) { DialogButton("Not now", onClick = onDismiss) }
                    }
                }
            }
        }
    }
}

private fun body(color: Color) =
    TextStyle(fontFamily = Gothic, fontSize = 13.5.sp, lineHeight = 19.sp, color = color)

@Composable
private fun Step(numeral: String, text: String) {
    val colors = KirieTheme.colors
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 12.dp)) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(numeral, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.onAccent))
        }
        Text(text, style = body(colors.ink), modifier = Modifier.padding(start = 12.dp, top = 2.dp))
    }
}

@Composable
private fun DialogButton(label: String, primary: Boolean = false, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (primary) colors.accent else colors.well)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = Gothic,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = if (primary) colors.onAccent else colors.ink,
            ),
        )
    }
}
