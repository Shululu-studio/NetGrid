package com.shululutechhub.netgrid.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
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
import androidx.compose.ui.window.Dialog
import com.shululutechhub.netgrid.models.LanDevice
import com.shululutechhub.netgrid.models.NetworkQualityTier
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.utils.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlinx.coroutines.launch

@Composable
fun OverviewScreen(
    state: NetGridUiState,
    liveWifiSsid: String,
    onStartSpeedTest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }
    val localDeviceLabel = remember {
        prefs.getString("device_label", Build.MODEL ?: "This Phone") ?: (Build.MODEL ?: "This Phone")
    }

    val simCards = remember(
        state.cellularFactors.carrierName,
        state.cellularFactors.networkType,
        state.cellularFactors.signalDbm
    ) {
        readDualSimCellularInfo(
            context = context,
            fallbackCarrier = state.cellularFactors.carrierName,
            fallbackType = state.cellularFactors.networkType,
            fallbackDbm = state.cellularFactors.signalDbm
        )
    }

    var isTestingFast by remember { mutableStateOf(false) }
    var fastPhase by remember { mutableStateOf("") }
    var fastLiveMbps by remember { mutableDoubleStateOf(0.0) }
    var fastLivePing by remember { mutableDoubleStateOf(0.0) }
    var fastResult by remember { mutableStateOf<FastComSpeedResult?>(null) }

    val fallbackSpeed = state.lastSpeedResult
    val shownDownload = when {
        isTestingFast && fastPhase == "Download" -> fastLiveMbps
        fastResult != null -> fastResult!!.downloadMbps
        else -> fallbackSpeed?.downloadMbps ?: 0.0
    }
    val shownUpload = when {
        isTestingFast && fastPhase == "Upload" -> fastLiveMbps
        fastResult != null -> fastResult!!.uploadMbps
        else -> fallbackSpeed?.uploadMbps ?: 0.0
    }
    val shownPing = when {
        isTestingFast -> fastLivePing
        fastResult != null -> fastResult!!.pingMs
        else -> fallbackSpeed?.pingMs ?: 0.0
    }
    val shownJitter = fastResult?.jitterMs ?: fallbackSpeed?.jitterMs ?: 0.0

    val isWifiConnected = state.wifiFactors.localIp.contains(".") && liveWifiSsid != "Not Connected"

    val activeTier = if (shownDownload > 0.0) {
        NetworkQualityTier.evaluateSpeed(shownDownload, shownPing)
    } else if (state.ispInfo.isOnline) {
        NetworkQualityTier.Good
    } else {
        NetworkQualityTier.Poor
    }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Network Topology",
                            fontSize = 14.sp,
                            color = NgTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isWifiConnected) liveWifiSsid else state.cellularFactors.networkType,
                            fontSize = 11.sp,
                            color = NgQualityGood,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. ISP Node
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
                            Text(state.ispInfo.publicIp, fontSize = 10.sp, color = NgTextMuted, maxLines = 1)
                        }

                        // Mshale: ISP -> Router (au Simu)
                        TopologyFlowArrow(
                            color = activeTier.color(),
                            modifier = Modifier.weight(0.55f)
                        )

                        // 2. Router Node (ukiwa kwenye Wi-Fi)
                        if (isWifiConnected) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(NgCyanAccent.copy(alpha = 0.14f))
                                        .border(1.8.dp, NgCyanAccent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Router,
                                        contentDescription = "Router",
                                        tint = NgCyanAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Router", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                Text(state.wifiFactors.gatewayIp, fontSize = 10.sp, color = NgTextMuted, maxLines = 1)
                            }

                            // Mshale: Router -> Simu
                            TopologyFlowArrow(
                                color = NgQualityGood,
                                modifier = Modifier.weight(0.55f)
                            )
                        }

                        // 3. Phone Node (Icon safi ya simu bila virangi)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(NgQualityExcellent.copy(alpha = 0.14f))
                                    .border(1.8.dp, NgQualityExcellent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Smartphone,
                                    contentDescription = "Phone",
                                    tint = NgQualityExcellent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = localDeviceLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isWifiConnected) state.wifiFactors.localIp else state.cellularFactors.networkType,
                                fontSize = 10.sp,
                                color = NgTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    if (!isTestingFast) {
                        scope.launch {
                            isTestingFast = true
                            fastPhase = "Ping"
                            fastLiveMbps = 0.0
                            fastLivePing = 0.0
                            try {
                                fastResult = runFastComSpeedTest { phase, mbps, ping ->
                                    fastPhase = phase
                                    fastLiveMbps = mbps
                                    fastLivePing = ping
                                }
                            } finally {
                                isTestingFast = false
                                fastPhase = ""
                            }
                        }
                    }
                },
                enabled = !isTestingFast,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF3B82F6),
                    disabledContainerColor = Color(0xFF2563EB)
                )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isTestingFast) "Testing $fastPhase..." else "Start Speed Test",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Powered by ${fastResult?.engineLabel ?: "Fast.com"}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        if (isTestingFast) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = NgQualityExcellent,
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
                    MetricBox("Download", "$shownDownload Mbps", NgQualityExcellent, Modifier.weight(1f))
                    MetricBox("Upload", "$shownUpload Mbps", NgQualityGood, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricBox("Ping", "$shownPing ms", NetworkQualityTier.evaluatePing(shownPing).color(), Modifier.weight(1f))
                    MetricBox("Jitter", "$shownJitter ms", NgTextPrimary, Modifier.weight(1f))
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

        // Dual SIM Cellular Speed Factors
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cellular Speed Factors", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                    simCards.forEachIndexed { index, sim ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SimCard,
                                    contentDescription = sim.slotLabel,
                                    tint = if (index == 0) NgQualityExcellent else NgCyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(sim.slotLabel, fontSize = 10.sp, color = NgTextMuted)
                                    Text(
                                        text = sim.carrierName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NgTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            FactorColumn("Standard", sim.networkType, NgQualityGood, Modifier.weight(0.9f))
                            FactorColumn("Signal", sim.signalLabel, NgTextPrimary, Modifier.weight(0.9f))
                        }
                        if (index < simCards.lastIndex) {
                            HorizontalDivider(color = NgBorder.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopologyFlowArrow(color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(color.copy(alpha = 0.85f))
        )
        Icon(
            imageVector = Icons.Default.ArrowForward,
            contentDescription = "Flow direction",
            tint = color,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun IspLogoBadge(code: String) {
    val ringColor = when (code.uppercase()) {
        "TTCL" -> NgQualityFair
        "VODACOM" -> NgQualityPoor
        "YAS", "TIGO" -> NgQualityExcellent
        "HALOTEL" -> NgQualityWeak
        "AIRTEL" -> NgQualityPoor
        "ZANTEL" -> NgQualityGood
        else -> NgQualityExcellent
    }
    val hasBrandCode = code.isNotBlank() && !code.equals("DEFAULT", ignoreCase = true)

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(ringColor.copy(alpha = 0.16f))
            .border(1.8.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Public,
                contentDescription = "ISP",
                tint = ringColor,
                modifier = Modifier.size(if (hasBrandCode) 18.dp else 24.dp)
            )
            if (hasBrandCode) {
                Text(code.take(4), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = ringColor)
            }
        }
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
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }
    val localDeviceLabel = remember {
        prefs.getString("device_label", Build.MODEL ?: "This Phone") ?: (Build.MODEL ?: "This Phone")
    }

    var search by remember { mutableStateOf("") }
    var pausedKeys by remember { mutableStateOf(setOf<String>()) }
    var deepDevices by remember { mutableStateOf<List<LanDevice>>(emptyList()) }
    var isDeepScanning by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<LanDevice?>(null) }

    fun triggerFullScan() {
        onRefresh()
        if (!isDeepScanning) {
            scope.launch {
                isDeepScanning = true
                try {
                    deepDevices = deepScanLanDevices(
                        context = context,
                        gatewayIp = state.wifiFactors.gatewayIp,
                        localIp = state.wifiFactors.localIp,
                        localDeviceLabel = localDeviceLabel
                    )
                } finally {
                    isDeepScanning = false
                }
            }
        }
    }

    LaunchedEffect(state.wifiFactors.localIp) {
        if (state.wifiFactors.localIp.contains(".") && deepDevices.isEmpty()) {
            triggerFullScan()
        }
    }

    // Unganisha vifaa vya deep scan + state.devices (bila kurudia IP)
    val mergedDevices = remember(deepDevices, state.devices) {
        val byIp = LinkedHashMap<String, LanDevice>()
        state.devices.forEach { byIp[it.ip] = it }
        deepDevices.forEach { d ->
            val existing = byIp[d.ip]
            if (existing == null || existing.name == existing.ip || existing.name.startsWith("Device ")) {
                byIp[d.ip] = d
            }
        }
        byIp.values.sortedBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 999 }
    }

    val filtered = remember(mergedDevices, search, localDeviceLabel) {
        mergedDevices.filter { d ->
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

    val scanningNow = isDeepScanning || state.isScanningLan

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Button(
            onClick = { triggerFullScan() },
            enabled = !scanningNow,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
        ) {
            Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (scanningNow) "Scanning Network..." else "Scan Device (${mergedDevices.size} found)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        if (scanningNow) {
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
                    text = if (scanningNow) "Scanning all Wi-Fi devices..." else "No devices found. Tap Scan Device.",
                    color = NgTextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.ip }) { device ->
                    val key = "${device.mac}_${device.ip}"
                    val isPaused = key in pausedKeys
                    val displayName = resolveFriendlyDeviceName(device, localDeviceLabel)
                    val joinedLabel = remember(device.ip, mergedDevices.size) {
                        recordAndFormatJoinedAgo(context, device.ip)
                    }

                    DeviceCard(
                        displayName = displayName,
                        joinedLabel = joinedLabel,
                        device = device,
                        isPaused = isPaused,
                        onCardClick = { selectedDevice = device },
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

    // Paneli ya Device Details ndani ya App
    selectedDevice?.let { dev ->
        val key = "${dev.mac}_${dev.ip}"
        val isPaused = key in pausedKeys
        val displayName = resolveFriendlyDeviceName(dev, localDeviceLabel)
        val joinedLabel = recordAndFormatJoinedAgo(context, dev.ip)

        DeviceDetailsDialog(
            displayName = displayName,
            joinedLabel = joinedLabel,
            device = dev,
            gatewayIp = state.wifiFactors.gatewayIp,
            isPaused = isPaused,
            onDismiss = { selectedDevice = null },
            onPauseToggle = {
                if (isPaused) {
                    pausedKeys = pausedKeys - key
                    if (state.isPaired) onUnblock(dev.mac)
                } else {
                    pausedKeys = pausedKeys + key
                    if (state.isPaired) onBlock(dev.mac) else openRouterAdmin()
                }
            },
            onBlock = {
                if (state.isPaired) onBlock(dev.mac) else openRouterAdmin()
            },
            onAdmin = openRouterAdmin
        )
    }
}

@Composable
private fun DeviceCard(
    displayName: String,
    joinedLabel: String,
    device: LanDevice,
    isPaused: Boolean,
    onCardClick: () -> Unit,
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
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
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

            Text(
                text = "IP: ${device.ip}  •  MAC: ${device.mac}",
                fontSize = 12.sp,
                color = NgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$joinedLabel  •  Tap for full details",
                fontSize = 11.sp,
                color = NgTextMuted
            )

            Spacer(Modifier.height(6.dp))

            // Solid Color Buttons: Pause = Amber, Resume = Blue, Block = Red, Admin = Blue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPauseToggle,
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPaused) Color(0xFF3B82F6) else Color(0xFFF59E0B),
                        contentColor = if (isPaused) Color.White else Color(0xFF0D1117)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(if (isPaused) "Resume" else "Pause", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onBlock,
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Block", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onAdmin,
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF3B82F6),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Admin", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DeviceDetailsDialog(
    displayName: String,
    joinedLabel: String,
    device: LanDevice,
    gatewayIp: String,
    isPaused: Boolean,
    onDismiss: () -> Unit,
    onPauseToggle: () -> Unit,
    onBlock: () -> Unit,
    onAdmin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var probing by remember { mutableStateOf(true) }
    var probe by remember { mutableStateOf<DeviceDetailProbe?>(null) }

    LaunchedEffect(device.ip) {
        probing = true
        probe = probeDeviceDetails(device.ip)
        probing = false
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = NgSurface),
            border = BorderStroke(1.dp, NgBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = NgQualityExcellent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = probe?.hostName ?: displayName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NgTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = NgTextSecondary)
                    }
                }

                HorizontalDivider(color = NgBorder.copy(alpha = 0.6f))

                DetailInfoRow("IP Address", device.ip)
                DetailInfoRow("MAC / ID", device.mac)
                DetailInfoRow("Device Type", device.type)
                DetailInfoRow("Gateway", gatewayIp.ifBlank { "--" })
                DetailInfoRow("Activity", joinedLabel)
                DetailInfoRow(
                    "Live Ping",
                    if (probing) "Measuring..." else probe?.pingMs?.let { "$it ms" } ?: "No ICMP reply"
                )
                DetailInfoRow(
                    "Status",
                    if (probing) "Checking..." else if (probe?.reachable == true) "Online & Reachable" else "Idle / Filtered"
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Detected Services / Open Ports", fontSize = 11.sp, color = NgTextMuted)
                    val services = probe?.openServices.orEmpty()
                    Text(
                        text = if (probing) "Scanning ports..."
                        else if (services.isEmpty()) "None exposed (Firewall active)"
                        else services.joinToString(", "),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (services.isNotEmpty()) NgQualityGood else NgTextSecondary
                    )
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        scope.launch {
                            probing = true
                            probe = probeDeviceDetails(device.ip)
                            probing = false
                        }
                    },
                    enabled = !probing,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NgElevated)
                ) {
                    Text(if (probing) "Testing..." else "Re-Ping & Scan Ports", fontSize = 12.sp, color = NgTextPrimary, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPauseToggle,
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPaused) Color(0xFF3B82F6) else Color(0xFFF59E0B),
                            contentColor = if (isPaused) Color.White else Color(0xFF0D1117)
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(if (isPaused) "Resume" else "Pause", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onBlock,
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Block", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onAdmin,
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6), contentColor = Color.White),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Admin", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = NgTextMuted)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NgTextPrimary)
    }
}
