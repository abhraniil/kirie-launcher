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
): List<T> = when (sort) {
    DrawerSort.A_TO_Z -> items
    DrawerSort.MOST_USED -> items.sortedByDescending { launchCounts[key(it)] ?: 0 }
    DrawerSort.NEWEST -> items.sortedByDescending(installedAt)
}
