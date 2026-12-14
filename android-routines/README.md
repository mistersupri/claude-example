# Routines — native Android trigger/action automation

A Kotlin + Jetpack Compose app in the spirit of iOS Shortcuts and Samsung Modes & Routines.
A **routine** has one or more **triggers** (any of them starts it) and an ordered list of **actions**.

![Home](docs/screenshots/1_home.png)

| Editor | Action picker | Permissions | Activity |
|---|---|---|---|
| ![](docs/screenshots/2_editor.png) | ![](docs/screenshots/3_action_picker.png) | ![](docs/screenshots/4_permissions.png) | ![](docs/screenshots/5_activity.png) |

## Triggers
Tap/home‑screen shortcut · time of day (days of week, exact alarms) · phone boots · charger connected/disconnected ·
battery below X% · screen on / unlocked / off · headphones plugged/unplugged · Wi‑Fi connected/disconnected ·
Bluetooth device connects/disconnects (optional name filter) · airplane mode · app opened / closed · notification received (app/text filter).

## Actions
Open app · close app (force stop or kill) · open link · flashlight on/off/toggle · Do Not Disturb · ringer mode · volume ·
brightness · auto‑rotate · vibrate · open settings page · **open Gemini** · **ask Gemini** (prefilled, optional auto‑send) ·
voice assistant · system buttons (home/back/recents/notifications/quick settings/lock/screenshot/power menu) · media keys ·
show notification · speak text · toast · copy to clipboard · call · send SMS · timer · wait.

Triggers and actions are data‑driven: add one by appending a `Def` in `model/Catalog.kt` and handling its id in
`engine/Actions.kt` (actions) or firing `Engine.fire(ctx, "<id>", extras)` (triggers).

## Permissions
The **Permissions** tab lists every permission, why it's needed, which routines use it, and opens the right system screen:
notifications, exact alarms, display‑over‑apps (lets background routines start apps), modify system settings,
Do Not Disturb access, Accessibility service, notification access, Bluetooth, phone, SMS, unrestricted battery.
Routine tiles and the editor show a ⚠ when a routine uses something not yet granted.

How it keeps working in the background: a foreground `MonitorService` holds the dynamic receivers Android no longer
delivers to the manifest; `AlarmManager` drives time triggers; `AutomationService` (accessibility) reports app
changes and performs system/UI actions; `NotificationService` feeds notification triggers; `BootReceiver` restores everything.

## Build
```
echo "sdk.dir=/path/to/android-sdk" > local.properties   # needs platforms;android-36 + build-tools
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:recordPaparazziDebug   # re-render screenshots (JVM, no emulator) into app/src/test/snapshots
```
Requires JDK 21+. minSdk 28, targetSdk 35.

## Platform limits worth knowing
* Android 10+ doesn't let apps toggle Wi‑Fi/Bluetooth/airplane directly; those actions open the system panel.
* Force‑stop works by driving the App info screen through the accessibility service (English/Indonesian/French/German labels).
* "Ask Gemini" shares the prompt to the Gemini app; auto‑send taps its Send button via accessibility and may need label tweaks per Gemini version.
* Screenshots here were rendered by Paparazzi (layoutlib), not a device; the APK was built but not run on hardware.
