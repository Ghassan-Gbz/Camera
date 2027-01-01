package com.gbz.spycamera.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.ConnectionState
import com.gbz.spycamera.domain.PairedDevice
import com.gbz.spycamera.ui.components.GbzCard

@Composable
fun DashboardScreen(
    connectionState: ConnectionState,
    preferredMethod: ConnectionMethod,
    pairedDevices: List<PairedDevice>,
    onOpenCamera: () -> Unit,
    onOpenViewer: () -> Unit,
    onOpenPairing: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    onConnectPaired: (PairedDevice) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GBZ Spy Camera",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Status: ${connectionState.name.lowercase().replaceFirstChar(Char::uppercase)} · ${preferredMethod.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onOpenCamera,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text("Camera Device")
                }
                OutlinedButton(
                    onClick = onOpenViewer,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text("Viewer Device")
                }
            }
        }

        item {
            GbzCard {
                Text("Wireless Priority", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                ConnectionMethod.entries.forEachIndexed { idx, method ->
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${method.label}", fontWeight = FontWeight.Medium)
                            Text(
                                method.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (method == preferredMethod) {
                            Text(
                                "Preferred",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onOpenPairing, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Link, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text("Pair Devices (QR / 6-Digit Code)")
                }
            }
        }

        item {
            Text(
                text = "Paired Devices",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (pairedDevices.isEmpty()) {
            item {
                GbzCard {
                    Text(
                        "No paired devices saved yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onOpenPairing) {
                        Text("Pair Your First Device")
                    }
                }
            }
        } else {
            items(pairedDevices, key = { it.id }) { device ->
                GbzCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${device.transport.label} · ${device.hostAddress}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onConnectPaired(device) }) {
                            Text("Connect")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Settings")
                }
                TextButton(onClick = onOpenPrivacy) {
                    Icon(Icons.Rounded.Shield, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Privacy")
                }
                TextButton(onClick = onOpenAbout) {
                    Text("About")
                }
            }
        }
    }
}
