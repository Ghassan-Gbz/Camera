# GBZ Spy Camera

**Developer & Creator:** Ghassan Bin Zia  
**Package Name:** `com.gbz.spycamera`  
**Stack:** Kotlin 2.0 · Jetpack Compose · Material 3 · CameraX · MediaCodec (H.264) · Wi-Fi Direct · mDNS · BLE Assist  
**Cost & Cloud:** 100% Free — No paid APIs, no subscriptions, no Firebase, no cloud servers.

## Overview

GBZ Spy Camera turns two Android smartphones into a transparent, encrypted, local-network remote camera and live viewer system.

- **Mode A — Camera Device:** Activates only after explicit user approval, shows an unmistakable foreground active-camera indicator and persistent notification with an instant **Stop Streaming** action, supports front/rear camera switching, torch/flash, zoom, tap-to-focus, exposure compensation, and configurable H.264 streaming profiles.
- **Mode B — Viewer Device:** Discovers approved camera devices over Wi-Fi Direct, Local Wi-Fi / Hotspot (mDNS `_gbzspy._tcp.`), or BLE pairing assistance, authenticates via 6-digit pairing code or QR code, displays live hardware-decoded H.264 video with FPS, resolution, and latency RTT readouts, supports remote camera switching when permitted, fullscreen/landscape viewing, and immediate disconnect.

## Connection Priority

1. **Wi-Fi Direct (`WifiP2pManager`)** — Direct peer-to-peer link with no router or internet required.
2. **Local Wi-Fi / Mobile Hotspot (`NsdManager` mDNS)** — Fast local LAN streaming when both phones share a router or hotspot.
3. **Bluetooth Low Energy (`BluetoothLeAdvertiser` / `BluetoothLeScanner`)** — Low-power discovery and pairing metadata assistance only (never used for high-resolution video).

## Streaming Profiles

| Profile | Resolution | Target FPS | Target Bitrate |
| --- | --- | --- | --- |
| Low | 640×480 | 24 fps | 900 kbps |
| Standard | 1280×720 | 30 fps | 2.4 Mbps |
| High | 1920×1080 | 30 fps | 4.8 Mbps |

Actual throughput adapts dynamically to device encoder capability, thermal/battery-saving settings, and measured RTT latency.

## Build & Install

See [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md) for mobile-friendly GitHub Actions APK builds and local Gradle commands.

## Privacy & Ethical Use

See [PRIVACY.md](PRIVACY.md). GBZ Spy Camera strictly forbids covert surveillance, unauthorized camera access, permission bypasses, or hidden recording.

Developed by **Ghassan Bin Zia**.
