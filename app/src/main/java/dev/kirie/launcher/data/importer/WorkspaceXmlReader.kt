package dev.kirie.launcher.data.importer

import dev.kirie.launcher.data.Slot
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

/**
 * Reads Android's home-screen layout XML: the `<workspace>` format that Launcher3 (and phone
 * makers' launchers built on it) export through "EXPORT_LAYOUT_XML", and that default layouts
 * are written in.
 *
 * ```
 * <workspace rows="5" columns="4">
 *   <autoinstall container="desktop" screen="0" x="1" y="2" packageName="…" className="…"/>
 *   <autoinstall container="hotseat" rank="0" packageName="…" className="…"/>
 *   <folder container="desktop" screen="0" x="0" y="0" titleText="Games"> <autoinstall …/> </folder>
 *   <appwidget container="desktop" screen="1" x="0" y="0" spanX="4" spanY="2" packageName="…" className="…"/>
 *   <shortcut container="desktop" screen="0" x="3" y="3" packageName="…" shortcutId="…"/>
 * </workspace>
 * ```
 *
 * Attributes may carry a namespace prefix (`launcher:x`) and containers may be written as
 * numbers (-100 home, -101 dock); both are accepted.
 */
internal object WorkspaceXmlReader {
    fun looksLikeWorkspace(text: String): Boolean = text.contains("<workspace") || text.contains("<favorites")

    fun read(text: String): ForeignLayout? = try {
        parse(text)
    } catch (e: Exception) {
        null
    }

    private fun parse(text: String): ForeignLayout? {
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(StringReader(text))
        var columns: Int? = null
        var rows: Int? = null
        val homeRaw = mutableListOf<Pair<Long, (Int) -> ForeignItem?>>()
        val dockRaw = mutableListOf<Pair<Int, (Int) -> ForeignItem?>>()
        var sawRoot = false

        // The folder being read, and its apps so far.
        var folderAttrs: Map<String, String>? = null
        val folderApps = mutableListOf<Pair<String, String?>>()

        fun attrs(): Map<String, String> = buildMap {
            for (i in 0 until parser.attributeCount) put(parser.getAttributeName(i).substringAfter(':'), parser.getAttributeValue(i))
        }

        fun add(a: Map<String, String>, make: (Slot) -> ForeignItem?) {
            when (a["container"]) {
                "hotseat", "-101" -> {
                    val rank = (a["rank"] ?: a["screen"] ?: a["x"])?.toIntOrNull() ?: dockRaw.size
                    dockRaw += rank to { i: Int -> make(Slot.Dock(i)) }
                }
                null, "", "desktop", "-100" -> {
                    val screen = a["screen"]?.toLongOrNull() ?: 0
                    val x = a["x"]?.toIntOrNull() ?: 0
                    val y = a["y"]?.toIntOrNull() ?: 0
                    homeRaw += screen to { page: Int -> make(Slot.Home(page, x.coerceAtLeast(0), y.coerceAtLeast(0))) }
                }
                else -> Unit // Inside a folder, or a container Kirie doesn't have.
            }
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')
            when (event) {
                XmlPullParser.START_TAG -> {
                    val a = attrs()
                    when (tag) {
                        "workspace", "favorites" -> {
                            sawRoot = true
                            columns = a["columns"]?.toIntOrNull()
                            rows = a["rows"]?.toIntOrNull()
                        }
                        "folder" -> {
                            folderAttrs = a
                            folderApps.clear()
                        }
                        "autoinstall", "favorite" -> {
                            val pkg = a["packageName"]
                            if (pkg != null) {
                                if (folderAttrs != null) folderApps += pkg to a["className"]
                                else add(a) { slot -> ForeignItem.App(pkg, a["className"], slot) }
                            }
                        }
                        "appwidget" -> {
                            val pkg = a["packageName"]
                            val cls = a["className"]
                            if (pkg != null && cls != null && folderAttrs == null) {
                                val sx = a["spanX"]?.toIntOrNull() ?: 1
                                val sy = a["spanY"]?.toIntOrNull() ?: 1
                                add(a) { slot -> if (slot is Slot.Home) ForeignItem.Widget("$pkg/$cls", slot, sx, sy) else null }
                            }
                        }
                        "shortcut" -> {
                            val pkg = a["packageName"]
                            val id = a["shortcutId"]
                            if (pkg != null && id != null && folderAttrs == null) {
                                add(a) { slot -> ForeignItem.Shortcut(pkg, id, a["title"].orEmpty(), slot) }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (tag == "folder") {
                    val fa = folderAttrs
                    folderAttrs = null
                    if (fa != null) {
                        val apps = folderApps.toList()
                        val title = fa["titleText"] ?: fa["title"] ?: ""
                        add(fa) { slot -> ForeignItem.Folder(title, apps.map { (p, c) -> ForeignItem.App(p, c, slot) }, slot) }
                    }
                }
            }
            event = parser.next()
        }
        if (!sawRoot) return null
        val pages = ForeignLayouts.pageIndex(homeRaw.map { it.first })
        val items = homeRaw.mapNotNull { (screen, make) -> make(pages.getValue(screen)) } +
            dockRaw.sortedBy { it.first }.withIndex().mapNotNull { (i, entry) -> entry.second(i) }
        return ForeignLayout("Android home layout", items, columns, rows, dockRaw.size.takeIf { it > 0 })
    }
}
