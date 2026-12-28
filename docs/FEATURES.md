# Kirie Launcher features guide

Everything below is free. Screenshots are from the Android emulator (API 37, 1080 × 2400).
They were taken before the December 2026 redesign, so colours, type and shapes look different today.
Settings live under **long-press an empty spot › Settings**, in four tabs: Home · Drawer · Gestures · More.
A live phone in the middle shows every change, with the part you are changing marked. The tabs stay at the
bottom of every screen: tap the one you are on to close what is open. Each tab is one list under a live phone: tap a row and its options open right there. Settings opens again where you left it.
**More › Theme** makes the settings screen white or black, or lets it follow the phone (Auto).
How Kirie should look and move is written down in [DESIGN.md](DESIGN.md).

---

## 1. Home screen

### Widgets
Long-press an empty spot › **Widgets**. Kirie's own widgets show as live previews; tap one and it goes on
this page, or on the next page with room, and the home screen moves there with it.
Long-press a placed widget to move, resize or remove it. Icons in the way slide over to free
spots on the same page, and an icon dropped on a widget takes the nearest free spot.

| Widget picker | Resize |
|---|---|
| ![Widget picker](screenshots/02-widget-picker.png) | ![Resize](screenshots/03-widget-resize.png) |

### Widget stacks
Long-press a widget › **Stack a widget here** and pick another, or drag a widget onto one of the
same size or bigger. Swipe up or down on the stack to flip through up to eight widgets. In its long-press
menu, **Turn by itself** moves on to the next one every 15 seconds, and **Take out of stack** gives
a widget its own spot again.

### Now playing and Screen time
- **Now playing**: cover, title, artist, progress and buttons for whatever is playing, on a card
  tinted from the cover. Needs notification access; tap the widget to allow it.
- **Screen time**: today's time in apps and the apps that took most of it. Tap for the full list.
  Needs Usage access; nothing leaves the phone.

### World clock and weather
- **World clock**: up to a few cities with their time and how far ahead or behind they are. Tap to choose cities.
- **Weather**: larger cards add the next hours and up to 7 days.

### Lists, days and people
- **To-do**: tick things on the card; tap the card to add, remove or clear them. Typing "todo buy milk"
  or "add bread to my list" in the drawer's search adds it too.
- **Habit**: one tap a day. Dots show the past weeks, with the days in a row under them.
- **Countdown**: days until a date, or since one. **Every year** makes it a birthday.
- **People**: up to four faces from your contacts; a tap opens the dialler with their number.
- **Photo**: a picture of your own as a card, a circle or a flower. Pictures are not part of a backup.
- **Year in dots**: a dot for every day of the year, with today in the accent colour.
- **Sunrise, sunset**: the sun's way across the day for your weather place, worked out on the phone.
- **Timers**: 5, 10 or 25 minutes with one tap, in your own clock app.
- **Suggested apps**: the apps you usually open around this time that aren't on the home screen already.
- **Coming up**: today's date beside the next events in your calendar. Tap an event to open it.
- **Quick controls**: the torch, and one tap to Android's internet panel, Bluetooth, volume and your alarms.
- **Counter**: count glasses of water, laps or points; it can start at 0 every day.
- **Stacked clock** and **Word clock** ("It's twenty past ten") stand on the wallpaper without a card.

### Widget colour
Long-press one of Kirie's widgets › **Colour**: Auto (from the wallpaper), White, Black or Clear, for that widget only.

### Kirie clock & date
Pick **Clock & date** at the top of the widget picker. Tap it to open your clock app.

![Kirie clock](screenshots/05-kirie-clock.png)

### Folders
Drag an app onto another app to make a folder. Tap the name (or **Rename** in its menu) to change it, and **Add apps** to pick several at once. Drag an app over another one to change their order (the first ones show on the closed folder), or off the card to take it out; long-press › **Remove from folder** does the same. The folder opens out of its icon and closes back into it.

![Folder](screenshots/04-folder.png)

### Line up the icons
Long-press an empty spot. A page with gaps between its icons has a grid button under it: tap it to line them up
in rows, and tap again to put them back. Widgets stay where they are.

### Every screen size
On small phones icons shrink a little rather than touch or lose their names. On tablets, unfolded phones and
in landscape the page, the dock and the drawer stay centred with larger icons, and the drawer and the widget
picker show more columns.

### Home screen settings
Grid size, side space, dock, app names, page dots, **Endless pages** (the first page follows the last),
**Lock layout** and **Widgets**. **Reset home screen** is under **More › Backup**.

