<p align="center">
  <img src="docs/icon.png" width="128" alt="PhoneMaterial+ icon" />
</p>

<h1 align="center">PhoneMaterial+</h1>

<p align="center">
  A full replacement phone (dialer) app for Android, built with Jetpack Compose and Material 3 Expressive,<br/>
  with signature <b>Aurora Expressive</b>, <b>Material 3 Frosted</b>, and <b>Liquid Glass</b> design systems.
</p>

<p align="center">
  <a href="https://github.com/rafyvitto/PhoneMaterialPlus/releases"><img src="https://img.shields.io/github/v/release/rafyvitto/PhoneMaterialPlus?include_prereleases&label=release&color=0a7bbb" alt="Latest release" /></a>
  <a href="https://github.com/rafyvitto/PhoneMaterialPlus/actions/workflows/tests.yml"><img src="https://img.shields.io/github/actions/workflow/status/rafyvitto/PhoneMaterialPlus/tests.yml?branch=main&label=tests" alt="Tests" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/rafyvitto/PhoneMaterialPlus?color=0a7bbb" alt="License: GPL-3.0" /></a>
  <a href="https://github.com/rafyvitto/PhoneMaterialPlus/stargazers"><img src="https://img.shields.io/github/stars/rafyvitto/PhoneMaterialPlus?style=social" alt="GitHub stars" /></a>
</p>

> [!WARNING]
> **PhoneMaterial+ is in heavy development and is not ready for prime time.**
> It is an early alpha: expect bugs, missing pieces and breaking changes between builds. Calling
> is a critical function, so please keep your stock phone app installed and be ready to switch back
> (Settings → Apps → Default apps → Phone app) if something goes wrong. Don't rely on it for
> emergency calls yet.

---

## Screenshots

<p align="center">
  <img src="docs/showcase.gif" width="760" alt="PhoneMaterial+ feature showcase animation" />
</p>

> Contact photos, names and phone numbers have been blurred for privacy.

| Aurora Expressive | Material 3 Expressive | Liquid Glass | Material 3 Frosted | Settings |
|:---:|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home-aurora.jpg" width="175" alt="Home, Aurora Expressive with scalloped avatars and One UI floating pill" /> | <img src="docs/screenshots/home-expressive.jpg" width="175" alt="Home, Material 3 Expressive" /> | <img src="docs/screenshots/home-liquid-glass.jpg" width="175" alt="Home, Liquid Glass" /> | <img src="docs/screenshots/home-frosted.jpg" width="175" alt="Home, Material 3 Frosted" /> | <img src="docs/screenshots/settings.jpg" width="175" alt="Modernized Settings in Aurora Expressive" /> |

### Incoming calls

| Full screen (home screen, locked or screen off) | Heads-up pop-up (while using another app) |
|:---:|:---:|
| <img src="docs/screenshots/incoming-call.jpg" width="240" alt="Full-screen incoming call with the caller's photo in black and white, a pulsing answer button, and Decline and Message buttons" /> | <img src="docs/screenshots/incoming-call-popup.jpg" width="240" alt="Compact incoming-call pop-up with Decline and Answer buttons shown over the home screen" /> |
| Caller photo in black & white, swipe up to answer or down to decline, plus **Decline** and **Message** (quick replies). | A compact CallStyle notification with **Answer** / **Decline**, so a call doesn't take over the app you're in. |

### Foldables

> Rendered previews of the call screens on a book-style foldable's inner screen, using a made-up sample contact.

| In call, open flat | Incoming call, open flat | In call, half-open (tabletop) |
|:---:|:---:|:---:|
| <img src="docs/screenshots/foldable-in-call-open.jpg" width="240" alt="In-call screen on an unfolded inner screen: caller details on top, a compact 3 by 2 grid of call controls with the hang-up button centered below" /> | <img src="docs/screenshots/foldable-incoming-open.jpg" width="240" alt="Incoming call on an unfolded inner screen: avatar and caller name on top, Decline, Answer and Message in one row below" /> | <img src="docs/screenshots/foldable-in-call-tabletop.jpg" width="310" alt="In-call screen in the half-open layout: caller on the upper half, call controls with the hang-up button beside them on the lower half" /> |
| Caller on top, controls as a compact group with hang-up centered below, instead of the phone layout stretched across the screen. | Caller on top; **Decline**, the answer button and **Message** in one row. | Caller on the upright half, controls on the flat half with hang-up beside them. On the phone the split follows the hinge. |

