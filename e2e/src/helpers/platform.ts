import { browser } from '@wdio/globals';

export type Platform = 'android' | 'ios';

export const platform = (): Platform => (browser.isIOS ? 'ios' : 'android');

export const isAndroid = (): boolean => platform() === 'android';
