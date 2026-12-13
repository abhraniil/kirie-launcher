package dev.kirie.launcher.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.settings.Seal
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/** A small paper card offering to make Kirie the phone's home app. */
@Composable
fun DefaultHomeCard(onSet: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    PaperSheet(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(start = 20.dp, end = 10.dp, top = 18.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Seal(size = 26.dp)
                Text(
                    "Make Kirie your home screen",
                    style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = colors.ink),
                )
            }
            Text(
                "Kirie isn't your default home app yet, so the Home button still opens your old launcher.",
                style = TextStyle(fontFamily = Gothic, fontSize = 13.5.sp, lineHeight = 19.sp, color = colors.muted),
                modifier = Modifier.padding(top = 8.dp, end = 10.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Spacer(Modifier.weight(1f))
                TextAction("Not now", onLater)
                TextAction("Set as default", color = colors.accent, onClick = onSet)
            }
        }
    }
}
