<div align="center">
  <img src="docs/scrollless.svg" width="92" alt="ScrollLess sunset icon">
  <h1>ScrollLess</h1>
  <p>A gradual screen filter for the Android apps you want to use less.</p>

  [![Android CI](https://github.com/devriez/ScrollLess/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/devriez/ScrollLess/actions/workflows/android.yml)
  ![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-38634e)
  ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-704074)
  ![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-374762)
</div>

Choose an app, set a fade time, and open it as usual. A light or dark overlay gradually obscures the screen. You can leave the app, take a timed break, or review your usage later. The overlay lets touches pass through.

**Development build** · Russian interface · Android 8.0 and above

## Try it

1. Open the project in Android Studio with JDK 21 and Android SDK 35. Run the `app` debug configuration.
2. In **Настройки → Приложения**, select an app. Set **Время усиления фильтра** to five seconds for a quick demo.
3. Enable **ScrollLess monitor** in Android Accessibility settings. Open the selected app and watch the filter darken. Switch to an unselected app to clear it.
4. Optionally grant Usage Access to compare recent activity with usage before installation.

The default fade lasts one minute. You can adjust it from 1 to 120 seconds, pause filtering for 15 minutes, or exempt one app for an hour. Debug builds also include sample statistics and a Pro switch for trying weekly schedules and unlimited app selection. There is no billing integration.

[Build and device setup in Russian](docs/setup-ru.md) · [Architecture and design decisions](docs/architecture.md)

## Inside the app

| Area | How it works |
| --- | --- |
| [Filter timing](app/src/main/java/com/devriez/blackwhite/domain/FilterTiming.kt) | Two smooth interpolation segments give light and dark filters different midpoint opacity. The preview and service share the same function. |
| [App switching](app/src/main/java/com/devriez/blackwhite/service/OverviewTracker.kt) | A transition from a selected app starts a check for Android Recents. A five-second grace period begins only after the service detects the task switcher. |
| [Usage history](app/src/main/java/com/devriez/blackwhite/util/UsageMetrics.kt) | Sessions split at local midnight. Daily averages distinguish missing records from measured days with zero selected-app usage. |
| [UI state](app/src/main/java/com/devriez/blackwhite/ui/ScrollLessViewModel.kt) | Compose collects settings and device data with lifecycle awareness. Usage queries run on an I/O dispatcher while the UI is active. |

## Permissions and data

- **Accessibility** provides window events and the overlay. The service can inspect window hierarchies. It uses package names, view IDs and class names to identify apps and Recents. It does not read message text or capture screenshots.
- **Usage Access** is optional. It allows historical comparisons through Android's `UsageStatsManager`. The accessibility service can still record app durations while enabled without this permission.
- Preferences DataStore stores settings, package names, durations and break history locally. The app declares no Internet permission. Android system backups are enabled.

Recents detection depends on launcher conventions. Usage history depends on what the device retains. Test both on the target device before relying on the reported totals.

## Build and verify

```sh
./gradlew :app:assembleDebug
./gradlew :app:ktlintCheck :app:testDebugUnitTest :app:lintDebug :app:compileReleaseKotlin
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Run `./gradlew :app:ktlintFormat` to apply the Kotlin style rules. The [JVM tests](app/src/test/java/com/devriez/blackwhite) cover filter timing, schedule boundaries, session accounting, settings recovery and Recents transitions. Device checks are listed in the [setup guide](docs/setup-ru.md).
