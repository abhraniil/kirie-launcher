package dev.kirie.launcher.ui.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.ButtonTone
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/** Whether the first-run tour should show: only once, and only on a fresh install. */
object WelcomeTour {
    private const val PREFS = "kirie_welcome"
    private const val SEEN = "seen"

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(SEEN, false)) return false
        // People updating from an older Kirie already know their way round: mark it seen for them.
        val fresh = try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.firstInstallTime == info.lastUpdateTime
        } catch (e: Exception) {
            false
        }
        if (!fresh) markSeen(context)
        return fresh
    }

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SEEN, true).apply()
    }
}

/** The first choice sits over the actual home screen. */
@Composable
fun WelcomeSheet(onStartFresh: () -> Unit, onImport: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.BottomCenter,
    ) {
        KirieSheet(Modifier.systemBarsPadding().padding(16.dp).widthIn(max = 440.dp).fillMaxWidth()) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(40.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MoveToInbox, null, tint = colors.onAccentSoft, modifier = Modifier.size(24.dp))
                }
                Text("Welcome to Kirie", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = colors.ink))
                Text("Use a backup from Nova, Lawnchair or Kirie.", style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted))
                KirieButton("Import a layout", onImport, Modifier.padding(top = 8.dp).fillMaxWidth(), tone = ButtonTone.FILLED)
                KirieButton("Start fresh", onStartFresh, Modifier.fillMaxWidth())
            }
        }
    }
}
