package dev.kirie.launcher.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.system.WallpaperSetter
import dev.kirie.launcher.system.WallpaperSetter.Backdrop
import dev.kirie.launcher.system.WallpaperSetter.Framing
import dev.kirie.launcher.system.WallpaperSetter.Mode
import dev.kirie.launcher.ui.common.ButtonTone
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.common.KirieIconButton
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Kirie's wallpaper setter: pick a photo, frame it full screen exactly as it will look (pinch and
 * drag, or show the whole photo), then set it on the home screen, lock screen or both. See
 * [WallpaperSetter] for why this keeps Android from zooming the wallpaper.
 */
class WallpaperActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Dark whatever the system says: the controls float over a photo.
        setContent { KirieTheme(forceDark = true) { WallpaperEditor(onDone = ::finish) } }
    }
}

@Composable
private fun WallpaperEditor(onDone: () -> Unit) {
    val colors = KirieTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screen = LocalConfiguration.current.let { remember(it) { WallpaperSetter.screenSize(context) } }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var framing by rememberSaveable(stateSaver = FramingSaver) { mutableStateOf(Framing()) }
    var busy by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Kept when Android starts the screen again (dark mode, font size, unfolding), so the photo
    // and its framing stay and the picker isn't opened a second time.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf<String?>(null) }
    var asked by rememberSaveable { mutableStateOf(false) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) {
            if (picked == null) onDone()
            return@rememberLauncherForActivityResult
        }
        if (uri.toString() != picked) framing = Framing()
        picked = uri.toString()
    }
    val pickPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            pickPhoto()
        }
    }
    LaunchedEffect(picked) {
        val uri = picked ?: return@LaunchedEffect
        if (uri == shown) return@LaunchedEffect
        busy = true
        val loaded = withContext(Dispatchers.IO) {
            runCatching { WallpaperSetter.load(context, Uri.parse(uri), maxOf(screen.x, screen.y)) }.getOrNull()
        }
        busy = false
        if (loaded == null) {
            Toast.makeText(context, "That picture can't be opened. Try another one", Toast.LENGTH_LONG).show()
            if (photo == null) onDone() else picked = shown
        } else {
            photo = loaded
            shown = uri
        }
    }

    fun set(home: Boolean, lock: Boolean) {
        val p = photo ?: return
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    // The preview is the whole window; render the same framing at the screen's size.
                    WallpaperSetter.apply(context, WallpaperSetter.render(p, screen.x, screen.y, framing, WallpaperSetter.systemZoom()), home, lock)
                }.isSuccess
            }
            busy = false
            Toast.makeText(context, if (ok) "Wallpaper set" else "Android didn't accept that wallpaper. Try another picture", Toast.LENGTH_SHORT).show()
            if (ok) onDone()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { size = it },
    ) {
        val p = photo
        if (p != null && size != IntSize.Zero) {
            Preview(p, framing, size, onFraming = { framing = it })
        }

        if (p != null) {
            KirieSheet(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(),
                opacity = 0.92f,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        if (framing.mode == Mode.FILL) "Pinch and drag to frame it" else "Nothing cut off",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = colors.ink),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Fill screen", framing.mode == Mode.FILL, Modifier.weight(1f)) { framing = framing.copy(mode = Mode.FILL) }
                        Choice("Whole photo", framing.mode == Mode.FIT, Modifier.weight(1f)) { framing = framing.copy(mode = Mode.FIT) }
                    }
                    if (framing.mode == Mode.FIT) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Choice("Blurred edges", framing.backdrop == Backdrop.BLUR, Modifier.weight(1f)) { framing = framing.copy(backdrop = Backdrop.BLUR) }
                            Choice("Black edges", framing.backdrop == Backdrop.BLACK, Modifier.weight(1f)) { framing = framing.copy(backdrop = Backdrop.BLACK) }
                        }
                    }
                    Text(
                        "Set on",
                        style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = colors.accent),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KirieButton("Home", { set(home = true, lock = false) }, Modifier.weight(1f), enabled = !busy)
                        KirieButton("Lock", { set(home = false, lock = true) }, Modifier.weight(1f), enabled = !busy)
                        KirieButton("Both", { set(home = true, lock = true) }, Modifier.weight(1f), tone = ButtonTone.FILLED, enabled = !busy)
                    }
                }
            }
            EditorTopBar(
                onCancel = onDone,
                onLive = { SystemActions.openSystemWallpaperPicker(context); onDone() },
                onOther = pickPhoto,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
    }
}

