# How Kirie looks and moves

Kirie should feel like part of the phone: calm surfaces in the wallpaper's own colour, big clear
type, and movement you can feel. When in doubt, take something away.

## Rules

1. **Colour comes from the wallpaper.** Use `KirieTheme.colors` only. Never write a hex colour for a
   surface or text. `ground` is a full screen, `sheet` floats over the wallpaper, `card` groups rows
   on either, `well` is pressed into a card. `accentSoft` marks what is selected; solid `accent` is
   for one thing per screen.
2. **Depth is tone.** No outlines round cards, no hard offset shadows, no hairline round everything.
   A soft shadow only for things that float over live content (menus, a dragged widget).
3. **Shapes:** `KirieShapes.Sheet` (32), `Card` (24), `Inner` (16), `Pill`. Grouped rows are separate
   tiles 2dp apart: big corners at the ends of the group, 6dp between neighbours.
4. **Type is Figtree (`Brand`).** Screen title 22sp Bold, on one line with
   the back arrow. Card or dialog title 20sp
   SemiBold. Row 16sp Medium, supporting line 13.5sp Normal in `muted`. Section label 13sp SemiBold
   in `accent`, sentence case. Nothing smaller than 12sp, no letter-spaced capitals.
5. **Space:** 20dp screen sides, 16-20dp inside cards, 20dp between groups. Rows at least 52dp,
   with a control beside its label whenever it fits.
   Touch targets at least 48dp.
6. **Icons** are Material Symbols style rounded icons (`Icons.Rounded.*`, already a dependency) at
   22-24dp, often on a 40dp `accentSoft` circle. No hand-drawn glyphs where a Material icon exists.
7. **Motion is springs** from `KirieMotion`: `spatial` for moving and resizing, `quick` for presses,
   `effects` for colour and fades. Things grow out of what was touched and can be interrupted.
   Read animated values in `graphicsLayer {}` or draw code, never in composition.
8. **On the wallpaper** text and icons are white (or ink with dark labels) with a soft shadow;
   anything sitting on it is either solid tonal or frosted, one style per screen.
9. **Words** are short and plain. Say what a thing does. No explanations under rows that explain
   themselves, no jargon, sentence case.
10. **Dark mode, font scale 1.3 and TalkBack** work on every screen: contrast 4.5:1 for text, nothing
    cut off, every control labelled.
11. **Settings** stay shallow: every topic of a tab is in sight in one row, and a topic is a
    handful of controls that fit the screen without scrolling. Nothing is swiped sideways and there
    are no pages inside pages. A live preview stays in place above the controls that change it, always at one height, so
    nothing moves under the finger. Settings opens where it was left. An option earns its place by
    being something people really choose; otherwise Kirie picks the good default.
12. **Glass** (settings, `Glass.kt`) is real blurred glass with a thin rim of light, only for what
    floats over scrolling content. Never glass on glass.
13. **Settings are white or black** and never tinted by the accent or the wallpaper. Their colour comes
    from the icons: Material icons in white on a bright plate, one colour per subject
    (`SettingsIcons.kt`), and one blue for controls.
