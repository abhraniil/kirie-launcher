package dev.kirie.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieTheme

/** Kirie's own mark: a K on a soft square in the accent colour. */
@Composable
internal fun Seal(size: Dp = 34.dp) {
    val colors = KirieTheme.colors
    // Sized in dp: the letter belongs to the mark and doesn't grow with the text size.
    val letter = with(LocalDensity.current) { (size * 0.56f).toSp() }
    Box(
        Modifier
            .size(size)
            .background(colors.accent, RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Text("K", style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.Bold, fontSize = letter, lineHeight = letter, color = colors.onAccent))
    }
}
