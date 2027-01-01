import { restartApp } from '../../src/helpers/app.js';
import { byTag, tapWhenVisible, typeInto } from '../../src/helpers/locators.js';
import { switchTab } from '../../src/screens/main-tabs.js';
import { Tags } from '../../src/tags.js';

describe('Profile form', () => {
  it('keeps typed letters in order', async () => {
    await restartApp();
    await switchTab('profile', Tags.profileEdit);
    await tapWhenVisible(byTag(Tags.profileEdit));

    // typeInto() reads each field back and fails when the letters are lost or out of order.
    await typeInto(byTag(Tags.profileName), 'Ada Lovelace');
    await typeInto(byTag(Tags.profileEmail), 'ada@example.com');
    await typeInto(byTag(Tags.profileBio), 'draft');
  });
});
