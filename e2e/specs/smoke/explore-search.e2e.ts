import { restartApp } from '../../src/helpers/app.js';
import { byTag, byText, readField, tapWhenVisible, typeInto, waitForState } from '../../src/helpers/locators.js';
import { switchTab } from '../../src/screens/main-tabs.js';
import { Tags } from '../../src/tags.js';

const QUERY = 'qwertyuiop';

describe('Explore search', () => {
  it('searches for the whole typed text and clears with the filters', async () => {
    await restartApp();
    await switchTab('explore', Tags.exploreSearch);

    await typeInto(byTag(Tags.exploreSearch), QUERY);
    // The title shows the text that the list was filtered by, so it must match the field.
    await byText(`No results for "${QUERY}"`).waitForDisplayed();

    await tapWhenVisible(byTag(Tags.exploreSearchSubmit));
    await tapWhenVisible(byTag(Tags.exploreClearFilters));
    await waitForState(
      async () => !(await readField(byTag(Tags.exploreSearch))).includes(QUERY),
      'The search field kept its text after the filters were cleared',
    );
  });
});
