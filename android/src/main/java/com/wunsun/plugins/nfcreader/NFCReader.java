package com.wunsun.plugins.nfcreader;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Build;
import android.util.Log;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Logger;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.UnsupportedEncodingException;
import java.util.concurrent.atomic.AtomicBoolean;

@CapacitorPlugin(name = "NFCReader")
public class NFCReader extends Plugin {

    private NfcAdapter nfcAdapter;
    private final AtomicBoolean isScanning = new AtomicBoolean(false);
    private final char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();

    private String lastProcessedTagId = null;
    private long lastProcessedTime = 0;
    private static final long DEBOUNCE_TIME_MS = 1000;

    @Override
    public void load() {
        super.load();
        // Get NfcAdapter instance
        nfcAdapter = NfcAdapter.getDefaultAdapter(getContext());
    }

    @PluginMethod
    public void startScan(PluginCall call) {
        if (nfcAdapter == null) {
            call.reject("NFC not supported on this device.");
            return;
        }
        if (!nfcAdapter.isEnabled()) {
            call.reject("NFC is disabled. Please enable it in settings.");
            return;
        }

        // PendingIntent for Foreground Dispatch
        Intent intent = new Intent(getActivity(), getActivity().getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int pendingIntentFlags;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // For Android S (31) or higher, need FLAG_MUTABLE or FLAG_IMMUTABLE
            pendingIntentFlags = PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        } else {
            pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(getActivity(), 0, intent, pendingIntentFlags);

        // Filter Intent for NFC
        IntentFilter[] filters = new IntentFilter[]{
            new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
            new IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
        };

        try {
            // Activate Foreground Dispatch
            nfcAdapter.enableForegroundDispatch(getActivity(), pendingIntent, filters, null);
            isScanning.set(true);
            JSObject ret = new JSObject();
            ret.put("message", "NFC scan started.");
            call.resolve(ret);
            Log.d("NFC_DEBUG", "NFC scan started successfully");
        } catch (Exception e) {
            call.reject("Failed to enable foreground dispatch: " + e.getLocalizedMessage());
        }
    }

    @PluginMethod
    public void stopScan(PluginCall call) {
        if (isScanning.getAndSet(false) && nfcAdapter != null) {
            try {
                // Deactivate Foreground Dispatch
                nfcAdapter.disableForegroundDispatch(getActivity());
                Log.d("NFC_DEBUG", "NFC scan stopped successfully");
            } catch (Exception e) {
                Logger.error("Failed to disable foreground dispatch", e);
            }
        }
        
        // Reset debouncing variables when stopping scan
        lastProcessedTagId = null;
        lastProcessedTime = 0;
        
        call.resolve();
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        Log.d("NFC_DEBUG", "handleOnNewIntent called, Scanning: " + isScanning.get());
        
        if (!isScanning.get()) {
            Log.d("NFC_DEBUG", "Not scanning, ignoring intent");
            return;
        }
        
        String action = intent.getAction();
        Log.d("NFC_DEBUG", "Action: " + action);
        
        if (!NfcAdapter.ACTION_NDEF_DISCOVERED.equals(action) && 
            !NfcAdapter.ACTION_TAG_DISCOVERED.equals(action)) {
            Log.d("NFC_DEBUG", "Not an NFC intent, ignoring");
            return;
        }

        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) {
            Log.d("NFC_DEBUG", "No tag found in intent");
            return;
        }

        String currentTagId = bytesToHex(tag.getId());
        long currentTime = System.currentTimeMillis();
        
        Log.d("NFC_DEBUG", "Tag detected: " + currentTagId);
        Log.d("NFC_DEBUG", "Last processed tag: " + lastProcessedTagId);
        Log.d("NFC_DEBUG", "Time since last: " + (currentTime - lastProcessedTime) + "ms");
        
        // Check debouncing - avoid processing the same tag in a short time
        boolean isDuplicateTag = currentTagId.equals(lastProcessedTagId);
        boolean isWithinDebounceTime = (currentTime - lastProcessedTime) < DEBOUNCE_TIME_MS;
        
        if (isDuplicateTag && isWithinDebounceTime) {
            Log.d("NFC_DEBUG", "Duplicate tag detected within debounce time, skipping: " + currentTagId);
            return;
        }
        
        // Determine which action to process
        boolean shouldProcess = false;
        
        if (NfcAdapter.ACTION_NDEF_DISCOVERED.equals(action)) {
            Log.d("NFC_DEBUG", "Processing NDEF discovered tag");
            shouldProcess = true;
        } 
        else if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(action)) {
            Ndef ndef = Ndef.get(tag);
            if (ndef == null) {
                Log.d("NFC_DEBUG", "Processing non-NDEF tag");
                shouldProcess = true;
            } else {
                Log.d("NFC_DEBUG", "Skipping TAG_DISCOVERED for NDEF tag, waiting for NDEF_DISCOVERED");
                shouldProcess = false;
            }
        }
        
