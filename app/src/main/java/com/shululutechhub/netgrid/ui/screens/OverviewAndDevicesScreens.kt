package com.shululutechhub.netgrid.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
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
import com.shululutechhub.netgrid.models.NetworkQualityTier
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState

private val ipOnlyRegex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

internal fun resolveFriendlyDeviceName(device: LanDevice, localDeviceLabel: String): String {
    val raw = device.name.trim()
    val isMe = device.mac == "LOCAL-PHONE" || raw.equals("This Phone", ignoreCase = true)
    if (isMe) {
        return localDeviceLabel.ifBlank { Build.MODEL ?: "This Phone" }
    }

    val isGenericOrIp = raw.isBlank() ||
        raw == device.ip ||
        ipOnlyRegex.matches(raw) ||
        raw.startsWith("Device ", ignoreCase = true) ||
        raw.startsWith("Unknown", ignoreCase = true) ||
        raw.startsWith("Host ", ignoreCase = true)

    if (!isGenericOrIp) {
        return raw
    }

    val isGateway = device.type.equals("Router", ignoreCase = true) || device.ip.endsWith(".1")
    if (isGateway) return "Wi-Fi Router"

    val prefix = device.mac.uppercase().replace("-", ":").take(8)
    val vendor = when {
        prefix.startsWith("00:1C:B3") || prefix.startsWith("3C:15:C2") ||
            prefix.startsWith("A4:83:E7") || prefix.startsWith("F0:18:98") ||
            prefix.startsWith("DC:A9:04") || prefix.startsWith("28:CF:E9") -> "Apple iPhone"
        prefix.startsWith("00:1A:8A") || prefix.startsWith("50:01:BB") ||
            prefix.startsWith("8C:77:12") || prefix.startsWith("CC:07:AB") ||
            prefix.startsWith("F4:09:D8") -> "Samsung Galaxy"
        prefix.startsWith("28:6C:07") || prefix.startsWith("64:CC:2E") ||
            prefix.startsWith("F8:A4:5F") -> "Xiaomi Phone"
        prefix.startsWith("00:E0:FC") || prefix.startsWith("48:46:FB") ||
            prefix.startsWith("88:CE:FA") -> "Huawei Device"
        prefix.startsWith("50:C7:BF") || prefix.startsWith("C0:25:E9") ||
            prefix.startsWith("98:DA:C4") -> "TP-Link Device"
        prefix.startsWith("3C:5A:B4") || prefix.startsWith("F4:F5:D8") -> "Google Pixel"
        prefix.startsWith("B8:27:EB") || prefix.startsWith("DC:A6:32") -> "Raspberry Pi"
        else -> null
    }

    if (vendor != null) return vendor

    val hostNum = device.ip.substringAfterLast(".", "0")
    return when (device.type.lowercase()) {
        "mobile", "phone" -> "Smartphone #$hostNum"
        "laptop" -> "Laptop #$hostNum"
        "desktop", "pc" -> "Desktop PC #$hostNum"
        "router" -> "Wi-Fi Router"
        else -> "Network Device #$hostNum"
    }
}

