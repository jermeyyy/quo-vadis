import { restartApp } from '../../src/helpers/app.js';
import { systemBack } from '../../src/helpers/back.js';
import { byTag, tapWhenVisible, waitForState } from '../../src/helpers/locators.js';
import { Home } from '../../src/screens/home.screen.js';
import { Tags } from '../../src/tags.js';

const text = (tag: string) => byTag(tag).getText();

describe('Navigation with result', () => {
  beforeEach(async () => {
    await restartApp();
    await Home.open('result', Tags.resultPick);
    await tapWhenVisible(byTag(Tags.resultPick));
    await byTag(Tags.pickerItem('2')).waitForDisplayed();
  });

  it('returns the picked item to the caller', async () => {
    await tapWhenVisible(byTag(Tags.pickerItem('2')));
    await waitForState(async () => (await text(Tags.resultSelected)) === 'Banana', 'The picked item did not arrive');
  });

  it('returns null when the picker is dismissed', async () => {
    await systemBack();
    await waitForState(
      async () => (await text(Tags.resultMessage)) === 'Selection cancelled',
      'The caller did not learn about the cancellation',
    );
  });
});
