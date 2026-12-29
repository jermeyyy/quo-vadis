import { byTag, tapUntil } from '../helpers/locators.js';
import { Tags, type MainTab } from '../tags.js';

/**
 * Switches the bottom tab and waits for `shown`, a tag on the tab's current screen. The bar ignores taps while a tab
 * transition runs, so a swallowed tap is repeated.
 */
export async function switchTab(tab: MainTab, shown: string): Promise<void> {
  await tapUntil(
    async () => byTag(Tags.mainTab(tab)),
    () => byTag(shown).isDisplayed(),
    `Tab "${tab}" did not open (${shown} not shown)`,
  );
}
