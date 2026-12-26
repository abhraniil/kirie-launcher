# Kirie Launcher

**Kirie Launcher** (Kirie, 切り絵, Japanese paper-cut art) is a highly customisable Android home screen
(launcher), built with Kotlin and Jetpack Compose. It takes its colours
from your wallpaper, with soft shapes, clear type and movement that follows your finger.

The full list of features is in [docs/FEATURES.md](docs/FEATURES.md), the design rules in
[docs/DESIGN.md](docs/DESIGN.md).

## The basics

- **Home screen app.** Android offers Kirie as a home app, and the Home button returns to it.
- **Home screen grid with pages.** Icons sit on the wallpaper in a grid (4 × 5 by default).
  Swipe sideways for more pages; a new page appears when you drag an icon past the last one.
- **Dock.** A row of icons at the bottom that stays put on every page. On first run it is
  filled with your default phone, messages, browser and camera apps.
- **App drawer with search.** Swipe up on the home screen. Apps are listed A–Z; type to filter
  (accents and case are ignored) and press Go to open the first match. Pull down at the top,
  or press Back or Home, to close it.
- **Long-press an icon** for a menu: *Remove from home* / *Add to home*, *App info*, *Uninstall*.
  Keep your finger down and move instead to **drag** the icon: drop it on any cell or dock slot
  (dropping onto another icon swaps them), or hold it at the screen edge to flip pages.
  Dragging an app out of the drawer places it on the home screen.
- **Long-press an empty spot** to edit the home screen: pages, wallpaper, themes, widgets and settings.
- **Swipe down** on the home screen opens the notification shade.
- **Settings**, in four tabs: *Home*, *Drawer*, *Gestures* and *More*, with a search across all of them.
- Kirie's own surfaces follow the system's light or dark mode; settings can also be set to white or black.
- Work-profile apps show up with their badge, and icons of uninstalled apps are removed.

## Build and install

You need Android Studio (a 2026 release that supports Android Gradle Plugin 9.5) and an
Android 8.0+ phone or emulator.

1. **Open the project:** in Android Studio, *File → Open…* and pick this folder. Let the
   Gradle sync finish. If Studio asks to install Android SDK Platform 37.2 or Build Tools, accept.
2. **Run it:** pick your device and press **Run ▶**. That installs the `debug` build
   (package `dev.kirie.launcher.debug`, shown as *Kirie*).

From a terminal instead:

```bash
./gradlew assembleDebug          # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # installs it on the connected device
./gradlew testDebugUnitTest      # runs the unit tests
```

Every pull request is also built by GitHub Actions; the APK is attached to the run as
`kirie-debug-apk`.

## Make Kirie your default home screen

1. Press the **Home** button. Android asks which home app to use: pick **Kirie** and choose
   **Always**.
2. If it doesn't ask: open **Settings → Apps → Default apps → Home app** and pick **Kirie**.
   (You can also long-press an empty spot → *Kirie settings* → *Set Kirie as default home app*.)

To go back, pick your old launcher in the same setting. Uninstalling Kirie also restores it.

## Project layout

```
app/src/main/java/dev/kirie/launcher/
├── MainActivity.kt            Home activity (HOME intent, Home-button handling)
├── LauncherViewModel.kt       Glue between storage and UI; first-run defaults
├── data/
│   ├── AppRepository.kt       Installed apps via LauncherApps, live updates, icon cache
│   ├── IconProvider.kt        Where icons come from (hook for icon packs)
│   ├── LauncherSettings.kt    All settings + DataStore storage
│   ├── UsageRepository.kt     On-device launch counts for the "Most used" drawer order
│   ├── DrawerOrder.kt         Pure drawer sorting (A – Z, most used, newest)
│   ├── HomeLayout.kt          Home/dock layout model + storage (JSON in DataStore)
│   └── LayoutOps.kt           Pure layout edits: move/swap, add, remove, fit to grid
├── system/SystemActions.kt    Launch, app info, uninstall, wallpaper, notification shade
└── ui/
    ├── LauncherRoot.kt        Stacks home, drawer, settings; drag & drop; gestures
    ├── home/HomeScreen.kt     Pages, empty-cell menu, page dots, dock
    ├── drawer/AppDrawer.kt    Searchable app list
    ├── settings/              SettingsScreen (phone and pages), SettingsTopics (what is on them), controls
    ├── common/                AppIcon (tap/long-press/drag), DragController, KirieSheet
    └── theme/Theme.kt         Colours; Fonts.kt, Shapes.kt and Motion.kt beside it
```

Eleven fonts (Figtree is the default) are bundled in `res/font` under the SIL Open Font License, Roboto Slab under the
Apache License; the licence texts are in `licenses/`. `tools/build_fonts.py` makes them from the originals.

### Adding a setting

1. Add a field with a default to `LauncherSettings`.
2. Add a key and read/write it in `SettingsRepository`.
3. Add a control in `SettingsScreen` and use the value where it matters.

## Roadmap

- Lock-screen experience. Android doesn't let apps replace the secure lock screen, so this
  will be a wake-screen overlay and lock-screen wallpaper.

## Toolchain

Android Gradle Plugin 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Gradle 9.6.0,
Compose BOM 2026.12.00, compileSdk 37.2, targetSdk 37, minSdk 26.
