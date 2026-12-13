package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/** Every app with a paper switch: on means hidden from the drawer and search. */
@Composable
internal fun HiddenAppsDialog(
    apps: List<AppInfo>,
    hidden: Set<String>,
    onToggle: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    // Hidden apps first, then the rest A to Z.
    val sorted = apps.sortedBy { it.key !in hidden }
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp)) {
                Text("Hidden apps", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))
                Text(
                    "Hidden apps stay installed and keep any home-screen icons; they just leave the drawer and search.",
                    style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, lineHeight = 18.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                )
                LazyColumn(Modifier.heightIn(max = 440.dp).padding(top = 6.dp)) {
                    items(sorted, key = { it.key }) { app ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                SwitchRow(app.label, if (app.key in hidden) "Hidden" else "Shown", app.key in hidden) { onToggle(app, it) }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    TextAction("Done", onDismiss)
                }
            }
        }
    }
}
