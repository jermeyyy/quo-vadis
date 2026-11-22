---
name: ios-sim-verify
description: Build and run the NavPlayground demo app (Quo Vadis) on the iOS Simulator from the command line (Gradle framework link, xcodebuild + xcrun simctl), take screenshots and read logs. Use to verify iOS-specific changes (appleMain/iosMain, expect/actual, iOS swipe-back, UIKit interop) or reproduce iOS bugs.
---

# Verify the demo on the iOS Simulator

Facts: Xcode project `iosApp/iosApp.xcodeproj`, scheme **`iosApp`**, product **`NavPlayground`**, bundle id
`com.jermey.navplayground.NavPlayground` (plus `$(TEAM_ID)`, empty by default; see
`iosApp/Configuration/Config.xcconfig`). The Kotlin framework comes from `composeApp` through the Xcode build
phase, so `xcodebuild` builds the Kotlin side too (slow on the first run).

## 1. Fast checks first (no Xcode)

```sh
.claude/scripts/gradlew-serial :quo-vadis-core:compileKotlinIosSimulatorArm64       # library compiles for iOS
.claude/scripts/gradlew-serial :quo-vadis-core:iosSimulatorArm64Test                # library tests on iOS
.claude/scripts/gradlew-serial :composeApp:linkDebugFrameworkIosSimulatorArm64      # demo framework links
```

## 2. Build the app

```sh
xcrun simctl list devices available | grep -i iphone   # pick a device, e.g. "iPhone 17 Pro"
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro' \
  -derivedDataPath build/ios-derived build 2>&1 | tail -40
```

- The app bundle ends up in `build/ios-derived/Build/Products/Debug-iphonesimulator/NavPlayground.app`.
- When the build fails, search the output for `error:` and for the first Kotlin `e:` line from the Gradle build phase.
- Code signing isn't needed for the simulator. Don't change the team or signing settings.

## 3. Install, launch, observe

```sh
xcrun simctl boot "iPhone 17 Pro" 2>/dev/null; open -a Simulator
APP=build/ios-derived/Build/Products/Debug-iphonesimulator/NavPlayground.app
BUNDLE=$(/usr/libexec/PlistBuddy -c 'Print CFBundleIdentifier' "$APP/Info.plist")
xcrun simctl install booted "$APP"
xcrun simctl launch --console-pty booted "$BUNDLE"          # streams stdout/stderr
xcrun simctl io booted screenshot build/verification/ios-<step>.png
xcrun simctl terminate booted "$BUNDLE"
```

- Logs: `xcrun simctl spawn booted log show --last 5m --predicate 'process == "NavPlayground"' --style compact | tail -100`
- `simctl` can't drive taps or swipe-back gestures. For interactive flows (especially the iOS edge-swipe back), ask
  the user for a manual test (through the architect's HITL tool) and give exact steps and expected results.

## Reporting

Report the build result, the launch result and screenshot paths. On failure, include the first relevant error
lines.
