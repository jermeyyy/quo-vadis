import { restartApp } from '../../src/helpers/app.js';
import { systemBack } from '../../src/helpers/back.js';
import { byTag, tapWhenVisible } from '../../src/helpers/locators.js';
import { switchTab } from '../../src/screens/main-tabs.js';
import { Tags } from '../../src/tags.js';

describe('Main tabs', () => {
  beforeEach(restartApp);

  it('keeps the back stack of a tab while another tab is shown', async () => {
    await switchTab('settings', Tags.settingsAbout);
    await tapWhenVisible(byTag(Tags.settingsAbout));
    await byTag(Tags.settingsDetailBody).waitForDisplayed();

    await switchTab('home', Tags.homeMenu);
    await switchTab('settings', Tags.settingsDetailBody);

    await systemBack();
    await byTag(Tags.settingsAbout).waitForDisplayed();
  });
});
