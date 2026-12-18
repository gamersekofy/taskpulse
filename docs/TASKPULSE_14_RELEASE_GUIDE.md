# TaskPulse 14.x Release & Testing Guide

This guide documents **everything shipped in Phase 1 (`14.0`)** and **everything approved for Phase 2 (`14.1`)**, with numbered, checkbox-driven test cases so you can verify each fix and feature methodically and reference exact IDs (for example, `P1-2.3` or `P1-6.5`) in feedback.

> [!IMPORTANT]
> **Staged Delivery Status:** Only **Phase 1 (`14.0`)** is implemented in the repository right now. **Phase 2 (`14.1`)** is approved and documented below for visibility, **not yet built**—no Phase 2 code will be written until you finish testing Phase 1 and confirm you are ready to move on.

---

## Release Overview

| Module / Track | Version | `versionCode` | Status | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Phase 1** — `:app` (Phone & Tablet) | **`14.0.1`** | `31` | **Implemented — Ready to Test** | `14.0` + Phase 1 polish: Predictive Back on NFC tags, single-row project icon toolbar, landscape corner-anchored & wider spotlight rays, slower content-distorting NFC ripple, falling-confetti haptics |
| **Phase 2** — `:app` (Phone & Tablet) | **`14.1`** *(planned)* | `32` *(planned)* | **Planned — Not Yet Built** | 5 opt-in AGSL shader & optical glass effects; zero new permissions, dependencies, or Firestore changes |
| **Wear OS** — `:wear` | **`5.7-wear`** | `360010026` | **Updated — Ready to Test** | Calm/Soft spotlight beam toggle in Appearance Settings + shared rich haptic envelopes (including ~1.6s falling-confetti flutter) |

---

## Before You Test Phase 1 (Prerequisites)

1. **Keep Firebase config files in place:** `app/google-services.json` (and `wear/google-services.json` if also installing Wear) are intentionally gitignored. Ensure yours are present locally before building so Google Sign-In and Firestore work.
2. **Deploy the updated `firestore.rules` first:** Phase 1 updates `firestore.rules` (and `firebase-blueprint.json`) for the optional `enableDndDuringFocus` field on work items and the new `users/{userId}/nfcTags/{tagId}` subcollection. Deploy them to your Firebase project targeting named database `ai-studio-android-flowstat-58062aad-a218-4bca-a22e-cc1d0e59acd1` before testing DND or NFC saving (otherwise Firestore will reject those writes):
   ```bash
   firebase deploy --only firestore:rules
   ```
   *(All 10 rules tests in `firestore.test.js` pass locally against the Firestore emulator.)*
3. **Recommended test hardware & inputs:**
   - **Phone (Android 14–16, HDR OLED + NFC)** — covers HDR headroom/gainmaps, `NfcAntennaInfo`, Android 15+ Modes/DND, and Android 16 haptic envelopes (if supported by the vibrator).
   - **Tablet (no NFC, plus mouse/trackpad)** — covers non-NFC gating, peeking-card hover, and Quick Add chip dragging/scrolling.
   - **Phone in landscape with 3-button navigation** — covers wallet safe-area insets.
   - **1–2 blank or rewritable NFC tags** (e.g., NTAG213/215/216) — optional; the **Preview NFC ripple** button still lets you inspect the animation without a physical tag.
   - **Wear OS watch (optional)** — covers the new **`Calm spotlight`** toggle in Appearance Settings and shared rich haptic envelopes (`5.7-wear`).

---

# Part 1 — Phase 1 (`14.0`): Implemented Features & Testing Checklist

**Status:** Implemented and verified (debug builds + `firestore.test.js` + `TaskPulse140Test` / regression suites).

---

## 1.1 Mobile & Tablet Bug Fixes

