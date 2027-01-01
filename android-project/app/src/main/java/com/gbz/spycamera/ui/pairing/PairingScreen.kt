package com.gbz.spycamera.ui.pairing

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbz.spycamera.domain.DiscoveredPeer
import com.gbz.spycamera.domain.PairedDevice
import com.gbz.spycamera.domain.PairingPayload
import com.gbz.spycamera.security.SessionCrypto
import com.gbz.spycamera.ui.components.GbzCard
import com.gbz.spycamera.utils.QrCodeGenerator

@Composable
fun PairingScreen(
    localPayload: PairingPayload,
    discoveredPeers: List<DiscoveredPeer>,
    pairedDevices: List<PairedDevice>,
    onStartDiscovery: () -> Unit,
    onManualConnect: (host: String, code: String, token: String) -> Unit,
    onRemovePaired: (String) -> Unit
) {
    var hostInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf(localPayload.token) }
    val qrBitmap = remember(localPayload) {
        QrCodeGenerator.generate(SessionCrypto.encodePairingUri(localPayload), 420)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Device Pairing", style = MaterialTheme.typography.headlineMedium)

        GbzCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("This Device QR Pairing Card", style = MaterialTheme.typography.titleMedium)
                qrBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "GBZ Spy Camera QR pairing code",
                        modifier = Modifier.size(200.dp)
                    )
                }
                Text(
                    "6-Digit Code: ${localPayload.code}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Share this code only with a trusted viewer phone on your local Wi-Fi or Wi-Fi Direct link.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        GbzCard {
            Text("Connect by IP & Pairing Code", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = hostInput,
                onValueChange = { hostInput = it },
                label = { Text("Camera Local IP (e.g. 192.168.49.1)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.filter(Char::isDigit).take(6) },
                label = { Text("6-Digit Pairing Code") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Session Token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onManualConnect(hostInput.trim(), codeInput.trim(), tokenInput.trim()) },
                enabled = hostInput.isNotBlank() && codeInput.length == 6,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Connect to Camera")
            }
        }

        GbzCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Nearby Cameras", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onStartDiscovery) {
                    Text("Scan")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (discoveredPeers.isEmpty()) {
                Text(
                    "Tap Scan to search Wi-Fi Direct, Local Wi-Fi (mDNS), and BLE advertisements.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                discoveredPeers.forEach { peer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.name, fontWeight = FontWeight.Medium)
                            Text(
                                "${peer.transport.label} · ${peer.detail}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { hostInput = peer.hostAddress }) {
                            Text("Select")
                        }
                    }
                }
            }
        }

        if (pairedDevices.isNotEmpty()) {
            GbzCard {
                Text("Saved Devices", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                pairedDevices.forEach { device ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, fontWeight = FontWeight.Medium)
                            Text(
                                "${device.hostAddress} · Key ${device.tokenFingerprint}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onRemovePaired(device.id) }) {
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}
