import { PluginListenerHandle, WebPlugin } from '@capacitor/core';

import type { NFCReaderPlugin, NfcTag } from './definitions';

export class NFCReaderWeb extends WebPlugin implements NFCReaderPlugin {
  // Metode untuk menangani event listener di web (wajib diimplementasikan)
  async addListener(eventName: string, listenerFunc: (tag: NfcTag) => void): Promise<PluginListenerHandle> {
    console.warn(`[NFCReaderWeb] Listener added for event: ${eventName}. Events will not fire in the browser.`);
    // Memanggil super.addListener adalah cara yang benar untuk mendaftarkan listener di lingkungan web
    return super.addListener(eventName, listenerFunc);
  }

  // Metode untuk menghapus semua listener (wajib diimplementasikan)
  async removeAllListeners(): Promise<void> {
    return super.removeAllListeners();
  }

  // Implementasi startScan (Karena NFC tidak ada di browser, kita lempar error atau unimplemented)
  async startScan(): Promise<{ message: string }> {
    console.warn('[NFCReaderWeb] Attempted to start NFC scan. Feature is unavailable in the browser.');
    // Gunakan this.unimplemented() agar developer tahu ini fitur native
    throw this.unimplemented('NFC scanning is not implemented in the browser.');
  }

  // Implementasi stopScan (Hanya konsol log karena tidak ada sesi yang perlu dihentikan)
  async stopScan(): Promise<void> {
    console.log('[NFCReaderWeb] stopScan called. No active session to stop.');
    return;
  }
}
