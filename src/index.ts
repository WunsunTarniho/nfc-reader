import { registerPlugin } from '@capacitor/core';

import type { NFCReaderPlugin } from './definitions';

const NFCReader = registerPlugin<NFCReaderPlugin>('NFCReader', {
  web: () => import('./web').then((m) => new m.NFCReaderWeb()),
});

export * from './definitions';
export { NFCReader };
