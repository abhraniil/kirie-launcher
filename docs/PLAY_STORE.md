# Publishing Kirie on Google Play

Policies checked on 30 December 2026. They change: open the linked page before submitting.

## Only the account owner can do these

1. **Developer account.** Register, verify identity, declare trader status.
2. **Upload key.** Create it once and back it up somewhere safe:
   `keytool -genkeypair -v -keystore upload.jks -alias kirie -keyalg RSA -keysize 4096 -validity 10000`
   Then add four GitHub Actions secrets: `KIRIE_KEYSTORE_BASE64` (`base64 -w0 upload.jks`),
   `KIRIE_KEYSTORE_PASSWORD`, `KIRIE_KEY_ALIAS` (`kirie`), `KIRIE_KEY_PASSWORD`.
   Enrol in Play App Signing and upload the `kirie-play-bundle` artifact from CI.
   A phone with an earlier CI build needs one uninstall (export a backup first).
3. **Privacy policy URL.**
   `https://github.com/abhraniil/kirie-launcher/blob/main/app/src/main/assets/legal/PRIVACY.md`
   (or host the same text elsewhere). Play also wants a developer contact email on the listing.
4. **Closed test.** A personal account created after 13 November 2023 needs 12 testers opted in
   for 14 days in a row before production ([policy](https://support.google.com/googleplay/android-developer/answer/14151465)).
5. **Console forms**, with the drafts below.
6. **Kirie Ultimate.** Set up a payments profile (merchant account), then under Monetise create a
   one-time product with the id `kirie_ultimate`, give it a price and activate it. Add licence
   testers to try a purchase without paying. Settle the weather licence first (see the end).
7. **Free codes for friends.** In Play Console: Monetise with Play › Promo codes › Create promo
   code, choose the `kirie_ultimate` product, the number of one-time codes and an end date, and
   send one code to each person. They tap **See it › Have a code?** (or redeem it in the Play Store).
   Limits: 500 codes a quarter across the app, each code works once, a promotion lasts up to a year
   ([codes](https://developer.android.com/google/play/billing/promo),
   [console help](https://support.google.com/googleplay/android-developer/answer/6321495)).
   It only works in a copy of Kirie installed from Google Play, not the GitHub APK.

## Contacts declaration

Decided on 1 January 2027: launch targeting Android 16 (API 36), with inline contact search as
it is. From 27 January 2027, `READ_CONTACTS` on apps targeting Android 17 (API 37) or later needs
this declaration, showing the Contact Picker isn't enough
([policy](https://support.google.com/googleplay/android-developer/answer/16935362)). API 36 is
Play's minimum for new apps and updates since 31 August 2026
([target API](https://developer.android.com/google/play/requirements/target-sdk)), so the rule
doesn't apply yet. Before Play requires API 37, replace inline contact search with a hand-off to
the system Contact Picker, or file the declaration below. We found no launcher exemption, so
approval isn't certain.

Draft: "Kirie is a home screen launcher with universal search. Core use: as the user types in
the launcher's search, it shows matching contacts beside apps, so they can call or message a
person in one step. The Contact Picker is not sufficient: it opens a separate system screen and
returns only the contacts picked there, so the app cannot match the user's typing against their
contacts inside its own results. Contact search is off until the user turns it on in Settings,
when Android asks for the permission. Contacts are read on the device while searching and are
never collected, shared or sent off the device."

If refused: remove `READ_CONTACTS` from the manifest, contact search (`search/SearchProviders.kt`,
its switch in Settings) and the contacts line in the privacy policy. The People widget uses the
system picker; check it still works without the permission before releasing.

## Accessibility declaration

Not an accessibility tool (`isAccessibilityTool` is not set).

Draft: "Kirie uses the AccessibilityService API only to receive taps on the camera notch over
other apps, and to run the action the user assigned to a notch tap or a home-screen gesture:
torch, screenshot, lock screen, notifications, quick settings, recent apps or power menu. It
does not read window content or typed text, and collects and shares no data. A disclosure with Agree and Not now is shown
before the user is sent to Accessibility settings."

Video to record: open Kirie, set a notch tap, show the disclosure, press Not now, show it again,
press Agree, turn the service on, use the tap, then use a home-screen gesture set to lock the
screen.

## Data safety

| Question | Answer |
|---|---|
| Collects data | Yes |
| Shares data | No (our reading: each transfer is a feature the user asked for) |
| Approximate location | Collected, optional, app functionality |
| In-app search history (city search and optional Wikipedia suggestions) | Collected, optional, app functionality |
| Contacts, calendar, notifications, app usage, installed apps | Stay on the device, not collected |
| Audio (voice search, Ultimate) | Processed on the device only, never sent or stored: not collected |
| Encrypted in transit | Yes |
| Processed only ephemerally | No (forecast and city search providers keep logs) |
| Account or deletion request | No accounts |

Offline voice (Ultimate) records only while the user dictates, turns speech into text with TinyASR on the
device and discards the sound. Language files are downloaded from GitHub (or Hugging Face) on request; only
the file request itself leaves the phone. `RECORD_AUDIO` is not a restricted permission and needs no
declaration form, but the listing should say voice search runs on the device.

Purchases go through Google Play Billing and Kirie only reads, on the device, whether
`kirie_ultimate` is owned, so purchase history is not collected. News feeds are fetched from
addresses the user types; nothing about the user is sent beyond the request itself.

## Other forms

- Ads: no. App access: no login needed. Target audience: 18+ (or 13+), not designed for children.
- Content rating: utility app, no objectionable content.
- [Financial features declaration](https://support.google.com/googleplay/android-developer/answer/13849271):
  required of every app. Kirie has none.
- [Health apps declaration](https://support.google.com/googleplay/android-developer/answer/14738291):
  required of every app. Kirie has no health features.

## Store listing draft

- Name: Kirie Launcher
- Short description (80 max): A clean, private home screen you can shape your way.
- Full description (Play requires it to be clear about what costs money): "Kirie is a customisable home screen with a fast app drawer, universal
  search, folders, its own widgets and gestures. No ads, no accounts,
  no tracking. Optional: tap the camera notch for torch or screenshot, or lock the screen with a
  home-screen gesture. These use Android's AccessibilityService API only to feel notch taps and
  run your chosen action. An optional one-time purchase, Kirie Ultimate, adds themes, icon styles,
wallpaper tools and more."
- Still needed: 512×512 icon, 1024×500 feature graphic, 2 to 8 phone screenshots.

## Keep in mind

- [MET Norway](https://api.met.no/doc/TermsOfService) and [CityAPI](https://cityapi.org/terms)
  permit commercial use. Their credits are in the app's weather settings. Review their traffic
  limits before broad rollout.
- The code has no licence yet (see the README).
- Kirie has no server, so a purchase is checked on the phone only. Google recommends
  [verifying purchases on a server](https://developer.android.com/google/play/billing/security);
  without one, a modified app can unlock Ultimate.
