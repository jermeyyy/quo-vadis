import { byTag, scrollToTag, swipeUntilDisplayed, tapWhenVisible, waitForState } from '../helpers/locators.js';
import { Tags } from '../tags.js';

/** Detail screen of the master-detail pattern. */
export const Detail = {
  /** Waits until the detail screen shows this title, for example "Item 3" for the item id "item_3". */
  async waitForTitle(title: string): Promise<void> {
    await waitForState(
      async () => (await byTag(Tags.detailTitle).getText()) === title,
      `Detail screen does not show "${title}"`,
    );
  },

  /** After a pop the detail list is still scrolled down to the related items: wait for the list, then scroll up. */
  async waitForTitleAfterReturn(title: string, previousTitle: string): Promise<void> {
    await waitForState(async () => {
      const el = await byTag(Tags.detailTitle);
      return !(await el.isDisplayed()) || (await el.getText()) !== previousTitle;
    }, `Detail screen still shows "${previousTitle}"`);
    await swipeUntilDisplayed(byTag(Tags.detailTitle), { down: true });
    await this.waitForTitle(title);
  },

  async openRelated(index: number): Promise<void> {
    await tapWhenVisible(await scrollToTag(Tags.relatedItem(index)));
  },
};
