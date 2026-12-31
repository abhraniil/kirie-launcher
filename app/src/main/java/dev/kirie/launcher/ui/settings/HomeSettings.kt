package dev.kirie.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import dev.kirie.launcher.data.DockBackground
import dev.kirie.launcher.data.EdgePadding
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.PageEffect
import dev.kirie.launcher.ui.theme.DeepGrey
import dev.kirie.launcher.ui.theme.PaleGrey

/** Home > Grid: how many apps fit on a page. */
@Composable
internal fun GridTopic(s: LauncherSettings, onChange: Change, ultimate: Boolean = false) {
    Section("Grid", keywords = "home screen size layout") {
        StepperRow("Columns", s.gridColumns, LauncherSettings.COLUMNS_RANGE, { v -> onChange { it.copy(gridColumns = v) } })
        StepperRow("Rows", s.gridRows, LauncherSettings.ROWS_RANGE, { v -> onChange { it.copy(gridRows = v) } })
        SegmentedRow("Side space", EdgePadding.entries, s.edgePadding, ::edgePaddingName, { v -> onChange { it.copy(edgePadding = v) } })
        if (ultimate) SwitchRow("Place icons anywhere", "An icon stays where you let it go", s.freeIcons) { v -> onChange { it.copy(freeIcons = v) } }
    }
}

/** Home > Pages: how the home screen's pages behave. */
@Composable
internal fun PagesTopic(s: LauncherSettings, onChange: Change) {
    Section("Pages", keywords = "home screen loop swipe effect") {
        PillRow("Swiping looks like", PageEffect.entries, s.pageEffect, ::pageEffectName, { v -> onChange { it.copy(pageEffect = v) } })
        SwitchRow("Page dots", "", s.showPageIndicator) { v -> onChange { it.copy(showPageIndicator = v) } }
        SwitchRow("Endless pages", "The first page follows the last", s.loopPages) { v -> onChange { it.copy(loopPages = v) } }
        SwitchRow("Lock layout", "Nothing moves by accident", s.lockLayout) { v -> onChange { it.copy(lockLayout = v) } }
    }
}

@Composable
internal fun DockTopic(s: LauncherSettings, onChange: Change, ultimate: Boolean = false) {
    Section("Dock") {
        StepperRow("Apps", s.dockSlots, LauncherSettings.DOCK_RANGE, { v -> onChange { it.copy(dockSlots = v) } }, description = if (s.dockSlots == 0) "Dock hidden" else "")
        if (ultimate) SwitchRow("Music with headphones", "Your music apps come up over the dock", s.headphoneMusic) { v -> onChange { it.copy(headphoneMusic = v) } }
        if (s.dockSlots > 0) {
            if (ultimate) SwitchRow("Second row", "Another row of places over the dock", s.secondDock) { v -> onChange { it.copy(secondDock = v) } }
            SwatchRow(
                "Background", listOf(DockBackground.NONE, DockBackground.TRANSLUCENT, DockBackground.GLASS, DockBackground.PAPER, DockBackground.INK), s.dockBackground, ::dockBackgroundName,
                { v -> onChange { it.copy(dockBackground = v) } },
                checkColor = { if (it == DockBackground.INK) Color.White else Color.Black },
                labelled = false,
            ) { look, _ ->
                when (look) {
                    DockBackground.NONE -> emptyDisc()
                    DockBackground.TRANSLUCENT -> disc(SolidColor(Color(0xFFDFE7FB)))
                    DockBackground.GLASS -> disc(GlassDisc)
                    DockBackground.PAPER -> disc(SolidColor(PaleGrey), rim = true)
                    DockBackground.INK -> disc(SolidColor(DeepGrey), rim = true)
                }
            }
        }
    }
}
