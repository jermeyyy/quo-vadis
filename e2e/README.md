# Quo Vadis e2e (Appium + WebdriverIO + Mocha)

Smoke suite that drives the demo app on the Android emulator and the iOS Simulator. It checks what unit tests can't:
that navigation, back handling and back gestures work in the running app. Dev-only; nothing here is published.

## Prerequisites

- Node 22 or 24 LTS.
- Global Appium 3 with the drivers `uiautomator2` and `xcuitest` (`appium driver list --installed`). The wdio
  appium-service starts it (`command: 'appium'`); it is not an npm dependency.
- `cd e2e && npm ci`
- **Android:** emulator booted (`emulator-5554`, override with `ANDROID_SERIAL`; start one with
  `android emulator start Pixel_9_Pro`) and the debug APK built: `./gradlew :androidApp:assembleDebug` (override the
  path with `DEMO_APK`).
- **iOS:** simulator available (default `iPhone 17 Pro`, override `IOS_DEVICE_NAME` / `IOS_UDID` /
  `IOS_PLATFORM_VERSION`) and the app built into `build/ios-derived`:

  ```sh
  xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
    -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -derivedDataPath build/ios-derived build
  ```

  Override the `.app` path with `DEMO_APP`. With several simulator runtimes installed, `name=iPhone 17 Pro` can fail
  ("Unable to find a device"). Build with `-destination 'platform=iOS Simulator,id=<UDID>'`
  (`xcrun simctl list devices available`) and run with `IOS_UDID=<UDID> IOS_PLATFORM_VERSION=<runtime>`.

To test the demo with the compiler plugin instead of KSP, add `-PquoVadis.backend=compiler` to the Gradle command, and
`QUO_VADIS_BACKEND=compiler` to the end of the `xcodebuild` command.

The suite installs the app that is already built, so rebuild it after every Kotlin change. It replaces a demo app that is
already on the device and clears its data for every spec.

## Commands

```sh
cd e2e
npm run typecheck                                      # tsc --noEmit
npm run e2e:android                                    # smoke suite on Android
npm run e2e:ios                                        # smoke suite on the iOS Simulator
npm run e2e:android -- --spec specs/smoke/tabs.e2e.ts  # a single spec
npm run e2e:android -- --spec specs/adhoc/x.e2e.ts     # ad-hoc specs are git-ignored and never part of the suite
```

Appium ports: Android 4723, iOS 4724 (`APPIUM_PORT` overrides), so both can run at the same time.

## Smoke suite

| Spec | Flow |
|---|---|
| `tabs` | Settings → About → Home tab → Settings tab still shows About → back |
| `master-detail` | list → item → related item, popped one by one; edge swipe goes back, a cancelled swipe stays |
| `result` | `navigateForResult`: a picked item arrives at the caller; dismissing the picker returns `null` |
| `back-handler` | back with unsaved text asks first; "Keep editing" stays, "Discard" leaves |
| `explore-search` | the whole typed text is searched for; clearing the filters empties the field |
| `profile-form` | typing in the profile form's name, email and bio keeps every letter, in order |
| `menu-deep-link` | modal menu → deep link screen → link with an argument → back |

The Android edge-swipe test is skipped on an emulator with 3-button navigation. Switch with
`adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural`.

## Artifacts

`build/e2e/<platform>/` (git-ignored): `appium.log` and wdio logs. Every failed test leaves a screenshot, the page
source and, on Android, the logcat tail in `failures/<run-id>/`.

## Layout

```
e2e/
  wdio.shared.conf.ts   wdio.android.conf.ts   wdio.ios.conf.ts
  src/tags.ts           test tags, mirrors DemoTestTags.kt in navigation-api
  src/helpers/          locators.ts (byTag, scrollToTag, typing), back.ts (system back, edge swipe), app.ts, platform.ts
  src/screens/          page objects
  specs/smoke/*.e2e.ts  specs
```

## Writing a spec

1. Add any new tag to `src/tags.ts` **and** `DemoTestTags.kt`, and apply `Modifier.testTag(...)` in the UI. Locate with
   `byTag(Tags.x)`. Use `byText` only in dialogs and sheets: they are separate windows, where Android exposes no tags.
2. Add or extend a page object in `src/screens/`.
3. Create `specs/smoke/<name>.e2e.ts`. Each test is independent and starts with `restartApp()`, which gives a fresh
   navigation tree on the Home tab. Use explicit waits (`waitForDisplayed`, `waitForState`), never sleeps.
4. Platform differences go in helpers and page objects (`isAndroid()`), never in specs.
5. When a spec exposes a bug, keep the assertion and report the bug.

## Notes

- **Android locators:** Compose exposes the bare test tag as the resource id. UiAutomator2's `id=` strategy adds the
  package prefix, so `byTag()` uses `android=new UiSelector().resourceId("<tag>")`.
- **Android reinstall:** debug builds always have the same version, so `enforceAppInstall` is on. Without it UiAutomator2
  tests whatever APK was installed before.
- **Taps** right after a swipe can be swallowed while the list still moves, on both platforms. `scrollToTag()` waits until the element
  stops moving, and `tapUntil()` repeats idempotent taps.
- **iOS gestures:** send drags in small steps, as `edgeSwipeBack()` does. iOS doesn't recognise one long move as an edge
  swipe.
- **iOS typing:** `typeInto()` reads the field back and retries, because characters can get lost while the keyboard
  animates in. Use it instead of raw `setValue()`.
