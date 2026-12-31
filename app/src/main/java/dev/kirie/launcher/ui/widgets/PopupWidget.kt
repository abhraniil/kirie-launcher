package dev.kirie.launcher.ui.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.widgets.KirieWidgetHost

/**
 * An icon's pop-up widget (Ultimate): another app's widget over the home screen, gone with a touch
 * outside it. [onMissing] is called when Android no longer knows the widget's id.
 */
@Composable
fun PopupWidget(appWidgetId: Int, onDismiss: () -> Unit, onMissing: () -> Unit) {
    val context = LocalContext.current
    val host = remember { KirieWidgetHost.get(context) }
    val info = remember(appWidgetId) { host.infoFor(appWidgetId) }
    if (info == null) {
        LaunchedEffect(appWidgetId) { onMissing() }
        return
    }
    // As tall as the widget asks to be, within what a pop-up can sensibly take.
    val height = with(context.resources.displayMetrics) { (info.minHeight / density).coerceIn(140f, 420f) }.dp
    Dialog(onDismissRequest = onDismiss) {
        KirieSheet(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)) {
            Box(Modifier.padding(8.dp)) {
                AndroidView(
                    factory = { host.createView(it, appWidgetId) ?: android.view.View(it) },
                    update = { view ->
                        view.post {
                            val d = view.resources.displayMetrics.density
                            (view as? dev.kirie.launcher.widgets.KirieWidgetView)?.setSizeDp(view.width / d, view.height / d)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(height),
                )
            }
        }
    }
}
