package dev.kirie.launcher.ui.home

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.ui.common.FormDialog
import dev.kirie.launcher.ui.settings.Hue
import dev.kirie.launcher.ui.settings.supportingStyle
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A few small cells on a dense grid still have room for the name.
        if (maxWidth in 96.dp..<162.dp && maxHeight in 80.dp..<162.dp) {
            Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, contentDescription = null, tint = look.strong, modifier = Modifier.size(28.dp))
                Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = widgetText(13.dp.caption(), look.bright, FontWeight.Bold), modifier = Modifier.padding(top = 6.dp))
            }
            return@BoxWithConstraints
        }
        val low = maxHeight < 132.dp
        val narrow = maxWidth < 162.dp
        // One low row, or one small cell: all of its height, and only the name.
        val flat = maxHeight < 76.dp || maxWidth < 76.dp
        val inside = Modifier.fillMaxSize().padding(horizontal = if (maxWidth < 76.dp) 2.dp else 16.dp, vertical = if (flat) 2.dp else 16.dp)
        val badge = @Composable {
            Box(Modifier.size(if (flat) 32.dp else 44.dp).background(look.strong, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = look.onStrong, modifier = Modifier.size(if (flat) 18.dp else 24.dp))
            }
        }
        val words = @Composable {
            Text(title, maxLines = if (low) 1 else 2, overflow = TextOverflow.Ellipsis, style = widgetText(17.dp.caption(), look.bright, FontWeight.Bold))
            if (!flat) Text(hint, maxLines = 2, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
        }
        when {
            narrow && maxHeight < 162.dp -> Box(inside, contentAlignment = Alignment.Center) { badge() }
            low -> Row(inside, verticalAlignment = Alignment.CenterVertically) {
                badge()
                Column(Modifier.padding(start = 12.dp)) { words() }
            }
            else -> Column(inside, verticalArrangement = Arrangement.SpaceBetween) {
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

/** Where a widget is edited. Changes are kept as they are made, so it only has a way out. */
@Composable
internal fun WidgetDialog(title: String, onDismiss: () -> Unit, side: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    FormDialog(title, onDismiss, side = side, content = content)

/** Text in an editor's list. */
@Composable
internal fun rowText(color: Color = KirieTheme.colors.ink) = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = color)

/** One thing in an editor's list, with a cross to take it out. */
@Composable
internal fun KeptRow(name: String, detail: String = "", icon: ImageVector, hue: Hue, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = hue.color, modifier = Modifier.size(24.dp))
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = rowText(), modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        if (detail.isNotEmpty()) Text(detail, maxLines = 1, style = supportingStyle())
        RemoveButton(name, onRemove)
    }
}

@Composable
internal fun RemoveButton(what: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Close, contentDescription = "Remove $what", tint = KirieTheme.colors.muted, modifier = Modifier.size(20.dp))
    }
}
