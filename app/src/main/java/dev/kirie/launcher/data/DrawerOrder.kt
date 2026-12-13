package dev.kirie.launcher.data

/**
 * Orders the drawer's apps. [items] must already be in A to Z order: the other orders
 * are stable sorts on top of it, so apps that tie stay alphabetical.
 */
fun <T> orderForDrawer(
    items: List<T>,
    sort: DrawerSort,
    key: (T) -> String,
    installedAt: (T) -> Long,
    launchCounts: Map<String, Int>,
    lastUsed: Map<String, Long> = emptyMap(),
): List<T> = when (sort) {
    DrawerSort.A_TO_Z -> items
    DrawerSort.MOST_USED -> items.sortedByDescending { launchCounts[key(it)] ?: 0 }
    DrawerSort.RECENT -> items.sortedByDescending { lastUsed[key(it)] ?: 0L }
    DrawerSort.NEWEST -> items.sortedByDescending(installedAt)
}
