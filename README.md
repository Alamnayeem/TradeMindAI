# TradeMind AI - Phase 1 (Android Foundation)

Native Android app (Kotlin) with a local HTML/CSS/JavaScript dashboard in a WebView and a
floating overlay assistant. Package: `com.trademind.ai` - minSdk 30 (Android 11) - targetSdk 35.

**Phase 1 does NOT contain** screen analysis, market data, technical analysis, AI chat or alerts.
Those buttons say "Coming Soon" and show no fake data. The app has no internet permission,
no accounts, no analytics and never places trades.

## What works in Phase 1
- Dashboard (status, quick actions, feature status, footer) and Settings page
- "Display over other apps" permission flow with an explanation first; status refreshes when you return
- Foreground service with a notification that has a **Stop Assistant** button
- Draggable round floating button, expandable menu (Analyze Screen / Ask AI / Live Monitor = Coming Soon, Settings = works, Stop Assistant), minimize button, tap outside to close
- Settings saved on the phone: button size, opacity, default position (dark theme only)

## Build the APK without a computer or Android Studio (GitHub website)
1. Create a new empty repository on github.com.
2. Unzip `TradeMindAI.zip`. On github.com open your repository, choose **Add file > Upload files**, and drag in **everything inside the `TradeMindAI` folder**, including the hidden `.github` folder, `gradlew`, `gradle/wrapper/gradle-wrapper.jar` and the `app` folder. Commit.
   - If your file manager hides `.github`, create the file `.github/workflows/android-build.yml` on GitHub (Add file > Create new file) and paste the content from this project.
3. Open the **Actions** tab. The "Android Build" workflow starts automatically (or press **Run workflow**).
4. When it is green, open the run and download **TradeMindAI-debug-apk** from *Artifacts*. Unzip it to get `app-debug.apk`.
5. Copy the APK to the phone, open it, and allow "Install unknown apps" if Android asks.
6. If the run is red, download **build-logs-and-reports** from the same run and send me `build-log.txt`.

## Build locally (optional)
JDK 17 and Android SDK 35 installed: `./gradlew clean assembleDebug`
APK: `app/build/outputs/apk/debug/app-debug.apk`. Unit tests: `./gradlew testDebugUnitTest`

## Project layout
- `overlay/` - `FloatingAssistantService`, `FloatingWindowManager`, `FloatingMenuController`, `OverlayMath`
- `permissions/PermissionManager`, `settings/SettingsRepository`, `ui/WebViewController`, `MainActivity`
- `assets/web/` - dashboard (`index.html`, `css/style.css`, `js/app.js` + modules)
- `market/ analysis/ ai/ monitoring/ screen/ database/` - documented interfaces for future phases only (no fake implementations)

## Security notes
- WebView serves only the bundled files (WebViewAssetLoader, no `file://`), blocks every other URL, has network loads blocked.
- JavaScript can call exactly one native method, and only a fixed list of action names is accepted.
- Permissions: overlay, foreground service (specialUse), notifications. No camera, microphone, storage, screen capture, accessibility or boot start.

## Android restrictions and limits
- The overlay permission can only be granted by you in Android Settings; the app cannot grant it itself.
- Overlays cannot appear over some system screens (e.g. the permission dialogs, some banking/secure screens).
- Android 13+: if you deny notifications, the assistant still runs but its notification may be hidden.
- Opening Settings from the floating menu works because apps with the overlay permission may start activities from the background.

## Verification status
Checked before delivery: XML resources and manifest are well-formed, the workflow YAML parses, the JavaScript
modules pass a syntax check, and every `R.*` reference has a matching resource.
**Not yet run:** the Gradle build, the unit tests, and all behaviour on a real Android 11 device. The first
GitHub Actions run is the first real compile - if it fails, send the `build-log.txt` and it will be fixed.

Device checklist (tick after you try it): dashboard opens / overlay permission flow / floating button appears /
drag works / menu opens and closes / Settings opens from the menu / Stop removes the button /
notification Stop works / pressing Start twice shows only one button.
