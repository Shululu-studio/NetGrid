package com.shululutechhub.netgrid.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
    var selectedMode by remember { mutableStateOf("Wi-Fi") }
    var reverseSort by remember { mutableStateOf(false) }
    var showEndpointEditor by remember { mutableStateOf(false) }

    val sortedDevices = remember(state.devices, reverseSort) {
        if (reverseSort) state.devices.reversed() else state.devices
    }

    fun openSystemSettings(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    ModeToggleItem(
                        label = "Wi-Fi",
                        icon = Icons.Default.Wifi,
                        selected = selectedMode == "Wi-Fi",
                        onClick = { selectedMode = "Wi-Fi" },
                        modifier = Modifier.weight(1f)
                    )
                    ModeToggleItem(
                        label = "Bluetooth",
                        icon = Icons.Default.Bluetooth,
                        selected = selectedMode == "Bluetooth",
                        onClick = { selectedMode = "Bluetooth" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (selectedMode == "Bluetooth") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NgSurface),
                    border = BorderStroke(1.dp, NgBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Bluetooth Pairing", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                        Text(
                            "Scan and pair nearby Bluetooth devices directly from Android Bluetooth settings.",
                            fontSize = 12.sp,
                            color = NgTextSecondary
                        )
                        Button(
                            onClick = { openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NgQualityExcellent)
                        ) {
                            Icon(Icons.Default.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Bluetooth Pair", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NgSurface),
                    border = BorderStroke(1.dp, NgBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "6-Digit Pairing Code",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary
                            )
                            Text(
                                text = if (showEndpointEditor) "Hide IP" else "Agent IP",
                                fontSize = 11.sp,
                                color = NgQualityExcellent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { showEndpointEditor = !showEndpointEditor }
                            )
                        }

                        if (showEndpointEditor) {
                            OutlinedTextField(
                                value = state.agentEndpoint,
                                onValueChange = onEndpointChange,
                                label = { Text("Agent Endpoint", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = onStartPairing,
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, NgBorder),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Get Code", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) },
                                    modifier = Modifier.weight(1f).height(36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, NgBorder),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Wi-Fi Settings", fontSize = 12.sp)
                                }
                            }
                        }

                        Text("Pairing Code", fontSize = 11.sp, color = NgTextSecondary)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.pairingCodeInput,
                                onValueChange = onCodeChange,
                                placeholder = { Text("482910", color = NgTextMuted) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NgQualityExcellent,
                                    unfocusedBorderColor = NgBorder,
                                    focusedContainerColor = NgElevated,
                                    unfocusedContainerColor = NgElevated
                                )
                            )
                            Button(
                                onClick = onPairConnect,
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NgQualityExcellent),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = if (state.isPaired) "Connected" else "Pair & Connect",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        if (!state.statusMessage.isNullOrBlank()) {
                            Text(
                                text = state.statusMessage,
                                fontSize = 11.sp,
                                color = NgQualityExcellent
                            )
                        }

                        if (state.isPaired) {
                            Text(
                                text = "Unpair Agent",
                                fontSize = 11.sp,
                                color = NgQualityPoor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onUnpair() }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Devices (${sortedDevices.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgTextPrimary
                )
                IconButton(
                    onClick = { reverseSort = !reverseSort },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Sort",
                        tint = NgTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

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
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap Searching Network below to discover devices.",
                            fontSize = 12.sp,
                            color = NgTextSecondary
                        )
                    }
                } else {
                    Column {
                        sortedDevices.forEachIndexed { index, device ->
                            PairingDeviceRow(device = device)
                            if (index < sortedDevices.lastIndex) {
                                HorizontalDivider(
                                    color = NgBorder.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = {
                        if (state.isPaired) onSyncStatus() else onScanDevices()
                    },
                    shape = RoundedCornerShape(50),
                    color = NgElevated,
                    border = BorderStroke(1.dp, NgBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.isScanningLan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = NgQualityExcellent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Radar,
                                contentDescription = null,
                                tint = NgQualityExcellent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (state.isScanningLan) "Searching Network..." else "Search Network",
                            fontSize = 13.sp,
                            color = NgTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggleItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NgElevated else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) NgTextPrimary else NgTextMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NgTextPrimary else NgTextMuted
        )
    }
}

@Composable
private fun PairingDeviceRow(device: LanDevice) {
    val isGateway = device.type.equals("Router", true) || device.name.contains("Router", true)
    val isMe = device.mac == "LOCAL-PHONE" || device.name.contains("This Phone", true)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = device.name,
            fontSize = 14.sp,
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
                    .clip(RoundedCornerShape(6.dp))
                    .background(NgQualityExcellent.copy(alpha = 0.2f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isGateway) "Gateway" else "Me",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgQualityExcellent
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = device.ip,
            fontSize = 12.sp,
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

