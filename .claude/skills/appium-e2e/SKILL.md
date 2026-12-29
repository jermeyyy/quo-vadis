---
name: appium-e2e
description: Run, write and debug the Appium end-to-end tests of the NavPlayground demo app (WebdriverIO + TypeScript + Mocha in e2e/) on the Android emulator and the iOS Simulator, and drive the app ad hoc with a short spec for manual verification, including back gestures. Use for any navigation flow verification or regression run instead of raw adb taps.
---

# Appium e2e (Android + iOS Simulator)

Source of truth for setup, commands and layout: **`e2e/README.md`** (read it first). The suite needs a global Appium 3
with the drivers `uiautomator2` and `xcuitest`; the wdio appium-service starts it.

## Before a run

1. Device:
   - Android: `adb devices` shows `emulator-5554` (set `ANDROID_SERIAL` otherwise). Build:
     `.claude/scripts/gradlew-serial :androidApp:assembleDebug`.
   - iOS: build into `build/ios-derived` with the xcodebuild command from the `ios-sim-verify` skill. If Xcode rewrites
     `iosApp/iosApp.xcodeproj/project.pbxproj`, don't commit it.
2. `cd e2e && npm ci` (once) and `npm run typecheck`.
3. **One user of a device at a time.** The Android emulator is shared with `android-verifier` and developers; the
   architect's Dispatch board says who owns it. iOS Simulator runs don't conflict with Android ones.

## Run

```sh
cd e2e
npm run e2e:android                                   # whole suite
npm run e2e:ios
npm run e2e:android -- --spec specs/smoke/<name>.e2e.ts
```

The suite tests the app that is **already built**: rebuild after every Kotlin change, or it verifies old code.

Artifacts: `build/e2e/<platform>/` (appium.log, wdio logs) and `failures/<run-id>/` (screenshot, page source, logcat
tail). Quote the failing spec, the assertion message and the artifact paths in reports.

## Ad-hoc verification (no new spec)

For a one-off check, write a throwaway spec under `e2e/specs/adhoc/` (git-ignored) that reuses the page objects and
helpers, run it with `--spec`, report, and delete it. Locate by test tag (`byTag(Tags.x)`): Android resource-id, iOS
accessibility id. Tags live in `navigation-api/src/commonMain/kotlin/com/jermey/navplayground/navigation/DemoTestTags.kt`
and are mirrored in `e2e/src/tags.ts`.

Back navigation (`e2e/src/helpers/back.ts`): `systemBack()` (Android system back, iOS edge swipe), `edgeSwipeBack()`,
`edgeSwipeBack({ cancel: true })` and `tapBackArrow()`. They check where a gesture ends up. How an animation or a
predictive-back preview *looks* still needs a manual check.

## Writing / maintaining specs (developers)

Follow "Writing a spec" in `e2e/README.md`: independent specs, explicit waits (never sleeps), platform branching only in
page objects and helpers, new tags added in both `DemoTestTags.kt` and `tags.ts`. A missing tag is an app change
(`Modifier.testTag`), so it belongs to a developer task, not to the verifier. When a spec exposes a library bug, keep the
assertion and report the bug; don't adjust the spec to the wrong behaviour.

## When to use something else

- adb-level checks (logcat, `dumpsys`, fold posture, process death) and the Desktop demo → `android-app-verify` skill /
  `android-verifier` agent.
- iOS build or log problems → `ios-sim-verify` skill.
- Tree, navigator and lifecycle logic → unit tests (`kmp-testing`). They are faster and more precise than a UI flow.