On the unfolded inner screen the app shows two panes: the list on the left and the selected contact on the right. These are real screenshots, with contact photos, names and numbers blurred.

| Recents + contact details | Favorites + contact details |
|:---:|:---:|
| <img src="docs/screenshots/foldable-two-pane-recents.jpg" width="400" alt="Two-pane layout on an unfolded foldable: Recents list on the left, the selected contact's details with Call, Text and Video on the right" /> | <img src="docs/screenshots/foldable-two-pane-favorites.jpg" width="400" alt="Two-pane layout on an unfolded foldable: Favorites grid on the left, the selected contact's details and recent calls on the right" /> |
| Tap a call to open the contact beside the list. The selected row stays highlighted. | Favorites, Contacts and search open details in the right pane too. |

### Flip cover screens (Galaxy Z Flip 5/6/7 & Motorola Razr)

> Rendered previews of the compact cover-screen call UI on a 3.4" clamshell cover display (`360×374dp`), using a sample contact.

| Incoming call (Tap mode) | Incoming call (Slide mode) | Active call controls | Cover DTMF dialpad |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/flip-cover-incoming.jpg" width="185" alt="Flip cover screen incoming call with Answer on the left, Reply in the center, and Decline on the right" /> | <img src="docs/screenshots/flip-cover-slide.jpg" width="185" alt="Flip cover screen incoming call with Slide to answer / decline bar and Reply pill" /> | <img src="docs/screenshots/flip-cover-in-call.jpg" width="185" alt="Flip cover screen ongoing call with Mute, Speaker, Keypad, Hold and a wide red End call button" /> | <img src="docs/screenshots/flip-cover-dialpad.jpg" width="185" alt="Flip cover screen compact DTMF dialpad with digits and T9 letters" /> |
| One-tap **Answer** (left), **Reply**, and **Decline** (right), auto-routing audio to speakerphone while closed. | Slide the green handle right to answer or red handle left to decline, preventing pocket touches. | Compact caller row with Wi-Fi / HD badges, single-row **Mute / Speaker / Keypad / Hold**, and wide **End call** pill. | Dynamically sized 4×3 DTMF keypad with clear T9 letters above the camera cutout. |

### One UI floating navigation pill

> Rendered previews of the optional **One UI** bottom navigation pill with a feathered progressive bottom blur and scroll-reactive fade in/out.

| One UI pill (Dark) | One UI pill (Aurora Expressive) |
|:---:|:---:|
| <img src="docs/screenshots/one-ui-nav-dark.jpg" width="240" alt="One UI floating bottom navigation pill in dark mode over a blurred call list" /> | <img src="docs/screenshots/one-ui-nav-aurora.jpg" width="240" alt="One UI floating bottom navigation pill in Aurora Expressive with orchid-to-cyan rim over a blurred call list" /> |
| Compact centered capsule with an elevated active oval and seamless feathered bottom blur. | Adapts to Aurora Expressive with velvet plum surfaces and luminous orchid-cyan rims. |

## Features

### Phone app basics
- **Default phone app.** Takes the system dialer role and handles all incoming and outgoing calls through Android's Telecom `InCallService`.
- **Four sections:** Favorites, Recents, Contacts and Voicemail. Swipe left and right between them with a fade/scale transition, or tap the navigation bar.
- **Search** for contacts by name or number from the search bar.
- **Nearby places (opt-in):** search results can also list nearby businesses with a phone number from OpenStreetMap. Tap to call, or tap the row to open it in your maps app. Off until you turn it on; when on, your search text and a location rounded to about 1 km are sent to public OpenStreetMap (Overpass) servers. These free servers are often busy, so results can take a while or fail; the app falls back to community mirrors and shows a "busy" note if none answer.
- **Material You** colors from your wallpaper, or a fixed accent color.

### Favorites
- Grid of starred contacts with large photo avatars in Material 3 Expressive shapes. Tap to call.
- **Frequents** list underneath, based on your call history.

