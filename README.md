# Touch Lock

Touch Lock is a small accessibility utility that freezes the app in front so
accidental screen touches cannot change it. It turns on only through Android's
both-volume-key accessibility shortcut, and the same shortcut always turns it
off.

## How it works

Touch Lock is an `AccessibilityService` registered as the target of the
volume-key accessibility shortcut:

- **On:** the system toggles the service on. The service adds a full-screen
  `TYPE_ACCESSIBILITY_OVERLAY` that consumes every touch, filters the Back, Home
  and Recents keys, and takes over touch gestures the same way TalkBack does.
- **Off:** the same shortcut toggles the service off. The system unbinds it,
  the overlay is removed, and touch is restored. There is deliberately no
  in-app lock button.

### Gesture capture

Android's system navigation gestures are handled by input monitors that see
touches before any window. An overlay alone cannot stop them. TalkBack solves
this with the `TouchInteractionController`: while a callback is registered, a
new touch can be classified as **touch exploration**, and the framework then
converts it into hover events instead of passing the raw gesture through.

Touch Lock does the same thing, only while its overlay is displayed. A real
swipe is captured (`state=TOUCH_INTERACTING` →
`requestTouchExploration()` → `state=TOUCH_EXPLORING`), and the service also
requests multi-finger gestures, so one- and two-finger swipes cannot pull down
the shade or trigger Home/Back/Recents. Gesture navigation remains enabled; the
system gestures simply work normally again after the volume chord unlocks.

This requires the built-in **Touch exploration** accessibility permission for
Touch Lock. It is a standard accessibility setting, not an extra app. Allow it
when Android asks; the grant persists across locks, so the app's status card
reads **Gesture lock: ready** while unlocked too.

On Android versions before 13, the `TouchInteractionController` is unavailable;
there the overlay still blocks touch and hardware keys, and 3-button navigation
is needed to prevent the system swipe from escaping.

### The safety interlock

The service refuses to engage unless **both** of these are true:

1. `accessibility_shortcut_target_service` contains Touch Lock (the
   volume-key shortcut is assigned to it), and
2. Android's one-time `accessibility_shortcut_dialog_shown` warning has been
   accepted.

The first shortcut use shows Android's confirmation dialog. That dialog is a
normal system window *below* accessibility overlays, so Touch Lock stays off
until the dialog has been shown. If the shortcut is configured while the
service is already running, the service disables itself (the app shows
"Confirm shortcut"); the next shortcut press starts a fresh, engaged instance.
Removing the shortcut assignment while locked immediately releases touch.
Turning the screen off or showing the keyguard also releases the overlay so the
device can be unlocked; it re-engages after unlock.

The only way to engage the lock is the shortcut that also disengages it, so an
accidental activation cannot leave you without a way out.

## Setup

1. Install the APK.
2. Open **Settings → Accessibility** and turn on **Touch Lock**. Allow
   **Touch exploration** when Android asks (the app will warn if this is
   missing).
3. On the same screen, open **Accessibility shortcut** and set the target to
   **Touch Lock**.
4. Press and hold both volume buttons once and accept Android's confirmation.
   Touch Lock disables itself at this point; the app status becomes **Ready**.
5. Hold both volume buttons to lock the current app. Hold them again to unlock.

The status card shows service on/off, shortcut set/unset, the one-time
confirmation state, and whether gesture capture is ready. The service is
normally off while unlocked; the volume chord turns it on and off.

Android 13+ may block accessibility for sideloaded apps. If Touch Lock is
greyed out under Accessibility, open the app's system settings, choose
**Allow restricted settings**, and try again.

## Build and test

Requires JDK 17+ and Android SDK 35.

```sh
./gradlew test lint assembleDebug
```

The debug APK is written to
`app/build/outputs/apk/debug/app-debug.apk`.

The JVM tests cover parsing of the system's colon-separated
`ComponentName` list, including the full and shorthand component forms and
malformed entries.

### Verified on the Android 15 emulator

- Real MT-B touchscreen swipes (not injected `input` events, which bypass the
  accessibility input filter): `TOUCH_INTERACTING` → touch exploration requested
  → `TOUCH_EXPLORING`; the app stayed in place with the overlay up.
- With the lock on, one-finger swipes from the top, bottom, left and right
  edges, plus two-finger swipes from the top and bottom, did not open the
  notification shade or leave Settings; top swipes opened the shade when
  unlocked.
- Volume chord on/off toggles the service; chord off removes the overlay and
  restores normal touch.
- First-run shortcut confirmation is visible and tappable; the service stays
  idle until it is accepted.
- Overlay sits above the status bar, notification shade, taskbar and the
  shortcut warning dialog (`mBaseLayer=311000`).
- Screen off hides the overlay; screen on re-engages it once interactive.
- Removing the shortcut target while locked releases the overlay.
- Hardware Back and Home key events are consumed; Recents was verified on the
  previous emulator run.
- The main screen pads for Android 15's edge-to-edge system bars; status states
  update live when the shortcut, dialog or Touch exploration grant changes.
- JVM tests: 6/6 passing. Lint: 0 issues.

Not yet verified on physical hardware: OEM shortcut mappings, the system's
Touch exploration prompt, and camera apps across screen-off/screen-on during a
recording.

TalkBack itself is open source (Apache-2.0, `google/talkback`); its
`TouchInteractionController` usage is the model for this implementation.
