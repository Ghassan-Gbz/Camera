package com.gbz.spycamera.ui.viewer

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gbz.spycamera.domain.ConnectionState
import com.gbz.spycamera.domain.StreamMetrics
import com.gbz.spycamera.ui.components.GbzCard
import com.gbz.spycamera.ui.components.MetricCell

@Composable
fun ViewerScreen(
    connectionState: ConnectionState,
    metrics: StreamMetrics,
    allowRemoteCameraSwitch: Boolean,
    onSurfaceReady: (android.view.Surface) -> Unit,
    onSurfaceDestroyed: () -> Unit,
    onSwitchRemoteCamera: () -> Unit,
    onDisconnect: () -> Unit
) {
    val context = LocalContext.current
    var fullscreen by remember { mutableStateOf(false) }

    DisposableEffect(fullscreen) {
        val activity = context as? Activity
        activity?.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (fullscreen) 0.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
                .clip(RoundedCornerShape(if (fullscreen) 0.dp else 20.dp))
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                onSurfaceReady(holder.surface)
                            }
                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                onSurfaceDestroyed()
                            }
                        })
                    }
                }
            )
            if (connectionState != ConnectionState.CONNECTED) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Waiting for approved camera stream...",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (!fullscreen) {
            GbzCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricCell("Quality", metrics.quality.label, Modifier.weight(1f))
                    MetricCell("FPS", "${metrics.fps} fps", Modifier.weight(1f))
                    MetricCell("Latency", "${metrics.latencyMs} ms", Modifier.weight(1f))
                    MetricCell(
                        "Resolution",
                        if (metrics.width > 0) "${metrics.width}×${metrics.height}" else "—",
                        Modifier.weight(1.2f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (allowRemoteCameraSwitch) {
                    OutlinedButton(onClick = onSwitchRemoteCamera, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Switch Lens")
                    }
                }
                OutlinedButton(onClick = { fullscreen = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Fullscreen")
                }
            }

            Button(
                onClick = onDisconnect,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Disconnect Immediately")
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = { fullscreen = false }) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Exit Fullscreen")
                }
            }
        }
    }
}
