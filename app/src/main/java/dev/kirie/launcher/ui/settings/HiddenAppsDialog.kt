package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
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
) = AppSwitchDialog(
    title = "Hidden apps",
    description = "Hidden apps stay installed and keep any home-screen icons; they just leave the drawer and search.",
    apps = apps,
    chosen = hidden,
    onText = "Hidden",
    offText = "Shown",
    onToggle = onToggle,
    onDismiss = onDismiss,
)

/** Every app with a paper switch, chosen apps first. */
@Composable
internal fun AppSwitchDialog(
    title: String,
    description: String,
    apps: List<AppInfo>,
    chosen: Set<String>,
    onText: String,
    offText: String,
    onToggle: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    // Order is fixed when the dialog opens, so rows don't jump while switching.
    val sorted = remember(apps) { apps.sortedBy { it.key !in chosen } }
    AppListDialog(title, description, onDismiss) {
        items(sorted, key = { it.key }) { app ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    SwitchRow(app.label, if (app.key in chosen) onText else offText, app.key in chosen) { onToggle(app, it) }
                }
            }
        }
    }
}

/** Every app as a tappable row; tapping one picks it and closes the dialog. */
@Composable
internal fun AppPickerDialog(
    title: String,
    apps: List<AppInfo>,
    selected: String?,
    onPick: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    AppListDialog(title, null, onDismiss) {
        items(apps, key = { it.key }) { app ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        onPick(app)
                        onDismiss()
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    app.label,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = colors.ink),
                )
                if (app.key == selected) {
                    Text("✓", style = TextStyle(fontFamily = Gothic, fontSize = 16.sp, color = colors.accent), modifier = Modifier.padding(end = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun AppListDialog(
    title: String,
    description: String?,
    onDismiss: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp)) {
                Text(title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))
                if (description != null) {
                    Text(
                        description,
                        style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, lineHeight = 18.sp, color = colors.muted),
                        modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 440.dp).padding(top = 6.dp), content = content)
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    TextAction("Close", onDismiss)
                }
            }
        }
    }
}
