package dev.kirie.launcher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.KirieWidget
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ReadyPage
import dev.kirie.launcher.data.ReadyPages
import dev.kirie.launcher.data.Slot
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.settings.PillButton
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieSettingsTheme
import dev.kirie.launcher.ui.theme.KirieTheme

/** A ready-made page as it would be on this phone, for its pictures. */
@Immutable
class ReadyPicture(val page: ReadyPage, val items: List<HomeItem>)

/**
 * Choosing what a new page starts with: one of the ready-made pages, each drawn with the person's own
 * apps, or nothing. The one chosen also shows full size on the "+" card above the sheet. Nothing is added
 * before the button is tapped; a tap above the sheet closes it.
 */
@Composable
fun ReadyPagesSheet(
    settings: LauncherSettings,
    pictures: List<ReadyPicture>,
    appsByKey: Map<String, AppInfo>,
    selected: ReadyPage,
    onSelect: (ReadyPage) -> Unit,
    onAdd: (ReadyPage) -> Unit,
    onEmpty: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) = KirieSettingsTheme(settings.settingsTheme) {
    val colors = KirieTheme.colors
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val low = maxHeight < 720.dp
        val across = if (maxWidth >= 600.dp) pictures.size else 3
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose))
        KirieSheet(
            // Keeps a tap on the sheet from closing it.
            Modifier.widthIn(max = 720.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
            RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        ) {
            Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)) {
                Text(
                    "Add a page",
                    maxLines = 1,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = colors.ink),
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    selected.about,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = colors.muted),
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                Column(
                    // Scrolls only where the screen is too low for all of them; the buttons always stay.
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pictures.chunked(across).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { picture ->
                                PageCard(picture, settings, appsByKey, picture.page == selected, if (low) 78.dp else 100.dp, Modifier.weight(1f)) { onSelect(picture.page) }
                            }
                            repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Empty page", onEmpty, Modifier.weight(1f), primary = false)
                    PillButton("Add ${selected.title}", { onAdd(selected) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** A small picture of the page with its name. The chosen one has a ring. */
@Composable
private fun PageCard(
    picture: ReadyPicture,
    settings: LauncherSettings,
    appsByKey: Map<String, AppInfo>,
    selected: Boolean,
    width: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = KirieTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            // The whole card, name included, not just the picture.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${picture.page.title}: ${picture.page.about}" }
            .padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .widthIn(max = width)
                .border(2.5.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(20.dp))
                .padding(6.dp),
        ) {
            // The home screen's own colours, not the sheet's.
            KirieTheme(settings.accent) {
                val home = KirieTheme.colors
                // Stands out from a white sheet and a black one, and from the widgets on it.
                val backdrop = remember(home) { Brush.linearGradient(listOf(lerp(home.accent, Color.White, 0.08f), lerp(home.accent, Color.Black, 0.4f))) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio((settings.gridColumns * CellWidth.value + PICTURE_EDGE) / (settings.gridRows * CellHeight.value + PICTURE_EDGE))
                        .clip(RoundedCornerShape(14.dp))
                        .background(backdrop)
                        .padding(3.dp),
                ) { ReadyPageFace(picture, settings, appsByKey) }
            }
        }
        Text(
            picture.page.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp, color = colors.ink),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp).clearAndSetSemantics { },
        )
    }
}

/** The page with made-up contents in its widgets, filling the room it gets; names only where they can be read. */
@Composable
internal fun ReadyPageFace(picture: ReadyPicture, settings: LauncherSettings, appsByKey: Map<String, AppInfo>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val cellW = maxWidth / settings.gridColumns
        val cellH = maxHeight / settings.gridRows
        // How big a cell is next to one on a phone.
        val scale = minOf(cellW / CellWidth, cellH / CellHeight * 1.25f).coerceAtMost(1f)
        picture.items.forEach { item ->
            val slot = item.slot as? Slot.Home ?: return@forEach
            val width = cellW * item.spanX
            val height = cellH * item.spanY
            Box(Modifier.offset(cellW * slot.x, cellH * slot.y).size(width, height), contentAlignment = Alignment.Center) {
                when (item) {
                    is HomeItem.App -> appsByKey[item.appKey]?.let { AppFace(it, settings, scale) }
                    is HomeItem.Builtin -> WidgetPreview(item.kind, scale, size = widgetSize(item.kind, DpSize(width / scale, height / scale)), name = ReadyPages.nameOf(picture.page, item.kind))
                    // Another app's calendar: Kirie's own stands in for it.
                    is HomeItem.Widget -> WidgetPreview(KirieWidget.AGENDA, scale, size = DpSize(width / scale, height / scale))
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun AppFace(app: AppInfo, settings: LauncherSettings, scale: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(app.iconOn(true), contentDescription = null, modifier = Modifier.size(settings.iconSizeDp.dp * scale))
        if (settings.showHomeLabels && scale > 0.6f) Text(
            app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFamily = Brand, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, color = Color.White,
                fontSize = with(LocalDensity.current) { (13.dp * scale).toSp() },
                shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 2f), 8f),
            ),
            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        )
    }
}

/** Twice the space round a small picture, next to cells of their full size. */
private const val PICTURE_EDGE = 24f
