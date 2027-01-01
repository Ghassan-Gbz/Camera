package com.gbz.spycamera.domain

import kotlinx.serialization.Serializable

enum class AppMode {
    CAMERA,
    VIEWER
}

@Serializable
enum class VideoProfile(
    val label: String,
    val width: Int,
    val height: Int,
    val defaultFps: Int,
    val bitrateBps: Int
) {
    LOW("Low", 640, 480, 24, 900_000),
    STANDARD("Standard", 1280, 720, 30, 2_400_000),
    HIGH("High", 1920, 1080, 30, 4_800_000)
}

@Serializable
enum class ConnectionMethod(val label: String, val subtitle: String) {
    WIFI_DIRECT("Wi-Fi Direct", "Direct peer-to-peer link without a router"),
    LOCAL_WIFI("Local Wi-Fi / Hotspot", "Shared router or mobile hotspot LAN"),
    BLE_ASSIST("BLE Assisted", "Low-power discovery and pairing handshake")
}

@Serializable
enum class CameraLens {
    REAR,
    FRONT
}

enum class ConnectionState {
    IDLE,
    DISCOVERING,
    PAIRING,
    AWAITING_APPROVAL,
    CONNECTED,
    RECONNECTING,
    ERROR
}

enum class ConnectionQuality(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    POOR("Poor"),
    OFFLINE("Offline")
}

@Serializable
data class PairedDevice(
    val id: String,
    val name: String,
    val hostAddress: String,
    val port: Int = DEFAULT_STREAM_PORT,
    val transport: ConnectionMethod = ConnectionMethod.WIFI_DIRECT,
    val tokenFingerprint: String,
    val lastConnectedEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class ConnectionLogEntry(
    val id: String,
    val deviceName: String,
    val mode: String,
    val transport: ConnectionMethod,
    val status: String,
    val timestampEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class AppSettings(
    val defaultLens: CameraLens = CameraLens.REAR,
    val defaultProfile: VideoProfile = VideoProfile.STANDARD,
    val defaultFps: Int = 30,
    val preferredMethod: ConnectionMethod = ConnectionMethod.WIFI_DIRECT,
    val autoReconnect: Boolean = true,
    val batterySavingMode: Boolean = false,
    val lowBandwidthMode: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val darkTheme: Boolean = true,
    val allowRemoteCameraSwitch: Boolean = true
)

data class DiscoveredPeer(
    val id: String,
    val name: String,
    val hostAddress: String,
    val port: Int = DEFAULT_STREAM_PORT,
    val transport: ConnectionMethod,
    val detail: String = ""
)

data class StreamMetrics(
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val bitrateKbps: Int = 0,
    val latencyMs: Int = 0,
    val droppedFrames: Int = 0,
    val quality: ConnectionQuality = ConnectionQuality.OFFLINE
)

data class CameraControls(
    val lens: CameraLens = CameraLens.REAR,
    val torchEnabled: Boolean = false,
    val zoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 4.0f,
    val exposureIndex: Int = 0,
    val minExposure: Int = -2,
    val maxExposure: Int = 2,
    val hasFlash: Boolean = false
)

@Serializable
data class PairingPayload(
    val host: String,
    val port: Int = DEFAULT_STREAM_PORT,
    val code: String,
    val token: String,
    val name: String,
    val transport: ConnectionMethod = ConnectionMethod.WIFI_DIRECT
)

@Serializable
data class ControlCommand(
    val type: String,
    val value: String = ""
)

const val DEFAULT_STREAM_PORT = 45880
const val MDNS_SERVICE_TYPE = "_gbzspy._tcp."
const val BLE_SERVICE_UUID = "6f14a810-4b22-4f9e-a7a1-5b8d9c045880"