What changed:
- **Focus peeking card hover highlight:** Replaced the unbounded circular hover/ripple target on the peeking card behind the Focus hero with a bounded, shape-clipped ripple, adjusted downward peek offset, and pointer/hand hover cursor.
- **Random task stays inside the wallet (mobile only):** After the random-task spotlight finishes, the full wallet switcher stays open instead of bouncing back to Focus. The picked card expands/focuses and scrolls into view, and tapping Shuffle again excludes the currently previewed card so you can rapidly re-roll. Wear OS behavior is unchanged.
- **Projects detail entry flash:** Restricted the frosted translucent scrim strictly to active predictive-back dragging, removing the brief Material You base-color flash when tapping a project to open it.
- **Quick Add chips mouse scrolling:** Added horizontal click-and-drag scrolling (after moving past system touch slop) and vertical mouse-wheel-to-horizontal scrolling on the Quick Add chip row without interfering with chip taps/clicks.
- **Wallet landscape safe-area insets:** Applied horizontal `navigationBars` and `displayCutout` insets to the wallet overlay and header row so **Switch task**, Shuffle, and Close clear the 3-button nav bar and camera cutout in phone landscape.
- **Project details single-row action toolbar (`14.0.1`):** Replaced the wrapping 3-row labeled action pills (**Edit**, **Archive**/**Unarchive**, **Add to home**, **Write NFC**, **Delete**) with a single compact horizontal row of tonal icon buttons (each preserving a full `48.dp` touch target, accessibility label, and tooltip), with the error-tinted **Delete** button anchored at the trailing edge and **Add Work Item** kept prominent below.

### Checklist

- [ ] **`P1-1.1` Peeking card hover (tablet/mouse):** On **Focus** with a second task queued so the peeking card is visible beneath the hero, move a mouse pointer over the peeking card.
  - *Expected:* Hover highlight is cleanly clipped inside the peeking card's rounded shape (no giant circular overlay behind the hero), and the cursor indicates a clickable target.
- [ ] **`P1-1.2` Random task stays in wallet (mobile):** Open the task wallet (with 3+ queued tasks) and tap **Shuffle**.
  - *Expected:* Spotlight plays and finishes; the wallet **stays open** with the picked task card focused/expanded and scrolled into view. Tapping **Shuffle** again does not pick the exact same card back-to-back (when other tasks exist).
- [ ] **`P1-1.3` Projects detail entry flash:** On **Projects** (test with **Aurora backdrop** both on and off), tap several projects to open their details, and also test an in-progress predictive-back swipe (both completing and canceling it).
  - *Expected:* Tapping into a project transitions cleanly with no brief Material You theme-color flash. Swiping back still reveals the frosted translucent surface only while actively dragging, and reverts cleanly if canceled.
- [ ] **`P1-1.4` Quick Add chips with a mouse:** Open **Quick Add** on a tablet/mouse setup. Click-and-drag horizontally across the quick-option chips, scroll the mouse wheel while hovering over them, and single-click a chip.
  - *Expected:* Both click-and-drag and mouse wheel scroll the chip strip smoothly; normal single clicks still toggle/apply the chip.
- [ ] **`P1-1.5` Wallet landscape insets (phone):** Rotate a phone to **landscape** (both left and right orientations, with 3-button nav enabled) and open the task wallet.
  - *Expected:* The **Switch task** title, **Shuffle** button, and **Close (`×`)** button sit completely clear of both the Android navigation bar and the display cutout, and remain easy to tap.
- [ ] **`P1-1.6` Project details single-row icon toolbar (`14.0.1`):** Open a non-Inbox project on a narrow phone (`~360dp` wide) with home-screen pinning and NFC available, then open an archived project.
  - *Expected:* All action icon buttons (**Edit**, **Archive**, **Add to home**, **Write NFC**, and trailing error-tinted **Delete**) align cleanly on **one horizontal row** with comfortable spacing and no wrapping, while **Add Work Item** remains prominent below. Long-pressing/hovering shows tooltips.

---

## 1.2 Dual-Style HDR Spotlight & HDR Glow Scope

What changed:
- **Two spotlight beam styles** selectable via two live side-by-side preview cards in **Settings → Appearance → Spotlight & Tap Effects → Spotlight beam style**:
  - **`Blinding`** (*"Bright & crisp"*, **default**): Narrow, vivid, intense beam with a crisp blazing-white core and brief entry pulse (peak HDR headroom `3.85×`, settling to `2.55×`).
  - **`Soft`** (*"Calm & pastel"*): Wider, gentler Samsung Health–inspired warm champagne / blush peach / airy sky beam with delicate HDR rim accents and drifting motes (peak HDR headroom `1.50×`, settling to `1.32×`).
- **`HDR glow effects` toggle** in **Settings → Appearance → Visual Effects** (**on by default** on supported HDR displays; disabled on SDR displays with *"This display doesn't report HDR support — standard glow is used"*).
- **Real HDR compositing:** Uses a lifecycle-aware, reference-counted `HdrWindowController` (`COLOR_MODE_HDR` on API 34+, `setDesiredHdrHeadroom` on API 35+) paired with procedural Android 14+ `Gainmap` sprites so highlights actually exceed SDR white without HWUI clamping to `[0, 1]`. Automatically resets to `COLOR_MODE_DEFAULT` / `0f` as soon as the effect ends, on app pause/stop, or under reduced motion / Battery Saver.
- **Aspect-aware corner anchor & landscape width (`14.0.1`):** Both **`Blinding`** and **`Soft`** spotlight rays (AGSL shader and HDR Gainmap sprites) now anchor cleanly to the exact top-left display corner (`(0.0, 0.01)`) across portrait, landscape phones, and tablets so the bright corner source stays visible instead of shifting above/inset from the edge. In landscape, **`Blinding`** widens substantially and both styles normalize distance attenuation so brightness doesn't wash out across wider screens.
- **Strict HDR scope (no film grain):**

| Effect | HDR Gainmap / Headroom? | Notes |
| :--- | :--- | :--- |
| Random-task **Spotlight** | **Yes** (when enabled) | `Blinding` peak `3.85×` / settled `2.55×`; `Soft` peak `1.50×` / settled `1.32×` |
| **NFC tap ripple** | **Yes** (when enabled) | Slower, thicker shockwave peak over ~1.85s |
| **Task deletion sparks** | **Yes** (when enabled) | Brief spark bloom on delete |
| **Confetti** | **No** (SDR) | Unchanged |
| **Film grain** | **Skipped** | Not added anywhere |

### Checklist

- [ ] **`P1-2.1` Preview cards in Appearance:** Open **Settings → Appearance → Spotlight & Tap Effects**.
  - *Expected:* **Spotlight beam style** shows two animated side-by-side preview cards: **Blinding** (*"Bright & crisp"*, selected by default) and **Soft** (*"Calm & pastel"*). Tapping either updates selection and persists across app restarts.
- [ ] **`P1-2.2` `Blinding` spotlight with HDR on:** On an HDR display with **HDR glow effects** on, trigger a random task from the wallet using **Blinding**.
  - *Expected:* Narrow, very bright central beam punches noticeably brighter than SDR UI white during the reveal pulse, settles smoothly without harshly dimming the rest of the screen, and exits cleanly back to normal SDR brightness afterward.
- [ ] **`P1-2.3` `Soft` spotlight with HDR on:** Switch to **Soft** and trigger a random task.
  - *Expected:* Wider, calm, warm pastel beam with subtle corner rim glow and drifting motes—visibly gentler than **Blinding** while still crisp and luminous.
- [ ] **`P1-2.4` `HDR glow effects` toggle off vs. on:** Toggle **HDR glow effects** off and trigger the spotlight (and delete a test task for sparks).
  - *Expected:* Effects remain visible and smooth, rendered purely at standard SDR brightness (no window brightness shift).
- [ ] **`P1-2.5` HDR toggle subtitle (NFC vs. non-NFC):** Inspect the subtitle under **HDR glow effects** on an NFC phone vs. a non-NFC tablet.
  - *Expected:* NFC+HDR device reads *"Brighter highlights for spotlight, NFC ripple & sparks"*. Non-NFC+HDR device reads *"Brighter highlights for spotlight & deletion sparks"* (omits NFC ripple). Non-HDR device disables the switch and reads *"This display doesn't report HDR support — standard glow is used"*.
- [ ] **`P1-2.6` Deletion sparks HDR vs. confetti SDR:** Delete a dummy task to verify bright HDR sparks, then complete a dummy task to verify confetti remains standard SDR (no sudden HDR jump).
- [ ] **`P1-2.7` No film grain:** Inspect dark backgrounds, spotlight vignette, and aurora on an OLED display at high brightness.
  - *Expected:* Smooth gradients with no visible noisy film-grain overlay.
- [ ] **`P1-2.8` Reduced motion / Battery Saver & pause safety:** Enable **Battery Saver** (or system reduced motion), trigger spotlight, and also try pressing Home mid-spotlight.
  - *Expected:* Window headroom is not promoted under Battery Saver / reduced motion, and backgrounding mid-animation never leaves the screen stuck in HDR mode.
- [ ] **`P1-2.9` Landscape corner origin & wider blinding beam (`14.0.1`):** Rotate a phone to **landscape** and trigger the spotlight once with **`Blinding`** and once with **`Soft`**.
  - *Expected:* Both beams visibly burst right from the **top-left corner** of the display (the bright origin flare is clearly visible, not clipped or shifted upward). **`Blinding`** spans noticeably wider than before, closer in visual proportion to portrait.

---

## 1.3 Per-Task Focus Do Not Disturb

What changed:
- **Opt-in per task (off by default):** Stored as optional `WorkItem.enableDndDuringFocus` in Firestore.
- **Task editor control:** In New / Edit Work Item, toggle **`Silence notifications while working`** (*"Only during work periods — breaks stay unmuted"*). Turning it on without permission shows an inline banner (*"Allow Do Not Disturb access so TaskPulse can mute alerts automatically."*) with an **`Allow`** button opening Android's Notification Policy Access settings.
- **Settings row:** **Settings → Focus & Scheduling → `Focus Do Not Disturb`** shows live access status (*"Allowed • Opt in per task to mute during work periods"* or *"Tap to grant Do Not Disturb access for opted-in tasks"*).
- **System rule behavior:** Uses `AutomaticZenRule` named **`TaskPulse Focus`** (API 29+; on Android 15+ uses the updated `Builder` with `TYPE_OTHER`, focus icon, trigger description *"Active during opted-in TaskPulse work periods"*, and `setManualInvocationAllowed(false)` so it cannot be accidentally flipped on manually from system Modes). Falls back to `setInterruptionFilter` on API 24–28.
- **Strict active window:** Turns on **only** while an opted-in task is actively running in a **`WORK`** period. Automatically turns off on **`BREAK`**, pause, completion, task deletion, foreground service stop, or sign-out—even if `POST_NOTIFICATIONS` is denied.

### Checklist

- [ ] **`P1-3.1` Default off & permission banner:** Create a new task and scroll to the DND toggle before granting permission.
  - *Expected:* **Silence notifications while working** is **Off** by default. Toggling it **On** reveals the inline banner with the **Allow** button. Tapping **Allow** opens Android's DND access screen; returning after granting hides the banner.
- [ ] **`P1-3.2` Settings status row:** Check **Settings → Focus & Scheduling → Focus Do Not Disturb** before and after granting permission.
  - *Expected:* Subtitle switches from *"Tap to grant Do Not Disturb access for opted-in tasks"* to *"Allowed • Opt in per task to mute during work periods"*.
- [ ] **`P1-3.3` Activates during `WORK`, clears on `BREAK`:** Create an opted-in 2-block task with a break (you can tap **Next** to jump straight into the break instead of waiting) and start it.
  - *Expected:* DND / **`TaskPulse Focus`** mode turns **On** during the running work block, turns **Off** automatically when entering the break, and turns **On** again when the next work block begins.
- [ ] **`P1-3.4` Clears on pause, switch, complete, delete, sign-out:** While the opted-in task is running in `WORK` (DND active), test pausing, switching to a non-opted-in task, completing the task, deleting it, and signing out.
  - *Expected:* Every one of those transitions turns DND **Off** immediately (never stays stranded on).
- [ ] **`P1-3.5` Non-opted-in task stays untouched:** Start a normal task with the toggle **Off**.
  - *Expected:* DND does **not** turn on.
- [ ] **`P1-3.6` Android 15+ Modes entry (if on Android 15/16):** Open Android **Settings → Modes** (or **Modes and Routines** / **Do Not Disturb**).
  - *Expected:* **`TaskPulse Focus`** appears with the TaskPulse icon and description *"Active during opted-in TaskPulse work periods"*, and cannot be toggled on manually outside TaskPulse.
- [ ] **`P1-3.7` Background / screen-off behavior:** Start an opted-in work period, lock the screen or switch apps, and let it roll over into break (or pause it from the notification / Quick Settings tile).
  - *Expected:* DND toggles cleanly without needing the app in the foreground.

---

## 1.4 Quick Settings Tiles

What changed:
- Added two Quick Settings tiles (edit your Android Quick Settings shade to add them):
  1. **`Focus timer`**: Starts or pauses the current (or next queued) task directly via the foreground service using the cached widget snapshot—no need to open the app—or opens the app if no task is cached / signed out. Subtitles include `Tap to start`, `Updating…`, `No active tasks`, and `Sign in to use`.
  2. **`Quick add`** (`New task`): Collapses the shade and launches TaskPulse straight into the Quick Add flyout.

### Checklist

- [ ] **`P1-4.1` Add both tiles:** Open the Android Quick Settings editor and drag **Focus timer** and **Quick add** into your active shade.
  - *Expected:* Both tiles appear with crisp vector icons and matching labels.
- [ ] **`P1-4.2` `Focus timer` start & pause:** With at least one active task queued, tap **Focus timer** from the home screen (or another app).
  - *Expected:* Tile transitions briefly (`Updating…` if applicable) and flips to its active state as the timer begins running; tapping it again pauses the timer and returns the tile to inactive.
- [ ] **`P1-4.3` `Focus timer` state sync:** Start/pause a timer *inside* the app, then pull down Quick Settings.
  - *Expected:* Tile active/inactive state and subtitle reflect the live timer state.
- [ ] **`P1-4.4` `Focus timer` empty / signed-out states:** Test with no active tasks or while signed out.
  - *Expected:* Subtitle reflects `No active tasks` or `Sign in to use`, and tapping safely opens the app instead of crashing.
- [ ] **`P1-4.5` `Quick add` tile:** From the home screen or another app, tap **Quick add** in Quick Settings.
  - *Expected:* Notification shade collapses and TaskPulse opens directly with the Quick Add flyout ready to type.

---

## 1.5 App Shortcuts

What changed:
- **3 static shortcuts** (`res/xml/shortcuts.xml`) with badged circular icons: **`Quick add`**, **`Today`**, and **`Focus`**.
- **Up to 2 reactive dynamic shortcuts** managed by `ShortcutCoordinator`: prioritized **active → paused → queued**, deduplicated, excluding `DONE` tasks, and automatically cleared on sign-out.
- **Pinned shortcuts** from inside task detail and project detail (**`Add to home`** button, shown only when the launcher reports pinned-shortcut support).

### Checklist

- [ ] **`P1-5.1` Static shortcuts:** Long-press the TaskPulse launcher icon and tap **Quick add**, **Today**, and **Focus** one by one.
  - *Expected:* All 3 show cleanly with colored circular badge icons and jump straight to Quick Add, Today, and Focus (both cold start and warm start).
- [ ] **`P1-5.2` Dynamic shortcuts:** Have an active/paused/queued task, then long-press the TaskPulse icon.
  - *Expected:* Up to 2 top-priority tasks appear (active first, then paused, then queued), no completed tasks, and no duplicates. Tapping one opens/focuses that task.
- [ ] **`P1-5.3` Dynamic shortcut cleanup on sign-out:** Sign out of TaskPulse and long-press the app icon.
  - *Expected:* Dynamic task shortcuts are cleared immediately.
- [ ] **`P1-5.4` Pinned shortcuts:** Open a task detail sheet and a project detail view, tap **`Add to home`**, confirm the launcher prompt, and tap the resulting home-screen icon.
  - *Expected:* Each pinned shortcut jumps directly to that specific task (on Focus) or project detail screen.

---

## 1.6 NFC Tap-to-Focus, Prismatic Ripple & Tag Manager (Mobile Only)

What changed:
- **Configurable ripple origin** in **Settings → Appearance → Spotlight & Tap Effects → NFC tap ripple origin**:
  - **`Top edge`** (*"From top center"*, **default**): Ripple erupts from `(0.5, 0.0)`.
  - **`NFC coil`** (*"From your NFC coil"*): Uses Android 14+ `NfcAdapter.getNfcAntennaInfo()` to map your phone's real physical coil coordinates into screen space, automatically rotated for `0° / 90° / 180° / 270°` and safely clamped inside the screen. If the device doesn't report antenna coordinates, only **`NFC coil`** is disabled with *"Coil location isn't reported by this device"*.
- **Strict non-NFC device gating:** `android.hardware.nfc` is declared `required="false"`. On devices without NFC hardware:
  - Both ripple-origin preview cards are greyed out and disabled (*"NFC is not supported on this device"* / *"Unavailable"*).
  - The **`NFC tags`** row is completely hidden in Settings.
  - All **`Write NFC`** buttons are hidden in task and project detail screens.
  - Foreground dispatch never registers, the `nfcTags` Firestore listener never starts, and the tag manager auto-closes if ever reached.
- **Tag manager (`Settings → NFC tags`):** Synced to Firestore `users/{userId}/nfcTags/{tagId}`. Handles NFC-off banner (**`NFC is turned off`** + **`Open NFC settings`**), empty state (**`Write first tag`** / **`Turn on NFC`**), saved tags list (label, action, target, last-tapped time, rewrite, **`Preview NFC ripple`**, delete via **`Remove NFC tag?`**), and a pulsing radar **`Write NFC tag`** / **`Rewrite NFC tag`** dialog.
- **NDEF payload format:** `taskpulse://nfc?action=<...>&targetId=<...>&tagId=<...>` paired with an Android Application Record (`com.miaucorp.taskpulse`).
- **5 supported actions:** **`Focus & start`**, **`Select task`**, **`Open project`**, **`Toggle focus`**, **`Quick add`**.
- **Prismatic ripple overlay (`14.0.1`):** Slowed from `1.12s` to **`1.85s`** with a thicker wavefront and a real Android 13+ content-refraction `RenderEffect` that bends/distorts actual underlying UI pixels as the wave sweeps across the screen (optional HDR gainmap peak; calm ~480ms fade ring under reduced motion). Duplicate ripple haptic trigger removed.
- **NFC Tag Manager Predictive Back (`14.0.1`):** Upgraded **`Settings → NFC tags`** to `PredictiveBackHandler` matching Settings (edge-aware slide, subtle scale, rounded corners, and spring cancel recovery).
- **Why Wear OS NFC is excluded:** Wear OS restricts third-party apps from receiving background/NDEF tag scans (reserving the watch NFC radio for HCE/Wallet payments), so NFC actions and ripple stay mobile-only.

### Checklist

- [ ] **`P1-6.1` Ripple origin previews (NFC phone):** Open **Settings → Appearance → Spotlight & Tap Effects → NFC tap ripple origin**.
  - *Expected:* **Top edge** (*"From top center"*) is selected by default. If your phone reports antenna info (Android 14+), **NFC coil** (*"From your NFC coil"*) is enabled with the highlighted dot at the coil location; otherwise it is disabled with *"Coil location isn't reported by this device"*.
- [ ] **`P1-6.2` Coil alignment & rotation (if `NFC coil` available):** Select **NFC coil**, open **Settings → NFC tags**, and tap the **Preview NFC ripple** button in portrait and then in landscape (both sides).
  - *Expected:* The prismatic ripple bursts from the physical location of your phone's NFC coil in every rotation (and the write dialog says *"Hold a blank or rewritable NFC tag near the highlighted sensor spot on the back of your phone."*).
- [ ] **`P1-6.3` Strict non-NFC device gating (tablet):** Check a tablet/device without NFC hardware:
  1. **Settings → Appearance → Spotlight & Tap Effects** → subtitle reads *"NFC is not supported on this device"*; both cards are disabled and show *"Unavailable"*.
  2. **Settings** main list → **`NFC tags`** row is **not shown**.
  3. Task detail sheet & Project detail view → **`Write NFC`** button is **not shown**.
- [ ] **`P1-6.4` NFC turned off state:** Turn off NFC in Android system settings, then open **Settings** and tap **`NFC tags`**.
  - *Expected:* Settings subtitle reads *"NFC is turned off • Tap to manage"*. Inside the screen, the **`NFC is turned off`** banner shows **`Open NFC settings`**, which launches system NFC settings; turning NFC back on updates the UI cleanly.
- [ ] **`P1-6.5` Write from task detail & project detail:** Open a task → tap **`Write NFC`** (pre-selects **Focus & start** for that task). Open a project → tap **`Write NFC`** (pre-selects **Open project** for that project). Hold a tag to the back of the phone.
  - *Expected:* Radar dialog writes the tag, confirms success with haptic feedback, saves it to Firestore, and displays it in **`NFC tags`** with the updated saved count in Settings.
- [ ] **`P1-6.6` Write & test all 5 actions:** Create/rewrite tags for **`Focus & start`**, **`Select task`**, **`Open project`**, **`Toggle focus`**, and **`Quick add`**, then tap each tag:
  - *Expected:*
    - `Focus & start`: switches to Focus, selects the task, starts the timer.
    - `Select task`: switches to Focus and selects the task without auto-starting.
    - `Open project`: navigates to the Projects tab and opens that project's detail pane.
    - `Toggle focus`: starts/pauses the current focus timer.
    - `Quick add`: opens the Quick Add flyout.
    - Every tap fires the prismatic ripple (from the chosen origin), plays the NFC ripple haptic, closes any open settings/wallet/detail overlay before navigating, and updates the tag's last-tapped timestamp.
- [ ] **`P1-6.7` Tapping while app is closed / in another app:** Close or background TaskPulse and tap a written tag.
  - *Expected:* Android routes the `taskpulse://nfc` + AAR intent to TaskPulse, launches it, plays the ripple, and runs the action.
- [ ] **`P1-6.8` Rewrite & delete saved tag:** In **`NFC tags`**, rewrite an existing tag with a new label/action, then delete a tag and confirm **`Remove NFC tag?`**.
  - *Expected:* Both updates persist across app restart and sync via Firestore.
- [ ] **`P1-6.9` Missing / deleted target safety:** Delete a task that an existing NFC tag still points to, then tap that tag.
  - *Expected:* App handles it gracefully without crashing or entering a broken state.
- [ ] **`P1-6.10` Reduced motion ripple:** Turn on system reduced motion and tap **Preview NFC ripple**.
  - *Expected:* Displays a calm fade ring instead of the fast prismatic warp shockwave.
- [ ] **`P1-6.11` Sign-out safety:** Sign out and verify saved NFC tags don't leak to another account (and Firestore rules reject cross-user access).
- [ ] **`P1-6.12` Slower, thicker, content-distorting ripple (`14.0.1`):** Tap **Preview NFC ripple** (or scan a tag) over dense text/cards.
  - *Expected:* Ripple unfolds over ~1.85s with a thicker prismatic band that visibly bends/refracts underlying UI content, paired with a single longer haptic wave (no double buzz).
- [ ] **`P1-6.13` NFC Tag Manager Predictive Back (`14.0.1`):** Open **Settings → NFC tags**, begin a back gesture from either edge, release partway to cancel, then swipe back fully to close.
  - *Expected:* Screen smoothly scales, slides toward the gesture edge, rounds its corners, springs back on cancel, and dismisses cleanly on commit.

---

## 1.7 Shared Rich Haptic Envelopes & Confetti Feel (Mobile + Wear OS)

What changed:
- Extracted all 8 `BasicEnvelopeBuilder` haptic envelopes into **`SharedHapticEnvelopes`** (`:shared`) so mobile (`:app`) and Wear OS (`:wear` `5.7-wear`) share identical curves, falling back cleanly to API 30+ `VibrationEffect.Composition` and legacy `HapticFeedbackConstants`:
  - `SpotlightSwell`, `SpotlightReveal`, `NfcRipple` (lengthened to ~820ms), `NfcWriteSuccess`, `FocusStart`, `FocusPause`, `Celebration`, `DeleteSparks`.
- **Falling-confetti haptics (`14.0.1` / `5.7-wear`):** Upgraded `Celebration` to a 16-point **`~1.6s`** Samsung Health–inspired curve (crisp initial pop + secondary sparkle + tapering irregular flutters mimicking falling confetti), matched by staggered `CelebrationFlutterTaps` for API 30+ fallback devices.
- **Wear OS calm spotlight (`5.7-wear`):** Added a **`Calm spotlight`** toggle in **Watch Settings → Appearance** (`Blinding • Bright & crisp` default vs. `Soft • Calm & pastel`) mirroring the mobile calm ray palette and visible top-left origin flare.
- **Wear OS haptics parity (`5.7-wear`):** Upgraded `WatchHaptics` to run the full Android 16 envelope → API 30+ composition → legacy pipeline and wired `focusStart()`, `focusPause()`, `spotlightSwell()`, `spotlightReveal()`, `celebration()`, and `deleteSparks()`.
- Respects **Settings → Focus & Scheduling → `Haptic Feedback`** on mobile.

### Checklist

- [ ] **`P1-7.1` Distinct tactile feel (Android 16 supported device):** Trigger spotlight (swell + reveal), NFC ripple preview, NFC write success, Focus start, Focus pause, task completion (celebration), and task deletion (sparks).
  - *Expected:* Each event produces a crisp, noticeably tailored tactile curve (not a single flat buzz).
- [ ] **`P1-7.2` Older / non-envelope device fallback:** Trigger the same actions on a tablet or Android ≤ 15 phone.
  - *Expected:* Smooth fallback vibrations with no crashes or errors.
- [ ] **`P1-7.3` `Haptic Feedback` toggle off:** Disable **Settings → Focus & Scheduling → Haptic Feedback** and repeat a few actions.
  - *Expected:* Envelopes stay completely silent.
- [ ] **`P1-7.4` Falling-confetti celebration feel (phone & watch):** Complete a task on both phone and Wear OS watch.
  - *Expected:* Initial celebratory pop followed by tapering light flutters over ~1.6s matching the falling confetti particles.
- [ ] **`P1-7.5` Wear OS `Calm spotlight` toggle & haptics (`5.7-wear`):** On the watch, open **Settings → Appearance → Calm spotlight**, toggle between **`Blinding`** and **`Soft`**, and trigger a random task, focus start/pause, complete, and delete.
  - *Expected:* Random task renders the soft pastel beam when toggled on (and persists across restart), and watch actions play the shared rich haptic curves matching phone.

---

## 1.8 Quick Regression Checks

- [ ] **`P1-8.1` Existing tasks & projects compatibility:** Load older tasks created before `14.0` (without `enableDndDuringFocus`). Open, edit, and save one.
  - *Expected:* Loads with DND off and saves cleanly without schema/rules errors.
- [ ] **`P1-8.2` Version check:** Verify `:app` reports **`14.0.1`** (`versionCode 31`) and `:wear` reports **`5.7-wear`** (`versionCode 360010026`).
- [ ] **`P1-8.3` Wear OS random-task flow preserved:** On the watch, verify random-task selection still uses the prior watch flow (not the mobile stay-in-wallet change).
- [ ] **`P1-8.4` Tablet NFC-off / mouse coexistence:** Verify standard browsing on tablet (Focus, Today, Schedule, Projects, Search, Settings) shows no slowdowns, extra hover artifacts, or console/log errors.

---

## 1.9 Phase 1 Technical Reference (Changes & Tests)

- **Manifest permissions / features added:** `android.permission.NFC`, `android.hardware.nfc` (`required="false"`), `ACCESS_NOTIFICATION_POLICY` (already/required for DND rule control), Quick Settings tile services (`FocusTimerTileService`, `QuickAddTileService`), and `taskpulse://nfc` intent filter. *(No new permissions or dependencies in `14.0.1` / `5.7-wear`.)*
- **Firestore schema changes (in `firestore.rules` & `firebase-blueprint.json`):**
  - `WorkItem.enableDndDuringFocus` — optional `boolean` (rejects non-booleans like `"yes"` or `1`).
  - `users/{userId}/nfcTags/{tagId}` — owner-only CRUD, strict allowed keys, validates the 5 action types, enforces `targetId` for actions that require one, and keeps `userId` / `createdAt` immutable.
- **Automated checks verified on Phase 1 (`14.0.1` / `5.7-wear`):**
  - `firestore.test.js`: 10/10 passing against Firestore emulator (unchanged in `14.0.1`).
  - `:app:assembleDebug` and `:wear:assembleDebug`: passing.
  - `:shared:testDebugUnitTest` (including `SharedHapticEnvelopesTest`), `:app:testDebugUnitTest` (`TaskPulse140Test`, `TaskPulse136Test`, `TaskPulse134UiTest`, `UiFixesAndSettingsTest`), and `:wear:testDebugUnitTest` (`WatchUpdate1401Test`, `WatchUpdate136Test`): passing.

---
---

# Part 2 — Phase 2 (`14.1`): Planned Features (Not Yet Built)

> [!NOTE]
> **Not Yet Implemented:** Everything in Part 2 reflects the **approved Phase 2 plan** (`TaskPulse 14.1 — AGSL Shaders & Optical Glass Suite`). None of these toggles or shaders exist in the app yet. Draft test IDs (`P2-...`) are included so this document is ready to use immediately once Phase 2 is built.

### Confirmed Decisions & Guardrails

- **All 5 effects default to `Off`** (opt-in individually inside a new **Settings → Appearance → `Advanced Shaders & Glass`** section directly below **Spotlight & Tap Effects**). Task deletion stays on **`Sparks`** until you select **`Ember dissolve`**.
- **Zero cost when off:** The shared offscreen backdrop capture layer, gyroscope listener, and dissolve card-snapshot hooks stay completely inactive unless their corresponding toggle is enabled and visible.
- **Scoped HDR & no film grain:** Film grain remains **skipped** everywhere (only invisible sub-LSB micro-dithering against 8-bit OLED banding). **`Ember dissolve`** reuses the Phase 1 brief HDR peak (`~2.4×`) strictly along its molten burn edge when **HDR glow effects** is enabled. **`Breathing focus orb`** stays strictly **SDR** to prevent battery drain or card dimming during 25–90 minute sessions.
- **No new Gradle dependencies, no new permissions, no Firestore changes, and Wear OS stays at `5.7-wear`.** Uses existing Compose BOM `2025.09.00` (`Modifier.blur`, `rememberGraphicsLayer`, Android 13+ `RenderEffect.createRuntimeShaderEffect` / `createChainEffect`).

---

## 2.1 Liquid Glass Edge-Refraction Hybrid *(Planned)*

- **Toggle:** **Settings → Appearance → Advanced Shaders & Glass → `Liquid Glass edges`** (default: **Off**; requires **Android 13+**).
- **Confirmed scope:** Floating navigation pill (plus its gliding active tab capsule), primary scalloped cookie FAB, navigation rail FAB on landscape/tablets, inline **Quick Add** flyout, and **modal bottom sheets**.
- **Planned behavior:**
  - Chains a lightweight Gaussian blur with an SDF-gradient AGSL refraction `RenderEffect` and a fine top-edge Fresnel glint tinted with M3 semantic tokens (`surfaceContainerHigh`, `primary`, `primaryContainer`, `outlineVariant`) balanced for light and dark themes.
  - All icons and tab labels render *above* the shader so text stays razor sharp.
  - When enabled, disables the redundant full-width bottom gradient blur strip from **Floating bar blur** so the capsule rims don't get double-blurred into mush (**Floating bar blur** remains a separate toggle).
- **Draft checks (for after Phase 2 ships):**
  - [ ] **`P2-1.1`** *(Planned)* Default **Off**; disabled with *"Requires Android 13 or later"* on Android ≤ 12.
  - [ ] **`P2-1.2`** *(Planned)* Scrolling lists and aurora visibly bend near the outer rim of the floating nav pill and cookie FAB while icons/labels remain crisp.
  - [ ] **`P2-1.3`** *(Planned)* Gliding active tab capsule shows a frosted lens highlight during tab switches; nav rail FAB shows the glass rim on tablet/landscape.
  - [ ] **`P2-1.4`** *(Planned)* Quick Add flyout and modal bottom sheets display a refractive top bevel and caustic rim in both light and dark themes.

---

## 2.2 Iridescent Foil Sheen *(Planned)*

- **Toggle:** **Settings → Appearance → Advanced Shaders & Glass → `Iridescent foil sheen`** (default: **Off**; full AGSL on **Android 13+**, smooth layered-gradient fallback on older versions).
- **Confirmed scope:** **Focus hero card** and **wallet task cards** (works independently of **3D card tilt**, and shares pointer coordinates when both are enabled).
- **Planned behavior:**
  - Apple Card–style cosine-modulated thin-film spectrum (pearl, champagne, rose-gold, mint, lavender) softly blended with each card's own pastel color and ink so titles and timers never wash out.
  - Driven by `Sensor.TYPE_GAME_ROTATION_VECTOR` (fallback `TYPE_ROTATION_VECTOR`) — zero permissions, immune to desk/MagSafe compass drift — registered **only** while a foil card is visible and resumed, rotated for `display.rotation`, and auto-recentered to your natural holding angle.
  - Also responds smoothly to **mouse hover** and **touch press/drag** (critically damped springs) without blocking clicks or scrolling.
- **Draft checks (for after Phase 2 ships):**
  - [ ] **`P2-2.1`** *(Planned)* Default **Off**; enabling adds a subtle pearlescent sheen on the Focus hero card and wallet task cards without hurting legibility.
  - [ ] **`P2-2.2`** *(Planned)* Tilting the phone glides the sheen smoothly across the card in portrait, landscape, and flat-on-desk/lying-down angles (auto-recenters).
  - [ ] **`P2-2.3`** *(Planned)* On tablet/mouse, hovering and pressing/dragging steer the light band without blocking taps or wallet scrolling.
  - [ ] **`P2-2.4`** *(Planned)* Works cleanly both with **3D card tilt** on and off, and pauses sensor polling when backgrounded or under Battery Saver.

---

## 2.3 Ember Dissolve Task Deletion Effect *(Planned)*

- **Control:** **Settings → Appearance → Advanced Shaders & Glass → `Task deletion effect`** — two side-by-side miniature live preview cards: **`Sparks`** (**default**) and **`Ember dissolve`** (requires **Android 13+**; both muted when **Confetti & sparks** is turned off).
- **Planned behavior:**
  - Zero-overhead idle path: snapshot `GraphicsLayer` handles are only attached to tracked task cards when **`Ember dissolve`** is active on Android 13+.
  - On delete confirmation, captures the card's immutable `ImageBitmap` immediately before deleting (falling back to a theme-styled rounded card silhouette if deleted from a detail sheet or while offscreen) so Firestore deletion isn't delayed and the list closes the gap underneath cleanly.
  - Over ~1.05s, an organic jagged burn front consumes the card inward: intact card → warm charcoal ash → blackbody molten lip (`deep crimson → ember orange → gold → white-hot core`, optional brief `~2.4×` HDR bloom when **HDR glow effects** is on) + rising ember motes.
  - Plays a slightly longer, softer crackling fade haptic envelope (via the Phase 1 pipeline) distinct from **Sparks**.
- **Draft checks (for after Phase 2 ships):**
  - [ ] **`P2-3.1`** *(Planned)* Default is **`Sparks`**; **`Ember dissolve`** is disabled with *"Requires Android 13 or later"* on Android ≤ 12, and both cards are muted when **Confetti & sparks** is off.
  - [ ] **`P2-3.2`** *(Planned)* Deleting a task directly from a list dissolves the actual captured card pixels over ~1.05s with glowing burn edge, rising embers, and softer crackling haptic while the list collapses cleanly underneath.
  - [ ] **`P2-3.3`** *(Planned)* Deleting a task from a detail sheet (or offscreen card) gracefully plays the themed silhouette dissolve with no crash or stuck item.
  - [ ] **`P2-3.4`** *(Planned)* With **HDR glow effects** on, only the brief molten burn edge boosts HDR (released immediately on completion); under reduced motion, swaps to a crisp ~220ms fade-out.

---

## 2.4 Full-Screen Breathing Focus Orb *(Planned)*

- **Toggle:** **Settings → Appearance → Advanced Shaders & Glass → `Breathing focus orb`** (default: **Off**; full AGSL on **Android 13+**, smooth layered-gradient fallback on older versions).
- **Confirmed scope:** **Full-screen ambient backdrop behind the Focus tab**, smoothly crossfading out (~400ms) on Today, Schedule, Projects, Search, or when opening the focus wallet.
- **Session-aware states (strictly SDR, light & dark tuned):**

| Session State | Planned Palette | Cadence / Motion |
| :--- | :--- | :--- |
| **Idle** | Soft `primary` + `secondary` | Gentle low-contrast ~9s breath |
| **Active Work** | Grounded `primary` + `tertiary` (or project accent) | Steady ~6s inhale-hold-exhale; filaments enrich with progress |
| **Break** | Soothing `secondary` / cool teal-mint | Wide ~8s (4s in / 4s out) exhale-weighted breath |
| **Paused** | Muted luminosity | Settles gently into a near-still hold |
| **Overtime** | Subtle warm amber-coral perimeter halo | Gentle wrap-up cue (no harsh flashing) |

- **Coexistence with Aurora:** Blends atop **Aurora backdrop** with radial edge falloff so aurora ribbons peek gently around the outer corners.
- **Draft checks (for after Phase 2 ships):**
  - [ ] **`P2-4.1`** *(Planned)* Default **Off**; appears only behind the Focus tab and smoothly crossfades out when switching to Today, Schedule, Projects, Search, or opening the wallet.
  - [ ] **`P2-4.2`** *(Planned)* Palette and breathing tempo interpolate smoothly across Idle, Work, Break, Paused, and Overtime without snapping mid-breath.
  - [ ] **`P2-4.3`** *(Planned)* Blends cleanly with **Aurora backdrop** both on and off, in both light and dark themes.
  - [ ] **`P2-4.4`** *(Planned)* Stays strictly SDR (never triggers HDR headroom promotion).

---

## 2.5 OS-Level True Window Backdrop Blur *(Planned)*

- **Toggle:** **Settings → Appearance → Advanced Shaders & Glass → `Window backdrop blur`** (default: **Off**; requires **Android 12+** *and* live `WindowManager.isCrossWindowBlurEnabled`).
- **Planned scope:** **Modal bottom sheets, dialogs** (task detail, editor, NFC write dialog, delete dialog), and the **inline Quick Add flyout**.
  - Separate-window sheets/dialogs use native SurfaceFlinger `FLAG_BLUR_BEHIND` / `setBackgroundBlurRadius` (zero bitmap copy overhead) and restore cleanly on dismissal or when the OS disables blur.
  - Inline **Quick Add** uses animated in-app `Modifier.blur` scaled continuously with swipe-down dismiss progress, plus the shared backdrop capture layer.
  - **Main app window stays opaque** (not translucent over your home-screen wallpaper) so system predictive back-to-home animations and battery life stay reliable across OEM skins (including One UI).
- **Draft checks (for after Phase 2 ships):**
  - [ ] **`P2-5.1`** *(Planned)* Default **Off**; live subtitle updates to *"Requires Android 12 or later"* or *"Turned off by system settings or Battery Saver"* when unavailable.
  - [ ] **`P2-5.2`** *(Planned)* Opening modal sheets and dialogs cleanly blurs the live workspace behind them (including aurora/orb) under a lighter scrim, and leaves zero lingering blur when dismissed.
  - [ ] **`P2-5.3`** *(Planned)* Opening Quick Add blurs the workspace behind it and fades blur smoothly while swiping the flyout down to dismiss.

---

## 2.6 Phase 2 Compatibility & Fallback Summary *(Planned)*

| Effect | Android 13+ (API 33+) | Android 12 (API 31–32) | Android ≤ 11 (API 24–30) | Reduced Motion | Battery Saver |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Liquid Glass edges** | Full AGSL refraction + Fresnel | Disabled (*Requires Android 13+*) | Disabled (*Requires Android 13+*) | Static refractive edge | Same static edge |
| **Iridescent foil sheen** | Full AGSL thin-film | Layered-gradient fallback | Layered-gradient fallback | Frozen fixed angle; no sensor | Sensor paused; hover/tap still work |
| **Ember dissolve** | Full AGSL burn + embers | Disabled (*Requires Android 13+*) | Disabled (*Requires Android 13+*) | ~220ms crisp fade-out | Skips HDR burn-edge boost |
| **Breathing focus orb** | Full AGSL nebula | Layered-gradient fallback | Layered-gradient fallback | Static serene halo | Held static |
| **Window backdrop blur** | SurfaceFlinger + inline blur* | SurfaceFlinger + inline blur* | Disabled (*Requires Android 12+*) | Disabled / standard scrim | Auto-off when OS disables cross-window blur |

*\*Subject to live `WindowManager.isCrossWindowBlurEnabled` support on the device.*

---
---

# Part 3 — Feedback Template

Copy and fill in lines for any item you want adjusted (screenshots welcome):

```markdown
### Phase 1 Feedback
- **Device(s) & Android version:** (e.g., Galaxy S25 Ultra Android 16, Galaxy Tab S9 Android 15)
- **Rules deployed?** Yes / No

**Issues / Tweaks:**
- `[P1-x.y]` (Severity: Blocker / Minor / Polish) — What happened vs. what you expected:
- `[P1-x.y]` — ...

**Ready for Phase 2?** Not yet (fix above first) / Yes, start Phase 2!
```
