package com.gbz.spycamera.networking

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.DiscoveredPeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Primary wireless transport using Android Wi-Fi Direct (WifiP2pManager).
 * No router or internet connection required.
 */
class WifiDirectManager(private val context: Context) {
    private val manager: WifiP2pManager? =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val channel: WifiP2pManager.Channel? =
        manager?.initialize(context, context.mainLooper, null)

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _groupOwnerIp = MutableStateFlow<String?>(null)
    val groupOwnerIp: StateFlow<String?> = _groupOwnerIp.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready for Wi-Fi Direct discovery")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private var registered = false

    val isSupported: Boolean
        get() = manager != null && channel != null

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    manager?.requestPeers(channel) { list ->
                        _peers.value = list.deviceList.map { device ->
                            DiscoveredPeer(
                                id = device.deviceAddress,
                                name = device.deviceName.ifBlank { "Android Device" },
                                hostAddress = device.deviceAddress,
                                transport = ConnectionMethod.WIFI_DIRECT,
                                detail = "Wi-Fi Direct peer"
                            )
                        }
                    }
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    manager?.requestConnectionInfo(channel) { info: WifiP2pInfo ->
                        if (info.groupFormed) {
                            _groupOwnerIp.value = info.groupOwnerAddress?.hostAddress
                            _statusMessage.value = "Wi-Fi Direct group ready"
                        }
                    }
                }
            }
        }
    }

    fun register() {
        if (!isSupported || registered) return
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, filter)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        if (!isSupported) {
            _statusMessage.value = "Wi-Fi Direct unavailable on this device. Use Local Wi-Fi / Hotspot."
            return
        }
        manager?.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _statusMessage.value = "Scanning nearby Wi-Fi Direct cameras..."
            }

            override fun onFailure(reason: Int) {
                _statusMessage.value = "Wi-Fi Direct scan failed (code $reason). Try Local Wi-Fi / Hotspot."
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(deviceAddress: String, onError: (String) -> Unit) {
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
        }
        manager?.connect(channel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _statusMessage.value = "Pairing request sent over Wi-Fi Direct"
            }

            override fun onFailure(reason: Int) {
                onError("Wi-Fi Direct connection failed (code $reason)")
            }
        })
    }

    fun removeGroup() {
        manager?.removeGroup(channel, null)
        _groupOwnerIp.value = null
    }
}
