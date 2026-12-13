package dev.kirie.launcher.ui.common

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho
import kotlinx.coroutines.delay

/**
 * Mindful pause: before an app the person chose opens, a short countdown on paper and how often
 * they opened it today. "Open anyway" wakes up when the countdown ends; "Not now" is always there.
 */
@Composable
fun MindfulPause(
    app: AppInfo,
    opensToday: Int,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    seconds: Int = PAUSE_SECONDS,
) {
    val colors = KirieTheme.colors
    var left by rememberSaveable(app.key) { mutableIntStateOf(seconds) }
    LaunchedEffect(app.key) {
        while (left > 0) {
            delay(1000)
            left--
        }
    }
    Dialog(onDismissRequest = onCancel) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(48.dp))
                Text(
                    "A breath first",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink),
                    modifier = Modifier.padding(top = 14.dp),
                )
                Text(
                    when (opensToday) {
                        0 -> "You haven't opened ${app.label} yet today."
                        1 -> "You opened ${app.label} once today."
                        else -> "You opened ${app.label} $opensToday times today."
                    },
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    if (left > 0) "$left" else "·",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, color = colors.accent),
                    modifier = Modifier.padding(top = 10.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    PauseButton("Not now", filled = true, enabled = true, onClick = onCancel, modifier = Modifier.weight(1f))
                    PauseButton("Open anyway", filled = false, enabled = left == 0, onClick = onOpen, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PauseButton(label: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = KirieTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 46.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(if (filled) colors.accent else colors.well)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Text(
            label,
            style = TextStyle(
                fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                color = if (filled) colors.onAccent else colors.ink,
            ),
        )
    }
}

const val PAUSE_SECONDS = 5
