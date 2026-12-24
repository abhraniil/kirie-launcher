package dev.kirie.launcher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner sizes: the bigger the surface, the rounder. Buttons, chips and fields are full pills. */
object KirieShapes {
    /** The drawer, dialogs, bottom sheets, an open folder. */
    val Sheet = RoundedCornerShape(32.dp)

    /** A group of rows or a widget-sized card. */
    val Card = RoundedCornerShape(24.dp)

    /** A menu row, a tile or a picture inside a card. */
    val Inner = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(50)
}
