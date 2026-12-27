# SignalSwitch

<p align="center">
  <strong>Take control of your mobile network.</strong><br />
  Switch between Auto, 5G NR-only and 4G from your Android phone — no root required.
</p>

<p align="center">
  <a href="https://github.com/genuin-bro/5G-4G-toggle-swich/actions/workflows/build.yml"><img src="https://github.com/genuin-bro/5G-4G-toggle-swich/actions/workflows/build.yml/badge.svg?branch=main" alt="Android build" /></a>
  <img src="https://img.shields.io/badge/platform-Android%2013%2B-3DDC84?logo=android&logoColor=white" alt="Android 13+" />
  <img src="https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/access-Shizuku-4C8BF5" alt="Shizuku" />
</p>

SignalSwitch is an Android utility for changing the preferred mobile network types allowed by your device. It uses [Shizuku](https://shizuku.rikka.app/) to execute the required system command. **Root access is not required.**

> [!WARNING]
> Network-mode changes can interrupt mobile service. NR-only 5G may not register on carriers that use Non-Standalone (NSA) 5G with an LTE anchor. Availability and behavior depend on the phone, Android build, SIM and carrier. Keep a way to restore Auto or your device's normal network settings.

## Features

| Feature | What it does |
| --- | --- |
| **Auto** | Applies SignalSwitch's configured all-supported-network mask. |
| **5G** | Requests NR-only network mode. |
| **4G** | Requests LTE and legacy network types, with NR disabled. |
| **Quick Settings tile** | Cycles Auto → 5G → 4G from the notification shade. |
| **Call automation** | Temporarily applies Auto during a call and restores the saved selection after the call. |
| **Modern dashboard** | Material 3 interface with Shizuku onboarding and mode selection. |
| **No root** | Uses the official Shizuku service for privileged command execution. |

## Compatibility

- Android 13 or later is required for the Quick Settings tile.
- Minimum SDK: Android 10 (API 29).
- Official [Shizuku](https://shizuku.rikka.app/) must be installed, running and authorized.
- A supported device, active SIM and carrier configuration are required.
- Phone permission is required only when enabling call automation.

SignalSwitch currently targets Android SDK 35. A successful build does not guarantee that every device or carrier accepts every network-mode request.

## Getting started

### 1. Install and start Shizuku

1. Install the official Shizuku app.
2. Enable Developer options and Wireless debugging.
3. Follow Shizuku's [official Wireless debugging setup guide](https://shizuku.rikka.app/guide/setup/).
4. Start the Shizuku service and leave it running.

### 2. Connect SignalSwitch

1. Open SignalSwitch.
2. On the welcome screen, confirm Shizuku is running.
3. Tap **Grant Shizuku permission** and approve the request.
4. The dashboard becomes available after permission is granted.

### 3. Enable optional call automation

Turn on **Use Auto during calls** in the dashboard. Android will ask for Phone permission. Grant it to allow call-state detection. If permission is denied, call automation remains disabled; manual network switching continues to be available.

### 4. Add the Quick Settings tile

1. Expand Android Quick Settings.
2. Open the tile editor.
3. Find SignalSwitch and add its tile.
4. Tap the tile to cycle through Auto → 5G → 4G.

## Developer options note

On one maintainer test setup — Samsung Galaxy S23 FE, Android 16 and official Shizuku — SignalSwitch continued working after Developer options were turned off. This is a device-specific observation, not a general guarantee.

An ADB utility such as aShell may be used as an optional part of an individual Shizuku setup workflow. It is not a SignalSwitch dependency and does not replace Shizuku. Always verify that Shizuku remains active before relying on the app.

## Build from source

### Requirements

- Android Studio with a compatible Android SDK
- JDK 17
- Gradle 8.9 (the CI workflow uses this version)

### Build

```bash
git clone https://github.com/genuin-bro/5G-4G-toggle-swich.git
cd 5G-4G-toggle-swich
gradle assembleDebug
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

You can also open the cloned project in Android Studio and build the `app` configuration.

## How it works

SignalSwitch stores the user's preferred mode and sends the corresponding allowed-network-types command through a Shizuku UserService. Commands are processed asynchronously so the interface can update without waiting for the radio operation to finish.

The app currently applies the mode to the default data subscription. Multi-SIM selection and reading the modem's actual registered network mode are not presented as supported features.

## Troubleshooting

<details>
<summary><strong>Shizuku is not detected</strong></summary>

- Open Shizuku and confirm its service is running.
- Re-grant SignalSwitch permission from Shizuku if needed.
- Return to SignalSwitch and retry.
</details>

<details>
<summary><strong>The mode change fails or has no visible effect</strong></summary>

- Confirm that a SIM is active and selected for mobile data.
- Restart Shizuku and retry.
- Check whether your manufacturer or carrier allows the requested network mode.
- Remember that the displayed selection is the requested preference; it is not a live reading of the modem's registered radio technology.
</details>

<details>
<summary><strong>Call automation does not activate</strong></summary>

- Enable the feature in the dashboard.
- Grant Phone permission when Android asks.
- Check device battery/background restrictions.
- Test with a normal cellular call. Behavior may vary by Android version and manufacturer.
</details>

<details>
<summary><strong>5G NR-only causes loss of service</strong></summary>

Some carriers use NSA 5G, which requires an LTE anchor. Return to Auto or 4G using the tile, or restore the preferred network mode in Android Settings.
</details>

## Privacy and permissions

- **Shizuku access:** used to execute the network-mode command.
- **Phone permission:** used only for call-state detection when call automation is enabled.
- The app stores local preferences such as the selected mode and call automation setting.
- SignalSwitch does not need your Google account credentials or UPI app data.

See [SECURITY.md](SECURITY.md) for vulnerability reporting.

## Contributing

Bug reports, pull requests and tested device reports are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a change.

When reporting a device-specific issue, include the phone model, Android version, carrier (optional), SIM configuration, Shizuku version and exact reproduction steps. Never include passwords, account numbers or other private information.

## Project status

SignalSwitch is under active development. Treat builds as testing software until a release is published. Network switching, call automation and Quick Settings behavior must be verified on physical devices.

## Disclaimer

SignalSwitch is an independent community project and is not affiliated with Google, Samsung, Android or the Shizuku project. It cannot guarantee network availability, emergency calling behavior, carrier support or compatibility with third-party apps. Use at your own risk and follow your carrier's terms.
