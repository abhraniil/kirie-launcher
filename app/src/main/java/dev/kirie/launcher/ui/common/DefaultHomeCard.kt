package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/** A small card offering to make Kirie the phone's home app. */
@Composable
fun DefaultHomeCard(onSet: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    KirieSheet(modifier = modifier.fillMaxWidth().pointerInput(Unit) {}) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(48.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "Make Kirie your home",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp, color = colors.ink),
                    )
                    Text(
                        "The Home button still opens your old launcher.",
                        style = TextStyle(fontFamily = Brand, fontSize = 14.sp, lineHeight = 19.sp, color = colors.muted),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                KirieButton("Not now", onLater, tone = ButtonTone.PLAIN)
                KirieButton("Set as home", onSet, tone = ButtonTone.FILLED)
            }
        }
    }
}
