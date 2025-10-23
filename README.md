# nfc-reader

This plugin used to support newest nfc in android

## Install

```bash
npm install nfc-reader
npx cap sync
```

## API

<docgen-index>

* [`startScan()`](#startscan)
* [`stopScan()`](#stopscan)
* [`addListener('tagDiscovered', ...)`](#addlistenertagdiscovered-)
* [`removeAllListeners()`](#removealllisteners)
* [Interfaces](#interfaces)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

### startScan()

```typescript
startScan() => Promise<{ message: string; }>
```

Memulai sesi pemindaian NFC.

**Returns:** <code>Promise&lt;{ message: string; }&gt;</code>

--------------------


### stopScan()

```typescript
stopScan() => Promise<void>
```

Menghentikan sesi pemindaian NFC.

--------------------


### addListener('tagDiscovered', ...)

```typescript
addListener(eventName: 'tagDiscovered', listenerFunc: (tag: NfcTag) => void) => Promise<PluginListenerHandle>
```

Listener yang dipicu ketika tag NFC ditemukan.

| Param              | Type                                                        |
| ------------------ | ----------------------------------------------------------- |
| **`eventName`**    | <code>'tagDiscovered'</code>                                |
| **`listenerFunc`** | <code>(tag: <a href="#nfctag">NfcTag</a>) =&gt; void</code> |

**Returns:** <code>Promise&lt;<a href="#pluginlistenerhandle">PluginListenerHandle</a>&gt;</code>

--------------------


### removeAllListeners()

```typescript
removeAllListeners() => Promise<void>
```

--------------------


### Interfaces


#### PluginListenerHandle

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`remove`** | <code>() =&gt; Promise&lt;void&gt;</code> |


#### NfcTag

| Prop              | Type                      |
| ----------------- | ------------------------- |
| **`id`**          | <code>string</code>       |
| **`type`**        | <code>string</code>       |
| **`ndefMessage`** | <code>NdefRecord[]</code> |


#### NdefRecord

| Prop          | Type                  |
| ------------- | --------------------- |
| **`tnf`**     | <code>number</code>   |
| **`type`**    | <code>number[]</code> |
| **`id`**      | <code>number[]</code> |
| **`payload`** | <code>number[]</code> |
| **`text`**    | <code>string</code>   |

</docgen-api>
