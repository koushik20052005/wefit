# WeFit — Android app

Native Android shell (WebView) that loads the WeFit app from `app/src/main/assets/wefit.html`.
The app itself is a single self-contained HTML file: PIN login (1234), dashboard with
calorie/protein rings, 78 foods with photos, workout tracker, dark theme toggle in Me.

## Build the APK

Requirements: JDK 17, Android SDK 34, Gradle 8.5+.

```sh
cd android
gradle assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew` works too once `gradle/wrapper/gradle-wrapper.jar` is present
(the wrapper jar is a standard Gradle file — download it from the Gradle
distribution if it is missing from your checkout).

## Home screen widget

The APK includes a WeFit home screen widget (like Duolingo's): today's kcal
(big), protein bar and day streak on a dark card with lime accents; tapping
it opens the app. Add it from the launcher: long-press home screen →
Widgets → WeFit → drag it on.

How it works: the web app calls `Android.saveWidgetData(...)` (see
`MainActivity.WidgetBridge`) after every data change; MainActivity writes
today's numbers to SharedPreferences (`wefit_widget`) and refreshes the
widget (`WeFitWidgetProvider`). The widget also refreshes every 30 minutes
from the last saved values. The bridge call is guarded in JS, so the same
HTML works as a plain website with no bridge present.

## Notes

- Package: `com.wefit.app`, version 1.0, minSdk 24.
- The web app source of truth is the `wefit` artifact; `index.html` at the
  repo root is the same file, served by Vercel as the website.
- Launcher icon is a vector adaptive icon (lime rounded square + black W),
  so the project builds from a fresh clone with no binary assets.
