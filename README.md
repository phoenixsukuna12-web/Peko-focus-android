# PEKO Focus

A small Android companion for PEKO focus sessions.

## Features
- Custom focus duration, break duration, and cycle count.
- Start, pause, resume, skip, and stop.
- Uses Android Do Not Disturb access during focus phases.
- Schedules phase transitions with Android alarms.
- Attempts to recover an active session after reboot.
- Optional `peko://focus/...` intent bridge for the PEKO web app.

## Build
GitHub Actions builds the debug APK on pushes to `main`.

1. Open the repository's **Actions** tab.
2. Open the latest successful **Android build** run.
3. Download the `peko-focus-debug` artifact.
4. Extract it and install `app-debug.apk` on an Android device.

## Permissions
The app asks the user to grant Do Not Disturb policy access in Android Settings.
Exact alarms may be unavailable unless the user allows them; in that case Android may delay transitions.

## Important behavior
The app stores the DND interruption filter that was active when a session starts and restores that filter when focus ends or the session is stopped. Android settings, OEM behavior, battery restrictions, and user changes to DND can affect this behavior. Test on the target device before relying on it.

## Web bridge
Include `peko-focus.js` in the PEKO web project when integration is ready. Calls:
- `PekoFocus.start()`
- `PekoFocus.pause()`
- `PekoFocus.resume()`
- `PekoFocus.skip()`
- `PekoFocus.stop()`

The Android app must be installed for the bridge to work.
