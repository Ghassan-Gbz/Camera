package com.gbz.spycamera.ui.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbz.spycamera.ui.components.GbzCard

@Composable
fun PrivacyScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Privacy & Security", style = MaterialTheme.typography.headlineMedium)
        GbzCard {
            Text("Explicit Owner Approval", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "No viewer can access your camera without matching the temporary 6-digit pairing code, " +
                    "256-bit session token, and receiving explicit approval on the camera phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GbzCard {
            Text("Encrypted Local Streaming", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "All video frames and remote camera commands are encrypted with AES-256-GCM over your " +
                    "local Wi-Fi Direct or LAN socket. Nothing is routed through external servers or cloud APIs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GbzCard {
            Text("No Stealth Mode or Hidden Recording", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "A persistent high-priority Android foreground notification with an immediate Stop button " +
                    "remains visible whenever the camera is streaming. Video is never saved silently.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AboutScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("About GBZ Spy Camera", style = MaterialTheme.typography.headlineMedium)
        GbzCard {
            Text("Developed by Ghassan Bin Zia", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Package: com.gbz.spycamera · Version 1.0.0\n" +
                    "Built with Kotlin, Jetpack Compose, Material 3, CameraX, MediaCodec H.264, " +
                    "Wi-Fi Direct, mDNS, and optional BLE pairing assistance.\n\n" +
                    "100% Free — No paid APIs, subscriptions, or mandatory cloud services.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
