# SignalSwitch

Switch your phone's preferred mobile network mode between **Auto**, **5G (NR only)**, and **4G (LTE + legacy)** using an Android Quick Settings tile.

SignalSwitch uses [Shizuku](https://shizuku.rikka.app/) to run the required system command. **Root is not required.**

> **Important:** Android manufacturers and mobile carriers handle network modes differently. SignalSwitch cannot guarantee that every mode is available or behaves identically on every phone. Test on your own device and SIM.

## Features

- **Auto** — allows all network types in the app's configured automatic mode.
- **5G** — requests NR-only mode.
- **4G** — requests LTE and legacy network types, with NR disabled.
- **Quick Settings tile** — switch modes from the notification shade.
- **Call automation** — when a call is detected, SignalSwitch temporarily selects Auto and restores the preferred mode after the call ends.
- **No root required** — Shizuku provides the shell access used by the app.

## Requirements

- Android 13 or later for the Quick Settings tile.
- A working installation of [official Shizuku](https://shizuku.rikka.app/).
- A device and carrier that permit the requested network-mode changes.
- Phone permission if you want automatic switching during calls.

The project currently targets Android SDK 35. Actual support can vary by manufacturer, Android build, SIM configuration, and carrier.

## Setup

### 1. Install and start Shizuku

1. Install the official Shizuku app.
2. Enable **Developer options** and **Wireless debugging** in Android settings.
3. Open Shizuku and follow its **Wireless debugging** pairing and start instructions.
4. Keep Shizuku running.

Shizuku's official guide: https://shizuku.rikka.app/guide/setup/

### 2. Give SignalSwitch permission

1. Open SignalSwitch.
2. Grant the requested Phone permission if you want call automation.
3. Tap the permission button in SignalSwitch and approve its Shizuku access request.

SignalSwitch needs Shizuku to be running and its permission to be granted before the network command can run.

### 3. Add the Quick Settings tile

1. Pull down the notification shade fully.
2. Open the Quick Settings edit screen.
3. Find the SignalSwitch / network tile and drag it into your active tiles.
4. Tap the tile to cycle through **Auto → 5G → 4G → Auto**.

The tile reports when Shizuku is unavailable. Start Shizuku again if needed.

## Optional: Turning Developer options off

On the maintainer's test device — **Samsung Galaxy S23 FE, Android 16, official Shizuku** — Shizuku and SignalSwitch continued working after Developer options were turned off. The maintainer also reported that Google Pay worked in that setup.

This is a device-specific test result, **not a guarantee for all Android phones**.

Some users may use an ADB utility such as **aShell** with Wireless debugging as part of their own setup workflow. aShell is optional and is not a SignalSwitch dependency. It does not replace Shizuku; SignalSwitch still requires Shizuku to be running and authorized.

If you try turning Developer options off, first verify that Shizuku still shows as running and that SignalSwitch can change modes. If Shizuku stops, enable Developer options again and follow Shizuku's setup instructions. Do not assume that hiding or turning off Developer options disables every debugging-related service, or that every banking/UPI app will behave the same way.

## How call automation works

When Android reports an incoming or active call, SignalSwitch temporarily applies Auto mode. When the call ends, it restores the user's saved preferred mode.

- The temporary Auto mode is not intended to overwrite your saved choice.
- If you choose another mode from the Quick Settings tile during a call, that becomes the preferred mode restored after the call.
- Grant Phone permission for call detection.
- Call automation should be tested on your own device; phone manufacturers may restrict background broadcasts or phone-state access.

## Network-mode notes

- **5G / NR only** requests NR-only network mode. Some 5G deployments use Non-Standalone (NSA) 5G, which depends on an LTE anchor. NR-only can therefore cause loss of service or prevent registration on some networks.
- **4G** disables NR in the configured allowed-network mask and retains LTE and legacy network types.
- **Auto** applies the app's configured all-supported-network mask. It does not force your carrier to provide 5G or any particular signal quality.

Changing the preferred network mode may temporarily interrupt mobile data or calls. If you lose service, switch back to Auto using the tile when possible, or use your phone's network settings.

## Troubleshooting

**The tile says “Start Shizuku”**
- Open Shizuku and check that its service is running.
- Make sure SignalSwitch has Shizuku permission.

**The tile is unavailable or the mode change fails**
- Confirm that the device is running Android 13 or later.
- Check that the SIM is active and selected as the default data SIM.
- Restart Shizuku and try again.
- Some manufacturers or carriers may block or ignore the requested command.

**Call automation does not work**
- Grant SignalSwitch Phone permission.
- Check whether your device restricts background activity.
- Test with a normal call; behavior can vary by Android version and manufacturer.

**5G-only mode loses signal**
- Your carrier may use NSA 5G or may not allow NR-only registration. Return to Auto or use 4G.

## Building from source

1. Clone this repository.
2. Open the project in Android Studio.
3. Allow Gradle to sync.
4. Build the app using the Android Gradle build tools.

The project uses Kotlin, Android Gradle Plugin, AndroidX, Material Components, and the Shizuku API/provider libraries.

## Privacy and permissions

- Shizuku is used to execute the network-mode command.
- Phone permission is used for call-state detection and call automation.
- The app's current implementation uses the default data subscription and its SIM slot when applying a mode.

## Disclaimer

SignalSwitch is an independent project and is not affiliated with Google, Samsung, Android, or the Shizuku project. Network availability, emergency calling, carrier behavior, and third-party app compatibility are outside the app's control. Use network-mode changes carefully and keep a working way to restore your device's normal network settings.

## Contributing

Bug reports and tested device details are welcome. When reporting an issue, include your phone model, Android version, carrier (if comfortable sharing), SIM configuration, Shizuku version, and the steps to reproduce it. Do not post private account information or personal identifiers.
