# Contributing to SignalSwitch

Thanks for helping improve SignalSwitch.

## Before opening an issue

- Search existing issues to avoid duplicates.
- Use a clear title and include exact reproduction steps.
- Include device model, Android version, Shizuku version and SIM configuration when relevant.
- Remove personal identifiers, phone numbers, account details and other private information from logs or screenshots.

## Development setup

1. Install Android Studio and JDK 17.
2. Clone the repository.
3. Open the project in Android Studio or run `gradle assembleDebug`.
4. Test changes on an emulator where possible and on physical hardware for Shizuku, telephony and Quick Settings behavior.

## Pull request guidelines

- Keep changes focused and explain the user-facing reason.
- Preserve existing network-mode masks unless the change is specifically reviewed and tested.
- Do not claim a network mode was applied unless the command result confirms it; a successful command does not reveal the modem's registered radio technology.
- Request only permissions needed for a clearly described feature.
- Update README or troubleshooting documentation when behavior changes.
- Include build/test results and note any physical-device testing that remains.

## Testing expectations

A passing CI build is necessary but not sufficient for radio-related changes. Test on real hardware with Shizuku and document the device, Android version and SIM/carrier setup. Never test emergency calling behavior as part of routine validation.
