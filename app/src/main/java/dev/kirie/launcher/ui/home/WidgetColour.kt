package dev.kirie.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.WidgetTone
import dev.kirie.launcher.ui.common.LocalIconStyle
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** The look of a card in a colour of its own; null for [WidgetTone.AUTO], which every widget decides for itself. */
@Composable
internal fun toneLook(tone: WidgetTone): WidgetLook? {
    val accent = KirieTheme.colors.accent
    val lightWallpaper = LocalIconStyle.current.darkLabels
    return remember(tone, accent, lightWallpaper) { plainLook(tone, accent, lightWallpaper) }
}

/** Greys without a hint of the accent, and the accent itself only for what stands out. */
internal fun plainLook(tone: WidgetTone, accent: Color, lightWallpaper: Boolean): WidgetLook? {
    val onLight = tone == WidgetTone.WHITE || (tone == WidgetTone.CLEAR && lightWallpaper)
    val tonal = tonalLook(accent, dark = !onLight)
    return when (tone) {
        WidgetTone.AUTO -> null
        WidgetTone.WHITE -> WidgetLook(
            fill = SolidColor(Color.White), bright = Color(0xFF111113), dim = Color(0xFF5F6066), faint = Color(0xFFE9E9EC),
            strong = tonal.strong, onStrong = Color.White, soft = Color(0xFFF1F1F3), container = Color(0xFFD6D6DB), dark = false,
        )
        WidgetTone.BLACK -> WidgetLook(
            fill = SolidColor(Color(0xFF0C0C0E)), bright = Color.White, dim = Color(0xFFA9AAB0), faint = Color(0xFF29292D),
            strong = tonal.strong, onStrong = tonal.onStrong, soft = Color(0xFF1F1F23), container = Color(0xFF424249), dark = true,
        )
        // See-through, so everything on it is one plain ink that reads on the wallpaper.
        WidgetTone.CLEAR -> {
            val ink = if (onLight) Color(0xFF111113) else Color.White
            val pane = if (onLight) Color.White.copy(alpha = 0.46f) else Color.Black.copy(alpha = 0.34f)
            WidgetLook(
                fill = SolidColor(pane), bright = ink, dim = ink.copy(alpha = 0.84f), faint = ink.copy(alpha = 0.18f),
                strong = ink, onStrong = if (onLight) Color.White else Color(0xFF111113), soft = ink.copy(alpha = 0.12f), container = ink.copy(alpha = 0.32f), dark = !onLight,
            )
        }
    }
}

private fun toneName(tone: WidgetTone) = when (tone) {
    WidgetTone.AUTO -> "Auto"
    WidgetTone.WHITE -> "White"
    WidgetTone.BLACK -> "Black"
    WidgetTone.CLEAR -> "Clear"
}

/** Four small cards to choose from; the widget changes at once behind the dialog. */
@Composable
internal fun WidgetColourDialog(tone: WidgetTone, onPick: (WidgetTone) -> Unit, onDismiss: () -> Unit) {
    // Drawn as on the home screen, whose colours the sheet doesn't have.
    val home = KirieTheme.colors
    val looks = WidgetTone.entries.associateWith { toneLook(it) ?: tonalLook(home.accent, home.dark) }
    WidgetDialog("Widget colour", onDismiss) {
        val colors = KirieTheme.colors
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            WidgetTone.entries.forEach { option ->
                val on = option == tone
                Column(
                    Modifier.weight(1f).clip(KirieShapes.Inner).selectable(on, role = Role.RadioButton) { onPick(option) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ToneSwatch(option, looks.getValue(option), on)
                    Text(toneName(option), maxLines = 1, style = rowText(if (on) colors.ink else colors.muted).copy(fontSize = 14.sp), modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        NoteText(if (tone == WidgetTone.AUTO) "Auto takes its colour from the wallpaper." else "Only this widget changes.")
    }
}

@Composable
private fun ToneSwatch(tone: WidgetTone, look: WidgetLook, selected: Boolean) {
    val colors = KirieTheme.colors
    // As on a dark or light wallpaper: a see-through card needs something behind it.
    val shape = RoundedCornerShape(18.dp)
    val behind = if (LocalIconStyle.current.darkLabels) listOf(Color(0xFFDDE1E8), Color(0xFFB9C0CC)) else listOf(Color(0xFF8A93A3), Color(0xFF4C5361))
    Box(Modifier.size(64.dp).then(if (selected) Modifier.border(2.dp, colors.accent, RoundedCornerShape(22.dp)) else Modifier).padding(5.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(54.dp).clip(shape)
                .then(if (tone == WidgetTone.CLEAR) Modifier.background(Brush.verticalGradient(behind)) else Modifier)
                .background(look.fill)
                .border(1.dp, colors.line, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text("12", style = widgetText(20.dp.numeral(), look.bright, FontWeight.Bold))
            Box(Modifier.offset(x = 17.dp, y = (-17).dp).size(7.dp).background(look.strong, CircleShape))
        }
    }
}
