package com.gbz.spycamera.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gbz.spycamera.domain.AppSettings
import com.gbz.spycamera.domain.ConnectionState
import com.gbz.spycamera.domain.DiscoveredPeer
import com.gbz.spycamera.domain.PairedDevice
import com.gbz.spycamera.domain.PairingPayload
import com.gbz.spycamera.domain.StreamMetrics
import com.gbz.spycamera.domain.VideoProfile
import com.gbz.spycamera.streaming.VideoEncoder
import com.gbz.spycamera.ui.camera.CameraScreen
import com.gbz.spycamera.ui.dashboard.DashboardScreen
import com.gbz.spycamera.ui.info.AboutScreen
import com.gbz.spycamera.ui.info.PrivacyScreen
import com.gbz.spycamera.ui.pairing.PairingScreen
import com.gbz.spycamera.ui.settings.SettingsScreen
import com.gbz.spycamera.ui.viewer.ViewerScreen
import com.gbz.spycamera.utils.DeviceCapabilities

object Routes {
    const val DASHBOARD = "dashboard"
    const val CAMERA = "camera"
    const val VIEWER = "viewer"
    const val PAIRING = "pairing"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    settings: AppSettings,
    capabilities: DeviceCapabilities,
    connectionState: ConnectionState,
    metrics: StreamMetrics,
    localPayload: PairingPayload,
    discoveredPeers: List<DiscoveredPeer>,
    pairedDevices: List<PairedDevice>,
    connectedViewerName: String?,
    isStreaming: Boolean,
    remoteSwitchCounter: Int,
    onVideoConfig: (ByteArray) -> Unit,
    onEncodedFrame: (ByteArray) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearHistory: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStartStreaming: (VideoProfile, Int, VideoEncoder) -> Unit,
    onStopStreaming: () -> Unit,
    onManualConnect: (String, String, String) -> Unit,
    onConnectPaired: (PairedDevice) -> Unit,
    onRemovePaired: (String) -> Unit,
    onSurfaceReady: (android.view.Surface) -> Unit,
    onSurfaceDestroyed: () -> Unit,
    onSwitchRemoteCamera: () -> Unit,
    onDisconnectViewer: () -> Unit
) {
    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                connectionState = connectionState,
                preferredMethod = settings.preferredMethod,
                pairedDevices = pairedDevices,
                onOpenCamera = { navController.navigate(Routes.CAMERA) },
                onOpenViewer = { navController.navigate(Routes.VIEWER) },
                onOpenPairing = { navController.navigate(Routes.PAIRING) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onConnectPaired = {
                    onConnectPaired(it)
                    navController.navigate(Routes.VIEWER)
                }
            )
        }
        composable(Routes.CAMERA) {
            CameraScreen(
                settings = settings,
                pairingCode = localPayload.code,
                connectedViewerName = connectedViewerName,
                isStreaming = isStreaming,
                remoteSwitchCounter = remoteSwitchCounter,
                onVideoConfig = onVideoConfig,
                onEncodedFrame = onEncodedFrame,
                onStartStreaming = onStartStreaming,
                onStopStreaming = onStopStreaming,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.VIEWER) {
            ViewerScreen(
                connectionState = connectionState,
                metrics = metrics,
                allowRemoteCameraSwitch = settings.allowRemoteCameraSwitch,
                onSurfaceReady = onSurfaceReady,
                onSurfaceDestroyed = onSurfaceDestroyed,
                onSwitchRemoteCamera = onSwitchRemoteCamera,
                onDisconnect = {
                    onDisconnectViewer()
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.PAIRING) {
            PairingScreen(
                localPayload = localPayload,
                discoveredPeers = discoveredPeers,
                pairedDevices = pairedDevices,
                onStartDiscovery = onStartDiscovery,
                onManualConnect = { host, code, token ->
                    onManualConnect(host, code, token)
                    navController.navigate(Routes.VIEWER)
                },
                onRemovePaired = onRemovePaired
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                capabilities = capabilities,
                onUpdateSettings = onUpdateSettings,
                onClearHistory = onClearHistory
            )
        }
        composable(Routes.PRIVACY) { PrivacyScreen() }
        composable(Routes.ABOUT) { AboutScreen() }
    }
}
