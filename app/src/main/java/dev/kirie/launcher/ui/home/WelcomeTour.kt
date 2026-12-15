package dev.kirie.launcher.ui.home

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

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

private class TourStep(val title: String, val body: String, val art: DrawScope.(Color, Color) -> Unit)

private val STEPS = listOf(
    TourStep("Swipe up for your apps", "Every app, with search for apps, contacts, settings and the web. Type and press Go to open the first match.") { ink, accent ->
        val w = size.width
        drawRoundRect(ink, Offset(w * 0.28f, w * 0.08f), androidx.compose.ui.geometry.Size(w * 0.44f, w * 0.84f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = Stroke(2.dp.toPx()))
        drawLine(accent, Offset(w * 0.5f, w * 0.78f), Offset(w * 0.5f, w * 0.36f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(accent, Offset(w * 0.5f, w * 0.36f), Offset(w * 0.42f, w * 0.46f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(accent, Offset(w * 0.5f, w * 0.36f), Offset(w * 0.58f, w * 0.46f), 3.dp.toPx(), StrokeCap.Round)
    },
    TourStep("Hold anywhere to edit", "Long-press the home screen for pages, widgets, wallpapers and themes. Long-press an icon to move it, or drop it on another to make a folder.") { ink, accent ->
        val w = size.width
        for (x in 0..2) for (y in 0..2) {
            val on = x == 1 && y == 1
            drawRoundRect(
                if (on) accent else ink,
                Offset(w * (0.18f + x * 0.24f), w * (0.18f + y * 0.24f)),
                androidx.compose.ui.geometry.Size(w * 0.16f, w * 0.16f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.04f),
                style = if (on) androidx.compose.ui.graphics.drawscope.Fill else Stroke(1.6.dp.toPx()),
            )
        }
        drawCircle(accent.copy(alpha = 0.25f), w * 0.2f, Offset(w * 0.5f, w * 0.5f))
    },
    TourStep("Make it yours", "Kirie Settings has gestures, icon packs and shapes, the dock, the drawer's look and more. Find it in the drawer or from the edit screen.") { ink, accent ->
        val w = size.width
        drawCircle(ink, w * 0.22f, Offset(w * 0.5f, w * 0.5f), style = Stroke(2.dp.toPx()))
        for (i in 0 until 8) {
            val a = Math.PI / 4 * i
            val c = Math.cos(a).toFloat()
            val s = Math.sin(a).toFloat()
            drawLine(ink, Offset(w * (0.5f + 0.22f * c), w * (0.5f + 0.22f * s)), Offset(w * (0.5f + 0.34f * c), w * (0.5f + 0.34f * s)), 2.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(accent, w * 0.09f, Offset(w * 0.5f, w * 0.5f))
    },
    TourStep("Bring your home screen", "Import a backup from Nova, Lawnchair or Kirie, or add the apps you use most. Both are also in Kirie Settings › Extras › Backup & import.") { ink, accent ->
        val w = size.width
        // A card sliding into a grid.
        for (x in 0..1) for (y in 0..1) {
            drawRoundRect(
                ink,
                Offset(w * (0.44f + x * 0.22f), w * (0.3f + y * 0.22f)),
                androidx.compose.ui.geometry.Size(w * 0.16f, w * 0.16f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.04f),
                style = Stroke(1.6.dp.toPx()),
            )
        }
        drawLine(accent, Offset(w * 0.1f, w * 0.5f), Offset(w * 0.36f, w * 0.5f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(accent, Offset(w * 0.36f, w * 0.5f), Offset(w * 0.28f, w * 0.42f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(accent, Offset(w * 0.36f, w * 0.5f), Offset(w * 0.28f, w * 0.58f), 3.dp.toPx(), StrokeCap.Round)
    },
)

/**
 * Four short cards on first start: how to reach apps, how to edit, where settings are, and
 * how to bring a home screen over from another launcher. Skip or Start closes it for good;
 * [onImport] and [onMostUsed] close it too, then start that.
 */
@Composable
fun WelcomeTourCard(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onImport: () -> Unit = {},
    onMostUsed: () -> Unit = {},
) {
    val colors = KirieTheme.colors
    var step by rememberSaveable { mutableIntStateOf(0) }
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.BottomCenter,
    ) {
        PaperSheet(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(Modifier.padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 14.dp)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally { it * dir / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it * dir / 4 } + fadeOut())
                    },
                    label = "tour",
                ) { i ->
                    val s = STEPS[i]
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, color = colors.ink))
                            Text(
                                s.body,
                                style = TextStyle(fontFamily = Gothic, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted),
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Box(
                            Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.well),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.size(64.dp)) { s.art(this, colors.ink, colors.accent) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        STEPS.indices.forEach { i ->
                            Box(
                                Modifier
                                    .height(6.dp)
                                    .width(if (i == step) 18.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (i == step) colors.accent else colors.line),
                            )
                        }
                    }
                    if (step < STEPS.lastIndex) {
                        TourButton("Skip", filled = false, onClick = onDone)
                        Spacer(Modifier.width(6.dp))
                        TourButton("Next", filled = true) { step++ }
                    }
                }
                if (step == STEPS.lastIndex) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    ) {
                        TourButton("Import", filled = false) { onDone(); onImport() }
                        TourButton("Most used", filled = false) { onDone(); onMostUsed() }
                        TourButton("Start", filled = true, onClick = onDone)
                    }
                }
            }
        }
    }
}

@Composable
private fun TourButton(label: String, filled: Boolean, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .then(if (filled) Modifier.background(colors.accent) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            label,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Gothic, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = if (filled) colors.onAccent else colors.ink),
        )
    }
}
