import { existsSync, readdirSync } from 'node:fs';
import { REPO_ROOT, artifactsFor, sharedConfig } from './wdio.shared.conf.js';

/**
 * Android emulator run. Prereqs: emulator booted and the debug APK built with
 *   .claude/scripts/gradlew-serial :androidApp:assembleDebug
 * Env overrides: ANDROID_SERIAL (default emulator-5554), DEMO_APK (APK path), APPIUM_PORT (default 4723).
 */
const apk =
  process.env.DEMO_APK ??
  (() => {
    const dir = `${REPO_ROOT}androidApp/build/outputs/apk/debug/`;
    const found = existsSync(dir) ? readdirSync(dir).find((f) => f.endsWith('.apk')) : undefined;
    return `${dir}${found ?? 'androidApp-debug.apk'}`;
  })();
const port = Number(process.env.APPIUM_PORT ?? 4723);

export const config = {
  ...sharedConfig('android'),
  port,
  services: [
    [
      'appium',
      {
        command: 'appium', // global Appium 3.x
        // adb_shell: the back-gesture spec reads the emulator's navigation mode
        args: { port, allowInsecure: 'uiautomator2:adb_shell', log: `${artifactsFor('android')}appium.log` },
      },
    ],
  ],
  capabilities: [
    {
      platformName: 'Android',
      'appium:automationName': 'UiAutomator2',
      'appium:udid': process.env.ANDROID_SERIAL ?? 'emulator-5554',
      'appium:app': apk,
      'appium:appPackage': 'com.jermey.navplayground',
      'appium:appActivity': '.MainActivity',
      // Debug builds keep versionCode 1 / versionName 1.0, so without this UiAutomator2 skips the install
      // ("no need to install/upgrade") and tests a stale APK.
      'appium:enforceAppInstall': true,
      'appium:noReset': false, // clean app data every session
      'appium:language': 'en',
      'appium:locale': 'US', // region only: UiAutomator2 combines it with `language` (en_US)
      'appium:newCommandTimeout': 240,
      'appium:adbExecTimeout': 60_000,
      // The specs wait explicitly, so don't let every command wait up to 10 s for the app to go idle.
      'appium:settings[waitForIdleTimeout]': 0,
      'appium:settings[actionAcknowledgmentTimeout]': 0,
    },
  ],
};
