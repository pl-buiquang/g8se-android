<div align="center">

<img src="docs/images/logo.svg" width="112" alt="">

# G8 SE Bridge

**Play your PC games with a GameSir G8 SE, through your phone.**

[![Android 13+](https://img.shields.io/badge/Android-13%2B-2A475E?style=for-the-badge&labelColor=0E141B&logo=android&logoColor=A4D007)](#requirements) [![Kotlin](https://img.shields.io/badge/Kotlin-2.4-2A475E?style=for-the-badge&labelColor=0E141B&logo=kotlin&logoColor=66C0F4)](https://kotlinlang.org) [![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-UI-2A475E?style=for-the-badge&labelColor=0E141B&logo=jetpackcompose&logoColor=66C0F4)](https://developer.android.com/compose) [![Bluetooth HID](https://img.shields.io/badge/Bluetooth-HID-2A475E?style=for-the-badge&labelColor=0E141B&logo=bluetooth&logoColor=66C0F4)](#how-it-works) [![MIT license](https://img.shields.io/badge/License-MIT-66C0F4?style=for-the-badge&labelColor=0E141B)](LICENSE)

<img src="docs/images/controller.webp" width="860" alt="The app connected to a computer, with a live view of the controller">

</div>

The G8 SE only works with the phone it is plugged into. This app reads it over USB and presents the phone to your computer as a standard Bluetooth gamepad. No root, no extra hardware, and nothing to install on the computer.

## Features

- 🎮 **Full controller**: buttons, D-pad, analog sticks and analog triggers
- ⚡ **Low delay**: about 13 ms from the app to the computer
- 🌙 **Dimmed play mode**: a black screen with only the battery level
- 🔒 **Works in the background**: lock the phone or switch apps while you play
- 🔁 **One tap back to Android**: use the controller on the phone again without unplugging it
- 🔋 **Stops by itself**: unplug the controller and the app closes
- 🛠️ **Log and debug mode**: button presses, raw reports and report rates

## Screenshots

| Dimmed play mode | Log | Debug mode |
|:---:|:---:|:---:|
| <img src="docs/images/dimmed.webp" alt="Black screen with a small controller icon and the battery level"> | <img src="docs/images/log.webp" alt="Timestamped log of connections and button presses"> | <img src="docs/images/debug.webp" alt="Raw controller report, report rates and test buttons"> |

## How it works

```mermaid
flowchart LR
    A["🎮 G8 SE"] -- USB-C --> B["📱 Android phone<br>G8 SE Bridge"]
    B -- Bluetooth HID --> C["🖥️ Computer"]
```

## Requirements

- An Android 13 or later phone that supports the Bluetooth HID device profile. The app tells you if yours does not.
- A GameSir G8 SE in Android mode (dark blue light). Hold **View + Menu** for 2 seconds to change mode.
- A computer with Bluetooth.

Tested with a Galaxy S25 on Android 17, connected to Linux and Windows. Other phones may behave differently.

## Install

Download the APK from the [latest release](https://github.com/pl-buiquang/g8se-android/releases/latest) and open it on the phone. Android asks you to allow installing apps from your browser or file manager.

To build it yourself, you need JDK 17, the Android SDK, and USB or wireless debugging enabled on the phone:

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

> [!TIP]
> If the buttons lag, disconnect the phone in the computer's Bluetooth settings, then connect from the app. A connection opened by the computer can stay in a Bluetooth power-saving mode that delays the input.

## Use

- **Dim screen and play** turns the screen black and shows only a small icon and the phone's battery. Tap to come back.
- The controller keeps working with another app open or the phone locked.
- **Use on this phone** stops the bridge and gives the controller back to Android games.
- The bridge also stops when you unplug the controller, swipe the app away or tap **Stop** in the notification. In the background, it stops after 1 minute without a computer or 20 minutes without input.
- **Debug** shows button presses in the log, raw reports and report rates.

## Performance

Measured on a Galaxy S25 with the controller mostly idle.

| Mode | Battery use |
|---|---|
| Normal screen | 309 mA |
| Dimmed play mode | 191 mA |
| Phone locked | 169 mA |

The delay between the app and a Linux computer was 13 ms (median) and 33 ms at most, with 1,250 of 1,250 reports received. It does not include the USB link between the controller and the phone. Expect higher battery use in real games.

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

---

<div align="center">
<sub>This is an unofficial project, not affiliated with GameSir.</sub>
</div>
