# G8 SE Bridge

An Android app that turns a phone and a GameSir G8 SE into a Bluetooth gamepad for a computer.

The G8 SE only works with the phone it is plugged into. This app reads it over USB and presents the phone to the computer as a standard Bluetooth gamepad.

```
G8 SE ──USB-C──▶ Android phone ──Bluetooth──▶ computer
```

This is an unofficial project, not affiliated with GameSir.

## Requirements

- An Android 13 or later phone that supports the Bluetooth HID device profile. The app tells you if yours does not.
- A GameSir G8 SE in Android mode (dark blue light). Hold View + Menu for 2 seconds to change mode.
- A computer with Bluetooth.

Tested with a Galaxy S25 on Android 17, connected to Linux and Windows. Other phones may behave differently.

## Install

There is no prebuilt APK yet. With JDK 17, the Android SDK, and USB or wireless debugging enabled on the phone:

```
./gradlew :app:installDebug
```

## Connect

The first time:

1. Plug the controller into the phone, open the app and accept the permissions.
2. Tap **Choose a device** (or **Other device**), then **Make the phone visible**.
3. On the computer, pair with the phone from the Bluetooth settings.
4. In the app, open the device list again and pick the computer.

After that, plug the controller in and tap **Connect to** followed by the computer's name.

If the buttons lag, disconnect the phone in the computer's Bluetooth settings, then connect from the app. A connection opened by the computer can stay in a Bluetooth power-saving mode that delays the input.

## Use

- **Dim screen and play** turns the screen black and shows only a small icon and the phone's battery. Tap to come back.
- The controller keeps working with another app open or the phone locked.
- **Use on this phone** stops the bridge and gives the controller back to Android games.
- The bridge also stops when you unplug the controller, swipe the app away or tap **Stop** in the notification. In the background, it stops after 1 minute without a computer or 20 minutes without input.
- **Debug** shows button presses in the log, raw reports and report rates.

## Limits

- Only the G8 SE in Android mode is supported (USB ID `3537:1138`).
- Windows sees a generic gamepad, not an Xbox controller. Steam can map it. Other games may ignore it.
- No vibration.
- L4 and R4 send the same input as LT and RT by default.
- The M button is ignored, because it sends volume down and power.

## Development

```
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

| File | Role |
|---|---|
| `UsbGamepad.kt` | Reads the raw USB reports |
| `ReportPump.kt` | Sends the latest state when it changes, at most every 8 ms |
| `Bridge.kt` | Connects USB and Bluetooth, and holds the app state |
| `BridgeService.kt` | Keeps the bridge running in the background and stops it when unused |
| `GamepadReport.kt` | HID report descriptor and report format |

## License

[MIT](LICENSE)
