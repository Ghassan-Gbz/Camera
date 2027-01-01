package com.gbz.spycamera

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.gbz.spycamera.bluetooth.BleAssistManager
import com.gbz.spycamera.data.PreferencesRepository
import com.gbz.spycamera.domain.AppSettings
import com.gbz.spycamera.domain.ConnectionLogEntry
import com.gbz.spycamera.domain.ConnectionState
import com.gbz.spycamera.domain.ControlCommand
import com.gbz.spycamera.domain.DEFAULT_STREAM_PORT
import com.gbz.spycamera.domain.PairedDevice
import com.gbz.spycamera.domain.PairingPayload
import com.gbz.spycamera.domain.StreamMetrics
import com.gbz.spycamera.networking.LocalDiscoveryManager
import com.gbz.spycamera.networking.StreamClient
import com.gbz.spycamera.networking.StreamServer
import com.gbz.spycamera.networking.WifiDirectManager
import com.gbz.spycamera.security.SessionCrypto
import com.gbz.spycamera.services.CameraStreamService
import com.gbz.spycamera.streaming.VideoDecoder
import com.gbz.spycamera.ui.components.ViewerApprovalDialog
import com.gbz.spycamera.ui.navigation.AppNavHost
import com.gbz.spycamera.ui.theme.GbzSpyCameraTheme
import com.gbz.spycamera.utils.DeviceCapabilityChecker
import com.gbz.spycamera.utils.Haptics
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var prefs: PreferencesRepository
    private lateinit var wifiDirect: WifiDirectManager
    private lateinit var localDiscovery: LocalDiscoveryManager
    private lateinit var bleAssist: BleAssistManager
    private lateinit var streamServer: StreamServer
    private lateinit var streamClient: StreamClient

    private var videoDecoder: VideoDecoder? = null
    private var lastConfig: ByteArray? = null

    private val connectionState = MutableStateFlow(ConnectionState.IDLE)
    private val streamMetrics = MutableStateFlow(StreamMetrics())
    private val connectedViewerName = MutableStateFlow<String?>(null)
    private val isStreaming = MutableStateFlow(false)
    private val remoteSwitchCounter = MutableStateFlow(0)

    private var pendingApproval: Pair<String, String>? = null
    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions applied cleanly on next action */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefs = PreferencesRepository(this)
        wifiDirect = WifiDirectManager(this)
        localDiscovery = LocalDiscoveryManager(this)
        bleAssist = BleAssistManager(this)
        val capabilities = DeviceCapabilityChecker.inspect(this)

        val sessionCode = SessionCrypto.generatePairingCode()
        val sessionToken = SessionCrypto.generateSessionToken()
        val localPayload = PairingPayload(
            host = "192.168.49.1",
            port = DEFAULT_STREAM_PORT,
            code = sessionCode,
            token = sessionToken,
            name = Build.MODEL ?: "GBZ Android Camera"
        )

        var approvalStateCallback: ((Pair<String, String>?) -> Unit)? = null

        streamServer = StreamServer(
            scope = lifecycleScope,
            onViewerApprovalNeeded = { remoteIp, viewerName ->
                val deferred = CompletableDeferred<Boolean>()
                approvalDeferred = deferred
                pendingApproval = viewerName to remoteIp
                runOnUiThread { approvalStateCallback?.invoke(pendingApproval) }
                deferred.await()
            },
            onViewerConnected = { name, ip ->
                connectedViewerName.value = "$name ($ip)"
                connectionState.value = ConnectionState.CONNECTED
                lifecycleScope.launch {
                    prefs.appendHistory(
                        ConnectionLogEntry(
                            id = UUID.randomUUID().toString(),
                            deviceName = name,
                            mode = "Camera",
                            transport = localPayload.transport,
                            status = "Connected"
                        )
                    )
                }
            },
            onViewerDisconnected = {
                connectedViewerName.value = null
                if (!isStreaming.value) connectionState.value = ConnectionState.IDLE
            },
            onControlCommand = { cmd ->
                if (cmd.type == "SWITCH_CAMERA") {
                    remoteSwitchCounter.value += 1
                }
            }
        )

        streamClient = StreamClient(
            scope = lifecycleScope,
            onConnected = {
                connectionState.value = ConnectionState.CONNECTED
            },
            onVideoConfig = { cfg ->
                lastConfig = cfg
                videoDecoder?.start(cfg)
            },
            onVideoFrame = { frame ->
                videoDecoder?.decodeFrame(frame)
            },
            onMetrics = { metrics ->
                streamMetrics.value = metrics
            },
            onError = {
                connectionState.value = ConnectionState.ERROR
            },
            onDisconnected = {
                connectionState.value = ConnectionState.IDLE
                streamMetrics.value = StreamMetrics()
            }
        )

        CameraStreamService.onStopRequested = {
            streamServer.stop()
            localDiscovery.unregisterService()
            bleAssist.stopAdvertising()
            isStreaming.value = false
            connectionState.value = ConnectionState.IDLE
        }

        requestRuntimePermissions()
        wifiDirect.register()

        setContent {
            val settings by prefs.settingsFlow.collectAsState(initial = AppSettings())
            val pairedDevices by prefs.pairedDevicesFlow.collectAsState(initial = emptyList())
            val connState by connectionState.collectAsState()
            val metrics by streamMetrics.collectAsState()
            val viewerName by connectedViewerName.collectAsState()
            val streaming by isStreaming.collectAsState()
            val switchCount by remoteSwitchCounter.collectAsState()
            val p2pPeers by wifiDirect.peers.collectAsState()
            val mdnsPeers by localDiscovery.peers.collectAsState()
            val blePeers by bleAssist.peers.collectAsState()
            var incomingRequest by remember { mutableStateOf<Pair<String, String>?>(null) }
            approvalStateCallback = { incomingRequest = it }

            val navController = rememberNavController()

            GbzSpyCameraTheme(darkTheme = settings.darkTheme) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    incomingRequest?.let { (name, ip) ->
                        ViewerApprovalDialog(
                            deviceName = name,
                            remoteIp = ip,
                            onAllow = {
                                Haptics.pulse(this, settings.vibrationEnabled)
                                incomingRequest = null
                                approvalDeferred?.complete(true)
                            },
                            onDeny = {
                                incomingRequest = null
                                approvalDeferred?.complete(false)
                            }
                        )
                    }

                    AppNavHost(
                        navController = navController,
                        settings = settings,
                        capabilities = capabilities,
                        connectionState = connState,
                        metrics = metrics,
                        localPayload = localPayload,
                        discoveredPeers = p2pPeers + mdnsPeers + blePeers,
                        pairedDevices = pairedDevices,
                        connectedViewerName = viewerName,
                        isStreaming = streaming,
                        remoteSwitchCounter = switchCount,
                        onVideoConfig = { cfg -> streamServer.sendVideoConfig(cfg) },
                        onEncodedFrame = { frame -> streamServer.sendVideoFrame(frame) },
                        onUpdateSettings = { updated ->
                            lifecycleScope.launch { prefs.updateSettings(updated) }
                        },
                        onClearHistory = {
                            lifecycleScope.launch { prefs.clearHistory() }
                        },
                        onStartDiscovery = {
                            connectionState.value = ConnectionState.DISCOVERING
                            wifiDirect.discoverPeers()
                            localDiscovery.startDiscovery()
                            bleAssist.startScan()
                        },
                        onStartStreaming = { _, _, encoder ->
                            isStreaming.value = true
                            connectionState.value = ConnectionState.AWAITING_APPROVAL
                            encoder.start()
                            streamServer.start(sessionCode, sessionToken)
                            localDiscovery.registerCameraService("GBZ-${Build.MODEL}")
                            bleAssist.startAdvertising(sessionCode)
                        },
                        onStopStreaming = {
                            isStreaming.value = false
                            streamServer.stop()
                            localDiscovery.unregisterService()
                            bleAssist.stopAdvertising()
                            connectionState.value = ConnectionState.IDLE
                        },
                        onManualConnect = { host, code, token ->
                            connectionState.value = ConnectionState.PAIRING
                            streamClient.connect(
                                host = host,
                                port = DEFAULT_STREAM_PORT,
                                pairingCode = code,
                                sessionToken = token,
                                viewerName = Build.MODEL ?: "GBZ Viewer",
                                width = settings.defaultProfile.width,
                                height = settings.defaultProfile.height
                            )
                            lifecycleScope.launch {
                                prefs.upsertPairedDevice(
                                    PairedDevice(
                                        id = host,
                                        name = "GBZ Camera ($host)",
                                        hostAddress = host,
                                        transport = settings.preferredMethod,
                                        tokenFingerprint = SessionCrypto.tokenFingerprint(token)
                                    )
                                )
                            }
                        },
                        onConnectPaired = { device ->
                            connectionState.value = ConnectionState.PAIRING
                            streamClient.connect(
                                host = device.hostAddress,
                                port = device.port,
                                pairingCode = sessionCode,
                                sessionToken = sessionToken,
                                viewerName = Build.MODEL ?: "GBZ Viewer",
                                width = settings.defaultProfile.width,
                                height = settings.defaultProfile.height
                            )
                        },
                        onRemovePaired = { id ->
                            lifecycleScope.launch { prefs.removePairedDevice(id) }
                        },
                        onSurfaceReady = { surface ->
                            videoDecoder?.release()
                            videoDecoder = VideoDecoder(
                                surface = surface,
                                width = settings.defaultProfile.width,
                                height = settings.defaultProfile.height
                            ).also { decoder ->
                                lastConfig?.let { decoder.start(it) }
                            }
                        },
                        onSurfaceDestroyed = {
                            videoDecoder?.release()
                            videoDecoder = null
                        },
                        onSwitchRemoteCamera = {
                            streamClient.sendControlCommand(ControlCommand(type = "SWITCH_CAMERA"))
                        },
                        onDisconnectViewer = {
                            streamClient.disconnect()
                            videoDecoder?.release()
                            videoDecoder = null
                        }
                    )
                }
            }
        }
    }

    private fun requestRuntimePermissions() {
        val perms = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    override fun onDestroy() {
        super.onDestroy()
        wifiDirect.unregister()
        localDiscovery.stopDiscovery()
        localDiscovery.unregisterService()
        bleAssist.stopScan()
        bleAssist.stopAdvertising()
        streamServer.stop()
        streamClient.disconnect()
        videoDecoder?.release()
    }
}
