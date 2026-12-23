# How ScrollLess applies a filter

ScrollLess uses one Android application module. The activity and accessibility service have independent lifetimes. They observe the same Preferences DataStore so filtering can continue after the user leaves the Compose UI.

```mermaid
flowchart TD
    UI[Compose screens] -->|user actions| VM[ScrollLessViewModel]
    VM -->|settings and device state| UI
    VM -->|edits| Store[SettingsStore]
    Store -->|settings flow| VM
    Stats[UsageStatsManager] -->|foreground events| Metrics[Session and daily totals]
    Metrics --> VM
    Store <-->|preferences and history| DS[(DataStore)]
    Store -->|settings flow| Service[BlackWhiteAccessibilityService]
    Windows[Window events] --> Service
    Service -->|usage and breaks in protection| Store
    Service -->|app and time| Rules[Schedule, pauses and fade]
    Rules --> Overlay[Accessibility overlay]
```

## From a window event to a visible filter

1. The service checks the active package and focused application windows. A short system interruption can preserve the last selected package.
2. The selected app must be enabled, within schedule and outside both global pauses and temporary app exemptions.
3. A monotonic clock drives the fade. A brief switch away preserves the elapsed ramp time. The overlay takes neither input focus nor touch events.
4. Recents has its own state machine. Window IDs and class names help distinguish a task switcher from a launcher home screen. The traversal has node, depth and child limits. An unconfirmed screen stays clear.

## Measuring usage

The device query reconstructs foreground sessions from Android events. One pass over those sessions produces daily totals. Today's timeline hides sessions shorter than three seconds while totals include them. Local day boundaries account for clock changes.

Completed-day comparisons exclude the installation day and the current day. A recorded day that contains only other apps counts as zero. A missing day is unknown and does not increase the denominator. The stored history and system data can overlap, so the app uses fallback values instead of adding both sources together.

## Persistence and compatibility

The application ID is `com.devriez.scrollless`. The Kotlin namespace and Android component names retain `com.devriez.blackwhite` for compatibility with existing installs. The settings file is `blackwhite_settings`. JSON codecs isolate nested maps and pause intervals from DataStore edits. New selections check the app limit inside the same edit that writes the updated set.

## Verification boundaries

JVM tests exercise the pure rules and persistence codecs. They cannot establish how a specific launcher reports Recents, whether the OS keeps a service running, or how much usage history a device provides. Use the [manual checklist](setup-ru.md) for those cases.
