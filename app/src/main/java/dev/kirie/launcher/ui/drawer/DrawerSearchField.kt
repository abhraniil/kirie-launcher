package dev.kirie.launcher.ui.drawer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** The drawer's search field: one filled pill with a magnifier, the typed text and a clear button. */
@Composable
internal fun DrawerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    /** Kirie's own voice search (Ultimate), shown while the field is empty; null for none. */
    onMic: (() -> Unit)? = null,
) {
    val colors = KirieTheme.colors
    val surfaces = LocalDrawerSurfaces.current
    val textStyle = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = colors.ink)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        cursorBrush = SolidColor(colors.accent),
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(KirieShapes.Pill)
                    .background(surfaces.well)
                    .padding(start = 18.dp, end = 4.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Search apps and more", maxLines = 1, overflow = TextOverflow.Ellipsis, style = textStyle.copy(color = colors.muted))
                    }
                    inner()
                }
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(KirieMotion.effects()) + scaleIn(KirieMotion.quick(), initialScale = 0.5f),
                    exit = fadeOut(KirieMotion.effects()) + scaleOut(KirieMotion.effects(), targetScale = 0.5f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQueryChange("") },
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.ink, modifier = Modifier.size(22.dp))
                    }
                }
                if (onMic != null && query.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Search by voice", onClick = onMic)
                            .semantics { contentDescription = "Search by voice" },
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        },
    )
}
