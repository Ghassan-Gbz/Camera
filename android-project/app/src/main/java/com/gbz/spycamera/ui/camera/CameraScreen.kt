package com.gbz.spycamera.ui.camera

import android.content.Intent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gbz.spycamera.camera.CameraXManager
import com.gbz.spycamera.domain.AppSettings
import com.gbz.spycamera.domain.VideoProfile
import com.gbz.spycamera.services.CameraStreamService
import com.gbz.spycamera.streaming.VideoEncoder
import com.gbz.spycamera.ui.components.CameraConsentDialog
import com.gbz.spycamera.ui.components.GbzCard

@Composable
fun CameraScreen(
    settings: AppSettings,
    pairingCode: String,
    connectedViewerName: String?,
    isStreaming: Boolean,
    remoteSwitchCounter: Int,
    onVideoConfig: (ByteArray) -> Unit,
    onEncodedFrame: (ByteArray) -> Unit,
    onStartStreaming: (profile: VideoProfile, fps: Int, encoder: VideoEncoder) -> Unit,
    onStopStreaming: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraXManager(context) }
    val controls by cameraManager.controls.collectAsState()

    var selectedProfile by remember { mutableStateOf(settings.defaultProfile) }
    var selectedFps by remember { mutableIntStateOf(settings.defaultFps) }
    var selectedLens by remember { mutableStateOf(settings.defaultLens) }
    var showConsent by remember { mutableStateOf(false) }
    var encoderRef by remember { mutableStateOf<VideoEncoder?>(null) }
    var previewRef by remember { mutableStateOf<PreviewView?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(remoteSwitchCounter) {
        if (remoteSwitchCounter > 0 && settings.allowRemoteCameraSwitch) {
            val next = if (selectedLens == com.gbz.spycamera.domain.CameraLens.REAR) {
                com.gbz.spycamera.domain.CameraLens.FRONT
            } else {
                com.gbz.spycamera.domain.CameraLens.REAR
            }
            selectedLens = next
            previewRef?.let { pv ->
                cameraManager.bindCamera(
                    lifecycleOwner = lifecycleOwner,
                    previewView = pv,
                    lens = next,
                    profile = selectedProfile,
                    onFrame = { proxy ->
                        if (isStreaming) encoderRef?.encodeFrame(proxy)
                        proxy.close()
                    },
                    onError = { errorMsg = it }
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            encoderRef?.stop()
            cameraManager.release()
        }
    }

    if (showConsent) {
        CameraConsentDialog(
            onApprove = {
                showConsent = false
                val effectiveBitrate = if (settings.lowBandwidthMode || settings.batterySavingMode) {
                    (selectedProfile.bitrateBps * 0.65f).toInt()
                } else {
                    selectedProfile.bitrateBps
                }
                val encoder = VideoEncoder(
                    width = selectedProfile.width,
                    height = selectedProfile.height,
                    fps = selectedFps,
                    bitrateBps = effectiveBitrate,
                    onConfig = onVideoConfig,
                    onEncodedFrame = { data, _, _ -> onEncodedFrame(data) }
                )
                encoderRef = encoder
                val intent = Intent(context, CameraStreamService::class.java).apply {
                    action = CameraStreamService.ACTION_START
                    putExtra(CameraStreamService.EXTRA_PROFILE_LABEL, "${selectedProfile.width}×${selectedProfile.height} · ${selectedFps} fps")
                }
                ContextCompat.startForegroundService(context, intent)
                onStartStreaming(selectedProfile, selectedFps, encoder)
            },
            onDismiss = { showConsent = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Camera Device", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (isStreaming) "CAMERA ACTIVE · Sharing Live" else "Standby · Not sharing",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isStreaming) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row {
                if (controls.hasFlash) {
                    IconButton(onClick = { cameraManager.setTorch(!controls.torchEnabled) }) {
                        Icon(
                            if (controls.torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                            contentDescription = "Toggle flash"
                        )
                    }
                }
                IconButton(onClick = {
                    val next = if (selectedLens == com.gbz.spycamera.domain.CameraLens.REAR) {
                        com.gbz.spycamera.domain.CameraLens.FRONT
                    } else {
                        com.gbz.spycamera.domain.CameraLens.REAR
                    }
                    selectedLens = next
                    previewRef?.let { pv ->
                        cameraManager.bindCamera(
                            lifecycleOwner = lifecycleOwner,
                            previewView = pv,
                            lens = next,
                            profile = selectedProfile,
                            onFrame = { proxy ->
                                if (isStreaming) encoderRef?.encodeFrame(proxy)
                                proxy.close()
                            },
                            onError = { errorMsg = it }
                        )
                    }
                }) {
                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera")
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            previewRef?.let { cameraManager.focusAt(it, offset.x, offset.y) }
                        }
                    },
                factory = { ctx ->
                    PreviewView(ctx).also { pv ->
                        previewRef = pv
                        cameraManager.bindCamera(
                            lifecycleOwner = lifecycleOwner,
                            previewView = pv,
                            lens = selectedLens,
                            profile = selectedProfile,
                            onFrame = { proxy ->
                                if (isStreaming) encoderRef?.encodeFrame(proxy)
                                proxy.close()
                            },
                            onError = { errorMsg = it }
                        )
                    }
                }
            )
            if (isStreaming) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(Color(0xCCDC2626), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "LIVE CAMERA ACTIVE",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        errorMsg?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        GbzCard {
            Text(
                "Pairing Code: $pairingCode",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                connectedViewerName?.let { "Connected viewer: $it" } ?: "No viewer connected",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        GbzCard {
            Text("Quality & Frame Rate", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = selectedProfile == profile,
                        onClick = { selectedProfile = profile },
                        label = { Text("${profile.label} ${profile.height}p") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 30).forEach { fps ->
                    FilterChip(
                        selected = selectedFps == fps,
                        onClick = { selectedFps = fps },
                        label = { Text("$fps fps") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Zoom: ${"%.1f".format(controls.zoomRatio)}x", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = controls.zoomRatio,
                onValueChange = { cameraManager.setZoom(it) },
                valueRange = 1f..controls.maxZoomRatio
            )
            if (controls.maxExposure > controls.minExposure) {
                Text("Exposure: ${controls.exposureIndex}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = controls.exposureIndex.toFloat(),
                    onValueChange = { cameraManager.setExposure(it.toInt()) },
                    valueRange = controls.minExposure.toFloat()..controls.maxExposure.toFloat()
                )
            }
        }

        Button(
            onClick = {
                if (isStreaming) {
                    encoderRef?.stop()
                    encoderRef = null
                    val stopIntent = Intent(context, CameraStreamService::class.java).apply {
                        action = CameraStreamService.ACTION_STOP
                    }
                    context.startService(stopIntent)
                    onStopStreaming()
                } else {
                    showConsent = true
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isStreaming) Color(0xFFDC2626) else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(if (isStreaming) "Stop Streaming Immediately" else "Start Streaming")
        }
    }
}
