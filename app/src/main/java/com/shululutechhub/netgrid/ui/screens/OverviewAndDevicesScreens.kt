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
