# shortcutX

An Android app that browses launchable installed apps and asks the current
launcher to pin a shortcut to a selected app. It supports a custom shortcut
label and an image chosen through the system photo picker. Shortcut Maker's own
launcher icon is fully transparent; shortcuts created for other apps use their
original icons unless you choose a custom image. Custom images can be cropped
with pinch-to-zoom and drag controls, and are saved with rounded corners.

## Build

Open this directory in Android Studio, or run:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`.
The minified, resource-shrunk release APK is written to
`app\build\outputs\apk\release\app-release.apk`. The local release build uses
the machine's Android debug key for installable testing; sign it with your own
release key before distribution.

## Android and launcher limitations

- The app lists apps with an enabled `MAIN` / `LAUNCHER` activity. Apps without
  a launchable activity cannot be opened directly as a home-screen shortcut.
- Android asks the default launcher to approve pinned shortcuts. Some launchers
  do not support pinning, and launchers may replace a fully transparent app
  icon with a fallback.
- Android does not let an app define a shortcut's hitbox. The launcher controls
  the cell size and tap behavior.
- Installed-app visibility uses a manifest `<queries>` declaration for
  launcher activities. No broad package visibility or storage permission is
  requested.
