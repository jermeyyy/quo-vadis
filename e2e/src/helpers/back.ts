import { $, browser } from '@wdio/globals';
import { isAndroid } from './platform.js';
import { tapWhenVisible } from './locators.js';

const DRAG_STEPS = 20;
const DRAG_STEP_MS = 20;

/** The back arrow of the current screen's top bar. */
export async function tapBackArrow(): Promise<void> {
  await tapWhenVisible(
    isAndroid()
      ? $('android=new UiSelector().description("Back")')
      : $('-ios predicate string:type == "XCUIElementTypeButton" AND label == "Back"'),
  );
}

/** What a user does to go back: the system back on Android, the edge swipe on iOS (which has no system back). */
export async function systemBack(): Promise<void> {
  if (isAndroid()) await browser.back();
  else await edgeSwipeBack();
}

/** False on an Android device with 3-button navigation, which has no back gesture. */
export async function hasBackGesture(): Promise<boolean> {
  if (!isAndroid()) return true;
  const mode = await browser.execute('mobile: shell', {
    command: 'settings',
    args: ['get', 'secure', 'navigation_mode'],
  });
  return String(mode).trim() === '2';
}

/**
 * Drag from the left edge. By default it goes most of the way across and commits the back navigation; with
 * `cancel: true` it goes out, returns to the edge and lifts there, which must leave the current screen in place.
 * The drag is sent in small steps: iOS does not recognise a single long pointerMove as an edge pan.
 */
export async function edgeSwipeBack({ cancel = false }: { cancel?: boolean } = {}): Promise<void> {
  const { width, height } = await browser.getWindowSize();
  const y = Math.round(height * 0.5);
  const start = 1;
  const far = Math.round(width * (cancel ? 0.4 : 0.8));
  const move = (x: number, duration: number) => ({ type: 'pointerMove' as const, duration, x, y });
  const drag = (from: number, to: number) =>
    Array.from({ length: DRAG_STEPS }, (_, i) =>
      move(Math.round(from + ((to - from) * (i + 1)) / DRAG_STEPS), DRAG_STEP_MS),
    );
  await browser.performActions([
    {
      type: 'pointer',
      id: 'finger1',
      parameters: { pointerType: 'touch' },
      actions: [
        move(start, 0),
        { type: 'pointerDown', button: 0 },
        ...drag(start, far),
        ...(cancel ? [{ type: 'pause' as const, duration: 200 }, ...drag(far, start), { type: 'pause' as const, duration: 200 }] : []),
        { type: 'pointerUp', button: 0 },
      ],
    },
  ]);
  await browser.releaseActions();
}
