import { WebPlugin } from '@capacitor/core';

import type { NFCReaderPlugin } from './definitions';

export class NFCReaderWeb extends WebPlugin implements NFCReaderPlugin {
  async echo(options: { value: string }): Promise<{ value: string }> {
    console.log('ECHO', options);
    return options;
  }
}
