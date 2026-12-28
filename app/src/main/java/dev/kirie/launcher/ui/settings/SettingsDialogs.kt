package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.common.focusRing
import dev.kirie.launcher.ui.common.holdToConfirm
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/**
 * A dialog opened from a settings row. Dialogs inherit the settings search, so without this one
 * opened from a search result would hide each of its own rows that doesn't match.
 */
@Composable
internal fun SettingsDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    // As large as the screen, so that it knows where the keyboard is and can keep its buttons over it.
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DismissOnHome(onDismissRequest)
        CompositionLocalProvider(
            LocalSettingsQuery provides "",
            LocalSearchHits provides null,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .focusRing()
                    // Outside the sheet a tap closes it. Back does too, so TalkBack needs no button here.
                    .pointerInput(Unit) { detectTapGestures { dismiss() } }
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.widthIn(max = 480.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }) { content() }
            }
        }
    }
}

/**
 * The usual dialog: a title, an optional line under it, [content] and then [buttons] on the right.
 * Give long content `weight(1f, fill = false)` and its own scrolling, so the buttons stay in view.
 */
@Composable
internal fun SheetDialog(
    title: String,
    description: String? = null,
    onDismiss: () -> Unit,
    buttons: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = KirieTheme.colors
    SettingsDialog(onDismissRequest = onDismiss) {
        KirieSheet {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 24.dp, bottom = if (buttons == null) 16.dp else 12.dp)) {
                Text(
                    title,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = colors.ink),
                    modifier = Modifier.padding(horizontal = 12.dp).semantics { heading() },
                )
                if (!description.isNullOrEmpty()) {
                    Text(description, style = supportingStyle(), modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp))
                }
                Column(Modifier.weight(1f, fill = false).padding(top = 14.dp), content = content)
                if (buttons != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { buttons() }
                }
            }
        }
    }
}

@Composable
internal fun TextAction(label: String, onClick: () -> Unit) = TextAction(label, color = null, onClick = onClick)

/** A text button in [color] (ink when null). */
@Composable
internal fun TextAction(label: String, color: Color?, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(KirieShapes.Pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            maxLines = 1,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = color ?: KirieTheme.colors.ink),
        )
    }
}

/** A filled pill: solid when [primary], tonal otherwise. */
@Composable
internal fun PillButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true) {
    val colors = KirieTheme.colors
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(KirieShapes.Pill)
            .background(if (primary) colors.accent else colors.accentSoft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Brand,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (primary) colors.onAccent else colors.onAccentSoft,
            ),
        )
    }
}

/** The red button for what can't be undone: held, not tapped (see [holdToConfirm]). [action] is what it does. */
@Composable
internal fun HoldButton(label: String, action: String, onHeld: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(KirieShapes.Pill)
            .background(colors.danger.copy(alpha = 0.12f))
            .holdToConfirm(action, colors.danger.copy(alpha = 0.3f), onHeld)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.danger))
    }
}

/** Asks before something that can't be undone. */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetDialog(
        title,
        onDismiss = onDismiss,
        buttons = {
            TextAction("Cancel", onDismiss)
            PillButton(confirm, onConfirm)
        },
    ) {
        Text(
            message,
            style = supportingStyle(),
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        )
    }
}

/** A rounded one-line search field with a magnifier and a clear button. */
@Composable
internal fun SearchField(query: String, placeholder: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    val style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.ink)
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        textStyle = style,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // The results are already there, so Search only puts the keyboard away.
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(KirieShapes.Pill)
                    .background(colors.well)
                    .padding(start = 16.dp, end = 4.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style.copy(color = colors.muted))
                    inner()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = colors.muted, modifier = Modifier.size(22.dp))
                    }
                }
            }
        },
    )
}

/** A rounded one-line text field; [label] is its placeholder and its name for TalkBack. */
@Composable
internal fun EntryField(
    value: TextFieldValue,
    onValue: (TextFieldValue) -> Unit,
    label: String,
    keyboardOptions: KeyboardOptions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /** A button at the field's end. */
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = KirieTheme.colors
    val style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.ink)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        textStyle = style,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).background(colors.well, KirieShapes.Pill).padding(start = 20.dp, end = if (trailing == null) 20.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style.copy(color = colors.muted))
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}
