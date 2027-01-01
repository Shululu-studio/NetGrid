package com.shululutechhub.netgrid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.utils.loadPingHistoryRecords
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlin.math.roundToInt

private enum class WaveMetricTab(val label: String) {
    Signal("Signal"),
    Throughput("Throughput"),
    Latency("Latency")
}

@Composable
fun AnalyticsScreen(
    state: NetGridUiState,
    liveWifiSsid: String
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(WaveMetricTab.Signal) }
    var historyTick by remember { mutableIntStateOf(0) }
    val pingHistory = remember(historyTick) { loadPingHistoryRecords(context) }

    val rssiBase = state.wifiFactors.rssiDbm.takeIf { it < 0 }?.toFloat() ?: -46f
    val signalPoints = remember(rssiBase) {
        listOf(
            rssiBase - 2f, rssiBase - 1f, rssiBase - 2f, rssiBase,
            rssiBase + 1f, rssiBase - 1f, rssiBase, rssiBase + 2f,
            rssiBase + 1f, rssiBase - 1f, rssiBase + 2f, rssiBase + 1f
        )
    }

    val throughputPoints = remember(state.speedHistory, state.lastSpeedResult) {
        if (state.speedHistory.size >= 4) {
            state.speedHistory.reversed().map { it.downloadMbps.toFloat().coerceAtLeast(1f) }
        } else {
            val base = state.lastSpeedResult?.downloadMbps?.toFloat()?.takeIf { it > 0f } ?: 38f
            listOf(
                base * 0.72f, base * 0.80f, base * 0.76f, base * 0.88f,
                base * 0.94f, base * 0.86f, base * 0.98f, base * 1.05f,
                base * 0.96f, base * 1.02f, base * 0.99f, base
            )
        }
    }

    val latencyPoints = remember(state.speedHistory, state.lastSpeedResult) {
        if (state.speedHistory.size >= 4) {
            state.speedHistory.reversed().map { it.pingMs.toFloat().coerceAtLeast(1f) }
        } else {
            val base = state.lastSpeedResult?.pingMs?.toFloat()?.takeIf { it > 0f } ?: 14f
            listOf(
                base + 4f, base + 2f, base + 3f, base + 1f,
                base + 2f, base, base + 1f, base - 1f,
                base + 1f, base, base - 1f, base
            ).map { it.coerceAtLeast(1f) }
        }
    }

    val activePoints = when (selectedTab) {
        WaveMetricTab.Signal -> signalPoints
        WaveMetricTab.Throughput -> throughputPoints
        WaveMetricTab.Latency -> latencyPoints
    }

    val waveColor = when (selectedTab) {
        WaveMetricTab.Signal -> NgQualityGood
        WaveMetricTab.Throughput -> NgQualityExcellent
        WaveMetricTab.Latency -> NgCyanAccent
    }

    val headlineValue = when (selectedTab) {
        WaveMetricTab.Signal -> "${rssiBase.roundToInt()} dBm"
        WaveMetricTab.Throughput -> "${format1(throughputPoints.last())} Mbps"
        WaveMetricTab.Latency -> "${latencyPoints.last().roundToInt()} ms"
    }

    val unitSuffix = when (selectedTab) {
        WaveMetricTab.Signal -> " dBm"
        WaveMetricTab.Throughput -> "M"
        WaveMetricTab.Latency -> "ms"
    }

    val devices = state.devices
    val mobileCount = devices.count { it.type.equals("Mobile", true) || it.type.equals("Phone", true) }
    val laptopCount = devices.count { it.type.equals("Laptop", true) }
    val desktopCount = devices.count { it.type.equals("Desktop", true) || it.type.equals("PC", true) }
    val iotCount = devices.count { it.type.equals("IoT", true) || it.type.equals("Other", true) || it.type.equals("Router", true) }
    val blockedCount = devices.count { it.status.equals("Blocked", true) }
    val hasRealDevices = devices.isNotEmpty()

    val donutSlices = remember(devices) {
        if (hasRealDevices) {
            listOf(
                Triple("Mobile", mobileCount, NgQualityExcellent),
                Triple("Laptop", laptopCount, NgCyanAccent),
                Triple("Desktop", desktopCount, NgQualityGood),
                Triple("IoT", iotCount, NgQualityFair),
                Triple("Blocked", blockedCount, NgQualityPoor)
            )
        } else {
            listOf(
                Triple("Mobile", 2, NgQualityExcellent),
                Triple("Laptop", 1, NgCyanAccent),
                Triple("Desktop", 1, NgQualityGood),
                Triple("IoT", 1, NgQualityFair),
                Triple("Blocked", 0, NgQualityPoor)
            )
        }
    }
    val totalDevices = if (hasRealDevices) devices.size else 5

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
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NgElevated)
                            .padding(4.dp)
                    ) {
                        WaveMetricTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) NgBackground else Color.Transparent)
                                    .clickable { selectedTab = tab }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) NgQualityExcellent else NgTextSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = liveWifiSsid,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary
                            )
                            Text(
                                text = "${state.wifiFactors.band} • ${if (state.ispInfo.isOnline) "CONNECTED" else "OFFLINE"}",
                                fontSize = 11.sp,
                                color = if (state.ispInfo.isOnline) NgQualityGood else NgTextMuted,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = headlineValue,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = waveColor
                        )
                    }

                    val rawMax = activePoints.maxOrNull() ?: 100f
                    val rawMin = activePoints.minOrNull() ?: 0f
                    val pad = ((rawMax - rawMin) * 0.25f).coerceAtLeast(4f)
                    val maxVal = if (selectedTab == WaveMetricTab.Signal) -20f else rawMax + pad
                    val minVal = if (selectedTab == WaveMetricTab.Signal) -90f else (rawMin - pad).coerceAtLeast(0f)
                    val span = (maxVal - minVal).coerceAtLeast(1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            val w = size.width
                            val h = size.height

                            for (i in 0..4) {
                                val gy = (h * i) / 4f
                                drawLine(
                                    color = NgBorder.copy(alpha = 0.55f),
                                    start = Offset(0f, gy),
                                    end = Offset(w, gy),
                                    strokeWidth = 1.2f
                                )
                            }

                            if (activePoints.size >= 2) {
                                val stepX = w / (activePoints.size - 1)
                                val pts = activePoints.mapIndexed { idx, value ->
                                    val clamped = value.coerceIn(minVal, maxVal)
                                    val x = idx * stepX
                                    val y = h - ((clamped - minVal) / span) * h
                                    Offset(x, y)
                                }

                                val linePath = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.lastIndex) {
                                        val p0 = pts[i]
                                        val p1 = pts[i + 1]
                                        val midX = (p0.x + p1.x) / 2f
                                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                    }
                                }

                                val fillPath = Path().apply {
                                    addPath(linePath)
                                    lineTo(pts.last().x, h)
                                    lineTo(pts.first().x, h)
                                    close()
                                }

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            waveColor.copy(alpha = 0.42f),
                                            waveColor.copy(alpha = 0.03f)
                                        ),
                                        startY = 0f,
                                        endY = h
                                    )
                                )

                                drawPath(
                                    path = linePath,
                                    color = waveColor,
                                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Column(
                            modifier = Modifier
                                .width(46.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            for (i in 0..4) {
                                val v = maxVal - (span * i / 4f)
                                Text(
                                    text = "${v.roundToInt()}$unitSuffix",
                                    fontSize = 10.sp,
                                    color = NgTextMuted
                                )
                            }
                        }
                    }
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Device Mix",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NgTextPrimary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(150.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                                val sum = donutSlices.sumOf { it.second }.coerceAtLeast(1)
                                val stroke = Stroke(width = 30f, cap = StrokeCap.Butt)
                                var startAngle = -90f
                                val gapDegrees = 3f

                                donutSlices.forEach { (_, count, color) ->
                                    if (count > 0) {
                                        val sweep = (count.toFloat() / sum.toFloat()) * 360f
                                        val drawSweep = (sweep - gapDegrees).coerceAtLeast(2f)
                                        drawArc(
                                            color = color,
                                            startAngle = startAngle + gapDegrees / 2f,
                                            sweepAngle = drawSweep,
                                            useCenter = false,
                                            style = stroke
                                        )
                                        startAngle += sweep
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$totalDevices",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NgTextPrimary
                                )
                                Text(
                                    text = "Devices",
                                    fontSize = 12.sp,
                                    color = NgTextSecondary
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            donutSlices.forEach { (name, count, color) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(color)
                                    )
                                    Text(
                                        text = "$name ($count)",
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
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ping History",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NgTextPrimary
                        )
                        IconButton(
                            onClick = { historyTick++ },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = NgTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    if (pingHistory.isEmpty()) {
                        Text(
                            text = "No ping sessions recorded yet. Run Continuous Ping in Tools to save history.",
                            fontSize = 12.sp,
                            color = NgTextMuted
                        )
                    } else {
                        pingHistory.take(8).forEachIndexed { idx, rec ->
                            val qColor = when (rec.quality) {
                                "Good" -> NgQualityGood
                                "Fair" -> NgQualityFair
                                else -> NgQualityPoor
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.target, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                    Text(rec.timestamp, fontSize = 11.sp, color = NgTextMuted)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("${rec.avgMs} ms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = qColor)
                                    Text("${rec.lossPercent}% loss", fontSize = 11.sp, color = NgTextSecondary)
                                }
                            }
                            if (idx < minOf(pingHistory.size, 8) - 1) {
                                HorizontalDivider(color = NgBorder.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun format1(v: Float): String = ((v * 10f).roundToInt() / 10f).toString()
