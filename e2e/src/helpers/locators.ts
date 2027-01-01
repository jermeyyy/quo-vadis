import { $, browser } from '@wdio/globals';
import { isAndroid } from './platform.js';

/**
 * Platform-agnostic locator for a test tag.
 * Android: resource-id. testTagsAsResourceId exposes the bare tag (no package prefix), but
 * UiAutomator2's `id=` strategy prepends the app package to ids without a colon, so match it exactly with
 * UiSelector.resourceId instead.
 * iOS: accessibility id (CMP exposes testTag as accessibilityIdentifier).
 */
export function byTag(tag: string): ChainablePromiseElement {
  return isAndroid() ? $(`android=new UiSelector().resourceId("${tag}")`) : $(`~${tag}`);
}

/**
 * Visible-text locator, for controls in dialogs and sheets: those are separate windows, where Android exposes no tags.
 * On iOS only the text itself matches, not an icon with the same content description.
 */
export function byText(text: string): ChainablePromiseElement {
  const quoted = JSON.stringify(text);
  return isAndroid()
    ? $(`android=new UiSelector().text(${quoted})`)
    : $(`-ios predicate string:type == "XCUIElementTypeStaticText" AND label == ${quoted}`);
}

/** Unchanged position reads in a row after which a scrolled element counts as standing still. */
const STILL_READS = 3;

export type El = ChainablePromiseElement | WebdriverIO.Element;

export async function tapWhenVisible(el: El, timeout = 15_000): Promise<void> {
  const e = await el;
  await e.waitForDisplayed({ timeout });
  await e.click();
}

/**
 * Android: clearValue (ACTION_SET_TEXT "") then wait until the node reports empty text before addValue, because addValue
 * reads the node's current text and Compose semantics only update on the next frame. If the field still shows the old text
 * 2 s later the clear was really lost (app bug, not a harness race).
 */
async function clearAndroid(e: WebdriverIO.Element): Promise<void> {
  const before = (await e.getText().catch(() => '')) ?? '';
  if (before === '') return;
  await e.clearValue();
  let last = before;
  try {
    await browser.waitUntil(
      async () => {
        last = (await e.getText().catch(() => '')) ?? '';
        return last === '' || last !== before;
      },
      { timeout: 2_000, interval: 100 },
    );
  } catch {
    throw new Error(`clear lost: field still '${last}' 2s after clearValue`);
  }
}

export async function typeInto(el: El, value: string, timeout = 15_000): Promise<void> {
  if (!isAndroid()) return typeIntoIos(el, value, timeout);
  const e = await el;
  await e.waitForDisplayed({ timeout });
  try {
    await e.click();
    await clearAndroid(e);
    await e.addValue(value);
  } catch (err) {
    // The IME can still cover/clip the field (e.g. the keyboard of the previous field had not closed yet):
    // close it, re-locate and try once more.
    await hideKeyboardIfShown();
    const again = await el;
    await again.waitForDisplayed({ timeout });
    await again.click();
    await clearAndroid(again);
    await again.addValue(value);
    console.warn(`typeInto retried after: ${(err as Error).message.split('\n')[0]}`);
  }
}

/**
 * iOS: XCUITest types key by key; while a sheet or the keyboard is still animating in, Compose can drop characters
 * (seen: "120" -> "2"). Wait for the keyboard, type, read the field's `value` back and retry (cleared) until it matches. Password fields report bullets, so only their length is verified.
 */
async function typeIntoIos(el: El, value: string, timeout: number): Promise<void> {
  let got = '';
  for (let attempt = 0; attempt < 3; attempt++) {
    const e = await el;
    await e.waitForDisplayed({ timeout });
    await e.click();
    await browser.waitUntil(() => browser.isKeyboardShown(), { timeout: 5_000, interval: 250 }).catch(() => undefined);
    await e.clearValue().catch(() => undefined);
    await e.addValue(value);
    got = (await e.getAttribute('value')) ?? '';
    if (got === value) {
      if (attempt > 0) console.warn(`typeInto: "${value}" needed attempt ${attempt + 1} (fast typing read back wrong)`);
      return;
    }
    // Password fields (Compose renders them as plain text fields) report one bullet per character.
    if (/^[•●]+$/.test(got) && got.length === value.length) return;
  }
  throw new Error(`typeInto: field reads "${got}" after 3 attempts, expected "${value}"`);
}

/** The text a field shows now. An empty field may report its placeholder. */
export async function readField(el: El): Promise<string> {
  const e = await el;
  return (isAndroid() ? await e.getText() : await e.getAttribute('value')) ?? '';
}

export async function hideKeyboardIfShown(): Promise<void> {
  if (!isAndroid()) {
    // XCUITest's hideKeyboard is unreliable for Compose fields: press the IME action key instead
    // (Next/Done/Return move focus or dismiss the keyboard).
    for (const key of ["Next:", "Done", "Go", "Return", "return"]) {
      const el = await $(`-ios predicate string:(type == "XCUIElementTypeButton" OR type == "XCUIElementTypeKey") AND name == "${key}"`);
      if (await el.isExisting()) {
        await el.click();
        return;
      }
    }
    return;
  }
  try {
    if (await browser.isKeyboardShown()) await browser.hideKeyboard();
    // The layout (imePadding) only settles once the IME is gone; wait for it instead of racing the next tap.
    await browser.waitUntil(async () => !(await browser.isKeyboardShown()), { timeout: 5_000, interval: 250 });
  } catch {
    // best effort
  }
}

