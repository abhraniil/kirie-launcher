package dev.kirie.launcher.ui.common

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * For what is still there but [covered] by something or faded out: TalkBack doesn't read it, and a
 * keyboard's Tab and arrows pass it by.
 */
@Composable
internal fun Modifier.outOfReach(covered: Boolean): Modifier {
    val focus = LocalFocusManager.current
    var inside by remember { mutableStateOf(false) }
    LaunchedEffect(covered) { if (covered && inside) focus.clearFocus() }
    return this
        .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)
        .onFocusChanged { inside = it.hasFocus }
        .focusProperties { onEnter = { if (covered) cancelFocusChange() } }
        .focusGroup()
}
