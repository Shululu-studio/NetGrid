package com.shululutechhub.netgrid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlin.math.abs
import kotlin.math.roundToInt

private data class CandlePoint(
    val label: String,
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float,
    val volume: Float
)

@Composable
fun AnalyticsScreen(state: NetGridUiState) {
    val candles = remember(state.speedHistory) {
        if (state.speedHistory.size >= 4) {
            val rev = state.speedHistory.reversed()
            rev.mapIndexed { idx, item ->
                val prev = if (idx > 0) rev[idx - 1].downloadMbps.toFloat() else (item.downloadMbps.toFloat() * 0.92f)
                val close = item.downloadMbps.toFloat().coerceAtLeast(1f)
                val open = prev.coerceAtLeast(1f)
                val high = maxOf(open, close) * 1.12f
                val low = (minOf(open, close) * 0.88f).coerceAtLeast(0.5f)
                val label = item.timestamp.take(5).ifBlank { "T${idx + 1}" }
                CandlePoint(label, open, high, low, close, (item.uploadMbps.toFloat() + close * 0.35f))
            }
        } else {
            listOf(
                CandlePoint("11-30", 32.0f, 38.5f, 29.0f, 33.5f, 18f),
                CandlePoint("12-01", 33.5f, 39.0f, 31.0f, 32.0f, 16f),
                CandlePoint("12-02", 32.0f, 36.5f, 30.0f, 34.0f, 20f),
                CandlePoint("12-03", 34.0f, 37.5f, 31.5f, 33.0f, 15f),
                CandlePoint("12-04", 33.0f, 40.0f, 32.0f, 37.5f, 28f),
                CandlePoint("12-05", 37.5f, 41.0f, 34.0f, 35.0f, 24f),
                CandlePoint("12-06", 35.0f, 39.5f, 30.0f, 31.0f, 14f),
                CandlePoint("12-07", 31.0f, 34.0f, 28.0f, 30.5f, 12f),
                CandlePoint("12-08", 30.5f, 33.5f, 27.0f, 29.0f, 11f),
                CandlePoint("12-09", 29.0f, 32.0f, 26.5f, 28.5f, 10f),
                CandlePoint("12-10", 28.5f, 31.5f, 25.5f, 29.5f, 15f),
                CandlePoint("12-11", 29.5f, 35.0f, 27.0f, 32.5f, 22f),
                CandlePoint("12-12", 32.5f, 37.0f, 29.5f, 31.0f, 26f),
                CandlePoint("12-13", 31.0f, 34.0f, 28.0f, 29.8f, 13f),
                CandlePoint("12-14", 29.8f, 33.0f, 27.5f, 31.5f, 17f),
                CandlePoint("12-15", 31.5f, 35.5f, 28.5f, 32.0f, 19f),
                CandlePoint("12-16", 32.0f, 36.0f, 29.0f, 33.0f, 23f),
                CandlePoint("12-17", 33.0f, 35.5f, 30.5f, 31.5f, 18f),
                CandlePoint("12-18", 31.5f, 41.0f, 31.0f, 38.5f, 34f),
                CandlePoint("12-19", 38.5f, 42.0f, 36.0f, 39.5f, 30f),
                CandlePoint("12-20", 39.5f, 43.0f, 36.5f, 37.0f, 27f),
                CandlePoint("12-21", 37.0f, 41.5f, 35.0f, 38.0f, 29f),
                CandlePoint("12-22", 38.0f, 41.0f, 36.0f, 39.5f, 31f),
                CandlePoint("12-23", 39.5f, 42.5f, 37.0f, 38.5f, 35f),
                CandlePoint("12-24", 38.5f, 45.0f, 37.5f, 43.0f, 42f),
                CandlePoint("12-25", 43.0f, 46.0f, 39.5f, 41.0f, 38f)
            )
        }
    }

    var selectedIndex by remember(candles) { mutableIntStateOf((candles.size / 2).coerceIn(0, candles.lastIndex)) }
    val selected = candles[selectedIndex.coerceIn(0, candles.lastIndex)]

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
                Triple("IoT", iotCount, NgQualityWeak),
                Triple("Blocked", blockedCount, NgQualityPoor)
            )
        } else {
            listOf(
                Triple("Mobile", 2, NgQualityExcellent),
                Triple("Laptop", 1, NgCyanAccent),
                Triple("Desktop", 1, NgQualityGood),
                Triple("IoT", 1, NgQualityWeak),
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Speed Trend",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NgTextPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OhlcStat("O:", "${format1(selected.open)}M")
                        OhlcStat("H:", "${format1(selected.high)}M")
                        OhlcStat("L:", "${format1(selected.low)}M")
                        OhlcStat("C:", "${format1(selected.close)}M")
                    }

                    Text(
                        text = "MA(5)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NgQualityWeak
                    )

                    val maxVal = (candles.maxOfOrNull { it.high } ?: 50f) * 1.08f
                    val minVal = ((candles.minOfOrNull { it.low } ?: 10f) * 0.90f).coerceAtLeast(0f)
                    val span = (maxVal - minVal).coerceAtLeast(1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(candles) {
                                    detectTapGestures { offset ->
                                        val step = size.width / candles.size.coerceAtLeast(1)
                                        val idx = (offset.x / step).toInt().coerceIn(0, candles.lastIndex)
                                        selectedIndex = idx
                                    }
                                }
                        ) {
                            val count = candles.size.coerceAtLeast(1)
                            val stepX = size.width / count
                            val candleAreaH = size.height * 0.74f
                            val volumeTopY = size.height * 0.79f
                            val volumeMaxH = size.height * 0.21f
                            val maxVol = (candles.maxOfOrNull { it.volume } ?: 10f).coerceAtLeast(1f)

                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

                            for (i in 0..3) {
                                val gy = (candleAreaH * i) / 3f
                                drawLine(
                                    color = NgBorder.copy(alpha = 0.65f),
                                    start = Offset(0f, gy),
                                    end = Offset(size.width, gy),
                                    strokeWidth = 1.2f,
                                    pathEffect = dashEffect
                                )
                            }

                            val maPath = Path()
                            var selectedMaPoint = Offset.Zero

                            candles.forEachIndexed { idx, c ->
                                val cx = idx * stepX + stepX / 2f
                                val yHigh = candleAreaH - ((c.high - minVal) / span) * candleAreaH
                                val yLow = candleAreaH - ((c.low - minVal) / span) * candleAreaH
                                val yOpen = candleAreaH - ((c.open - minVal) / span) * candleAreaH
                                val yClose = candleAreaH - ((c.close - minVal) / span) * candleAreaH

                                val isUp = c.close >= c.open
                                val color = if (isUp) NgQualityGood else NgQualityPoor

                                drawLine(
                                    color = color,
                                    start = Offset(cx, yHigh),
                                    end = Offset(cx, yLow),
                                    strokeWidth = 2.2f
                                )

                                val bodyW = (stepX * 0.56f).coerceIn(4f, 13f)
                                val top = minOf(yOpen, yClose)
                                val bodyH = abs(yClose - yOpen).coerceAtLeast(4f)
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(cx - bodyW / 2f, top),
                                    size = Size(bodyW, bodyH),
                                    cornerRadius = CornerRadius(2f, 2f)
                                )

                                val barH = (c.volume / maxVol) * volumeMaxH
                                drawRoundRect(
                                    color = NgQualityExcellent.copy(alpha = 0.7f),
                                    topLeft = Offset(cx - bodyW / 2f, volumeTopY + (volumeMaxH - barH)),
                                    size = Size(bodyW, barH),
                                    cornerRadius = CornerRadius(2f, 2f)
                                )

                                val startWindow = (idx - 4).coerceAtLeast(0)
                                val maVal = candles.subList(startWindow, idx + 1).map { it.close }.average().toFloat()
                                val maY = candleAreaH - ((maVal - minVal) / span) * candleAreaH

                                if (idx == 0) maPath.moveTo(cx, maY) else maPath.lineTo(cx, maY)
                                if (idx == selectedIndex) {
                                    selectedMaPoint = Offset(cx, maY)
                                }
                            }

                            val selX = selectedIndex * stepX + stepX / 2f
                            drawLine(
                                color = NgTextMuted.copy(alpha = 0.7f),
                                start = Offset(selX, 0f),
                                end = Offset(selX, size.height),
                                strokeWidth = 1.5f,
                                pathEffect = dashEffect
                            )

                            drawPath(
                                path = maPath,
                                color = NgQualityWeak,
                                style = Stroke(width = 3f, cap = StrokeCap.Round)
                            )

                            drawCircle(
                                color = NgTextPrimary,
                                radius = 5f,
                                center = selectedMaPoint
                            )
                        }

                        Spacer(Modifier.width(8.dp))

                        Column(
                            modifier = Modifier
                                .width(44.dp)
                                .fillMaxHeight()
                                .padding(bottom = 44.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            for (i in 0..3) {
                                val v = maxVal - (span * i / 3f)
                                Text(
                                    text = "${format1(v)}M",
                                    fontSize = 10.sp,
                                    color = NgTextMuted
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 52.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val labelIndices = listOf(
                            0,
                            (candles.size * 0.25).toInt(),
                            selectedIndex,
                            (candles.size * 0.75).toInt(),
                            candles.lastIndex
                        ).distinct().sorted()

                        labelIndices.forEach { idx ->
                            Text(
                                text = candles[idx].label,
                                fontSize = 10.sp,
                                color = if (idx == selectedIndex) NgTextPrimary else NgTextMuted,
                                fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal
                            )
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
                            donutSlices.forEach { (name, _, color) ->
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
                                        text = name,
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
    }
}

@Composable
private fun OhlcStat(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 11.sp, color = NgTextMuted)
        Text(value, fontSize = 11.sp, color = NgTextSecondary, fontWeight = FontWeight.Medium)
    }
}

private fun format1(v: Float): String = ((v * 10f).roundToInt() / 10f).toString()
