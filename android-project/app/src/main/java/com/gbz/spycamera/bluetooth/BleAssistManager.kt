package com.gbz.spycamera.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.gbz.spycamera.domain.BLE_SERVICE_UUID
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.DiscoveredPeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Optional Bluetooth Low Energy discovery and pairing-assistance manager.
 * Strictly NOT used for video streaming transport.
 */
class BleAssistManager(context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter = bluetoothManager?.adapter
    private val serviceUuid = ParcelUuid(UUID.fromString(BLE_SERVICE_UUID))

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    val isSupported: Boolean
        get() = adapter != null && adapter.isEnabled

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: "GBZ Camera (BLE)"
            val peer = DiscoveredPeer(
                id = device.address,
                name = name,
                hostAddress = device.address,
                transport = ConnectionMethod.BLE_ASSIST,
                detail = "RSSI ${result.rssi} dBm · Pairing assist"
            )
            _peers.value = _peers.value.filterNot { it.id == peer.id } + peer
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {}

    @SuppressLint("MissingPermission")
    fun startAdvertising(pairingHint: String) {
        if (!isSupported) return
        val advertiser = adapter?.bluetoothLeAdvertiser ?: return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_POWER)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(serviceUuid)
            .addServiceData(serviceUuid, pairingHint.take(6).toByteArray(Charsets.UTF_8))
            .build()
        runCatching { advertiser.startAdvertising(settings, data, advertiseCallback) }
    }

    @SuppressLint("MissingPermission")
    fun stopAdvertising() {
        runCatching { adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback) }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!isSupported) return
        val scanner = adapter?.bluetoothLeScanner ?: return
        val filter = ScanFilter.Builder().setServiceUuid(serviceUuid).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        _peers.value = emptyList()
        runCatching { scanner.startScan(listOf(filter), settings, scanCallback) }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }
}