        if (shouldProcess) {
            lastProcessedTagId = currentTagId;
            lastProcessedTime = currentTime;
            
            JSObject tagData = convertTagToJSObject(tag);
            notifyListeners("tagDiscovered", tagData, true);
            Log.d("NFC_DEBUG", "Tag processed and event sent: " + currentTagId);
        } else {
            Log.d("NFC_DEBUG", "Tag processing skipped");
        }
    }

    private JSObject convertTagToJSObject(Tag tag) {
        JSObject jsTag = new JSObject();
        jsTag.put("id", bytesToHex(tag.getId()));
        jsTag.put("type", String.join(", ", tag.getTechList()));

        Ndef ndef = Ndef.get(tag);
        if (ndef != null) {
            try {
                ndef.connect();
                NdefMessage ndefMessage = ndef.getCachedNdefMessage();
                if (ndefMessage != null) {
                    jsTag.put("ndefMessage", convertNdefMessageToJSArray(ndefMessage));
                } else {
                    // Try to read the tag if cached message is not available
                    NdefMessage newMessage = ndef.getNdefMessage();
                    if (newMessage != null) {
                        jsTag.put("ndefMessage", convertNdefMessageToJSArray(newMessage));
                    }
                }
            } catch (Exception e) {
                Log.e("NFC_DEBUG", "Error reading NDEF data: " + e.getMessage());
                // Failed to read NDEF, continue without NDEF data
            } finally {
                try {
                    ndef.close();
                } catch (Exception ignored) {
                }
            }
        }

        return jsTag;
    }

    private JSArray convertNdefMessageToJSArray(NdefMessage ndefMessage) {
        JSArray jsRecords = new JSArray();
        for (NdefRecord record : ndefMessage.getRecords()) {
            JSObject jsRecord = new JSObject();
            jsRecord.put("tnf", record.getTnf());
            jsRecord.put("type", byteArrayToJSArray(record.getType()));
            jsRecord.put("id", byteArrayToJSArray(record.getId()));
            jsRecord.put("payload", byteArrayToJSArray(record.getPayload()));

            if (record.getTnf() == NdefRecord.TNF_WELL_KNOWN && new String(record.getType()).equals("T")) {
                jsRecord.put("text", NdefRecordParser.parseText(record.getPayload()));
            }

            jsRecords.put(jsRecord);
        }
        return jsRecords;
    }

    private JSArray byteArrayToJSArray(byte[] bytes) {
        JSArray jsArray = new JSArray();
        for (byte b : bytes) {
            jsArray.put(b & 0xFF);
        }
        return jsArray;
    }

    private String bytesToHex(byte[] hash) {
        char[] hexChars = new char[hash.length * 2];
        for (int i = 0; i < hash.length; i++) {
            int v = hash[i] & 0xFF;
            hexChars[i * 2] = HEX_ARRAY[v >>> 4];
            hexChars[i * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars);
    }

    private static class NdefRecordParser {
        public static String parseText(byte[] payload) {
            if (payload.length == 0) return "";
            try {
                byte statusByte = payload[0];
                String textEncoding = ((statusByte & 0x80) == 0) ? "UTF-8" : "UTF-16";
                int languageCodeLength = statusByte & 0x3F;

                return new String(payload, languageCodeLength + 1, payload.length - languageCodeLength - 1, textEncoding);
            } catch (UnsupportedEncodingException e) {
                return "";
            }
        }
    }
}