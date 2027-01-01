# Privacy & Security Policy — GBZ Spy Camera

**Developer:** Ghassan Bin Zia (`com.gbz.spycamera`)

## Core Commitments

1. **Zero Unauthorized Access:** The camera never activates automatically, remotely without consent, or in the background without an unmistakable user-initiated session.
2. **Explicit Camera-Owner Approval:** Before starting a broadcast or accepting a new viewer connection, the camera owner must explicitly approve the request on-screen.
3. **Visible Foreground Indicator:** While streaming, Android's mandatory camera foreground service keeps a persistent high-priority notification visible with an instant **Stop Streaming** action button.
4. **Encrypted Local Transport:** All signaling and video frames are encrypted end-to-end across the local link using AES-256-GCM with keys derived from the per-session 6-digit pairing code and a 256-bit cryptographically random session token.
5. **No Cloud, No Tracking, No Telemetry:** The app does not use Firebase, Supabase, analytics SDKs, advertising IDs, or external relay servers. No video endpoint is ever exposed to the public internet.
6. **No Hidden Recording:** Video frames are decoded strictly in memory for live viewing. Nothing is written to disk unless a user explicitly enables a local recording feature in a future release.
7. **Local Data Control:** Paired devices, connection history, and settings are stored strictly inside Android DataStore on the device and excluded from cloud backups. Users can clear all saved history and paired devices at any time in **Settings**.

## Permissions Explained

| Permission | Reason |
| --- | --- |
| `CAMERA` | Capture live video when the user explicitly starts Camera mode. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CAMERA` | Keep active user-approved camera streaming alive with a persistent visible notification. |
| `POST_NOTIFICATIONS` | Display the active-camera notification and Stop action on Android 13+. |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `CHANGE_NETWORK_STATE` | Local peer-to-peer TCP streaming and Wi-Fi Direct group management (no external cloud servers). |
| `NEARBY_WIFI_DEVICES` / `ACCESS_FINE_LOCATION` (≤ API 32) | Required by Android OS APIs to discover nearby Wi-Fi Direct peers. Never used for GPS tracking (`neverForLocation` set on API 33+). |
| `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` | Optional BLE discovery and pairing-token assistance only. |
| `VIBRATE` | Optional haptic feedback when pairing or disconnecting. |
