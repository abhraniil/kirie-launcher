package dev.kirie.launcher.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kirie.launcher.billing.Ultimate
import dev.kirie.launcher.ui.common.KirieButton
import dev.kirie.launcher.ui.settings.NoteText
import dev.kirie.launcher.ui.settings.TextAction
import dev.kirie.launcher.ui.settings.supportingStyle
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kirie.launcher.data.AppInfo
import dev.kirie.launcher.data.LauncherSettings
import dev.kirie.launcher.data.ThemePreset
import dev.kirie.launcher.ui.common.KirieSheet
import dev.kirie.launcher.ui.settings.IconsTopic
import dev.kirie.launcher.ui.settings.WallpaperTopic
import dev.kirie.launcher.ui.settings.WordTabs
import dev.kirie.launcher.ui.theme.KirieMotion
import dev.kirie.launcher.ui.theme.KirieSettingsTheme

/** The parts of [LookPanel], with what settings search finds them by. */
enum class LookTab(val title: String, val keywords: String) {
    THEMES("Themes", "theme look appearance " + ThemePreset.ALL.joinToString(" ") { it.title }),
    ICONS("Icons", "icon style shape size icon pack themed icons colour dark mono glass paper cut plain lines"),
    WALLPAPER("Wallpaper", "background picture photo changing rotation automatic photos dim"),
}

/**
 * Everything about how home looks, on a sheet over the home screen itself, which is the preview: themes,
 * icons and the wallpaper. Opened from edit mode's bar. A tap on the home screen above closes it, and so
 * does Back.
 */
@Composable
fun LookPanel(
    settings: LauncherSettings,
    apps: List<AppInfo>,
    tab: LookTab,
    onTab: (LookTab) -> Unit,
    ultimate: Boolean,
    preview: ThemePreset?,
    onPreview: (ThemePreset?) -> Unit,
    onUpgrade: () -> Unit,
    onChange: ((LauncherSettings) -> LauncherSettings) -> Unit,
    canUndo: Boolean,
    /** Puts back the look from before the sheet was opened, but not the wallpaper, which Android doesn't let Kirie read. */
    onUndo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) = KirieSettingsTheme {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val most = maxHeight * MOST_HEIGHT
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose))
        KirieSheet(
            // Keeps a tap on the sheet from closing it.
            Modifier.widthIn(max = 720.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
            RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        ) {
            Column(Modifier.navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                // Each part starts at its own top.
                key(tab) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize(KirieMotion.spatial())
                            .heightIn(max = most)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (tab) {
                            LookTab.THEMES -> {
                                if (preview != null) {
                                    UltimateThemePreview(preview, onUpgrade) { onPreview(null) }
                                } else {
                                    ThemeGrid(settings, apps, ultimate) { preset ->
                                        when {
                                            ultimate || preset.isFree -> onChange { preset.apply(it) }
                                            preset.id == "lagoon" -> onPreview(preset)
                                            else -> onUpgrade()
                                        }
                                    }
                                    ThemeExtras(settings, canUndo, onUndo, ultimate) { onChange { ThemePreset.standard(it) } }
                                    if (ultimate) MyThemes(settings, onChange)
                                }
                            }
                            LookTab.ICONS -> IconsTopic(settings, onChange, apps, ultimate, onUpgrade)
                            LookTab.WALLPAPER -> WallpaperTopic(settings, onChange, ultimate, onUpgrade)
                        }
                    }
                }
                Box(Modifier.padding(top = 2.dp, bottom = 6.dp)) {
                    WordTabs(LookTab.entries.map { it.title }, tab.ordinal) { onTab(LookTab.entries[it]) }
                }
            }
        }
    }
}

@Composable
private fun UltimateThemePreview(preset: ThemePreset, onUpgrade: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val purchase by remember(context) { Ultimate.get(context).state }.collectAsStateWithLifecycle()
    Text(preset.title, style = supportingStyle().copy(fontSize = 20.sp))
    NoteText("Preview only")
    KirieButton(
        purchase.price?.let { "Unlock Ultimate · $it" } ?: "Unlock Ultimate",
        onUpgrade,
        Modifier.fillMaxWidth(),
        tone = dev.kirie.launcher.ui.common.ButtonTone.FILLED,
    )
    TextAction("Back to themes", onBack)
}

/** The part of the screen the sheet's content takes at most, so home stays in view over it. */
private const val MOST_HEIGHT = 0.56f
