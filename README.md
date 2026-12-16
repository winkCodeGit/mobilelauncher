# Mareana Launcher

Android home-screen launcher with selectable layouts. Open the gear icon (or the app's Settings) to choose:

| Layout | Description |
|---|---|
| Classic Grid | 4 columns, icons + names, clock |
| Big Icons | 3 columns of large icons |
| Compact Grid | 6 columns, icons only |
| List | single column with icon and name |
| Minimal Text | text-only list |
| Home + All Apps | home shows pinned apps; "All apps" shows the rest |

Themes: Wallpaper, Light, Dark, AMOLED. Long-press an app to pin / info / uninstall.
Add a new layout by adding an entry to `LauncherStyle` and handling it in `HomeActivity.render()`.

## Build locally
Requires JDK 17 and the Android SDK.

    ./gradlew assembleDebug      # -> app/build/outputs/apk/debug/app-debug.apk

Install, then press Home and choose "Mareana Launcher" (or Settings -> Set as default launcher).

## Automatic builds (Bitbucket Pipelines)
`bitbucket-pipelines.yml` builds a debug APK on every push (download from Pipelines -> run -> Artifacts).
Optional repository variables:
- `BB_AUTH_STRING` = `username:app_password` -> also uploads each APK to the repo's Downloads page.
- Tagging `v*` builds a signed release APK; needs secured vars `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
