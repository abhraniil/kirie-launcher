package dev.kirie.launcher.ui.settings

import dev.kirie.launcher.system.SystemActions
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.TableRows
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SwipeDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.BuildConfig
import dev.kirie.launcher.billing.Shop
import dev.kirie.launcher.billing.Ultimate
import dev.kirie.launcher.ui.common.DismissOnHome
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme

/** One thing Ultimate adds, as the Buy screen lists it. */
internal class UltimateFeature(val icon: ImageVector, val name: String, val line: String)

/** Only what is built may stand here. */
internal val ULTIMATE_FEATURES = listOf(
    UltimateFeature(Icons.Outlined.Palette, "Themes, icons and wallpaper", "Ready looks, icon styles, packs and changing wallpapers"),
    UltimateFeature(Icons.Outlined.DashboardCustomize, "Theme maker", "Make your own look and keep it"),
    UltimateFeature(Icons.Outlined.Hexagon, "Extra icon shapes", "Hexagon, diamond, pebble and flower"),
    UltimateFeature(Icons.Outlined.Mic, "Offline voice search", "Speak in English or Hindi, heard on your phone"),
    UltimateFeature(Icons.Outlined.LocalShipping, "Parcel tracking", "Type a tracking number in search"),
    UltimateFeature(Icons.Outlined.SwipeDown, "Swipe down on icons", "A second app behind any icon"),
    UltimateFeature(Icons.Outlined.TableRows, "Second dock", "Another row of apps over the dock"),
    UltimateFeature(Icons.Outlined.SwipeRight, "Edge swipes", "Swipe in from either side to run an action"),
    UltimateFeature(Icons.Outlined.OpenWith, "Icons anywhere", "Put an icon just where you want it"),
    UltimateFeature(Icons.Outlined.NotificationsActive, "Notifications on home", "Read them and reply without opening the app"),
    UltimateFeature(Icons.Outlined.Newspaper, "News headlines", "From the feeds you choose"),
    UltimateFeature(Icons.Outlined.OpenInNew, "Pop-up widgets", "Swipe up on an icon to see its widget"),
    UltimateFeature(Icons.Outlined.Bookmarks, "Saved home screens", "Switch back to one you liked"),
    UltimateFeature(Icons.Outlined.CloudSync, "Automatic backups", "A backup file every week"),
    UltimateFeature(Icons.Outlined.Headphones, "Music with headphones", "Your music apps, when you plug in"),
    UltimateFeature(Icons.Outlined.Widgets, "Big folders", "Open their apps without opening the folder"),
    UltimateFeature(Icons.Outlined.Sort, "Sorting folders", "New apps find their own way in"),
)

/** The card at the top of Extras: what Ultimate is, and the way to it. */
@Composable
internal fun UltimateCard(owned: Boolean, onSee: () -> Unit) {
    val colors = KirieTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onSee)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Waves(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
            Text("Kirie Ultimate", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.ink))
            Text(if (owned) "Yours for good" else "More to make it yours", style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted))
        }
        if (owned) Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
        else PillButton("See it", onSee)
    }
}

@Composable
private fun Waves(modifier: Modifier) {
    Canvas(modifier.background(Brush.verticalGradient(listOf(Color(0xFF9CCBFF), Color(0xFF0A6FE8))))) {
        fun wave(top: Float, color: Color) {
            val path = Path().apply {
                moveTo(0f, size.height * top)
                cubicTo(size.width * 0.3f, size.height * (top - 0.18f), size.width * 0.65f, size.height * (top + 0.18f), size.width, size.height * (top - 0.05f))
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, color)
        }
        wave(0.55f, Color(0xFF3F8FF0))
        wave(0.74f, Color(0xFF0B4FA8))
        drawCircle(Color.White, size.width * 0.09f, Offset(size.width * 0.72f, size.height * 0.26f))
    }
}

/** Where Google Play takes a promo code. */
private const val REDEEM = "https://play.google.com/redeem"

/** The one screen about Ultimate: everything it adds, Buy and Cancel. It closes itself once bought. */
@Composable
internal fun UltimateSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Ultimate.get(context) }
    val state by store.state.collectAsStateWithLifecycle()
    var problem by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { store.refresh(force = true) }
    LaunchedEffect(state.owned) { if (state.owned) onDismiss() }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DismissOnHome(onDismiss)
        KirieSettingsTheme {
            val colors = KirieTheme.colors
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }.statusBarsPadding().padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .background(colors.sheet, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                ) {
                    Text(
                        "Kirie Ultimate",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = colors.ink),
                        modifier = Modifier.semantics { heading() },
                    )
                    Text("Pay once, yours for good.", style = TextStyle(fontFamily = Brand, fontSize = 16.sp, color = colors.muted))
                    Spacer(Modifier.height(12.dp))
                    // The list gives way, so Buy and Cancel stay in view.
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ULTIMATE_FEATURES.forEach { FeatureRow(it) }
                    }
                    val note = problem
                        ?: "Your payment is still going through. Ultimate unlocks when Google Play confirms it.".takeIf { state.pending }
                        ?: "Test build: Buy unlocks without paying.".takeIf { BuildConfig.DEBUG }
                    if (note != null) Text(note, style = supportingStyle(), modifier = Modifier.padding(top = 10.dp))
                    PillButton(
                        state.price?.let { "Buy for $it" } ?: "Buy",
                        {
                            val activity = context.activity()
                            if (activity != null) problem = store.buy(activity)
                        },
                        Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
                        primary = state.shop != Shop.UNAVAILABLE,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        // Google Play takes the code; Kirie picks up what it unlocked on the way back.
                        TextAction("Have a code?") { SystemActions.openInPlayStore(context, REDEEM) }
                        TextAction("Cancel", onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(feature: UltimateFeature) {
    val colors = KirieTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(Color(0xFFE9F1FE), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(feature.icon, contentDescription = null, tint = Color(0xFF0A6FE8), modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(feature.name, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.ink))
            Text(feature.line, style = TextStyle(fontFamily = Brand, fontSize = 14.sp, color = colors.muted))
        }
    }
}

/** The activity behind a screen's context, which Google Play's payment sheet needs. */
private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
