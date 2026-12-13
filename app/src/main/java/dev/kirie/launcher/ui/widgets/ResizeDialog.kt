package dev.kirie.launcher.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.ui.common.PaperSheet
import dev.kirie.launcher.ui.settings.StepperTile
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Gothic
import dev.kirie.launcher.ui.theme.KirieTheme
import dev.kirie.launcher.ui.theme.Mincho

/**
 * Two "− n +" tiles for a widget's width and height in cells. [onApply] answers whether the
 * new size fit; if not, the dialog stays open and says so.
 */
@Composable
fun ResizeDialog(
    title: String,
    spanX: Int,
    spanY: Int,
    columns: Int,
    rows: Int,
    onApply: (Int, Int, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KirieTheme.colors
    var w by remember { mutableIntStateOf(spanX) }
    var h by remember { mutableIntStateOf(spanY) }
    var blocked by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        PaperSheet(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("Resize", style = TextStyle(fontFamily = Mincho, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = colors.ink))
                Text(title, style = TextStyle(fontFamily = Gothic, fontSize = 13.sp, color = colors.muted), modifier = Modifier.padding(top = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp, end = 3.dp, bottom = 3.dp)) {
                    Column(Modifier.weight(1f)) {
                        StepperTile("Width", w, 1..columns, onValue = { w = it; blocked = false })
                    }
                    Column(Modifier.weight(1f)) {
                        StepperTile("Height", h, 1..rows, onValue = { h = it; blocked = false })
                    }
                }
                Text(
                    if (blocked) "Something is in the way. Move it first, or pick a smaller size." else "Size in home-screen cells",
                    style = TextStyle(fontFamily = Gothic, fontSize = 12.5.sp, color = if (blocked) colors.accent else colors.muted),
                    modifier = Modifier.padding(top = 10.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    TextAction("Cancel", onDismiss)
                    TextAction("Apply") {
                        onApply(w, h) { ok -> if (ok) onDismiss() else blocked = true }
                    }
                }
            }
        }
    }
}
