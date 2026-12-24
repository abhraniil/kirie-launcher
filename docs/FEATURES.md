# Kirie Launcher features guide

Everything below is free. Screenshots are from the Android emulator (API 37, 1080 × 2400).
Settings live under **long-press an empty spot › Kirie settings**, in seven tabs:
Home screen · App drawer · Look & feel · Icons · Search · Gestures · Extras.

---

## 1. Home screen

### Widgets
Long-press an empty spot › **Widgets**, then tap one. It goes on this page, or the next page with room.
Long-press a placed widget to move, resize or remove it. Icons in the way slide over to free
spots on the same page.

| Widget picker | Resize |
|---|---|
| ![Widget picker](screenshots/02-widget-picker.png) | ![Resize](screenshots/03-widget-resize.png) |

### Widget stacks
Long-press a widget › **Stack a widget here** and pick another, or drag a widget onto one of the
same size. Swipe up or down on the stack to flip through up to eight widgets. In its long-press
menu, **Turn by itself** moves on to the next one every 15 seconds, and **Take out of stack** gives
a widget its own spot again.

### Now playing and Screen time
- **Now playing**: cover, title, artist, progress and buttons for whatever is playing, on a card
  tinted from the cover. Needs notification access; tap the widget to allow it.
- **Screen time**: today's time in apps and the apps that took most of it. Tap for the full list.
  Needs Usage access; nothing leaves the phone.

### Kirie clock & date
Pick **Clock & date** at the top of the widget picker. Tap it to open your clock app.

![Kirie clock](screenshots/05-kirie-clock.png)

### Folders
Drag an app onto another app to make a folder. Tap the name (or **Rename** in its menu) to change it, and **Add apps** to pick several at once. Drag an app out, or long-press it › **Remove from folder**.

![Folder](screenshots/04-folder.png)

### Home screen settings
Grid size, dock, page dots, dock labels, **Loop pages** (swipe past the last page to wrap
round to the first), **Add a widget** and **Reset home screen**.

