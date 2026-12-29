import { restartApp } from '../../src/helpers/app.js';
import { systemBack } from '../../src/helpers/back.js';
import { byTag, byText, scrollToTag, swipeUntilDisplayed, tapWhenVisible } from '../../src/helpers/locators.js';
import { Detail } from '../../src/screens/detail.screen.js';
import { Home } from '../../src/screens/home.screen.js';
import { Tags } from '../../src/tags.js';

const DETAIL_LINK = 'app://master_detail/detail/42';

describe('Modal menu and deep links', () => {
  it('opens the deep link screen from the modal menu and follows a link with an argument', async () => {
    await restartApp();
    await Home.waitUntilVisible();
    await tapWhenVisible(byTag(Tags.homeMenu));
    await byText('Navigation Patterns').waitForDisplayed();
    // The sheet opens half expanded with this entry below the fold.
    await swipeUntilDisplayed(byText('Deep Link Demo'));
    await tapWhenVisible(byText('Deep Link Demo'));

    await tapWhenVisible(await scrollToTag(Tags.deepLink(DETAIL_LINK)));
    await Detail.waitForTitle('42');

    await systemBack();
    await byTag(Tags.deepLink(DETAIL_LINK)).waitForDisplayed();
  });
});
