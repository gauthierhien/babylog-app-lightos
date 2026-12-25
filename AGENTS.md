# Babylog for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`, SDK 0.4.4). Babylog lives only in `tool/` (`com.gauthierhien.babylog`); everything else is the SDK and stays untouched so `git pull upstream main` keeps working. Always pass `-R gauthierhien/babylog-app-lightos` to `gh` (plain `gh` resolves to upstream). Commits use code@hien.design (repo-local git config).

`README.md` (with `screenshots/`) presents the tool and is ours: keep our version on upstream merges.

Spec: `spec.md` (French). Linear project: "Babylog App LightOS" (P-GAU-27), stories GAU-565 to GAU-576.

Conventions inherited from the Countdowns and Trails tools (`~/Projects/countdowns-app-lightos`, `~/Projects/trails-app-lightos`): command line only (no Android Studio), emulator AVD `LP3`, phone install with `tool/scripts/upload_tool.py` and the git-excluded `device/` keys, LightOS components first, bar labels in CAPS, no long-press, no animation, scroll wheel left to the system, plain JVM tests with `kotlin.test`. Never use the em-dash character.

The repo stays private until submission to tools.thelightphone.com; publishing steps need Gauthier's OK.

## Build and test (command line, no Android Studio)

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17) ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
$ANDROID_HOME/emulator/emulator -avd LP3 -no-audio -no-snapshot-save &
$ANDROID_HOME/platform-tools/adb install -r tool/build/outputs/apk/debug/tool-debug.apk
```

Light Phone III (USB cable, Tool Manager open): `./gradlew :tool:assembleDebug && python3 tool/scripts/upload_tool.py http://lightphone-4422.local:54448 device/auth-key.txt`. Quit and relaunch the phone's Tool Manager after an install so it picks up the Baby Log folder. Shut the emulator down when done (`adb emu kill`).

## Code layout

- `model/` (events, details, settings) and `logic/` (rules of spec section 6, timeline, edit draft, formatting) and `store/` have no `android.*` import: they are covered by the JVM tests.
- `ui/`: Timeline (initial screen), Log, Entry sheet, pickers copied from Countdowns (`Pickers.kt`), choice and delete screens.
- `BabylogEntryPoint.kt`: Tool Manager folder and the shared `Babylog` repository.

## Data

`files/shared/babylog/events-YYYY-MM.json` (month of the start, phone zone) and `settings.json`, through `LightFileShare.writeBytes` (temporary file then atomic rename). A file that fails to parse is renamed `.bad`. Read them on the emulator with `adb shell run-as com.gauthierhien.babylog cat files/shared/babylog/...`.

## Spikes (S1, 2026-12-12)

- Log screen: a list, not a grid. Eight of the 12 types fit on the emulator screen with their "ago" hint, the rest scroll; the order puts the daily ones first (Nap, Bottle, Breastfeeding, Diaper).
- Pickers: Countdowns' `TimePickerScreen` / `DatePickerScreen` reused as is (keypad key reads SET); future days are greyed and inert.
- Storage: `LightFileShare.writeBytes` is already atomic, no extra code needed.
- Tool Manager folder (`babylog`, `canBeBackedUp = true`): declared, to be checked on the LP3 (the emulator has no LightOS server).
- No `LightGrid` component exists in SDK 0.4.4 (`LightGrid` is only the grid unit constants).
