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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** Mindful pause: what it is, which apps wait, for how long, and how often a day is enough. */
@Composable
internal fun MindfulPage(s: LauncherSettings, onChange: Change, apps: List<AppInfo>) {
    var choosing by remember { mutableStateOf(false) }
    val chosen = remember(apps, s.mindfulApps) { apps.filter { it.key in s.mindfulApps } }
    if (LocalPageTitle.current != null) MindfulHero(s.mindfulSeconds, chosen) { choosing = true }
    Section("Mindful pause", keywords = "limit wellbeing breathe") {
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
                description = if (s.mindfulDailyLimit == 0) "" else "For each app. After that the wait is longer.",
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

/** How many chosen apps show under the circle. */
private const val HERO_APPS = 6

/** A circle that breathes, with the seconds in it, over the apps that wait (or a way to choose them). */
@Composable
private fun MindfulHero(seconds: Int, chosen: List<AppInfo>, onChoose: () -> Unit) {
    val colors = KirieTheme.colors
    // Read only while drawing.
    val breath = rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .background(colors.accentSoft, KirieShapes.Card)
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Box(Modifier.size(148.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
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
            Text("$seconds", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = colors.onAccent))
        }
        Text(
            "A breath before the apps that pull you in",
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = colors.onAccentSoft),
            modifier = Modifier.padding(top = 16.dp),
        )
        if (chosen.isEmpty()) {
            PillButton("Choose apps", onChoose, Modifier.padding(top = 18.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 18.dp).clearAndSetSemantics { }) {
                chosen.take(HERO_APPS).forEach { app -> Image(app.icon, contentDescription = null, modifier = Modifier.size(36.dp)) }
            }
        }
    }
}