/** Cancel, and where else a wallpaper can come from. The two go under each other when text is large. */
@Composable
internal fun EditorTopBar(onCancel: () -> Unit, onLive: () -> Unit, onOther: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KirieIconButton(Icons.Rounded.Close, "Cancel", onCancel)
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhotoButton("Live wallpapers", onLive)
            PhotoButton("Other photo", onOther)
        }
    }
}

private val FramingSaver = listSaver<Framing, Any>(
    save = { listOf(it.mode.name, it.zoom, it.panX, it.panY, it.backdrop.name) },
    restore = { Framing(Mode.valueOf(it[0] as String), it[1] as Float, it[2] as Float, it[3] as Float, Backdrop.valueOf(it[4] as String)) },
)

/** The full-screen preview. It covers the whole window, so it matches the wallpaper 1:1. */
@Composable
private fun Preview(photo: Bitmap, framing: Framing, size: IntSize, onFraming: (Framing) -> Unit) {
    val w = size.width.toFloat()
    val h = size.height.toFloat()
    val image = remember(photo) { photo.asImageBitmap() }
    // "Whole photo" has no gestures, so its preview is simply the real render at half size.
    val fit by produceState<Bitmap?>(null, photo, framing.mode, framing.backdrop, size) {
        value = if (framing.mode != Mode.FIT) null else withContext(Dispatchers.Default) {
            WallpaperSetter.render(photo, size.width / 2, size.height / 2, framing)
        }
    }
    val current by rememberUpdatedState(framing)
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(photo, size) {
                detectTransformGestures { centroid, pan, gestureZoom, _ ->
                    val f = current
                    if (f.mode != Mode.FILL) return@detectTransformGestures
                    val zoom = (f.zoom * gestureZoom).coerceIn(1f, 6f)
                    val ratio = zoom / f.zoom
                    // Zoom around the fingers: the point under the centroid stays put.
                    val cx = centroid.x - w / 2
                    val cy = centroid.y - h / 2
                    val px = (f.panX * w - cx) * ratio + cx + pan.x
                    val py = (f.panY * h - cy) * ratio + cy + pan.y
                    onFraming(WallpaperSetter.clamped(photo.width, photo.height, w, h, f.copy(zoom = zoom, panX = px / w, panY = py / h)))
                }
            },
    ) {
        val bmp = fit
        if (framing.mode == Mode.FIT && bmp != null) {
            drawImage(bmp.asImageBitmap(), dstSize = IntSize(size.width, size.height), filterQuality = FilterQuality.Low)
        } else if (framing.mode == Mode.FILL) {
            val r = WallpaperSetter.photoRect(photo.width, photo.height, w, h, framing)
            drawImage(
                image,
                dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                dstSize = IntSize(r.width().roundToInt(), r.height().roundToInt()),
                filterQuality = FilterQuality.Low,
            )
        }
    }
}

/** One of a pair of options; the chosen one is tinted. */
@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        modifier
            .clip(KirieShapes.Inner)
            .background(if (selected) colors.accentSoft else colors.well)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (selected) colors.onAccentSoft else colors.ink),
        )
    }
}

/** A button straight on the photo: solid, so its text reads on light photos too. */
@Composable
private fun PhotoButton(label: String, onClick: () -> Unit) {
    val colors = KirieTheme.colors
    Box(
        Modifier
            .clip(KirieShapes.Pill)
            .background(colors.well)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, maxLines = 2, textAlign = TextAlign.Center, style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.ink))
    }
}
