import { byTag, scrollToTag, tapWhenVisible, waitForState } from '../helpers/locators.js';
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

  async openRelated(index: number): Promise<void> {
    await tapWhenVisible(await scrollToTag(Tags.relatedItem(index)));
  },
};