/** Wait until `check()` resolves true (polls the UI; no fixed sleeps). */
export async function waitForState(check: () => Promise<boolean>, timeoutMsg: string, timeout = 15_000): Promise<void> {
  await browser.waitUntil(async () => {
    try {
      return await check();
    } catch {
      return false;
    }
  }, { timeout, interval: 300, timeoutMsg });
}

/**
 * Taps the element returned by `locate()` until `check()` holds (up to `attempts` taps, `perTry` ms each). On iOS a
 * tap that lands while a lazy list is still settling after a swipe can be swallowed; re-locating and tapping again
 * is safe for idempotent selections (radio chips, swatches, opening a dialog). For a toggle, `check` must test the
 * target state (a swallowed tap leaves it unchanged, so the retry is correct) and the state must flip within `perTry`.
 */
export async function tapUntil(
  locate: () => Promise<WebdriverIO.Element>,
  check: () => Promise<boolean>,
  timeoutMsg: string,
  attempts = 3,
  perTry = 5_000,
): Promise<void> {
  for (let i = 0; i < attempts; i++) {
    await (await locate()).click();
    const ok = await browser
      .waitUntil(async () => check().catch(() => false), { timeout: perTry, interval: 300 })
      .then(() => true, () => false);
    if (ok) return;
  }
  throw new Error(timeoutMsg);
}

/** One upward swipe in the middle of the screen (content moves up), short enough not to fling. */
export async function swipeUp(fraction = 0.45, down = false): Promise<void> {
  const { width, height } = await browser.getWindowSize();
  const x = Math.round(width / 2);
  const y0 = Math.round(height * (down ? 0.3 : 0.7));
  const y1 = Math.round(height * (down ? 0.3 + fraction : 0.7 - fraction));
  await browser.performActions([
    {
      type: 'pointer',
      id: 'finger1',
      parameters: { pointerType: 'touch' },
      actions: [
        { type: 'pointerMove', duration: 0, x, y: y0 },
        { type: 'pointerDown', button: 0 },
        { type: 'pointerMove', duration: 400, x, y: y1 },
        { type: 'pointerUp', button: 0 },
      ],
    },
  ]);
  await browser.releaseActions();
}

/** Swipes (up by default) until `el` is displayed. For content without a tag to scroll to, such as a bottom sheet. */
export async function swipeUntilDisplayed(el: El, { down = false, maxSwipes = 6 } = {}): Promise<void> {
  for (let i = 0; i < maxSwipes; i++) {
    if (await (await el).isDisplayed().catch(() => false)) return;
    await swipeUp(0.45, down);
  }
  await (await el).waitForDisplayed({ timeout: 5_000 });
}

/**
 * Swipe the screen up until the element with `tag` is displayed (fully enough to tap) and return it. Lazy lists
 * dispose off-screen rows, so callers should re-locate through this function rather than keep element references.
 * Stops early when the page source no longer changes (end of the list).
 */
export async function scrollToTag(tag: string, maxSwipes = 15, fromTop = false): Promise<WebdriverIO.Element> {
  let lastSource = '';
  if (fromTop) {
    // The list may be restored scrolled down; go back to the top (stops when the page no longer changes).
    let prev = '';
    for (let i = 0; i < 12; i++) {
      await swipeUp(0.6, true);
      const src = await browser.getPageSource();
      if (src === prev) break;
      prev = src;
    }
  }
  for (let i = 0; i <= maxSwipes; i++) {
    const el = await byTag(tag);
    if (await el.isDisplayed().catch(() => false)) {
      if (await inTapZone(el)) {
        // The list keeps scrolling with momentum after the pointer lifts, and Compose takes a tap during that time as
        // "stop scrolling" (seen on both platforms). Wait until the row stands still.
        await waitUntilStill(el);
        return el;
      }
    }
    const source = await browser.getPageSource();
    if (source === lastSource) break;
    lastSource = source;
    // Android: each loop costs several seconds (page source), so travel further while the row is not composed yet
    // (0.55 of the screen is still well inside the visible list, so nothing is skipped).
    await swipeUp(el && (await el.isExisting().catch(() => false)) ? 0.2 : isAndroid() ? 0.55 : 0.45);
  }
  if (!fromTop && !(await byTag(tag).isDisplayed().catch(() => false))) {
    // End of the list without finding the row: it may be above the start position; retry once from the top.
    return scrollToTag(tag, maxSwipes, true);
  }
  const el = await byTag(tag);
  await el.waitForDisplayed({ timeout: 5_000, timeoutMsg: `Could not scroll to ${tag}` });
  return el;
}

/**
 * Polls the element's position until it has not changed for STILL_READS reads in a row. One unchanged read is not
 * enough: the tail of a fling moves less than a pixel between reads and still swallows a tap.
 */
async function waitUntilStill(el: WebdriverIO.Element, timeout = 5_000): Promise<void> {
  let last = '';
  let unchanged = 0;
  await browser
    .waitUntil(
      async () => {
        const r = await el.getLocation().catch(() => null);
        const now = r ? `${Math.round(r.x)},${Math.round(r.y)}` : '';
        unchanged = now !== '' && now === last ? unchanged + 1 : 0;
        last = now;
        return unchanged >= STILL_READS;
      },
      { timeout, interval: 250 },
    )
    .catch(() => undefined);
}

/** True when the element's centre is in the middle 75% of the screen (clear of top bars and the bottom nav). */
async function inTapZone(el: WebdriverIO.Element): Promise<boolean> {
  const [loc, size, win] = await Promise.all([el.getLocation(), el.getSize(), browser.getWindowSize()]);
  const cy = loc.y + size.height / 2;
  return cy > win.height * 0.08 && cy < win.height * 0.8;
}
