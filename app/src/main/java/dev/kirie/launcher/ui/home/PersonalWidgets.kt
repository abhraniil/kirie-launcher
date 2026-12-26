package dev.kirie.launcher.ui.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.People
import dev.kirie.launcher.data.Person
import dev.kirie.launcher.data.WidgetPhotos
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Up to four people, a tap away from a call. Tap beside them to choose who. */
@Composable
internal fun PeopleWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val people = remember(stored) { People.decode(stored) }
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val save = { next: List<Person> -> WidgetStore.set(context, item.id, People.encode(next)) }
    // Android's own contact picker hands over just the number that was picked: no permission needed.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) scope.launch {
            val person = withContext(Dispatchers.IO) { readPerson(context, uri) }
            // Read afresh: the list may have changed while the picker was open.
            val now = People.decode(WidgetStore.get(context, item.id))
            if (person == null) Toast.makeText(context, "Couldn't read that contact", Toast.LENGTH_SHORT).show()
            else if (now.none { it.number == person.number }) save((now + person).take(People.MAX))
        }
    }
    WidgetFrame(
        item, drag, draggable, "People",
        if (people.isEmpty()) menuActions else listOf(IconMenuAction("Edit people") { editing = true }) + menuActions,
        onLongPress, { editing = true }, clickLabel = "Choose people",
    ) {
        Glass(square = item.isSquare, corners = CardCorners) {
            if (people.isEmpty()) EmptyFace(Icons.Rounded.Group, "People", "Tap to add someone to call")
            else PeopleFace(people) { person ->
                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", person.number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { Toast.makeText(context, "No phone app found", Toast.LENGTH_SHORT).show() }
            }
        }
    }
    if (editing) {
        val colors = KirieTheme.colors
        WidgetDialog("People", { editing = false }) {
            people.forEach { person ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(KirieShapes.Inner).background(colors.card).padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = rowText(), modifier = Modifier.weight(1f))
                    RemoveButton(person.name) { save(people - person) }
                }
            }
            if (people.size < People.MAX) {
                KirieButton("Add someone", {
                    runCatching { picker.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }
                        .onFailure { Toast.makeText(context, "No contacts app found", Toast.LENGTH_SHORT).show() }
                }, Modifier.padding(top = 12.dp))
            } else {
                Text("Remove someone to add another.", style = rowText(colors.muted).copy(fontSize = 13.5.sp), modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

private fun readPerson(context: Context, uri: Uri): Person? = runCatching {
    context.contentResolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.PHOTO_THUMBNAIL_URI), null, null, null)?.use { c ->
        if (!c.moveToFirst()) return@use null
        val number = c.getString(1)?.takeIf { it.isNotBlank() } ?: return@use null
        Person(c.getString(0)?.takeIf { it.isNotBlank() } ?: number, number, c.getString(2).orEmpty())
    }
}.getOrNull()