### Recents
- Call log grouped by contact/number, with call type icons (incoming, outgoing, missed, rejected, blocked, voicemail) and relative times.
- **All / Missed / Contacts** filters.
- Missed-call badge on the Recents tab. It clears once you actually open Recents.
- **Missed-call notifications:** as the default phone app, PhoneMaterial+ takes over Android's missed-call notification, so it no longer opens the stock dialer. It shows the caller's name or number, or a list when several calls were missed, with **Call back** and **Message** buttons. Tapping it opens Recents; opening Recents or swiping it away marks the calls as seen.
- Per-call actions: call back, send a message, add to contacts, copy number, edit number before calling, delete.
- **Call details** screen with the full history for a number, and the option to delete it.
- Clear the whole call history from the menu.

### Contacts
- Alphabetical contact list with section letters, plus a **Create new contact** shortcut.
- **Contact page:** big Call / Text / Video buttons, every number (tap to call, long-press to copy, message button), recent calls with that contact, star/unstar, edit, share, block/unblock.

### Dialpad
- Bottom-sheet dialpad with Material 3 Expressive shape-morphing keys.
- **Animations:** the keys cascade in when the dialpad opens, each press sends out a ripple ring, and the number "pops" as you type.
- **T9 contact suggestions** while dialing.
- Auto-formatted, auto-sizing number display.
- Long-press **0** for `+`, long-press **1** for voicemail, long-press backspace to clear.
- Add the dialed number to contacts.
- Optional dialpad **tones** and **haptics**.

### Incoming calls
- Full-screen incoming call screen with the caller's photo (black & white by default, can be turned off), name, number and location.
- **Swipe up to answer, swipe down to decline** (with accessibility actions for both), pulsing answer button.
- Red **Decline** and blue **Message** buttons (coloured glass on the glass designs). Message opens editable quick replies, or you can write your own.
- **Smart presentation:** full screen when you're on the home screen, when the phone is locked or when the screen is off. A compact pop-up with Answer / Decline when you're using another app.
  *Detecting the home screen needs the optional "Usage access" permission; there's a shortcut in Settings.*
- **Glass call pop-up:** on Material 3 Frosted and Liquid Glass, the compact pop-up is drawn in your glass design, with real blur of the app underneath on Android 12+. Tap it for the full call screen, swipe it up to hide it (the call stays in the notification shade).
  *Needs the optional "Display over other apps" permission; until then Android's standard CallStyle pop-up is used.*
- Shows over the lock screen and turns the screen on.

