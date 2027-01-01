package com.gbz.spycamera.utils

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.media.MediaFormat

data class DeviceCapabilities(
    val hasCamera: Boolean,
    val hasFrontCamera: Boolean,
    val hasFlash: Boolean,
    val hasWifiDirect: Boolean,
    val hasBle: Boolean,
    val hasH264Encoder: Boolean,
    val hasH264Decoder: Boolean
)

object DeviceCapabilityChecker {
    fun inspect(context: Context): DeviceCapabilities {
        val pm = context.packageManager
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        val hasEnc = codecs.any { it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } }
        val hasDec = codecs.any { !it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } }
        val btAdapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

        return DeviceCapabilities(
            hasCamera = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY),
            hasFrontCamera = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT),
            hasFlash = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH),
            hasWifiDirect = pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT),
            hasBle = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) && btAdapter != null,
            hasH264Encoder = hasEnc,
            hasH264Decoder = hasDec
        )
    }
}
