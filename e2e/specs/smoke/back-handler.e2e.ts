import { restartApp } from '../../src/helpers/app.js';
import { systemBack } from '../../src/helpers/back.js';
import { byTag, byText, hideKeyboardIfShown, tapWhenVisible, typeInto } from '../../src/helpers/locators.js';
import { Home } from '../../src/screens/home.screen.js';
import { Tags } from '../../src/tags.js';

describe('Back handler', () => {
  it('asks before it leaves unsaved changes', async () => {
    await restartApp();
    await Home.open('back_handler', Tags.backHandlerInput);
    await typeInto(byTag(Tags.backHandlerInput), 'draft');
    await hideKeyboardIfShown();

    await systemBack();
    await tapWhenVisible(byText('Keep editing'));
    await byText('Keep editing').waitForDisplayed({ reverse: true });
    await byTag(Tags.backHandlerInput).waitForDisplayed();

    await systemBack();
    await tapWhenVisible(byText('Discard'));
    await Home.waitUntilVisible();
  });
});
