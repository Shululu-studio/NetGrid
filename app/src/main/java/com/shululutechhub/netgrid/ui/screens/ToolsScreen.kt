package com.shululutechhub.netgrid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.utils.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ToolsScreen(state: NetGridUiState) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // DNS Tester
    var dnsTesting by remember { mutableStateOf(false) }
    var dnsResults by remember { mutableStateOf<List<DnsBenchmarkItem>>(emptyList()) }

    // Continuous Ping (Live Scrolling Right -> Left)
    val maxWindowPoints = 30
    var pingTarget by remember { mutableStateOf("8.8.8.8") }
    var isPinging by remember { mutableStateOf(false) }
    var pingSamples by remember { mutableStateOf<List<PingSample>>(emptyList()) }

    // DNS Lookup
    var lookupDomain by remember { mutableStateOf("google.com") }
    var lookupType by remember { mutableStateOf("A") }
    var isLookingUp by remember { mutableStateOf(false) }
    var lookupResult by remember { mutableStateOf<DnsLookupResult?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(isPinging, pingTarget) {
        if (!isPinging) return@LaunchedEffect
        var seq = (pingSamples.lastOrNull()?.seq ?: 0) + 1
        while (isActive && isPinging) {
            val sample = pingTargetOnce(pingTarget, seq)
            pingSamples = (pingSamples + sample).takeLast(maxWindowPoints)
            seq++
            delay(1000L)
        }
    }

    val okSamples = pingSamples.filter { it.success }
    val minPing = okSamples.minOfOrNull { it.latencyMs } ?: 0
    val maxPing = okSamples.maxOfOrNull { it.latencyMs } ?: 0
    val avgPing = if (okSamples.isNotEmpty()) okSamples.map { it.latencyMs }.average().roundToInt() else 0
    val lossPct = if (pingSamples.isNotEmpty()) {
        (((pingSamples.size - okSamples.size).toFloat() / pingSamples.size.toFloat()) * 100f).roundToInt()
    } else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        // 1. DNS SPEED BENCHMARK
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
                    Text("DNS Speed Benchmark", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                    Text("Compare Cloudflare, Google, Quad9, OpenDNS & your Router DNS.", fontSize = 12.sp, color = NgTextMuted)

                    if (dnsResults.isNotEmpty()) {
                        val maxLatency = (dnsResults.filter { it.reachable }.maxOfOrNull { it.latencyMs } ?: 100).coerceAtLeast(40)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dnsResults.forEachIndexed { idx, item ->
                                val isFastest = idx == 0 && item.reachable
                                val barColor = when {
                                    !item.reachable -> NgQualityPoor
                                    item.latencyMs < 40 -> NgQualityGood
                                    item.latencyMs < 90 -> NgQualityFair
                                    else -> NgQualityPoor
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NgElevated)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                            Spacer(Modifier.width(6.dp))
                                            Text(item.ip, fontSize = 11.sp, color = NgTextMuted)
                                            if (isFastest) {
                                                Spacer(Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(NgQualityGood.copy(alpha = 0.2f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text("FASTEST", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NgQualityGood)
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (item.reachable) "${item.latencyMs} ms" else "Timeout",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    val fraction = if (item.reachable) {
                                        (item.latencyMs.toFloat() / maxLatency.toFloat()).coerceIn(0.12f, 1f)
                                    } else 1f
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(NgBackground)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(barColor)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (!dnsTesting) {
                                scope.launch {
                                    dnsTesting = true
                                    dnsResults = runDnsBenchmark(state.wifiFactors.gatewayIp)
                                    dnsTesting = false
                                }
                            }
                        },
                        enabled = !dnsTesting,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                    ) {
                        Text(
                            text = if (dnsTesting) "Testing DNS Servers..." else "Run DNS Benchmark",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 2. CONTINUOUS PING MONITOR (Scrolling Right -> Left)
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
                        Text("Continuous Ping Monitor", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isPinging) "LIVE" else "IDLE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isPinging) NgQualityGood else NgTextMuted
                            )
                            if (pingSamples.isNotEmpty() && !isPinging) {
                                IconButton(
                                    onClick = { pingSamples = emptyList() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Reset", tint = NgTextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = pingTarget,
                        onValueChange = { if (!isPinging) pingTarget = it },
                        label = { Text("Target IP or Domain", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickTargets = listOfNotNull(
                            "8.8.8.8",
                            "1.1.1.1",
                            "google.com",
                            state.wifiFactors.gatewayIp.takeIf { it.contains(".") }
                        )
                        quickTargets.forEach { t ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (pingTarget == t) Color(0xFF3B82F6) else NgElevated)
                                    .clickable { if (!isPinging) pingTarget = t }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (t == state.wifiFactors.gatewayIp) "Router" else t,
                                    fontSize = 11.sp,
                                    color = if (pingTarget == t) Color.White else NgTextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Live Scrolling Graph: point mpya inaingia KULIA, za zamani zinasogea KUSHOTO
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(105.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NgElevated)
                            .padding(8.dp)
                    ) {
                        if (pingSamples.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isPinging) "Measuring live latency..." else "Tap Start Continuous Ping to monitor live latency",
                                    fontSize = 12.sp,
                                    color = NgTextMuted
                                )
                            }
                        } else {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val maxY = (pingSamples.maxOfOrNull { it.latencyMs } ?: 60).coerceAtLeast(40).toFloat()
                                val stepX = w / (maxWindowPoints - 1).coerceAtLeast(1)

                                // Grid lines nyembamba
                                for (g in 1..3) {
                                    val gy = h * (g / 4f)
                                    drawLine(NgBorder.copy(alpha = 0.35f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                                }

                                // Anza kupanga kutoka KULIA (w) kurudi KUSHOTO
                                val pts = pingSamples.mapIndexed { idx, s ->
                                    val distFromRight = (pingSamples.lastIndex - idx) * stepX
                                    val x = (w - distFromRight).coerceAtLeast(0f)
                                    val v = if (s.success) s.latencyMs.toFloat() else maxY
                                    val y = h - (v /
