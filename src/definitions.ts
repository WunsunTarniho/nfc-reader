import { PluginListenerHandle, Plugin } from '@capacitor/core';

export interface NdefRecord {
  tnf: number;
  type: number[]; // Array of numbers (byte array)
  id: number[];   // Array of numbers (byte array)
  payload: number[]; // Array of numbers (byte array)
  text?: string; // Teks yang diurai dari payload (opsional)
}

export interface NfcTag {
  id: string; // ID unik tag (hex string)
  type: string;
  ndefMessage?: NdefRecord[];
}

export interface NFCReaderPlugin extends Plugin {
  /** Memulai sesi pemindaian NFC. */
  startScan(): Promise<{ message: string }>;

  /** Menghentikan sesi pemindaian NFC. */
  stopScan(): Promise<void>;

  /** Listener yang dipicu ketika tag NFC ditemukan. */
  addListener(eventName: 'tagDiscovered', listenerFunc: (tag: NfcTag) => void): Promise<PluginListenerHandle>;

  removeAllListeners(): Promise<void>;
}