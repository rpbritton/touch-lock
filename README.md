# Touch Lock

Android accessibility utility that freezes the app in front so accidental
touches and system gestures cannot change it. No in-app lock button, no
network access.

## How it works

- **Toggle:** Android's both-volume-key accessibility shortcut turns Touch Lock
  on and off. The volume chord is the only way in and out.
- **Lock:** a full-screen `TYPE_ACCESSIBILITY_OVERLAY` consumes touches, filters
  Back/Home/Recents, and captures one- and two-finger swipes as touch
  exploration via `TouchInteractionController` (the mechanism TalkBack uses), so
  system gestures cannot leave the app.
- **Safety interlock:** the service stays idle unless the shortcut target is
  Touch Lock and Android's one-time shortcut confirmation has been shown.
  Removing the shortcut, turning the screen off, or showing the keyguard
  releases the overlay.
- **Permissions:** requires the built-in **Touch exploration** accessibility
  permission. Gesture capture needs Android 13+; older versions fall back to
  3-button navigation.

## Setup

1. Install `app/build/outputs/apk/debug/app-debug.apk`.
2. Open **Settings → Accessibility** and turn on **Touch Lock**; allow
   **Touch exploration** when asked.
3. Open **Accessibility shortcut** and set the target to **Touch Lock**.
4. Hold both volume buttons once and accept Android's confirmation.
5. Hold both volume buttons to lock the current app; hold them again to unlock.

On Android 13+, sideloaded apps may need **Allow restricted settings** in the
app's system settings before Accessibility accepts Touch Lock. The status card
shows service, shortcut, confirmation and gesture-lock state.

## Build and test

Requires JDK 17+ and Android SDK 36.

```sh
./gradlew test lint assembleDebug assembleRelease
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Verified on the Android 15 emulator: chord toggling, touch blocking,
one- and two-finger edge/top/bottom swipes, hardware Back/Home, screen off/on
re-engagement, shortcut removal, and Android 15 edge-to-edge layout. Still
untested on physical hardware: OEM shortcut mappings, the system Touch
exploration prompt, and camera apps across screen-off/on.

## Releases

Push a `v*` tag (or manually run **Release APK** for an existing tag) to test,
lint, sign and publish `touch-lock-<tag>.apk` plus its SHA-256 to GitHub
Releases. Shared secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) and the keystore setup are covered
in [RELEASING.md](RELEASING.md). Release builds use R8 and resource shrinking;
version name comes from the tag and `versionCode` is `1000 +` the commit count.

## License

MIT — see [LICENSE](LICENSE).
