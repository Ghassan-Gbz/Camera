package com.gbz.spycamera.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gbz.spycamera.domain.AppSettings
import com.gbz.spycamera.domain.CameraLens
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.VideoProfile
import com.gbz.spycamera.ui.components.GbzCard
import com.gbz.spycamera.utils.DeviceCapabilities

@Composable
fun SettingsScreen(
    settings: AppSettings,
    capabilities: DeviceCapabilities,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        GbzCard {
            Text("Default Camera", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CameraLens.entries.forEach { lens ->
                    FilterChip(
                        selected = settings.defaultLens == lens,
                        onClick = { onUpdateSettings(settings.copy(defaultLens = lens)) },
                        label = { Text(lens.name.lowercase().replaceFirstChar(Char::uppercase)) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Default Video Quality", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = settings.defaultProfile == profile,
                        onClick = { onUpdateSettings(settings.copy(defaultProfile = profile)) },
                        label = { Text(profile.label) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Default Frame Rate", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 30).forEach { fps ->
                    FilterChip(
                        selected = settings.defaultFps == fps,
                        onClick = { onUpdateSettings(settings.copy(defaultFps = fps)) },
                        label = { Text("$fps fps") }
                    )
                }
            }
        }

        GbzCard {
            Text("Preferred Connection Method", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ConnectionMethod.entries.forEach { method ->
                    FilterChip(
                        selected = settings.preferredMethod == method,
                        onClick = { onUpdateSettings(settings.copy(preferredMethod = method)) },
                        label = { Text(method.label) }
                    )
                }
            }
        }

        GbzCard {
            SettingToggle("Automatic reconnection", settings.autoReconnect) {
                onUpdateSettings(settings.copy(autoReconnect = it))
            }
            SettingToggle("Battery-saving mode", settings.batterySavingMode) {
                onUpdateSettings(settings.copy(batterySavingMode = it))
            }
            SettingToggle("Low-bandwidth adaptive mode", settings.lowBandwidthMode) {
                onUpdateSettings(settings.copy(lowBandwidthMode = it))
            }
            SettingToggle("Allow remote camera switch", settings.allowRemoteCameraSwitch) {
                onUpdateSettings(settings.copy(allowRemoteCameraSwitch = it))
            }
            SettingToggle("Vibration feedback", settings.vibrationEnabled) {
                onUpdateSettings(settings.copy(vibrationEnabled = it))
            }
            SettingToggle("Dark theme", settings.darkTheme) {
                onUpdateSettings(settings.copy(darkTheme = it))
            }
        }

        GbzCard {
            Text("Device Compatibility", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            CapabilityRow("Camera hardware", capabilities.hasCamera)
            CapabilityRow("Front camera", capabilities.hasFrontCamera)
            CapabilityRow("Flash / Torch", capabilities.hasFlash)
            CapabilityRow("Wi-Fi Direct", capabilities.hasWifiDirect)
            CapabilityRow("Bluetooth LE", capabilities.hasBle)
            CapabilityRow("H.264 Hardware Encoder", capabilities.hasH264Encoder)
            CapabilityRow("H.264 Hardware Decoder", capabilities.hasH264Decoder)
        }

        OutlinedButton(onClick = onClearHistory, modifier = Modifier.fillMaxWidth()) {
            Text("Clear Connection History")
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun CapabilityRow(label: String, supported: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            if (supported) "Supported" else "Unavailable",
            style = MaterialTheme.typography.labelMedium,
            color = if (supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
