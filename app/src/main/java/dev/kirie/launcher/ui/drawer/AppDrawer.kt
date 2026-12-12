package dev.kirie.launcher.ui.drawer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.ui.common.AppIcon
import dev.kirie.launcher.ui.common.DragController
import dev.kirie.launcher.ui.common.IconMenuAction
import dev.kirie.launcher.ui.common.PaperSheet

/** Matches an app by label, ignoring case and accents ("cafe" finds "Café"). */
fun matchesQuery(app: AppInfo, query: String): Boolean {
    if (query.isBlank()) return true
    return normalize(app.label).contains(normalize(query.trim()))
}

private fun normalize(s: String): String =
    java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()

/**
 * Every app, A to Z, on a paper sheet, with search on top.
 * Pull down at the top of the list (or press Back/Home) to close.
 */
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    query: String,
    onQueryChange: (String) -> Unit,
    settings: LauncherSettings,
    drag: DragController,
    onOpenApp: (AppInfo, Rect) -> Unit,
    menuFor: (AppInfo) -> List<IconMenuAction>,
    onDragStarted: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(apps, query) { apps.filter { matchesQuery(it, query) } }
    val gridState = rememberLazyGridState()
    val closeDistance = with(LocalDensity.current) { 96.dp.toPx() }
    val currentOnClose = rememberUpdatedState(onClose)

    // Closes the drawer when the list is already at the top and the user keeps pulling down.
    val pullToClose = remember(closeDistance) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > closeDistance) {
                        pulled = 0f
                        currentOnClose.value()
                    }
                } else if (available.y < 0f || consumed.y != 0f) {
                    pulled = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    PaperSheet(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Search apps") },
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    filtered.firstOrNull()?.let { onOpenApp(it, Rect.Zero) }
                }),
                trailingIcon = if (query.isNotEmpty()) {
                    { TextButton(onClick = { onQueryChange("") }) { Text("Clear") } }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )

            if (filtered.isEmpty()) {
                Text(
                    text = if (apps.isEmpty()) "Loading apps…" else "No apps match \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.drawerColumns),
                state = gridState,
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullToClose)
                    .navigationBarsPadding(),
            ) {
                items(filtered, key = { it.key }) { app ->
                    AppIcon(
                        app = app,
                        iconSize = settings.iconSizeDp.dp,
                        showLabel = true,
                        onWallpaper = false,
                        drag = drag,
                        dragSource = null,
                        onOpen = { onOpenApp(app, it) },
                        menuActions = menuFor(app),
                        onDragStarted = onDragStarted,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}
