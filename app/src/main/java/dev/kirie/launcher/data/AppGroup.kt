package dev.kirie.launcher.data

import androidx.compose.runtime.Immutable

/**
 * A named set of apps in the drawer: a drawer folder, or one of the user's own tabs.
 * [apps] are app keys, in the order they were added.
 */
@Immutable
data class AppGroup(val id: String, val name: String, val apps: List<String>) {
    companion object {
        /** One group per line: id, name and comma-separated app keys, split by tabs. */
        fun encode(groups: List<AppGroup>): String = groups.joinToString("\n") { g ->
            listOf(g.id, clean(g.name), g.apps.joinToString(",")).joinToString("\t")
        }

        fun decode(raw: String?): List<AppGroup> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split("\n").mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size < 2 || parts[0].isBlank()) return@mapNotNull null
                val apps = parts.getOrNull(2).orEmpty().split(",").filter { it.isNotBlank() }.distinct()
                AppGroup(parts[0], parts[1], apps)
            }.distinctBy { it.id }
        }

        fun newId(): String = java.util.UUID.randomUUID().toString().take(8)

        private fun clean(name: String) = name.replace('\t', ' ').replace('\n', ' ').trim()
    }
}

/** Replaces the group with [id] using [change]; groups left with no apps are kept. */
fun List<AppGroup>.edit(id: String, change: (AppGroup) -> AppGroup): List<AppGroup> =
    map { if (it.id == id) change(it) else it }

/** Moves [appKey] to the place of [toKey] in the group with [id]; the apps between them shift over. */
fun List<AppGroup>.moveWithin(id: String, appKey: String, toKey: String): List<AppGroup> = edit(id) { g ->
    val from = g.apps.indexOf(appKey)
    val to = g.apps.indexOf(toKey)
    if (from < 0 || to < 0) g else g.copy(apps = g.apps.toMutableList().apply { add(to, removeAt(from)) })
}

/** Moves [appKey] into group [id], taking it out of every other group in the list. */
fun List<AppGroup>.moveApp(appKey: String, id: String): List<AppGroup> = map { g ->
    when {
        g.id == id -> if (appKey in g.apps) g else g.copy(apps = g.apps + appKey)
        appKey in g.apps -> g.copy(apps = g.apps - appKey)
        else -> g
    }
}
