import { byTag, scrollToTag, tapUntil } from '../helpers/locators.js';
import { Tags, type HomePattern } from '../tags.js';

/** Home tab: a scrolling list of cards, each opening one navigation pattern. */
export const Home = {
  async waitUntilVisible(): Promise<void> {
    await byTag(Tags.homeMenu).waitForDisplayed({ timeout: 30_000 });
  },

  /** Opens a pattern card and waits until `opened` (a tag on the target screen) shows up. */
  async open(pattern: HomePattern, opened: string): Promise<void> {
    await this.waitUntilVisible();
    await tapUntil(
      () => scrollToTag(Tags.homePattern(pattern)),
      () => byTag(opened).isDisplayed(),
      `Home card "${pattern}" did not open (${opened} not shown)`,
    );
  },
};
