# Split Wallpaper

Android **live wallpaper** (no launcher): a two-tone split design with an emblem crossing the seam,
a date block, a live analog clock and live info (time, date, battery, day progress).

Open the app to pick a theme (Gold Wing, Neon Gate, Deep Ocean, Pine Peak, Dune Sun, Orbit, Eclipse)
and tap **Set as live wallpaper**. Preview in a browser: `../avengers-launcher/split.html`.

## Build locally
Requires JDK 17 and the Android SDK.

    ./gradlew assembleDebug      # -> app/build/outputs/apk/debug/fahadapp-debug.apk

`bitbucket-pipelines.yml` builds a debug APK on every push.
