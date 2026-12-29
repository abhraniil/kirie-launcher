package dev.kirie.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A low sheet of one-tap looks over the home screen, so each one can be tried and seen at once
 * behind it. Only the look changes (see [ThemePreset]), and the wallpaper if asked to; Undo puts
 * back the look from before the sheet was opened, not the wallpaper.
 */
@Composable
fun ThemesPanel(
    settings: LauncherSettings,
    apps: List<AppInfo>,
    onApply: (ThemePreset) -> Unit,
    onStandard: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    val inUse = ThemePreset.ALL.firstOrNull { it.matches(settings) }
    KirieSheet(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(Modifier.navigationBarsPadding().padding(top = 20.dp, bottom = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Themes",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.5).sp, color = colors.ink),
                    modifier = Modifier.weight(1f),
                )
                if (canUndo) KirieIconButton(Icons.AutoMirrored.Rounded.Undo, "Undo", onUndo)
                KirieIconButton(Icons.Rounded.Tune, "More look settings", onMore)
                KirieIconButton(Icons.Rounded.Close, "Close themes", onClose)
            }
            Text(
                inUse?.description ?: "Each one with your own apps. Tap one to try it.",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted),
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeGrid(settings, apps, onApply)
                ThemeExtras(settings, onStandard, Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}
