package dev.kirie.launcher.ui.home

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.ButtonTone
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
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

private class TourStep(val title: String, val body: String, val icon: ImageVector)

private val STEPS = listOf(
    TourStep("Swipe up for your apps", "Search finds apps, contacts, settings and the web too.", Icons.Rounded.KeyboardArrowUp),
    TourStep("Hold to change things", "Hold an empty spot for pages, widgets and themes. Hold an icon to move it.", Icons.Rounded.TouchApp),
    TourStep("Make it yours", "Icons, gestures, dock and drawer are all in Kirie Settings.", Icons.Rounded.Palette),
    TourStep("Set up your home screen", "Bring a backup from Nova, Lawnchair or Kirie, or start with the apps you use most.", Icons.Rounded.MoveToInbox),
)

/**
 * Four short cards on first start: how to reach apps, how to edit, where settings are, and
 * how to bring a home screen over from another launcher. Skip or Start closes it for good;
 * [onImport], [onMostUsed] and [onLooks] close it too, then start that.
 */
@Composable
fun WelcomeTourCard(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onImport: () -> Unit = {},
    onMostUsed: () -> Unit = {},
    onLooks: () -> Unit = {},
) {
    val colors = KirieTheme.colors
    var step by rememberSaveable { mutableIntStateOf(0) }
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.BottomCenter,
    ) {
        KirieSheet(
            modifier = Modifier
                .systemBarsPadding()
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(KirieMotion.spatial()) { it * dir / 4 } + fadeIn(KirieMotion.effects())) togetherWith
                            (slideOutHorizontally(KirieMotion.spatial()) { -it * dir / 4 } + fadeOut(KirieMotion.effects()))
                    },
                    label = "tour",
                ) { i -> StepPage(STEPS[i]) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 24.dp, bottom = 20.dp),
                ) {
                    STEPS.indices.forEach { i ->
                        Box(
                            Modifier
                                .height(8.dp)
                                .width(if (i == step) 24.dp else 8.dp)
                                .background(if (i == step) colors.accent else colors.line, CircleShape),
                        )
                    }
                }
                if (step < STEPS.lastIndex) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KirieButton("Skip", onDone, tone = ButtonTone.PLAIN)
                        KirieButton("Next", { step++ }, Modifier.weight(1f), tone = ButtonTone.FILLED)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KirieButton("Pick a starter look", { onDone(); onLooks() }, Modifier.fillMaxWidth())
                        KirieButton("Import a backup", { onDone(); onImport() }, Modifier.fillMaxWidth())
                        KirieButton("Add my most used apps", { onDone(); onMostUsed() }, Modifier.fillMaxWidth())
                        KirieButton("Start", onDone, Modifier.fillMaxWidth(), tone = ButtonTone.FILLED)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPage(step: TourStep) {
    val colors = KirieTheme.colors
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.size(88.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(step.icon, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(44.dp))
        }
        Text(
            step.title,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp, color = colors.ink),
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            step.body,
            // Two lines always, so the buttons stay put from card to card.
            minLines = 2,
            style = TextStyle(fontFamily = Brand, fontSize = 16.sp, lineHeight = 23.sp, color = colors.muted),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
