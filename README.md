# Rock

Rock is an Android focus-lock app. It lets you choose specific installed apps, lock them for a selected duration, and use a tightly limited emergency access window.

## Current implementation

This branch contains the first central-kernel implementation:

- Local timed lock policies stored on-device with SharedPreferences.
- Installed launcher-app discovery.
- Accessibility-based foreground app detection.
- A lock screen for apps whose lock timer is active.
- Emergency access lasting 5 minutes, with one grant per 15-minute interval.
- Emergency timing persists across app restarts.
- Android GitHub Actions workflow that builds a debug APK.

## Emergency rule

A successful emergency grant starts a 5-minute global grace window for locked apps. A new grant is available 15 minutes after the previous grant started. This means a 10-minute cooldown follows the 5-minute grace window.

## Required setup on the phone

1. Install Rock.
2. Open Rock and choose the apps to lock and the duration in minutes.
3. Open Android Settings from the permissions section.
4. Enable Rock under Accessibility / Installed apps.
5. Keep Rock allowed to run in the background. Some Android manufacturers apply additional battery restrictions.

Rock uses the Accessibility Service only to detect foreground app changes and show the lock screen. The service does not retrieve window text or send app-usage data to a server.

## Important limitations

- Accessibility permission must be explicitly enabled by the device owner.
- Android and OEM battery management can stop background services. Reliable enforcement must be tested on each target device, especially HONOR / MagicOS.
- A user who disables Rock's Accessibility permission, force-stops Rock, or uninstalls it can bypass app blocking. Rock is a self-control tool, not a tamper-proof parental-control or device-management system.
- The current app picker uses launcher-visible apps. System components and some work-profile apps may not appear.
- The current lock duration is set when each app is switched on. The active lock cannot be cancelled from the Rock app UI before its timer expires.

## Build

The GitHub Actions workflow runs gradle :app:assembleDebug using JDK 17 and Gradle 8.9. The debug APK is uploaded as a workflow artifact after a successful build.

## Technology

- Kotlin
- Jetpack Compose
- Material 3
- Android Accessibility Service
- SharedPreferences for local lock and emergency state
