package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings

/** Mindful pause: for how long, how often a day is enough, and the apps that wait. */
@Composable
internal fun MindfulTopic(s: LauncherSettings, onChange: Change, apps: List<AppInfo>, open: (String) -> Unit) {
    val count = apps.count { it.key in s.mindfulApps }
    Section("Mindful pause", keywords = "limit wellbeing breathe") {
        if (inSearch()) ActionRow("Apps that wait", onClick = { open("mindful") }, value = if (count == 0) "None" else counted(count, "app"))
        else NoteText("Apps you pick open after a short breath, so you can change your mind.")
        SegmentedRow("Seconds to wait", LauncherSettings.MINDFUL_SECONDS, s.mindfulSeconds, { "$it" }, { v -> onChange { it.copy(mindfulSeconds = v) } })
        SegmentedRow(
            "Opens a day",
            LauncherSettings.MINDFUL_LIMITS,
            s.mindfulDailyLimit,
            { if (it == 0) "Any" else "$it" },
            { v -> onChange { it.copy(mindfulDailyLimit = v) } },
            description = if (s.mindfulDailyLimit == 0) "" else "Then the wait is longer",
        )
        AppGrid(
            apps, s.mindfulApps,
            onTap = { app -> onChange { it.copy(mindfulApps = if (app.key in it.mindfulApps) it.mindfulApps - app.key else it.mindfulApps + app.key) } },
            onText = "Waits first", offText = "Opens at once",
        )
    }
}
