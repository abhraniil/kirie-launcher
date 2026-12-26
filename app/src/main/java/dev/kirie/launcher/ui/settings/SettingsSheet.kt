package dev.kirie.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieTheme

/** What is in the sheet that rises over a settings page. */
@Stable
internal class Sheet(val title: String, val onDismiss: () -> Unit, val content: @Composable ColumnScope.() -> Unit)

/** The place for a [Sheet] on the settings screen: over the page, but never over the tabs. */
@Stable
internal class SheetHost {
    var sheet by mutableStateOf<Sheet?>(null)
}

/** Null inside a dialog, where a list of choices opens as a dialog too. */
internal val LocalSheetHost = staticCompositionLocalOf<SheetHost?> { null }

/** Draws the host's sheet, with the page dimmed behind it. */
@Composable
internal fun SheetLayer(host: SheetHost) {
    val colors = KirieTheme.colors
    val focus = LocalFocusManager.current
    val sheet = host.sheet
    BackHandler(enabled = sheet != null) { sheet?.onDismiss?.invoke() }
    // The keyboard of the settings search would cover it.
    LaunchedEffect(sheet) { if (sheet != null) focus.clearFocus() }
    AnimatedVisibility(sheet != null, enter = fadeIn(KirieMotion.effects()), exit = fadeOut(KirieMotion.effects())) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.dark) 0.6f else 0.42f))
                .clickable(interactionSource = null, indication = null, onClickLabel = "Close") { sheet?.onDismiss?.invoke() },
        )
    }
    AnimatedContent(
        targetState = sheet,
        transitionSpec = {
            ContentTransform(
                slideInVertically(spring(dampingRatio = 1f, stiffness = 500f)) { it } + fadeIn(KirieMotion.effects()),
                slideOutVertically(spring(dampingRatio = 1f, stiffness = 700f)) { it } + fadeOut(KirieMotion.effects()),
                sizeTransform = null,
            )
        },
        contentAlignment = Alignment.BottomCenter,
        label = "settings-sheet",
        modifier = Modifier.fillMaxSize(),
    ) { shown ->
        if (shown != null) {
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 24.dp), contentAlignment = Alignment.BottomCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(colors.sheet)
                        // A tap beside the choices doesn't fall through to what closes the sheet.
                        .clickable(interactionSource = null, indication = null) {}
                        .semantics { paneTitle = shown.title }
                        .padding(horizontal = 16.dp)
                        .padding(top = 26.dp, bottom = 12.dp),
                ) {
                    Text(
                        shown.title,
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, color = colors.ink),
                        modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp).semantics { heading() },
                    )
                    shown.content(this)
                }
            }
        }
    }
}
