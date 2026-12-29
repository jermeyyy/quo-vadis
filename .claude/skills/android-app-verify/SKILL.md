---
name: android-app-verify
description: On-device verification of the NavPlayground demo app (Quo Vadis) on Android with the `android` CLI - start an emulator, build and launch the debug app, inspect UI via `android layout`, interact via `android input` (taps, back, scrolling), capture screenshots and logcat. Also covers running the Desktop demo. Use to smoke-test rendering, transition, back-handling or demo changes, or to reproduce Android bugs.
---

# Verify the demo app on Android (and Desktop)

For flow checks and regressions, use the Appium suite first (`appium-e2e` skill). This skill is for what it doesn't cover:
logs, process death, foldable layouts, screen recordings, quick exploration and Desktop.

The `android` CLI is faster and more agent-friendly than raw `adb`. Load the `android-cli` skill for the full command
reference. App facts: applicationId **`com.jermey.navplayground`**, launcher activity
**`com.jermey.navplayground.MainActivity`** (module `androidApp`, shared UI in `composeApp`), debug APK
`androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

## 1. Device

```sh
adb devices                                   # already running? reuse it (usually emulator-5554)
android emulator list                         # AVDs: Pixel_9_Pro, Pixel_9_Pro_Fold (use the Fold for pane/adaptive layouts)
android emulator start Pixel_9_Pro            # returns when booted; add --headless for no window
```

With more than one device connected, **every** command needs the serial, otherwise it fails with "Multiple devices
are currently online": `android run --device=emulator-5554 …`, `android layout --device=…`,
`android screen capture --device=…`. For input the flag goes **before** the subcommand:
`android input --device=emulator-5554 tap …`.

## 2. Build and launch

```sh
.claude/scripts/gradlew-serial :androidApp:assembleDebug -q --console=plain
android run --device=emulator-5554 --apks=androidApp/build/outputs/apk/debug/androidApp-debug.apk --activity=com.jermey.navplayground.MainActivity
```

- Clean state: `adb -s emulator-5554 shell pm clear com.jermey.navplayground`, then launch again.
- Never run `:androidApp:installDebug` without `ANDROID_SERIAL=<emulator>`: it installs on *every* connected
  device, including a physical phone.

## 3. Inspect (prefer layout over pixels)

```sh
android layout --pretty                        # interactive/text elements as JSON (text, content-desc, bounds, center, state)
android layout --full -o build/verification/layout.json
android screen capture -o build/verification/<step>.png
android screen capture --annotate -o build/verification/<step>-annotated.png   # numbered boxes when layout is insufficient
```

Assert on `text` / `content-desc` / `state` from `layout`. Controls with a tag from `DemoTestTags.kt` also expose it
as their resource id; dialogs and sheets don't.

## 4. Interact (selectors = comma-separated key=value; case-insensitive substring unless /regex/)

```sh
android input tap "text=Profile" --wait=5000          # bottom-nav tab / button by label
android input tap "desc=/^Open /" --match=first       # regex on content-desc
android input scroll "scrollable=true" --dir=down --until="text=Settings"
android input key BACK                                # system back → navigateBack()
```

Fallback when no selector works: `android screen capture --annotate`, then `android screen resolve` (replaces `#N`
with the coordinates of box N), then `adb shell input tap <x> <y>`.

**Back and predictive back:** `input key BACK` checks pop semantics (stack pop, tab history, modal dismiss, pane
back). An edge swipe (`adb shell input swipe 2 1200 600 1200 400`) triggers the predictive-back gesture on Android
13+, but don't rely on it to judge animation quality. Ask for a manual check instead.

To check a transition, capture screenshots before and after (and optionally mid-way with `screenrecord`:
`adb shell screenrecord --time-limit 5 /sdcard/t.mp4`, then `adb pull`).

## 5. Diagnose

```sh
adb logcat -c                                  # before the scenario
adb logcat -d -t 300 '*:E'                      # after a failure
adb logcat -d | grep -iE 'FATAL|AndroidRuntime|navplayground|quo.vadis' | tail -80
```

## Desktop demo

```sh
.claude/scripts/gradlew-serial :composeApp:run      # run in the background
screencapture -x build/verification/desktop-<step>.png
```

Desktop can't be driven by selectors. Use it for "does it start and render" checks plus screenshots, and stop the
process afterwards. Interactive desktop flows go to the user as manual-test steps.

## Reporting

For each scenario step: action → expected → observed (✅/❌), with screenshot paths under `build/verification/`
(gitignored) and the relevant logcat lines on failure.
