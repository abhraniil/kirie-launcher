# How Kirie looks and moves

Kirie should feel like part of the phone: calm surfaces in the wallpaper's own colour, big clear
type, and movement you can feel. When in doubt, take something away.

## Rules

1. **Colour comes from the wallpaper.** Use `KirieTheme.colors` only. Never write a hex colour for a
   surface or text. `ground` is a full screen, `sheet` floats over the wallpaper, `card` groups rows
   on either, `well` is pressed into a card. `accentSoft` marks what is selected; solid `accent` is
   for one thing per screen. Greys are all of one kind: `PaleGrey`, `MidGrey` and `DeepGrey` for
   swatches and small pictures.
2. **Depth is tone.** No outlines round cards, no hard offset shadows, no hairline round everything.
   A soft shadow only for things that float over live content (menus, a dragged widget).
3. **Shapes:** `KirieShapes.Sheet` (32), `Card` (24), `Inner` (16), `Pill`. Grouped rows are separate
   tiles 2dp apart: big corners at the ends of the group, 6dp between neighbours.
4. **Type is `Brand`**, the font chosen in settings (Figtree until then). Six sizes and no others:
   28sp screen title, 20sp page and dialog title, 16sp Medium row, 14sp details, buttons and chips,
   13sp SemiBold section label in `accent` (in settings `muted`), 12sp the smallest. Sentence case, no
   letter-spaced capitals. A remembered style or measured text needs `Brand` as a key. A new font goes
   through `tools/build_fonts.py`, which makes it as wide and as tall as Figtree, so no layout moves.
5. **Space:** 20dp screen sides, 16-20dp inside cards, 20dp between groups. Rows at least 52dp (44dp in settings),
   with a control beside its label whenever it fits.
   Touch targets at least 48dp (rows and controls in settings a little less, over their whole width).
6. **Icons** are Material Symbols style rounded icons (`Icons.Rounded.*`, already a dependency) at
   22-24dp, often on a 40dp `accentSoft` circle. No hand-drawn glyphs where a Material icon exists.
7. **Motion is springs** from `KirieMotion`: `spatial` for moving and resizing, `quick` for presses,
   `effects` for colour and fades. Things grow out of what was touched and can be interrupted.
   Read animated values in `graphicsLayer {}` or draw code, never in composition.
   Things that belong together fade together, not one after another. The moves Kirie has, to use
   again rather than invent others (all in `ui/common`):
   - what is chosen glides from choice to choice (`rememberGlidingHighlight`);
   - a menu grows out of the item it was held on (`KirieDropdown`);
   - what is dragged leans into the way it goes (`rememberDragTilt`);
   - a list gives at its end and springs back (`ElasticOverscrollFactory`, there for every list);
   - the home search bar opens into the search page and rolls back (`UnrollShape`);
   - a switch's thumb draws out and lands with a squash (`KirieSwitch`);
   - what can't be undone is held, not tapped (`holdToConfirm`); removing one icon stays quick;
   - a button that starts something slow becomes its progress, then a tick (`WorkButton`).
   With animations off in Android's settings all of them are simply there, and holding still takes
   its time.
8. **On the wallpaper** text and icons are white (or ink with dark labels) with a soft shadow;
   anything sitting on it is either solid tonal or frosted, one style per screen.
9. **Words** are short and plain. Say what a thing does. No explanations under rows that explain
   themselves, no jargon, sentence case. A message about something that failed says what is wrong and
   what helps.
10. **Dark mode, font scale 1.3 and TalkBack** work on every screen (settings and
    its sheets are light in both modes): contrast 4.5:1 for text, nothing
    cut off, every control labelled. Whatever has the keyboard's focus gets an outline
    (`Modifier.focusRing()`, once per window).
    A name on a button stays on one line. Small text (13sp and less) is never lighter than Medium.
11. **Settings** have a live phone at the top that stays there, and under it one list for each tab: a text
    row for each topic with its value at the end, and no icons. A tap opens a topic right under its row,
    with everything about it, and closes the one that was open; the list scrolls when it has to. There
    are no further pages, dialogs, sheets or "More" rows. While the list is closed the phone is whole; an
    open topic moves it to a close-up of the part it changes, about two fifths of the screen at most.
    Closed, the lists of Home, Drawer and Extras fit on a phone without scrolling.
    A few short choices are segments, more are pills with words, also for actions, apps are a grid to
    tap, and names and places are typed in a field in the list. Nothing is swiped sideways, and there are
    no cards inside cards. The four tabs stay at the end of every screen and are the way back, so there is no
    close or back button. Settings opens where it was left. An option earns its place by being something
    people really choose, and is in one place only; otherwise Kirie picks the good default. On a wide
    screen (tablet, open foldable) the whole phone stands beside the list.
    The rows sit in white cards (28dp corners, 14dp apart, a hairline between rows) on a pale ground with
    a soft blue to lilac sky at the top (`SettingsSky`). It is roomy: topic rows 52dp (44dp on a screen
    under 740dp tall), segments 44dp, pills 40dp, 18dp from the sides. A closed row's arrow points on,
    an open one's down. The tabs float on a nearly solid white capsule.
12. **Settings are always light**, whatever the phone's mode, and never tinted by the accent or the
    wallpaper. What is chosen is blue (`KirieSettingsTheme`): pills, switches, sliders, the tab and the
    mark round the part of the phone a topic is about; a chosen segment is a white pill. The only icons
    are the four tabs, the search and the arrow of a row; the sheets on the home screen may also use
    `Hue` for the icons in their lists. Red is for warnings and for what deletes.
13. **Editing one thing on the home screen** (a widget, an app) happens on a sheet at the bottom
    (`FormDialog`), light like settings, that leaves the thing itself in view above it.
    Everything about it is on that one sheet, with the button beside the title so the keyboard can't
    cover it. Nothing opens a second sheet or pop-up on top.
14. **How home looks** (themes, icons, wallpaper) is chosen on the Look sheet (`LookPanel`) over the home
    screen itself, which is the preview, so at least two fifths of it stay in view. It is not in settings a
    second time; the settings search leads there. See-through icons (`IconLook.seeThrough`) are only for
    right on the wallpaper (`AppInfo.homeIcon`); on any sheet or plate the solid `AppInfo.icon` is used.
