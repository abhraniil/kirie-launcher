package dev.kirie.launcher.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.ui.theme.Brand
import dev.kirie.launcher.ui.theme.KirieShapes
import dev.kirie.launcher.ui.theme.KirieTheme

/** FILLED is the one main action of a card, TONAL a second choice, PLAIN the way out. */
enum class ButtonTone { FILLED, TONAL, PLAIN }

/** The pill button of Kirie's cards and dialogs. */
@Composable
fun KirieButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ButtonTone = ButtonTone.TONAL,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = KirieTheme.colors
    val (fill, ink) = when (tone) {
        ButtonTone.FILLED -> colors.accent to colors.onAccent
        ButtonTone.TONAL -> colors.accentSoft to colors.onAccentSoft
        ButtonTone.PLAIN -> Color.Transparent to colors.ink
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(KirieShapes.Pill)
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = if (tone == ButtonTone.PLAIN) 14.dp else 18.dp, vertical = 8.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        Text(
            label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = ink),
        )
    }
}

/** A round tonal button with just an icon; [description] is what TalkBack says. */
@Composable
fun KirieIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KirieTheme.colors
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.well)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.ink, modifier = Modifier.size(22.dp))
    }
}
