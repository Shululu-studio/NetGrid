package com.shululutechhub.netgrid.ui.screens

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.models.LanDevice
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState

@Composable
fun PairingScreen(
    state: NetGridUiState,
    onEndpointChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onPairConnect: () -> Unit,
    onStartPairing: () -> Unit,
    onSyncStatus: () -> Unit,
    onScanDevices: () -> Unit,
    onUnpair: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }
    val localDeviceLabel = remember {
        prefs.getString("device_label", Build.MODEL ?: "This Phone") ?: (Build.MODEL ?: "This Phone")
    }

    var selectedMode by remember { mutableStateOf("WiFi") }
    var reverseSort by remember { mutableStateOf(false) }

    val isBluetoothEnabled = remember(selectedMode) {
        try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            manager?.adapter?.isEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    val sortedDevices = remember(state.devices, reverseSort) {
        if (reverseSort) state.devices.reversed() else state.devices
    }

    fun openBluetoothSettings() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp)
                ) {
                    DiscoveryModeToggle(
                        label = "WiFi",
                        icon = Icons.Default.Wifi,
                        selected = selectedMode == "WiFi",
                        onClick = { selectedMode = "WiFi" },
                        modifier = Modifier.weight(1f)
                    )
                    DiscoveryModeToggle(
                        label = "Bluetooth",
                        icon = Icons.Default.Bluetooth,
                        selected = selectedMode == "Bluetooth",
                        onClick = { selectedMode = "Bluetooth" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedMode == "Bluetooth") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = NgQualityExcellent.copy(alpha = 0.55f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = if (isBluetoothEnabled) "Bluetooth Enabled" else "Bluetooth Disabled",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NgTextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isBluetoothEnabled) {
                            "Open Bluetooth settings to view and pair nearby devices."
                        } else {
                            "Enable Bluetooth to scan for nearby devices."
                        },
                        fontSize = 14.sp,
                        color = NgTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = { openBluetoothSettings() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NgQualityExcellent)
                    ) {
                        Text(
                            text = if (isBluetoothEnabled) "Scan Bluetooth Devices" else "Enable Bluetooth",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Devices (${sortedDevices.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NgTextPrimary
                    )
                    IconButton(
                        onClick = { reverseSort = !reverseSort },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Sort",
                            tint = NgTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 86.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = NgSurface),
                            border = BorderStroke(1.dp, NgBorder),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (sortedDevices.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Tap Searching Network below to discover devices.",
                                        fontSize = 13.sp,
                                        color = NgTextSecondary
                                    )
                                }
                            } else {
                                Column {
                                    sortedDevices.forEachIndexed { index, device ->
                                        val friendly = resolveFriendlyDeviceName(device, localDeviceLabel)
                                        DiscoveryDeviceRow(
                                            displayName = friendly,
                                            device = device
                                        )
                                        if (index < sortedDevices.lastIndex) {
                                            HorizontalDivider(
                                                color = NgBorder.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedMode == "WiFi") {
            Surface(
                onClick = { onScanDevices() },
                shape = RoundedCornerShape(50),
                color = NgElevated,
                border = BorderStroke(1.dp, NgBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.isScanningLan) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = NgQualityExcellent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = NgQualityExcellent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (state.isScanningLan) "Searching Network..." else "Searching Network...",
                        fontSize = 14.sp,
                        color = NgTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryModeToggle(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NgBackground else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) NgQualityExcellent else NgTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NgQualityExcellent else NgTextSecondary
        )
    }
}

@Composable
private fun DiscoveryDeviceRow(displayName: String, device: LanDevice) {
    val isGateway = device.type.equals("Router", true) ||
        device.name.contains("Router", true) ||
        device.ip.endsWith(".1")
    val isMe = device.mac == "LOCAL-PHONE" || device.name.contains("This Phone", true)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                isGateway -> Icons.Default.Router
                isMe -> Icons.Default.Smartphone
                else -> Icons.Default.Devices
            },
            contentDescription = null,
            tint = if (isMe) NgQualityExcellent else NgTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = displayName,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NgTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isGateway || isMe) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NgQualityExcellent.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isGateway) "Gateway" else "Me",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgQualityExcellent
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = device.ip,
            fontSize = 13.sp,
            color = NgTextSecondary
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = NgTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
