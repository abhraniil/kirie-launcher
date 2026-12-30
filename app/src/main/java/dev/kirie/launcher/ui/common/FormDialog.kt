package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.kirie.launcher.data.SettingsTheme
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme

/** White or black, as chosen for settings: what edits a widget or an app looks like them. */
val LocalSettingsTheme = staticCompositionLocalOf { SettingsTheme.AUTO }

/**
 * Where one thing on the home screen is edited: a sheet at the bottom, over the keyboard, that leaves
 * what is being changed in view above it. Everything about it is on this one sheet. A tap outside or
 * Back calls [onDismiss], the button beside the title [onDone].
 */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    /** Null while there is nothing to finish: then Cancel stands in its place. */
    done: String? = "Done",
    onDone: () -> Unit = onDismiss,
    /** A quieter action before the button. */
    side: (@Composable () -> Unit)? = null,
    /** How far what [onDone] started is, when it takes a moment. */
    work: Work = Work.IDLE,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismiss)
    // As large as the screen: a window that wraps its content is not told how high the keyboard is.
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DismissOnHome(onDismiss)
        Box(Modifier.fillMaxSize().focusRing().pointerInput(Unit) { detectTapGestures { dismiss() } }.statusBarsPadding().padding(top = 24.dp), contentAlignment = Alignment.BottomCenter) {
            FormSheet(title, done, if (done == null) onDismiss else onDone, side, work, content)
        }
    }
}

/** The sheet itself. Its [content] scrolls when it is taller than the room there is; the title and the button stay. */
@Composable
internal fun FormSheet(
    title: String,
    done: String?,
    onDone: () -> Unit,
    side: (@Composable () -> Unit)? = null,
    work: Work = Work.IDLE,
    content: @Composable ColumnScope.() -> Unit,
) {
    KirieSettingsTheme(LocalSettingsTheme.current) {
        val colors = KirieTheme.colors
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .background(if (colors.dark) colors.sheet else colors.ground, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                // Keeps a tap on the sheet from closing it.
                .pointerInput(Unit) { detectTapGestures { } }
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // At large text the buttons leave the title too little room, so they go under it.
            val stacked = LocalDensity.current.fontScale >= 1.3f
            val heading: @Composable (Modifier) -> Unit = { modifier ->
                Text(
                    title,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = colors.ink),
                    modifier = modifier.semantics { heading() },
                )
            }
            val buttons: @Composable () -> Unit = {
                side?.invoke()
                if (done == null) TextAction("Cancel", onDone) else WorkButton(done, work, onDone)
            }
            val edges = Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)
            if (stacked) {
                Column(edges, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    heading(Modifier.fillMaxWidth())
                    Row(
                        Modifier.align(Alignment.End),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { buttons() }
                }
            } else {
                Row(edges, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    heading(Modifier.weight(1f))
                    buttons()
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                content = content,
            )
        }
    }
}