### During a call
- Call screen with status, number, caller location, a contact row with live call timer, and a 3×2 grid of round controls.
- **Mute, keypad (DTMF tones), speaker, hold, add call** and a big red hang-up button. When switched on, a button morphs from a circle into a rounded square and looks like the glass has been pressed in (it sinks, darkens with an inner shadow, and the icon turns the accent color).
- **Wi-Fi and HD indicators:** small pills next to the call status when your carrier reports a Wi-Fi call or HD Voice.
- **Audio output picker:** phone, speaker, wired headset and Bluetooth (shows the device name).
- **Multiple calls:** swap between calls, merge into a conference, manage conference participants (separate or remove).
- **SIM picker** on dual-SIM phones, with an option to remember the choice.
- The screen turns off when the phone is at your ear (proximity sensor).
- **RTT (real-time text):** switch a call to RTT, or accept the other person's request, and chat in a live transcript where each character appears as it's typed. Needs Android 9+, a carrier that supports RTT, and RTT turned on in Android's accessibility settings.
- Animated, subtle color-hue blur background (on Frosted / Liquid Glass the app's one can be swapped for plain dark grey in Settings → Appearance → Hue background; call screens keep theirs).
- **Ongoing call notification** in Android's call style: a red **Hang up** pill, **Mute** (amber while muted) and **Speaker** (blue while on), plus a "Return to call" banner inside the app.

### Call blocking
- Block or unblock numbers from Recents or a contact's page, or add them manually.
- Uses Android's system blocked-numbers list, so blocking also works with other apps.

### Spam & call screening
Settings → Spam & call screening. Every rule is off by default (all calls ring).
- **Unknown callers:** ring, silence or decline calls from numbers that aren't in your contacts and that you haven't called in the last 30 days.
- **Possible spoofed numbers:** ring, silence or decline calls that fail your carrier's caller ID verification (STIR/SHAKEN, Android 11+ with carrier support). They always show a warning.
- **Private & hidden numbers:** ring, silence or decline.
- **Blocked prefixes:** decline calls from numbers starting with a prefix such as `+1900`.
- Silenced calls skip the full-screen UI and pop-up and wait quietly in the notification shade with a "Silenced" note; declined calls show in Recents as blocked.
- Contacts always ring and emergency numbers are never screened. Screening runs entirely on the phone; no numbers are sent anywhere.

### Voicemail
- **New-voicemail notifications:** as the default phone app, PhoneMaterial+ takes over Android's "voicemail waiting" notification. It shows the message count, with **Call voicemail** and (if installed) **Open app** buttons. Dual-SIM phones get one per SIM.
- **Voicemail tab** in the bottom navigation bar, with a badge while messages are waiting. It has call voicemail, your voicemail number, greeting & PIN, and notification settings. A **voicemail card** also appears at the top of Recents while messages are waiting.
- **Carrier visual voicemail app hand-off:** opens your carrier's app (for example T-Mobile Visual Voicemail) for the message list and playback, or links to it on Google Play.
- PhoneMaterial+ doesn't download or play voicemails itself. On T-Mobile US, for example, the open visual voicemail protocol is closed to new activations, and the replacement only works for the carrier's own app and system phone apps.

### Call recording (via Shizuku, experimental)
Settings → Calls → Call recording. Off by default.
- Android doesn't let apps record calls, so PhoneMaterial+ uses **[Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next)** (or the original Shizuku): a small capture service runs with ADB (shell) privileges, which are allowed to read call audio. No root needed. Requires **Android 12+**, Shizuku started with wireless debugging, and access granted to PhoneMaterial+.
- A **Record** button appears next to the RTT pill during calls; while recording it turns red with a timer. **Auto-record** can start it for all calls or only numbers not in your contacts.
- Recordings are saved as AAC (.m4a) in the app's private storage and listed on the Call recording page, with play, share and delete.
- Both sides of the call are captured where the phone allows it; some phones only give one side. Android shows the microphone indicator for Shell while recording.
- Recording laws vary: in some places everyone on the call must agree. PhoneMaterial+ doesn't announce recordings, so you're asked to confirm you understand this before turning it on.

| Recording during a call | Call recording settings & recordings |
|:---:|:---:|
| <img src="docs/screenshots/call-recording-in-call.jpg" width="300" alt="In-call screen with the red Record pill showing a timer next to Switch to RTT"> | <img src="docs/screenshots/call-recording-settings.jpg" width="300" alt="Call recording page: Shizuku ready, recording switch, auto-record options and a saved recording"> |
| The **Record** pill turns red with a timer; tap it to stop. | Shizuku status, the on/off switch, **Record automatically**, and saved recordings with play, share and delete. |

<sub>Real screenshots; the number, caller name, photo and location are blurred.</sub>

### Caller info
- City/country for unknown numbers (Google's libphonenumber geocoder).
- International number formatting.

### Design & customization
- **Four design systems** (Settings → Appearance → Design system):
  - **Aurora Expressive:** signature velvet plum surfaces (`#181326` / `#211A36`), scalloped M3E Cookie medallions (`#352B56`), luminous orchid-to-cyan gradient rims with adjustable **Aurora rim glow**, and a **Scalloped M3E badges** toggle.
  - **Material 3 Expressive:** solid tonal surfaces, the default.
  - **Material 3 Frosted:** milky frosted acrylic with a bevel over a soft color backdrop.
  - **Liquid Glass:** clear glass that bends what's behind it, with rim highlights that follow the tilt of your phone.
- On the glass and Aurora designs, the search bar, dialpad, floating navigation bar, buttons, filters and list rows use floating pill chrome over the backdrop.
- **Light / Dark / System** theme.
- **Accent color:** wallpaper (dynamic) or a choice of preset colors, with **color styles** such as Tonal Spot, Vibrant and Expressive.
- **Navigation bar style (Settings → Appearance):** Choose between the active design system's **Default** navigation bar or the **One UI** floating pill—a compact centered capsule with a seamless feathered progressive bottom blur that smoothly fades out as you scroll down and fades back in as you scroll up. It adapts dynamically to **Aurora Expressive**, **Material 3 Frosted**, **Liquid Glass**, and **Material 3 Expressive**, and all four tab icons (**Favorites**, **Recents**, **Contacts**, **Voicemail**) feature smooth outlined-to-filled morphing animations.
- **Search & navigation bar shape:** rounded (pill) or squared corners.
- **Expressive motion:** spring-based animations, shape-morphing buttons and haptic feedback throughout.
- Adaptive layout, with a navigation rail on tablets and unfolded foldables.

### Foldables & tablets
- **Clamshell flip cover screen support (Galaxy Z Flip 5/6/7 & Motorola Razr):**
  - Renders incoming, active, and ended calls directly on the outer cover display (including a dedicated `Display 1` Flex Window overlay on Samsung Z Flip devices using the optional **Display over other apps** permission—no Good Lock / MultiStar setup required—plus a high-priority `CallStyle` direct-answer fallback).
  - Automatically detects folded posture via built-in display enumeration and the hardware hinge sensor (`TYPE_HINGE_ANGLE`), wakes the cover screen on incoming calls, routes audio to **speakerphone** while closed (unless Bluetooth or a wired headset is connected), disables ear-proximity blanking, and seamlessly hands off to the full inner call screen when unfolded mid-call.
  - **Cover screen settings sub-menu (flip foldables only):** Under **Settings → Calls → Cover screen**, flip-phone users can switch between **Tap to answer** (Answer on the left, Reply in the center, Decline on the right) and **Slide to answer** (dual-handle slide track to prevent accidental pocket answers), preview both styles, and check overlay permission status.
- **Two panes when unfolded:** the lists stay on the left; tapping a call, contact or favorite opens its details on the right instead of a new screen.
- **Dialpad beside your lists:** on the wide screen the dialpad opens in the right pane, so recents stay visible while you type.
- **Tabletop mode:** with a book-style foldable half-open on a table, the call screen splits at the fold. The caller and timer are on the upright half; the controls and hang-up button are on the flat half. Incoming calls split the same way.
- The layout follows the hinge, so nothing sits in the crease. Folded phones keep the normal layout.

### Settings
- **Modernized Foldate-inspired layout:** Live search pill, centered wide-screen column, active Design System **Hero Banner**, grouped `24.dp` section cards with tinted `32.dp` icon tiles, inset hairlines, wrap choice pills, raised segmented pill tracks, and right-aligned live values that dynamically adapt to all four design systems.
- Setup shortcuts for the default phone app, full-screen calls on the home screen (Usage access), and cover screen / glass call pop-ups (Display over other apps). Each one disappears once it's granted.
- Appearance (design system, color mode, Aurora rim glow & scalloped badges, navigation bar style, bar shape, accent color, color style).
- Display options: sort contacts by last name, show caller location, black & white caller photo, nearby places in search.
- Calls: cover screen (foldables only), blocked numbers, spam & call screening, voicemail, call recording, editable quick responses, calling accounts (SIMs, Wi-Fi calling, call forwarding), sounds and vibration, accessibility (TTY, hearing aids, RTT).
- Dialpad tones and haptics.
- **About & In-App GitHub Updater:** Developer card with GitHub links, a **Support development** card with a **Support me on Ko-fi** button, the studio **Welcome & setup guide** walkthrough, a **Credits** page, and a built-in **in-app GitHub updater**. Automatically checks GitHub Releases (including alpha pre-releases) every 12 hours, presents an expressive update dialog with release notes (**Update now**, **Later**, **Skip version**), streams & verifies the APK in-app with live progress, and installs directly via Android's `PackageInstaller` (with automatic resume after granting "Install unknown apps").

### Not included (yet)
- **Visual voicemail inside the app** (message list and playback): not planned for now. Carriers like T-Mobile US only allow it in their own app or system phone apps, so PhoneMaterial+ hands off to the carrier's app instead (see [Voicemail](#voicemail)).
- **Not possible for a regular app:** Google-style AI Call Screen (an assistant answering for you), because Android only gives system apps access to call audio. (Call recording works around this with Shizuku, see [Call recording](#call-recording-via-shizuku-experimental).)

## Requirements

- Android 8.0 (API 26) or newer. Glass shaders use AGSL on Android 13+; older versions get a simpler fallback look.
- To make and receive calls, PhoneMaterial+ must be set as the **default phone app** (you're asked on first launch).

## Install

Download the APK from the [Releases](https://github.com/rafyvitto/PhoneMaterialPlus/releases) page, install it, and accept the "default phone app" prompt.
You may need to allow installing apps from your browser or file manager. Release APKs are signed with the project's release key. If you previously installed a debug build you built yourself, uninstall it first: Android won't update an app signed with a different key.

## Build from source

1. Clone the repo and open it in a recent Android Studio.
2. Build with Gradle:
   ```sh
   ./gradlew :app:assembleDebug
   ```
   For a signed release build (`./gradlew :app:assembleRelease`), put a `keystore.properties` file in the project root with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. It's git-ignored. Without it, release builds come out unsigned.
3. Run the unit tests:
   ```sh
   ./gradlew :app:testDebugUnitTest
   ```

**Tech stack:** Kotlin, Jetpack Compose, Material 3 (Expressive), Android Telecom (`InCallService`, `TelecomManager`), DataStore, Coil 3, libphonenumber, graphics-shapes, Haze.

## Credits

PhoneMaterial+ stands on the shoulders of these projects:

- **[MotoFoldCher / LauncherMaterialPlus](https://github.com/rafyvitto/MotoFoldCher)** One of my other apps the base for the theming, Material 3 Expressive components and motion system, color schemes, typography, and both glass design systems. `Material3FrostedEngine.kt` and `LiquidGlassEngine.kt` are ported from it (GPL-3.0).
- **[QWEA0 / Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android)**: the Liquid Glass lens-rim AGSL shader (rounded-rectangle SDF refraction and dispersion) and the gravity-sensor specular light controller. Ported via MotoFoldCher (MIT License).
- **[Chris Banes / Haze](https://github.com/chrisbanes/haze)**: the real-time backdrop blur (`hazeBlur`) and refractive glass (`hazeGlass`) that power the Frosted and Liquid Glass surfaces (Apache License 2.0).
- **[marodriguezd / material-3-frosted](https://github.com/marodriguezd/material-3-frosted)**: the Material 3 Frosted design guidelines (translucent blurred chrome with Haze 2 over Material 3 Expressive, accessibility fallbacks) behind the Frosted design system (MIT License).
- **[kotlalipopus / Expressive-launcher](https://github.com/kotlalipopus/expressive-launcher)**: the Liquid Glass and Material 3 Expressive design tokens and specular chrome that inspired MotoFoldCher's glass styling (MIT License).
- **[Google libphonenumber](https://github.com/google/libphonenumber)**: phone number formatting and the caller-location geocoder (Apache License 2.0).
- **[Coil](https://github.com/coil-kt/coil)**: contact photo loading (Apache License 2.0).
- **[OpenStreetMap](https://www.openstreetmap.org/copyright)** via the **[Overpass API](https://overpass-api.de/)**: nearby-places data, © OpenStreetMap contributors (ODbL).
- **[kitsumed / ShizuCallRecorder](https://github.com/kitsumed/ShizuCallRecorder)**: the approach for capturing call audio through a Shizuku user service as shell (VOICE_CALL / uplink + downlink sources and the shell identity for AudioRecord) (GPL-3.0).
- **[Shizuku](https://github.com/RikkaApps/Shizuku)** / **[Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next)** and the Shizuku API: privileged access for call recording (Apache License 2.0).
- **[AndroidX / Jetpack Compose & Material 3](https://developer.android.com/jetpack/androidx)** (Apache License 2.0).

Each project above keeps its own license. Please see the linked repositories for the full license texts and copyright notices.

## Status

This is a personal project in active, heavy development. Issues and feedback are welcome, but expect things to change quickly.

## Support

If you enjoy PhoneMaterial+, you can support its development on **[Ko-fi](https://ko-fi.com/rafyvitto)** ☕

## License

PhoneMaterial+ is released under the [GNU General Public License v3.0](LICENSE). Code from the projects listed under [Credits](#credits) keeps its original license.
