import { restartApp } from '../../src/helpers/app.js';
import { edgeSwipeBack, hasBackGesture, systemBack, tapBackArrow } from '../../src/helpers/back.js';
import { byTag, tapWhenVisible } from '../../src/helpers/locators.js';
import { Detail } from '../../src/screens/detail.screen.js';
import { Home } from '../../src/screens/home.screen.js';
import { Tags } from '../../src/tags.js';

const ITEM = 'item_3';
const ITEM_TITLE = 'Item 3';
/** DetailScreen shows the id with spaces and a capital: "related_item_3_0". */
const RELATED_TITLE = 'Related item 3 0';

describe('Master-detail stack', () => {
  beforeEach(async () => {
    await restartApp();
    await Home.open('master_detail', Tags.masterItem(ITEM));
    await tapWhenVisible(byTag(Tags.masterItem(ITEM)));
    await Detail.waitForTitle(ITEM_TITLE);
  });

  it('pops one screen at a time, back to Home', async () => {
    await Detail.openRelated(0);
    await Detail.waitForTitle(RELATED_TITLE);

    await systemBack();
    await Detail.waitForTitleAfterReturn(ITEM_TITLE, RELATED_TITLE);
    await tapBackArrow();
    await byTag(Tags.masterItem(ITEM)).waitForDisplayed();
    await systemBack();
    await Home.waitUntilVisible();
  });

  it('goes back on a completed edge swipe and stays on a cancelled one', async function () {
    if (!(await hasBackGesture())) this.skip();

    await edgeSwipeBack({ cancel: true });
    await Detail.waitForTitle(ITEM_TITLE);
    await expect(byTag(Tags.masterItem(ITEM))).not.toBeDisplayed();

    await edgeSwipeBack();
    await byTag(Tags.masterItem(ITEM)).waitForDisplayed();
    await expect(byTag(Tags.detailTitle)).not.toBeDisplayed();
  });
});