@Composable
fun OverviewScreen(
    state: NetGridUiState,
    onStartSpeedTest: () -> Unit
) {
    val speed = state.lastSpeedResult
    val progress = state.speedProgress
    val isWifiConnected = state.wifiFactors.localIp.contains(".") &&
        state.wifiFactors.ssid != "Not Connected"

    val activeTier = if (progress.isRunning) progress.tier
    else if (speed != null) NetworkQualityTier.evaluateSpeed(speed.downloadMbps, speed.pingMs)
    else if (state.ispInfo.isOnline) NetworkQualityTier.Good else NetworkQualityTier.Poor

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Network Topology",
                        fontSize = 14.sp,
                        color = NgTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            IspLogoBadge(code = state.ispInfo.ispCode)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = state.ispInfo.displayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(state.ispInfo.publicIp, fontSize = 10.sp, color = NgTextMuted)
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .height(2.dp)
                                .background(activeTier.color().copy(alpha = 0.8f))
                        )

                        if (isWifiConnected) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(NgElevated)
                                        .border(1.5.dp, NgBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Router, contentDescription = "Router", tint = NgCyanAccent)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Router", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                Text(state.wifiFactors.gatewayIp, fontSize = 10.sp, color = NgTextMuted)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(0.55f)
                                    .height(2.dp)
                                    .background(NgQualityGood.copy(alpha = 0.8f))
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(NgQualityExcellent.copy(alpha = 0.18f))
                                    .border(1.5.dp, NgQualityExcellent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Smartphone, contentDescription = "Phone", tint = NgTextPrimary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = Build.MODEL ?: "This Phone",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isWifiConnected) state.wifiFactors.localIp else state.cellularFactors.networkType,
                                fontSize = 10.sp,
                                color = NgTextMuted
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onStartSpeedTest,
                enabled = !progress.isRunning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NgQualityExcellent,
                    disabledContainerColor = NgQualityExcellent.copy(alpha = 0.85f)
                )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Start Speed Test",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    if (progress.isRunning) {
                        Text(
                            text = "Testing ${progress.phase}...",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        if (progress.isRunning) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = progress.tier.color(),
                    trackColor = NgElevated
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBox(
                        title = "Download",
                        value = if (progress.isRunning && progress.phase == "Download") "${progress.currentMbps} Mbps"
                        else "${speed?.downloadMbps ?: 0.0} Mbps",
                        accent = NgQualityExcellent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "Upload",
                        value = if (progress.isRunning && progress.phase == "Upload") "${progress.currentMbps} Mbps"
                        else "${speed?.uploadMbps ?: 0.0} Mbps",
                        accent = NgQualityGood,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBox(
                        title = "Ping",
                        value = "${if (progress.isRunning) progress.pingMs else speed?.pingMs ?: 0.0} ms",
                        accent = NetworkQualityTier.evaluatePing(speed?.pingMs ?: progress.pingMs).color(),
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "Jitter",
                        value = "${speed?.jitterMs ?: 0.0} ms",
                        accent = NgTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("WiFi Speed Factors", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FactorColumn("Spectrum / Band", state.wifiFactors.band, NgQualityExcellent, Modifier.weight(1f))
                        FactorColumn("Link Speed", "${state.wifiFactors.linkSpeedMbps} Mbps", NgQualityGood, Modifier.weight(1f))
                        FactorColumn(
                            "Signal Strength",
                            "${state.wifiFactors.rssiDbm} dBm",
                            if (state.wifiFactors.rssiDbm > -65) NgQualityGood else if (state.wifiFactors.rssiDbm > -80) NgQualityFair else NgQualityPoor,
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cellular Speed Factors", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FactorColumn("Provider", state.cellularFactors.carrierName, NgTextPrimary, Modifier.weight(1f))
                        FactorColumn("Standard", state.cellularFactors.networkType, NgTextPrimary, Modifier.weight(1f))
                        FactorColumn("Signal", "${state.cellularFactors.signalDbm} dBm", NgTextPrimary, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun IspLogoBadge(code: String) {
    val ringColor = when (code) {
        "TTCL" -> NgQualityFair
        "VODACOM" -> NgQualityPoor
        "YAS" -> NgQualityFair
        "HALOTEL" -> NgQualityWeak
        "AIRTEL" -> NgQualityPoor
        "ZANTEL" -> NgQualityGood
        else -> NgQualityExcellent
    }
    val shortLabel = if (code == "DEFAULT") "ISP" else code.take(4)

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(ringColor.copy(alpha = 0.16f))
            .border(2.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(shortLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = ringColor)
    }
}

@Composable
private fun MetricBox(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = NgSurface),
        border = BorderStroke(1.dp, NgBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, fontSize = 11.sp, color = NgTextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun FactorColumn(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 11.sp, color = NgTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
    }
}

@Composable
fun DevicesScreen(
    state: NetGridUiState,
    onRefresh: () -> Unit,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }
    val localDeviceLabel = remember {
        prefs.getString("device_label", Build.MODEL ?: "This Phone") ?: (Build.MODEL ?: "This Phone")
    }

    var search by remember { mutableStateOf("") }
    var pausedKeys by remember { mutableStateOf(setOf<String>()) }

    val filtered = remember(state.devices, search, localDeviceLabel) {
        state.devices.filter { d ->
            val friendly = resolveFriendlyDeviceName(d, localDeviceLabel)
            search.isBlank() ||
                friendly.contains(search, ignoreCase = true) ||
                d.name.contains(search, ignoreCase = true) ||
                d.ip.contains(search, ignoreCase = true) ||
                d.mac.contains(search, ignoreCase = true)
        }
    }

    val openRouterAdmin: () -> Unit = {
        val gw = state.wifiFactors.gatewayIp
        val targetUrl = if (gw.contains(".")) "http://$gw" else "http://192.168.1.1"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Button(
            onClick = onRefresh,
            enabled = !state.isScanningLan,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NgQualityExcellent)
        ) {
            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.isScanningLan) "Scanning..." else "Scan Device",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        if (state.isScanningLan) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = NgQualityExcellent,
                trackColor = NgElevated
            )
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search device name, IP, MAC...", color = NgTextMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NgTextMuted, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NgQualityExcellent,
                unfocusedBorderColor = NgBorder,
                focusedContainerColor = NgSurface,
                unfocusedContainerColor = NgSurface
            )
        )

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (state.isScanningLan) "Scanning Wi-Fi..." else "No devices found. Tap Scan Device.",
                    color = NgTextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { "${it.mac}_${it.ip}" }) { device ->
                    val key = "${device.mac}_${device.ip}"
                    val isPaused = key in pausedKeys
                    val displayName = resolveFriendlyDeviceName(device, localDeviceLabel)

                    DeviceCard(
                        displayName = displayName,
                        device = device,
                        isPaused = isPaused,
                        onPauseToggle = {
                            if (isPaused) {
                                pausedKeys = pausedKeys - key
                                if (state.isPaired) onUnblock(device.mac)
                            } else {
                                pausedKeys = pausedKeys + key
                                if (state.isPaired) onBlock(device.mac) else openRouterAdmin()
                            }
                        },
                        onBlock = {
                            if (state.isPaired) onBlock(device.mac) else openRouterAdmin()
                        },
                        onAdmin = openRouterAdmin
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    displayName: String,
    device: LanDevice,
    isPaused: Boolean,
    onPauseToggle: () -> Unit,
    onBlock: () -> Unit,
    onAdmin: () -> Unit
) {
    val effectiveStatus = if (isPaused) "Paused" else device.status
    val statusColor = when (effectiveStatus.lowercase()) {
        "online" -> NgQualityGood
        "paused", "limited" -> NgQualityFair
        "blocked" -> NgQualityPoor
        else -> NgTextMuted
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = NgSurface),
        border = BorderStroke(1.dp, NgBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = NgTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(effectiveStatus, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                }
            }

            Text("IP: ${device.ip}  •  MAC: ${device.mac}", fontSize = 12.sp, color = NgTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("First connected: ${device.firstSeenUtc}", fontSize = 11.sp, color = NgTextMuted)

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPauseToggle,
                    modifier = Modifier.weight(1f).height(34.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, NgQualityFair.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NgQualityFair),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(if (isPaused) "Resume" else "Pause", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onBlock,
                    modifier = Modifier.weight(1f).height(34.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, NgQualityPoor.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NgQualityPoor),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Block", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onAdmin,
                    modifier = Modifier.weight(1f).height(34.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, NgQualityExcellent.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NgQualityExcellent),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Admin", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
