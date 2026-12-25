package dev.kirie.launcher.ui.settings

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** Mindful pause: what it is, which apps wait, for how long, and how often a day is enough. */
@Composable
internal fun MindfulTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    var choosing by remember { mutableStateOf(false) }
    val chosen = remember(apps, s.mindfulApps) { apps.filter { it.key in s.mindfulApps } }
    Section("Mindful", keywords = "pause limit wellbeing breathe") {
        ActionRow(
            "Apps that wait", "", { choosing = true },
            value = when (chosen.size) {
                0 -> "None"
                1, 2 -> chosen.joinToString(", ") { it.label }
                else -> "${chosen[0].label}, ${chosen[1].label} and ${chosen.size - 2} more"
            },
            icon = Icons.Rounded.Apps,
        )
        if (chosen.isNotEmpty()) {
            SegmentedRow("Seconds to wait", LauncherSettings.MINDFUL_SECONDS, s.mindfulSeconds, { "$it" }, { v -> onChange { it.copy(mindfulSeconds = v) } })
            SegmentedRow(
                "Opens a day",
                LauncherSettings.MINDFUL_LIMITS,
                s.mindfulDailyLimit,
                { if (it == 0) "Any" else "$it" },
                { v -> onChange { it.copy(mindfulDailyLimit = v) } },
                description = if (s.mindfulDailyLimit == 0) "" else "Then the wait is longer",
            )
        }
    }
    if (choosing) {
        AppSwitchDialog(
            title = "Apps that wait",
            description = "You can still open them, after a moment.",
            apps = apps,
            chosen = s.mindfulApps,
            onText = "Waits first",
            offText = "Opens at once",
            onToggle = { app, on -> onChange { it.copy(mindfulApps = if (on) it.mindfulApps + app.key else it.mindfulApps - app.key) } },
            onDismiss = { choosing = false },
        )
    }
}

/** How many chosen apps show beside the circle. */
private const val HERO_APPS = 5

/** What the page's preview shows: a circle that breathes, with the seconds in it, and the apps that wait. */
@Composable
internal fun MindfulPreview(s: LauncherSettings, apps: List<AppInfo>) {
    val colors = KirieTheme.colors
    val chosen = remember(apps, s.mindfulApps) { apps.filter { it.key in s.mindfulApps } }
    // Read only while drawing.
    val breath = rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(previewHeight())
            .background(colors.accentSoft, KirieShapes.Card)
            .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)
            .clearAndSetSemantics { },
    ) {
        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            // The outer rings are fainter and travel further, like a breath spreading.
            for (ring in 2 downTo 0) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = 0.5f + ring * 0.08f + (0.06f + ring * 0.12f) * breath.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .background(colors.accent.copy(alpha = if (ring == 0) 1f else 0.34f - ring * 0.1f), CircleShape),
                )
            }
            Text("${s.mindfulSeconds}", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = colors.onAccent))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                "A breath before the apps that pull you in",
                style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, color = colors.onAccentSoft),
            )
            if (chosen.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 12.dp)) {
                    chosen.take(HERO_APPS).forEach { app -> Image(app.icon, contentDescription = null, modifier = Modifier.size(28.dp)) }
                }
            }
        }
    }
}
