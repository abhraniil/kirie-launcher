<div align="center">

<img src="docs/screenshots/icon.png" width="96" alt="">

# Kirie Launcher

**A highly customisable home screen for Android, built with Kotlin and Jetpack Compose.**

[![Build](https://github.com/abhraniil/kirie-launcher/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/abhraniil/kirie-launcher/actions/workflows/build.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-34373C)
![Kotlin 2.5](https://img.shields.io/badge/Kotlin-2.5-34373C)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-34373C)

[Features](#features) · [Install](#install) · [Privacy](#privacy-and-permissions) · [Development](#development) · [Features guide](docs/FEATURES.md)

</div>

| Home screen | Widgets | More widgets | App drawer |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" width="200" alt="Home screen with the date, weather, a clock, a folder and apps"> | <img src="docs/screenshots/widgets.png" width="200" alt="Forecast, to-do, habit and world clock widgets"> | <img src="docs/screenshots/widgets-more.png" width="200" alt="Week, countdown, sunset, note and counter widgets"> | <img src="docs/screenshots/drawer.png" width="200" alt="App drawer with category tabs"> |

| Search | Look panel | Live settings | Midnight theme |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/search.png" width="200" alt="Search results with an app, a shortcut and a settings page"> | <img src="docs/screenshots/themes.png" width="200" alt="Look panel with two free themes and four Ultimate themes"> | <img src="docs/screenshots/settings-open.png" width="200" alt="Search bar settings under a live preview"> | <img src="docs/screenshots/dark.png" width="200" alt="Home screen with the free Midnight theme in dark mode"> |

Kirie (切り絵, the Japanese art of paper cutting) replaces your phone's home screen. It takes its colours
from your wallpaper, brings 48 widgets of its own, and lets you change nearly everything you see, with a live
preview while you do. There are no ads, no account and no tracking. An optional one-time purchase, Kirie Ultimate, adds [sixteen more features](docs/FEATURES.md#7-kirie-ultimate), including premium themes, advanced icon styles and wallpaper rotation.

## Highlights

- **Your home screen, your way:** grid, dock, icons, folders, fonts, colours and page effects, or a ready-made theme (two free, four with Ultimate).
- **48 built-in widgets:** weather, to-do, habits, calendar, now playing, world clock and more, which can be stacked in one spot.
- **Search that answers:** apps, sums, unit conversions, contacts, events, settings, timers, places and the web from one field.
- **Gestures everywhere:** eight on the home screen, and taps on the camera notch that work in any app.
- **Easy to move in:** import your layout from Nova, Lawnchair and other launchers, and back up everything to one file.
- **Private by design:** hidden apps behind your fingerprint, and permissions asked for only when a feature needs them.

<details>
<summary><b>More screenshots</b></summary>

| Unit conversion | Edit mode | Widget picker | Gestures |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/search-units.png" width="200" alt="Search showing 10 km as 6.2137 miles"> | <img src="docs/screenshots/edit.png" width="200" alt="Home screen in edit mode"> | <img src="docs/screenshots/widget-picker.png" width="200" alt="Widget picker with live previews"> | <img src="docs/screenshots/gestures.png" width="200" alt="Gesture settings"> |

</details>

## Features

The [features guide](docs/FEATURES.md) explains how to use each of these.

### Home screen

| Feature | What you get |
|---|---|
| Grid | 3 to 7 columns and 3 to 8 rows, with four side spacings |
| Pages | Up to 50 pages, a home page of your choice, page dots, and endless scrolling from the last page to the first |
| Page effects | Slide, Fold, Fade, Stack, Zoom and Swing |
| Edit mode | Long-press an empty spot, a gap between icons or the page dots to add, remove and reorder pages, or line up a page's icons in one tap |
| Ready-made pages | Office, Gaming, Media, Fitness, Travel and Study: widgets and your own matching apps, added in one go |
| Drag and drop | Icons make room as you drag, removed items can be undone, and the layout can be locked |
| Dock | 0 to 7 apps on a clear, glass, solid or dark background, or none |
| Search bar | Top, middle or bottom, in five styles, with adjustable height and opacity |
| Search bar buttons | Voice, Google Lens, date, app store, drawer and weather |
| Folders | Grid, stack or one-big-icon previews in five colours, with names suggested from the apps inside |
| Swipe up on an icon | Opens a second app from the same icon, or the first app of a folder |
| Every screen size | Fits small phones, tablets, foldables and landscape |

### Widgets

Kirie's own widgets show as live previews in the picker. Each can be resized, coloured (automatic, white,
black or clear) and stacked with up to seven others. Widgets from your other apps work too.

| Group | Widgets |
|---|---|
| Clocks | Clock & date, Shape clock, Dial clock, Live clock, Stacked clock, Word clock, World clock, Sticker clock, Flip board, Dot clock, Tape words, Orbit clock, Poster clock, Card clock, Tile clock, Block clock |
| Date and calendar | At a glance, Date, Date line, Week, Month, Big month, Coming up, Next alarm |
| Weather | Weather, Forecast, Sunrise and sunset |
| Lists and habits | To-do, Habit, Note, Counter, Countdown, Timers |
| Progress | Day progress, Year in dots, Age, Screen time |
| Phone | Battery, Battery ring, Battery bar, Phone status, Wi-Fi and Bluetooth, Torch, Quick controls |
| Apps, media and people | Suggested apps, Now playing, Photo, People |
| With Ultimate | Notifications with reply, News headlines |

**Now playing** works with any music app that shows media controls. One row tall and three or more cells wide, it
is a record bar: the cover turns while the music plays, with previous, play or pause, next and, when the player
offers it, shuffle. The shuffle button lights when the player calls it "Shuffle on", as YouTube Music does in English.

### App drawer

| Feature | What you get |
|---|---|
| Layout | Grid, list or pages, with 3 to 6 columns |
| Order | A to Z, most used, recent, newest or by icon colour |
| Tabs | Automatic categories, work apps, and tabs of your own |
| Folders and pins | Group apps inside the drawer, or pin favourites to the top |
| Suggested apps | Most used, recent, or what you usually open at this time of day |
| Background | Solid, glass, dark or clear, with opacity and tint |
| Hidden apps | Kept out of the drawer and search, with an optional Private tab behind fingerprint, face or screen lock. With "Ask to unlock" on, unhiding an app or switching the lock off asks too |

### Search

The best match comes first, initials work ("gm" finds Google Maps) and a typo is forgiven.

| Type | To get |
|---|---|
| `maps` | Apps, app shortcuts and Android settings pages |
| `15% of 80` or `2(3+4)` | The answer, ready to copy |
| `10 km to mi` or `72 f to c` | Length, weight, volume, speed, data, time, area and temperature conversions |
| `timer 5 min` or `alarm 7:30` | A timer or alarm in your clock app |
| `todo buy milk` | A new line on your To-do widget |
| `directions to the airport` | The route in your maps app |
| A number, email address or link | Call, message, email or open it |

Contacts, calendar events, Wikipedia and the web can be switched on as extra sources. Web search uses Google,
DuckDuckGo, Bing, Brave, Ecosia, Perplexity, Startpage, Yahoo, Kagi or your phone's own search.

### Look and feel

Long-press an empty spot and tap **Look** to change themes, icons and wallpaper over your own home screen.
**Ultimate** marks what needs the one-time purchase.

| Feature | What you get |
|---|---|
| Themes | Daylight and Midnight, each with its own wallpaper, with undo. **Ultimate:** Lagoon, Canyon, Dune, Afterglow and a theme maker |
| Colour | Material You colours from your wallpaper on Android 12+, or one of five accents |
| Icons | Six shapes, sizes from 40 to 72 dp, and Colour and Mono styles that work for every app. **Ultimate:** icon packs, four more shapes, and the Dark, Wallpaper, Glass, Paper cut, Plain, Lines, Pixel and Pastel styles |
| Per-app edits | Your own name for any app. **Ultimate:** an icon from any installed pack |
| Fonts | 12 choices, used across the whole launcher |
| Notification dots | A dot or a number, with a preview of the newest notification when you long-press the app |
| Wallpaper | Exact framing without Android's zoom, two built-in wallpapers, your own photo, and dimming. **Ultimate:** four more wallpapers, and photos that change by themselves from a folder or the web |
| Animations | Relaxed, Normal or Brisk; Android's "remove animations" setting is respected |

### Gestures

| Where | Gestures | Actions |
|---|---|---|
| Home screen | Swipe up or down, double tap, pinch in or out, two fingers up or down, press Home again | App drawer, search, notifications, quick settings, lock screen, recent apps, widgets, Kirie settings, torch, screenshot, power menu, next wallpaper (Ultimate), or any app |
| Camera notch, in any app (Android 9+) | One, two or three taps | Torch, screenshot, lock screen, notifications, quick settings or recent apps |

### Everyday extras

- **Mindful pause:** chosen apps open after a short breath, with an optional daily limit.
- **Import:** home screens from Nova, Lawnchair and other Launcher3-based launchers, with a preview before anything changes.
- **Backup and restore:** settings, layout, notes, lists and app edits in one file. Android asks you to add other apps' widgets again, and pictures in Photo widgets are not included.
- **Quick start:** fill the dock and first page with the apps you use most.
- **Work profile:** work apps appear with their badge and in a tab of their own.

### Kirie Ultimate

One purchase through Google Play, with no account or subscription. It can be bought once Kirie is on Google Play;
until then, the builds on GitHub have the free features. Besides what is marked above, it adds:

- **Home screen:** a second dock row, icons placed anywhere, big folders, folders that sort themselves, and saved home screens.
- **Gestures:** edge swipes, swiping down on an icon, and pop-up widgets.
- **Everyday:** parcel tracking in search, music apps when headphones connect, and a backup every week (Android 10+).

The [features guide](docs/FEATURES.md#7-kirie-ultimate) says where to find each one.

## Install

Kirie is in active development and has no store listing yet.

**Download the latest release.** Get the `.apk` from [Releases](https://github.com/abhraniil/kirie-launcher/releases/latest),
open it on your phone and allow the installation. No GitHub account is needed.

**Get updates.** Add `https://github.com/abhraniil/kirie-launcher` in
[Obtainium](https://github.com/ImranR98/Obtainium); it tells you when there is a new release and installs it.

> [!NOTE]
> A build you installed before there were releases is signed with a different key, so Android won't update it.
> Back up in Kirie's settings, uninstall it, install the release and import the backup.

**Or build it yourself.** See [Development](#development).

### Make Kirie your home screen

1. Press **Home**, pick **Kirie Launcher** and choose **Always**.
2. If Android doesn't ask, open **Settings › Apps › Default apps › Home app** and pick it there.

To go back, choose your old launcher in the same place, or uninstall Kirie.

## Privacy and permissions

Kirie has no account, ads, analytics or server of its own. Your layout, lists and app usage stay on the phone,
apart from the backups you make and Android's own device backup if you use it. Notification text is held in memory and
not saved. It goes online only for features you use:

| Feature | Connects to |
|---|---|
| Weather widgets | [CityAPI](https://cityapi.org/about) for city search, [MET Norway](https://api.met.no/) for forecasts at your chosen city or location rounded to about 1 km |
| Changing wallpapers from the web (Ultimate) | The source you pick (Lorem Picsum, Wikimedia Commons or your own link) |
| Wikipedia results, off by default | Wikipedia, with what you type |
| News widget (Ultimate) | The news sites whose feeds you add |
| Parcel tracking (Ultimate) | The carrier's website or 17TRACK, when you tap a result |
| Offline voice language files (Ultimate), when you download one | Hugging Face, or GitHub if that fails. What you say never leaves the phone |
| Buying Ultimate | Google Play |

Web searches open in your browser or search app. Everything below is optional, and Kirie works without it:

| Permission | Used for |
|---|---|
| Notification access | Notification dots and previews, Now playing |
| Usage access | Screen time, and filling the home screen with your most-used apps |
| Accessibility service | Lock screen, recent apps, screenshot and power menu gestures, and notch taps. It can't read what is on your screen |
| Contacts | Contacts in search |
| Calendar | Events in widgets and search |
| Approximate location | Weather where you are |
| Microphone (Ultimate) | Offline voice search, only while the mic shows it is listening. Speech is recognised on the phone and never sent or saved |

Before it sends you to turn on notification access, usage access or the accessibility service, Kirie says what it
will use it for and waits for you to agree. The full [privacy policy](app/src/main/assets/legal/PRIVACY.md) is also in
Kirie under **Settings › Extras**, beside the open-source licences.

## Development

### Requirements

- JDK 21 and the Android SDK, platform 37.2
- An Android Studio version that supports Android Gradle Plugin 9.5
- A phone or emulator with Android 8.0 (API 26) or newer

### Build and test

```bash
git clone https://github.com/abhraniil/kirie-launcher.git
cd kirie-launcher

./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # installs on every connected device
./gradlew testDebugUnitTest    # unit and screen tests
./gradlew assembleRelease      # optimised build
```

The debug build installs beside a release build, as `dev.kirie.launcher.debug`. Use the release build to judge
smoothness: it is optimised by R8 and includes a baseline profile.

### Tech stack

| Part | Version |
|---|---|
| Kotlin | 2.5.0 |
| Android Gradle Plugin / Gradle | 9.5.3 / 9.9.4 |
| Jetpack Compose BOM | 2026.12.00 |
| Storage and background work | DataStore 1.3.0, WorkManager 2.12.0 |
| Tests | JUnit 4, Robolectric, Roborazzi |
| Android | minSdk 26, targetSdk 36, compileSdk 37.2 |

### Project layout

```
app/src/main/java/dev/kirie/launcher/
├── MainActivity.kt         The home activity
├── LauncherViewModel.kt    Connects storage and UI
├── billing/                The Kirie Ultimate purchase
├── data/                   Settings, layout, apps, backups and imports
├── gesture/                Notch taps and system actions (accessibility service)
├── icons/                  Icon packs, shapes and the icon cache
├── media/                  Now playing
├── news/                   Headlines from RSS and Atom feeds
├── notifications/          Notification dots and previews
├── search/                 Calculator, units, ranking and other search sources
├── system/                 Launching, wallpaper, torch and screen lock
├── wallpaper/              Changing wallpapers
├── weather/                Forecasts from MET Norway and city search via CityAPI
├── widgets/                Hosting widgets from other apps
└── ui/                     Compose screens, shared parts and theme
```

<details>
<summary><b>Adding a setting</b></summary>

1. Add a field with a default to `LauncherSettings`.
2. Add a key, and read and write it in `SettingsRepository`.
3. Add its control to the matching topic in `ui/settings`. `SettingsTopics.kt` lists every topic.
4. Use the value where it matters.

All settings are saved together, so changing a default later doesn't reach existing installs. Give the setting a new key if it should.

</details>

### Contributing

Bug reports and ideas are welcome in [Issues](https://github.com/abhraniil/kirie-launcher/issues). For code, open a
pull request from a feature branch, follow the [design rules](docs/DESIGN.md) for anything visible, and try the change
on a device or emulator. GitHub Actions runs the tests and builds the APKs for every pull request, and each commit on
`main` is published as a signed release.

## Known limits

- Android doesn't let apps replace the secure lock screen.
- On Android 13+, an APK installed by hand may need **Allow restricted settings** in Kirie's app info before accessibility and notification access can be turned on.
- A news feed page and online search plugins are not included.

## Licence and credits

The code has no licence yet, so all rights are reserved for now.

The bundled fonts keep their own licences, in [`app/src/main/assets/legal/`](app/src/main/assets/legal): Roboto Slab under the Apache License 2.0
and the others under the SIL Open Font License. Weather data comes from [MET Norway](https://api.met.no/doc/License). City data comes from GeoNames via [CityAPI](https://cityapi.org/about).
