import { execFileSync } from 'node:child_process';
import { REPO_ROOT, artifactsFor, sharedConfig } from './wdio.shared.conf.js';

/**
 * iOS Simulator run. Prereqs: app built per .claude/skills/ios-sim-verify/SKILL.md:
 *   xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
 *     -destination 'platform=iOS Simulator,name=iPhone 17 Pro' -derivedDataPath build/ios-derived build
 * Env overrides: IOS_DEVICE_NAME (default "iPhone 17 Pro"), IOS_PLATFORM_VERSION, IOS_UDID, DEMO_APP (.app path),
 * APPIUM_PORT (default 4724, so Android and iOS runs can coexist).
 */
const app =
  process.env.DEMO_APP ?? `${REPO_ROOT}build/ios-derived/Build/Products/Debug-iphonesimulator/NavPlayground.app`;
const port = Number(process.env.APPIUM_PORT ?? 4724);

// The bundle id ends with the developer's TEAM_ID (iosApp/Configuration/Config.xcconfig), so read it from the build.
// The spec workers inherit it through the environment (see src/helpers/app.ts).
process.env.DEMO_BUNDLE_ID ??= execFileSync(
  '/usr/libexec/PlistBuddy',
  ['-c', 'Print CFBundleIdentifier', `${app}/Info.plist`],
  { encoding: 'utf8' },
).trim();

export const config = {
  ...sharedConfig('ios'),
  port,
  services: [['appium', { command: 'appium', args: { port, log: `${artifactsFor('ios')}appium.log` } }]],
  capabilities: [
    {
      platformName: 'iOS',
      'appium:automationName': 'XCUITest',
      'appium:deviceName': process.env.IOS_DEVICE_NAME ?? 'iPhone 17 Pro',
      ...(process.env.IOS_PLATFORM_VERSION ? { 'appium:platformVersion': process.env.IOS_PLATFORM_VERSION } : {}),
      ...(process.env.IOS_UDID ? { 'appium:udid': process.env.IOS_UDID } : {}),
      'appium:app': app,
      'appium:bundleId': process.env.DEMO_BUNDLE_ID,
      'appium:noReset': false,
      'appium:language': 'en',
      'appium:locale': 'en_US',
      'appium:waitForQuiescence': false, // Compose animations never go idle
      'appium:isHeadless': process.env.IOS_HEADED !== '1',
      'appium:newCommandTimeout': 240,
      'appium:wdaLaunchTimeout': 180_000,
    },
  ],
};
