package dev.kirie.launcher.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Whether Kirie Ultimate is bought, for screens that show what it adds only then. */
@Composable
fun ultimateOwned(): Boolean {
    val context = LocalContext.current
    val state = remember { Ultimate.get(context) }.state.collectAsStateWithLifecycle()
    return state.value.owned
}
