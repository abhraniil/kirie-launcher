package dev.kirie.launcher.ui.theme

import androidx.annotation.FontRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.kirie.launcher.R
import dev.kirie.launcher.data.AppFont

/**
 * The font of everything Kirie writes, from big headings to small captions: the one chosen in
 * settings. Reading it while composing is enough to follow the choice. A `remember`ed text style or
 * measured text needs it as a key.
 */
val Brand: FontFamily get() = chosen

/** Makes [font] the font of everything Kirie writes. */
fun useFont(font: AppFont) {
    chosen = font.family
}

/**
 * The typeface itself. All are made to be about as wide as Figtree and as tall in a line
 * (tools/build_fonts.py), so a layout that fits one fits all. Characters a font lacks come from the
 * phone's own.
 */
val AppFont.family: FontFamily get() = families.getValue(this)

private val families: Map<AppFont, FontFamily> = AppFont.entries.associateWith {
    when (it) {
        AppFont.FIGTREE -> variable(R.font.figtree)
        AppFont.PHONE -> FontFamily.Default
        AppFont.INTER -> variable(R.font.inter)
        AppFont.OUTFIT -> variable(R.font.outfit)
        AppFont.NUNITO -> variable(R.font.nunito)
        AppFont.SPACE_GROTESK -> variable(R.font.space_grotesk)
        AppFont.ATKINSON -> variable(R.font.atkinson)
        AppFont.CONDENSED -> variable(R.font.roboto_condensed)
        AppFont.LITERATA -> variable(R.font.literata)
        AppFont.SLAB -> variable(R.font.roboto_slab)
        AppFont.MONO -> variable(R.font.jetbrains_mono)
        AppFont.HANDWRITTEN -> variable(R.font.shantell)
    }
}

// After the families: what is above it is made first.
private var chosen by mutableStateOf(AppFont.FIGTREE.family)

/** One file with every weight in it. */
@OptIn(ExperimentalTextApi::class)
private fun variable(@FontRes file: Int) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(file, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)
