package dev.kirie.launcher.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.system.WallpaperSetter
import dev.kirie.launcher.system.WallpaperSetter.Backdrop
import dev.kirie.launcher.system.WallpaperSetter.Framing
import dev.kirie.launcher.system.WallpaperSetter.Mode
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
        setContent { KirieTheme { WallpaperEditor(onDone = ::finish) } }
    }
}

private val Bar = Color(0xCC111111)
private val Chip = Color(0x33FFFFFF)
/** Buttons straight on the photo: dark, so their white text reads on light photos too. */
private val ChipOnPhoto = Color(0x99000000)
private val ChipOn = Color(0xE6FFFFFF)

@Composable
private fun WallpaperEditor(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screen = remember { WallpaperSetter.screenSize(context) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var framing by remember { mutableStateOf(Framing()) }
    var busy by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) {
            if (photo == null) onDone()
            return@rememberLauncherForActivityResult
        }
        busy = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { WallpaperSetter.load(context, uri, maxOf(screen.x, screen.y)) }.getOrNull()
            }
            busy = false
            if (loaded == null) {
                Toast.makeText(context, "Can't open that image", Toast.LENGTH_SHORT).show()
                if (photo == null) onDone()
            } else {
                photo = loaded
                framing = Framing()
            }
        }
    }
    val pickPhoto = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(Unit) { pickPhoto() }

    fun set(home: Boolean, lock: Boolean) {
        val p = photo ?: return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                runCatching {
                    // The preview is the whole window; render the same framing at the screen's size.
                    WallpaperSetter.apply(context, WallpaperSetter.render(p, screen.x, screen.y, framing, WallpaperSetter.systemZoom()), home, lock)
                }.isSuccess
            }
            busy = false
            Toast.makeText(context, if (ok) "Wallpaper set" else "Couldn't set the wallpaper", Toast.LENGTH_SHORT).show()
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
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Bar)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Fill", framing.mode == Mode.FILL) { framing = framing.copy(mode = Mode.FILL) }
                    Pill("Whole photo", framing.mode == Mode.FIT) { framing = framing.copy(mode = Mode.FIT) }
                    if (framing.mode == Mode.FIT) {
                        Pill("Blur", framing.backdrop == Backdrop.BLUR) { framing = framing.copy(backdrop = Backdrop.BLUR) }
                        Pill("Black", framing.backdrop == Backdrop.BLACK) { framing = framing.copy(backdrop = Backdrop.BLACK) }
                    }
                }
                Text(
                    if (framing.mode == Mode.FILL) "Pinch and drag to frame it. This is exactly how it will look." else "The whole photo, nothing cut off.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Home screen", false, Modifier.weight(1f)) { set(home = true, lock = false) }
                    Pill("Lock screen", false, Modifier.weight(1f)) { set(home = false, lock = true) }
                    Pill("Both", true, Modifier.weight(1f)) { set(home = true, lock = true) }
                }
            }
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Pill("Cancel", false, color = ChipOnPhoto, onClick = onDone)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Live & other", false, color = ChipOnPhoto) { SystemActions.openSystemWallpaperPicker(context); onDone() }
                    Pill("Other photo", false, color = ChipOnPhoto, onClick = pickPhoto)
                }
            }
        }

        if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
    }
}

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
    val current by androidx.compose.runtime.rememberUpdatedState(framing)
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

@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, color: Color = Chip, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ChipOn else color)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) Color.Black else Color.White, fontSize = 13.sp)
    }
}