### Search bar
A Pixel-style search bar, on by default below the dock. Under **Home › Search bar** you can
turn it off or move it (top, middle, bottom), and choose its colour (Pixel, glass, light, dark,
accent), opacity, height, buttons and what a tap opens. It carries the mark of the search engine,
which is picked under **Drawer › Search** (Google, DuckDuckGo, Bing, Brave, Ecosia, Perplexity,
Startpage, Yahoo, Kagi or the phone's own). Tapping it opens Kirie's search
with the keyboard up, with a "Search <engine> for …" row under the results; the mic sends a
spoken query straight to the engine.

| Home screen | Home screen settings |
|---|---|
| ![Home](screenshots/01-home.png) | ![Settings › Home screen](screenshots/06-settings-home.png) |

---

## 2. Icons

### Shapes, icon packs and themed icons
**Settings › Home › Icons**: pick a shape (Phone, Circle, Squircle, Rounded, Square, Drop), any installed ADW/Nova icon pack, and themed (monochrome) icons on Android 13+.

| Shapes | Icon pack (Arcticons) | Icons settings |
|---|---|---|
| ![Shapes](screenshots/07-icon-shapes.png) | ![Icon pack](screenshots/08-icon-pack.png) | ![Settings › Icons](screenshots/12-settings-icons.png) |

### Rename an app or change its icon
Long-press an app › **Edit**. Type a new name, or choose any icon from an installed pack. **Reset** undoes it.

### Swipe up on an icon
In the same **Edit** card, choose an app that swiping up on this icon opens, so one icon holds two apps. For a folder,
long-press it › **Swipe up: open first app**; a tap still opens the folder.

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
The drawer follows your finger as you swipe it up. Long-press an app › **Pin to top** or **Hide**. Hidden apps are listed in **Settings › Drawer › Hidden apps**, where a tap hides or shows an app.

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

The best match comes first on its own card, initials work ("gm" finds Google Maps), and one typo is forgiven.
Below the results, chips search for the same words elsewhere.

Enter opens the best match, else the first result, else searches the web.

| Calculator | Units | Quick actions | History |
|---|---|---|---|
| ![Calculator](screenshots/16-search-calculator.png) | ![Units](screenshots/17-search-units.png) | ![Quick actions](screenshots/18-search-quick-actions.png) | ![History](screenshots/19-search-history.png) |

**Settings › Drawer › Search** turns each source on or off and picks the engine.

| Search settings | Dark mode |
|---|---|
| ![Settings › Search](screenshots/20-settings-search.png) | ![Dark mode](screenshots/21-dark-mode.png) |

---

## 4. Gestures

**Settings › Gestures**: swipe up/down, double tap, pinch in/out and two-finger swipe up/down.
Each can open the drawer, search, notifications, quick settings, lock the screen, show recent apps, open widgets, open Kirie settings, or **open an app** you choose. Tap *An app…* and pick it from the grid.
Lock screen and Recent apps need **Kirie gestures** turned on in Android's Accessibility settings (Kirie links you there).
**Notch taps, in any app**: tap the notch (camera cutout) once, twice or three times. Each count gets its own action: torch, screenshot, lock screen, notifications, quick settings, recent apps or nothing. Defaults: once = torch, twice = screenshot, three times = nothing. A single tap waits a moment only when a longer tap is set. Pulling down on the notch still opens notifications.
Notch taps also need **Kirie Launcher gestures** turned on in Accessibility. If Android says *Restricted setting* (Android 13+, APK installs), open Kirie's App info, tap ⋮, choose **Allow restricted settings**, then turn it on again. The in-app guide walks through this.

| Gestures | Choosing an app |
|---|---|
| ![Settings › Gestures](screenshots/22-settings-gestures.png) | ![App picker](screenshots/23-gesture-app-picker.png) |

---

## 5. Look & feel

Kirie takes its colours from your wallpaper (Android 12+), or from an accent you choose. **Themes**, in edit
mode, holds eight ready-made looks, with Undo. **More › Font** changes the font of the whole app: app names, widgets, drawer and settings, with twelve to choose
from. Also: label size, hide status bar, animation speed and page effect.

| Accent colours | Label font |
|---|---|
| ![Accent](screenshots/24-accent-colours.png) | ![Label font](screenshots/25-label-font.png) |

---

## 6. Extras

### Backup & restore
**Settings › More › Home app and backup › Back up now** saves settings, home layout, notes, World clock cities and app edits to a file you choose.
**Restore from a file** brings them back. Widgets from other apps come back as a "Tap to add" spot, because Android ties them to one install.

| Extras | Restored |
|---|---|
| ![Settings › Extras](screenshots/26-settings-extras.png) | ![Restored](screenshots/27-backup-restored.png) |

### Mindful pause
Choose apps that open only after a 5-second pause, which shows how often you opened the app today. **Not now** closes it; **Open anyway** works once the countdown ends.

![Mindful pause](screenshots/28-mindful-pause.png)

---

## Not included yet

Features other launchers only offer paid, or that need the network: a news feed page and online search plugins.
