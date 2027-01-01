/** Test tags of the demo app. Mirrors navigation-api/.../DemoTestTags.kt; change both together. */
export const Tags = {
  homeMenu: 'home.menu',
  detailTitle: 'detail.title',
  resultPick: 'result.pick',
  resultSelected: 'result.selected',
  resultMessage: 'result.message',
  backHandlerInput: 'back_handler.input',
  backHandlerStatus: 'back_handler.status',
  exploreSearch: 'explore.search',
  exploreSearchSubmit: 'explore.search.submit',
  exploreClearFilters: 'explore.clear_filters',
  profileEdit: 'profile.edit',
  profileName: 'profile.name',
  profileEmail: 'profile.email',
  profileBio: 'profile.bio',
  settingsAbout: 'settings.about',
  settingsDetailBody: 'settings.detail.body',
  mainTab: (tab: MainTab): string => `nav.${tab}`,
  homePattern: (pattern: HomePattern): string => `home.${pattern}`,
  masterItem: (itemId: string): string => `master.${itemId}`,
  relatedItem: (index: number): string => `detail.related.${index}`,
  pickerItem: (itemId: string): string => `picker.${itemId}`,
  deepLink: (uri: string): string => `deep_link.${uri}`,
} as const;

export type MainTab = 'home' | 'explore' | 'profile' | 'settings' | 'showcase';

export type HomePattern =
  | 'master_detail'
  | 'tabs'
  | 'process'
  | 'state_driven'
  | 'auth'
  | 'result'
  | 'panes'
  | 'back_handler'
  | 'container';
