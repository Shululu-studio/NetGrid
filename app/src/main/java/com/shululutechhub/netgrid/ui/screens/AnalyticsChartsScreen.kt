package com.shululutechhub.netgrid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.utils.PingHistoryRecord
import com.shululutechhub.netgrid.utils.PingSample
import com.shululutechhub.netgrid.utils.loadPingHistoryRecords
import com.shululutechhub.netgrid.utils.pingTargetOnce
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    state: NetGridUiState,
    liveWifiSsid: String
) {
    val context = LocalContext.current
    val maxWindow = 28
    var liveLatencySamples by remember { mutableStateOf<List<PingSample>>(emptyList()) }
    val pingHistory by remember { mutableStateOf<List<PingHistoryRecord>>(loadPingHistoryRecords(context)) }

    // Pima latency mubashara kila sekunde 1 ili graph isogee Kulia -> Kushoto
    LaunchedEffect(Unit) {
        var seq = 1
        while (isActive) {
            val sample = pingTargetOnce("1.1.1.1", seq)
            liveLatencySamples = (liveLatencySamples + sample).takeLast(maxWindow)
            seq++
            delay(1000L)
        }
    }

    val okSamples = liveLatencySamples.filter { it.success }
    val latestMs = okSamples.lastOrNull()?.latencyMs ?: 0
    val avgMs = if (okSamples.isNotEmpty()) okSamples.map { it.latencyMs }.average().roundToInt() else 0
    val maxMs = okSamples.maxOfOrNull { it.latencyMs } ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        // 1. LIVE LATENCY WAVE (Kulia -> Kushoto)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Live Latency Trend", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                            Text(
                                text = "$liveWifiSsid • ${state.ispInfo.displayName}",
                                fontSize = 11.sp,
                                color = NgTextMuted
                            )
                        }
                        Text(
                            text = if (latestMs > 0) "$latestMs ms" else "-- ms",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                latestMs == 0 -> NgTextMuted
                                latestMs < 50 -> NgQualityGood
                                latestMs < 110 -> NgQualityFair
                                else -> NgQualityPoor
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NgElevated)
                            .padding(10.dp)
                    ) {
                        if (liveLatencySamples.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Connecting live latency feed...", fontSize = 12.sp, color = NgTextMuted)
                            }
                        } else {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val maxY = (liveLatencySamples.maxOfOrNull { it.latencyMs } ?: 80).coerceAtLeast(50).toFloat()
                                val stepX = w / (maxWindow - 1).coerceAtLeast(1)

                                for (g in 1..3) {
                                    val gy = h * (g / 4f)
                                    drawLine(NgBorder.copy(alpha = 0.35f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                                }

                                // Kipimo kipya kinaingia KULIA, za zamani zinasogea KUSHOTO
                                val pts = liveLatencySamples.mapIndexed { idx, s ->
                                    val distFromRight = (liveLatencySamples.lastIndex - idx) * stepX
                                    val x = (w - distFromRight).coerceAtLeast(0f)
                                    val v = if (s.success) s.latencyMs.toFloat() else maxY
                                    val y = h - (v / maxY) * h * 0.88f
                                    Offset(x, y)
                                }

                                if (pts.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 0 until pts.lastIndex) {
                                            val midX = (pts[i].x + pts[i + 1].x) / 2f
                                            cubicTo(midX, pts[i].y, midX, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                                        }
                                    }
                                    val fill = Path().apply {
                                        addPath(path)
                                        lineTo(pts.last().x, h)
                                        lineTo(pts.first().x, h)
                                        close()
                                    }
                                    drawPath(fill, Brush.verticalGradient(listOf(NgQualityExcellent.copy(alpha = 0.35f), Color.Transparent)))
                                    drawPath(path, NgQualityExcellent, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                                }

                                drawCircle(NgQualityGood, radius = 5.5f, center = pts.last())
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AnalyticsStat("Current", "$latestMs ms", NgQualityGood)
                        AnalyticsStat("Average", "$avgMs ms", NgQualityExcellent)
                        AnalyticsStat("Peak", "$maxMs ms", NgQualityFair)
                    }
                }
            }
        }

        // 2. SAVED PING HISTORY
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ping History", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                    if (pingHistory.isEmpty()) {
                        Text(
                            text = "No saved ping sessions yet. Run Continuous Ping in Tools to save history.",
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.target, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                    Text("${rec.timestamp} • Loss ${rec.lossPercent}%", fontSize = 11.sp, color = NgTextMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${rec.avgMs} ms", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = qColor)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(qColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(rec.quality, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = qColor)
                                    }
                                }
                            }
                            if (idx < minOf(pingHistory.size, 8) - 1) {
                                HorizontalDivider(color = NgBorder.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = NgTextMuted)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
