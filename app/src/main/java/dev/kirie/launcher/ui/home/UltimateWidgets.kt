package dev.kirie.launcher.ui.home

import dev.kirie.launcher.ui.theme.KirieTheme
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import android.content.Context
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.data.HomeItem
import dev.kirie.launcher.data.WidgetStore
import dev.kirie.launcher.news.Feed
import dev.kirie.launcher.news.Headline
import dev.kirie.launcher.notifications.HomeNotification
import dev.kirie.launcher.notifications.NotificationStore
import dev.kirie.launcher.system.SystemActions
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.LocalAppsByPackage
import dev.kirie.launcher.ui.common.PaperField
import dev.kirie.launcher.ui.settings.Hue
import dev.kirie.launcher.ui.settings.PillButton
import dev.kirie.launcher.ui.settings.supportingStyle
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The newest notifications, each to open, and to answer where its app allows it. */
@Composable
internal fun NotificationsWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationStore.isAccessGranted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationStore.isAccessGranted(context)
        onPauseOrDispose { }
    }
    val all by NotificationStore.latest.collectAsStateWithLifecycle()
    val apps = LocalAppsByPackage.current
    // Only apps Kirie shows: hidden ones keep their notifications off the home screen too.
    val shown = remember(all, apps) { all.filter { it.packageName in apps } }
    var replyTo by remember { mutableStateOf<HomeNotification?>(null) }
    val tap = { if (!allowed) SystemActions.openNotificationAccess(context) }
    WidgetFrame(item, drag, draggable, "Notifications", menuActions, onLongPress, tap, clickLabel = "Allow notification access".takeIf { !allowed }) {
        Glass(corners = CardCorners) {
            when {
                !allowed -> EmptyFace(Icons.Rounded.Notifications, "Notifications", "Tap to allow access")
                shown.isEmpty() -> EmptyFace(Icons.Rounded.Notifications, "All caught up", "New ones show up here")
                else -> {
                    val look = widgetLook()
                    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        val rows = (maxHeight / 56.dp).toInt().coerceAtLeast(1)
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                            shown.take(rows).forEach { n ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable(role = Role.Button) { n.open?.let(NotificationStore::open) },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    apps[n.packageName]?.let { Image(it.icon, contentDescription = it.label, modifier = Modifier.size(32.dp)) }
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(n.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.bright, FontWeight.Bold))
                                        Text(n.text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
                                    }
                                    if (n.reply != null) {
                                        Text(
                                            "Reply",
                                            style = widgetText(13.dp.caption(), look.onStrong, FontWeight.Bold),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(look.strong)
                                                .clickable(role = Role.Button) { replyTo = n }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    replyTo?.let { to -> ReplyDialog(context, to) { replyTo = null } }
}

@Composable
private fun ReplyDialog(context: Context, to: HomeNotification, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    WidgetDialog("Reply to ${to.title}", onClose) {
        Text(to.text, style = supportingStyle(), maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp))
        PaperField(text, { text = it.take(1000) }, placeholder = "Your reply")
        PillButton(
            "Send",
            {
                val action = to.reply ?: return@PillButton
                if (text.isBlank()) return@PillButton
                if (!NotificationStore.reply(context, action, text.trim())) Toast.makeText(context, "That app no longer takes this reply", Toast.LENGTH_SHORT).show()
                onClose()
            },
            Modifier.padding(top = 10.dp),
        )
    }
}

/** How long headlines are kept before the feeds are asked again. */
private const val FRESH = 60 * 60 * 1000L

/** The last answer, for while the phone is offline or the card is redrawn. */
private val cache = HashMap<String, Pair<Long, List<Headline>>>()

/** Headlines from the feeds the person added. A tap on one opens it in the browser. */
@Composable
internal fun NewsWidget(item: HomeItem.Builtin, drag: DragController, draggable: Boolean, menuActions: List<IconMenuAction>, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val stored by rememberStored(item.id)
    val feeds = remember(stored) { Feed.decode(stored) }
    var editing by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose { }
    }
    val key = feeds.joinToString(" ")
    val headlines by produceState(cache[key]?.second, key, resumed) {
        value = cache[key]?.second
        val age = System.currentTimeMillis() - (cache[key]?.first ?: 0L)
        if (feeds.isEmpty() || age < FRESH) return@produceState
        val found = withContext(Dispatchers.IO) {
            Feed.merge(
                feeds.map { url ->
                    try {
                        Feed.fetch(url)
                    } catch (e: IOException) {
                        emptyList()
                    }
                },
            )
        }
        if (found.isNotEmpty()) cache[key] = System.currentTimeMillis() to found
        value = found.ifEmpty { cache[key]?.second ?: emptyList() }
    }
    val menu = menuActions + IconMenuAction("Choose feeds") { editing = true }
    WidgetFrame(item, drag, draggable, "News", menu, onLongPress, { editing = true }, clickLabel = "Choose feeds") {
        Glass(corners = CardCorners) {
            val list = headlines
            when {
                feeds.isEmpty() -> EmptyFace(Icons.Rounded.Newspaper, "News", "Tap to add a feed")
                list == null -> EmptyFace(Icons.Rounded.Newspaper, "News", "Loading…")
                list.isEmpty() -> EmptyFace(Icons.Rounded.Newspaper, "No headlines", "Check the address or the connection")
                else -> {
                    val look = widgetLook()
                    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)) {
                        val rows = (maxHeight / 52.dp).toInt().coerceAtLeast(1)
                        val commonSource = list.first().source.takeIf { source -> source.isNotBlank() && list.take(rows).all { it.source == source } }
                        val shownRows = if (commonSource != null) ((maxHeight - 20.dp) / 52.dp).toInt().coerceAtLeast(1) else rows
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                            if (commonSource != null) {
                                Text(commonSource, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim, FontWeight.Medium))
                            }
                            list.take(shownRows).forEach { h ->
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable(role = Role.Button) { SystemActions.openWeb(context, h.link) },
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(h.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = widgetText(14.dp.caption(), look.bright, FontWeight.Bold))
                                    val when_ = if (h.at > 0) DateUtils.getRelativeTimeSpanString(h.at).toString() else ""
                                    Text(listOf(h.source.takeUnless { it == commonSource }.orEmpty(), when_).filter { it.isNotEmpty() }.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(12.dp.caption(), look.dim))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (editing) FeedsDialog(context, item.id, feeds) { editing = false }
}

@Composable
private fun FeedsDialog(context: Context, id: String, feeds: List<String>, onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    fun add() {
        val url = Feed.address(typed)
        if (url == null) {
            wrong = typed.isNotBlank()
            return
        }
        WidgetStore.set(context, id, Feed.encode((feeds - url + url).takeLast(Feed.MAX_FEEDS)))
        typed = ""
    }
    WidgetDialog("News feeds", onClose) {
        Text("Add the address of a site's RSS or Atom feed. Kirie asks that site for it directly.", style = supportingStyle(), modifier = Modifier.padding(bottom = 10.dp))
        feeds.forEach { url ->
            KeptRow(url.removePrefix("https://"), icon = Icons.Rounded.Newspaper, hue = Hue.BLUE) { WidgetStore.set(context, id, Feed.encode(feeds - url)) }
        }
        PaperField(
            typed,
            { typed = it; wrong = false },
            placeholder = "example.com/feed",
            // An address is not a sentence: no capitals, no corrections.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            onDone = ::add,
        )
        if (wrong) Text("That isn't a web address. It can't have spaces in it.", style = supportingStyle(), color = KirieTheme.colors.danger, modifier = Modifier.padding(top = 8.dp))
        PillButton("Add feed", ::add, Modifier.padding(top = 10.dp))
    }
}

/** The gallery's picture of the two: a name and a few made-up lines. */
@Composable
internal fun LinesFace(title: String, lines: List<Pair<String, String>>) {
    val look = widgetLook()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        Text(title, style = widgetText(14.dp.caption(), look.dim, FontWeight.Bold))
        lines.forEach { (who, what) ->
            Column {
                Text(who, maxLines = 1, style = widgetText(14.dp.caption(), look.bright, FontWeight.Bold))
                Text(what, maxLines = 1, overflow = TextOverflow.Ellipsis, style = widgetText(13.dp.caption(), look.dim))
            }
        }
    }
}
