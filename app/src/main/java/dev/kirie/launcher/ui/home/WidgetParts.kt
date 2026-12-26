package dev.kirie.launcher.ui.home

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/* Pieces shared by the widgets that hold something of your own. */

/** What widget [id] keeps, followed as it changes (a restored backup, or its own editor). */
@Composable
internal fun rememberStored(id: String): State<String?> {
    val context = LocalContext.current
    val stored = remember(id) { mutableStateOf(WidgetStore.get(context, id)) }
    DisposableEffect(id) {
        val prefs = WidgetStore.prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key -> if (key == id) stored.value = p.getString(id, null) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return stored
}

/** A widget with nothing in it yet: what it is, and what a tap does. */
@Composable
internal fun EmptyFace(icon: ImageVector, title: String, hint: String) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        val low = maxHeight < 100.dp
        val narrow = maxWidth < 130.dp
        val badge = @Composable {
            Box(Modifier.size(44.dp).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(24.dp))
            }
        }
        val words = @Composable {
            Text(title, maxLines = if (low) 1 else 2, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold))
            Text(hint, maxLines = 2, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
        }
        when {
            narrow && maxHeight < 130.dp -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { badge() }
            low -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                badge()
                Column(Modifier.padding(start = 12.dp)) { words() }
            }
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                badge()
                Column { words() }
            }
        }
    }
}

/** A round tick box: an outline, or a filled circle with a tick. */
@Composable
internal fun TickCircle(done: Boolean, size: Dp, line: Color, fill: Color, tick: Color, modifier: Modifier = Modifier) {
    val circle = if (done) Modifier.background(fill, CircleShape) else Modifier.border(size * 0.09f, line, CircleShape)
    Box(modifier.size(size).then(circle), contentAlignment = Alignment.Center) {
        if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = tick, modifier = Modifier.size(size * 0.7f))
    }
}

/** The card a widget is edited on. Changes are kept as they are made, so it only has a way out. */
@Composable
internal fun WidgetDialog(title: String, onDismiss: () -> Unit, side: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = KirieTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        DismissOnHome(onDismiss)
        KirieSheet {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
                Text(title, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink), modifier = Modifier.padding(bottom = 16.dp))
                // On a low screen, or over the keyboard, this part scrolls so the buttons stay in sight.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                    side?.invoke()
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

/** Text in an editor's list. */
@Composable
internal fun rowText(color: Color = KirieTheme.colors.ink) = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = color)

@Composable
internal fun RemoveButton(what: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Close, contentDescription = "Remove $what", tint = KirieTheme.colors.muted, modifier = Modifier.size(20.dp))
    }
}