### Search bar
A Pixel-style search bar, on by default below the dock. Under **Home › Search bar** you can
move it (top, above the dock, below the dock), pick the search engine (Google, DuckDuckGo,
Bing, Brave, Ecosia, Perplexity, Startpage, Yahoo, Kagi or the phone's default), the logo
(engine mark, Kirie seal, loupe or none), the shape (pill, rounded, square), the colour (glass,
light, dark, accent), its opacity, and whether it has a mic. Tapping it opens Kirie's search
with the keyboard up, with a "Search <engine> for …" row under the results; the mic sends a
spoken query straight to the engine.

| Home screen | Home screen settings |
|---|---|
| ![Home](screenshots/01-home.png) | ![Settings › Home screen](screenshots/06-settings-home.png) |

---

## 2. Icons

### Shapes, icon packs and themed icons
**Settings › Icons**: pick a shape (Phone, Circle, Squircle, Rounded, Square, Drop), any installed ADW/Nova icon pack, and themed (monochrome) icons on Android 13+.

| Shapes | Icon pack (Arcticons) | Icons settings |
|---|---|---|
| ![Shapes](screenshots/07-icon-shapes.png) | ![Icon pack](screenshots/08-icon-pack.png) | ![Settings › Icons](screenshots/12-settings-icons.png) |

### Rename an app or change its icon
Long-press an app › **Edit**. Type a new name, or choose any icon from an installed pack. **Reset** undoes it.

![Edit app](screenshots/09-edit-app.png)

### Notification dots and app shortcuts
Dots show as a dot or a count (needs notification access, linked in settings). Long-press an app to preview its newest notification and see its shortcuts. Tap the pin beside a shortcut to put it on home.

| Notification dots | Shortcuts & preview |
|---|---|
| ![Dots](screenshots/10-notification-dots.png) | ![Shortcuts](screenshots/11-app-shortcuts.png) |

---

## 3. App drawer & search

### Drawer
Category tabs (Games, Social, Music, Work…), an **A–Z scrubber**, and sorting by A–Z, Most used, Recent or Newest.
Long-press an app › **Pin to top** or **Hide**. Hidden apps are listed in **Settings › App drawer › Hidden apps**.

| Categories | A–Z scrubber | Hidden apps |
|---|---|---|
| ![Categories](screenshots/13-drawer-categories.png) | ![Scrubber](screenshots/14-drawer-scrubber.png) | ![Hidden apps](screenshots/15-hidden-apps.png) |

### Universal search
Type in the drawer to find apps, plus:
- **Calculator**: `12*7+1` = 85 (tap to copy)
- **Units**: `10 km to mi`, `72 f to c`, `5 kg in lb`
- **Contacts** with a Call button, **Android settings** pages, **app shortcuts**
- **Quick actions**: call or text a number, email an address, open a link
- **Web search** with your choice of engine, and recent searches as chips

The best match comes first, and initials work too: "gm" finds Google Maps.

Enter opens the first app, else the first result, else searches the web.

| Calculator | Units | Quick actions | History |
|---|---|---|---|
| ![Calculator](screenshots/16-search-calculator.png) | ![Units](screenshots/17-search-units.png) | ![Quick actions](screenshots/18-search-quick-actions.png) | ![History](screenshots/19-search-history.png) |

**Settings › Search** turns each source on or off and picks the engine.

| Search settings | Dark mode |
|---|---|
| ![Settings › Search](screenshots/20-settings-search.png) | ![Dark mode](screenshots/21-dark-mode.png) |

---

## 4. Gestures

**Settings › Gestures**: swipe up/down, double tap, pinch in/out and two-finger swipe up/down.
Each can open the drawer, search, notifications, quick settings, lock the screen, show recent apps, open widgets, open Kirie settings, or **open an app** you choose.
Lock screen and Recent apps need **Kirie gestures** turned on in Android's Accessibility settings (Kirie links you there).
**Notch taps, in any app**: tap the notch (camera cutout) once, twice or three times. Each count gets its own action: torch, screenshot, lock screen, notifications, quick settings, recent apps or nothing. Defaults: once = torch, twice = screenshot, three times = nothing. A single tap waits a moment only when a longer tap is set. Pulling down on the notch still opens notifications.
Notch taps also need **Kirie Launcher gestures** turned on in Accessibility. If Android says *Restricted setting* (Android 13+, APK installs), open Kirie's App info, tap ⋮, choose **Allow restricted settings**, then turn it on again. The in-app guide walks through this.

| Gestures | Choosing an app |
|---|---|
| ![Settings › Gestures](screenshots/22-settings-gestures.png) | ![App picker](screenshots/23-gesture-app-picker.png) |

---

## 5. Look & feel

Accent colour (Red, Indigo, Matcha, Sakura, Gold, or **Auto** from your wallpaper on Android 12+), label font (Phone, Gothic, Mincho), label size, hide status bar, animation speed and page effect.

| Accent colours | Label font |
|---|---|
| ![Accent](screenshots/24-accent-colours.png) | ![Label font](screenshots/25-label-font.png) |

---

## 6. Extras

### Backup & restore
**Settings › Extras › Back up now** saves settings, home layout, notes and app edits to a file you choose.
**Restore from a file** brings them back. Widgets aren't included (Android ties them to one install), so add them again after restoring.

| Extras | Restored |
|---|---|
| ![Settings › Extras](screenshots/26-settings-extras.png) | ![Restored](screenshots/27-backup-restored.png) |

### Mindful pause
Choose apps that open only after a 5-second pause, which shows how often you opened the app today. **Not now** closes it; **Open anyway** works once the countdown ends.

![Mindful pause](screenshots/28-mindful-pause.png)

---

## Not included yet

Features other launchers only offer paid, or that need the network: a news feed page, private space, online search plugins, importing a Nova layout, and daily online wallpapers.
