import { browser } from '@wdio/globals';
import { isAndroid } from './platform.js';
import { byTag } from './locators.js';
import { Tags } from '../tags.js';

const ANDROID_PACKAGE = 'com.jermey.navplayground';

function appArgs(): Record<string, string> {
  if (isAndroid()) return { appId: ANDROID_PACKAGE };
  const bundleId = process.env.DEMO_BUNDLE_ID;
  if (!bundleId) throw new Error('DEMO_BUNDLE_ID is not set (wdio.ios.conf.ts reads it from the built app)');
  return { bundleId };
}

/** Kill and relaunch the app, so a test starts from the Home tab with a fresh navigation tree. */
export async function restartApp(): Promise<void> {
  await browser.execute('mobile: terminateApp', appArgs());
  await browser.execute('mobile: activateApp', appArgs());
  await byTag(Tags.mainTab('home')).waitForDisplayed({ timeout: 60_000 });
}