/** As many faces as fit side by side, their names under them. */
@Composable
internal fun PeopleFace(people: List<Person>, onCall: (Person) -> Unit) {
    val look = widgetLook()
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        val columns = (maxWidth / 72.dp).toInt().coerceIn(1, People.MAX)
        // A square card has room for a second row.
        val rows = if (maxHeight >= 150.dp) 2 else 1
        val shown = people.take(columns * rows).chunked(columns)
        val named = maxHeight / shown.size >= 64.dp
        val face = minOf((maxHeight / shown.size) - if (named) 26.dp else 4.dp, maxWidth / columns - 12.dp, 60.dp).coerceAtLeast(24.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            shown.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { person ->
                        Column(
                            Modifier.weight(1f).clip(KirieShapes.Inner).clickable(role = Role.Button, onClickLabel = "Call", onClick = rememberTap { onCall(person) }),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val photo = rememberFace(person.photo)
                            Box(Modifier.size(face).clip(CircleShape).background(look.soft), contentAlignment = Alignment.Center) {
                                if (photo != null) Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else Text(person.initials, maxLines = 1, softWrap = false, style = widgetText((face * 0.36f).numeral(), look.strong, FontWeight.Bold))
                            }
                            if (named) Text(
                                person.name.substringBefore(' '),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = widgetText(13.dp.caption(), look.bright),
                                modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The contact's own picture, when Kirie may see contacts; their initials do otherwise. */
@Composable
private fun rememberFace(uri: String): ImageBitmap? {
    if (uri.isEmpty()) return null
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    return photo
}

/** How a Photo widget is cut. */
internal enum class PhotoShape(val label: String) { CARD("Card"), CIRCLE("Circle"), FLOWER("Flower") }

private val Flower: Shape = GenericShape { size, _ -> addPath(cookiePath(Offset(size.width / 2, size.height / 2), size.minDimension / 2, lobes = 8, depth = 0.11f)) }

private val PhotoShape.shape: Shape get() = when (this) {
    PhotoShape.CARD -> CardCorners
    PhotoShape.CIRCLE -> CircleShape
    PhotoShape.FLOWER -> Flower
}

/** A picture of your own. Tap to change it or its shape. */
@Composable
internal fun PhotoWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    // "SHAPE|when the picture was chosen": the second part tells a new picture from the old one.
    val stored by rememberStored(item.id)
    val shape = PhotoShape.entries.firstOrNull { it.name == stored?.substringBefore('|') } ?: PhotoShape.CARD
    val version = stored?.substringAfter('|', "").orEmpty()
    var photo by remember(item.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.id, version) { photo = withContext(Dispatchers.IO) { WidgetPhotos.load(context, item.id)?.asImageBitmap() } }
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { WidgetPhotos.save(context, item.id, uri) }
            if (ok) {
                val kept = WidgetStore.get(context, item.id)?.substringBefore('|') ?: PhotoShape.CARD.name
                WidgetStore.set(context, item.id, "$kept|${System.currentTimeMillis()}")
            } else Toast.makeText(context, "Couldn't open that picture", Toast.LENGTH_SHORT).show()
        }
    }
    val pick = {
        runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { Toast.makeText(context, "No photo picker found", Toast.LENGTH_SHORT).show() }
        Unit
    }
    val picture = photo
    WidgetFrame(
        item, drag, draggable, "Photo", menuActions, onLongPress, { if (picture == null) pick() else editing = true },
        clickLabel = if (picture == null) "Choose a photo" else "Change the photo",
    ) {
        if (picture != null) PhotoFace(picture, shape)
        else Glass(square = item.isSquare, corners = CardCorners) { EmptyFace(Icons.Rounded.AddPhotoAlternate, "Photo", "Tap to choose one") }
    }
    if (editing && picture != null) {
        WidgetDialog("Photo", { editing = false }) {
            ShapeChoice(shape) { WidgetStore.set(context, item.id, "${it.name}|$version") }
            KirieButton("Choose another photo", { pick() }, Modifier.padding(top = 20.dp))
        }
    }
}

@Composable
internal fun PhotoFace(photo: ImageBitmap, shape: PhotoShape) {
    // The card fills its cells; the round shapes need a square to be round in.
    val box = if (shape == PhotoShape.CARD) Modifier.fillMaxSize() else Modifier.aspectRatio(1f)
    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
        Image(photo, contentDescription = "Photo", contentScale = ContentScale.Crop, modifier = box.clip(shape.shape))
    }
}

@Composable
private fun ShapeChoice(selected: PhotoShape, onPick: (PhotoShape) -> Unit) {
    val colors = KirieTheme.colors
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        PhotoShape.entries.forEach { shape ->
            val on = shape == selected
            Column(
                Modifier.weight(1f).clip(KirieShapes.Inner).selectable(on, role = Role.RadioButton) { onPick(shape) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.size(52.dp)) {
                    drawOutline(shape.previewOutline(size, layoutDirection, this), if (on) colors.accent else colors.muted.copy(alpha = 0.35f))
                }
                Text(shape.label, maxLines = 1, style = rowText(if (on) colors.ink else colors.muted).copy(fontSize = 14.sp), modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** The card's corners are for a whole widget; at this size they'd make it a circle. */
private fun PhotoShape.previewOutline(size: Size, direction: LayoutDirection, density: Density): Outline =
    (if (this == PhotoShape.CARD) RoundedCornerShape(12.dp) else shape).createOutline(size, direction, density)
