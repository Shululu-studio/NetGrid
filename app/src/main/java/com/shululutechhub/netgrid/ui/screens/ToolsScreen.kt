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
                                    drawPath(fill, Brush.verticalGradient(listOf(NgCyanAccent.copy(alpha = 0.35f), Color.Transparent)))
                                    drawPath(path, NgCyanAccent, style = Stroke(width = 3f, cap = StrokeCap.Round))
                                }

                                val latest = pts.last()
                                drawCircle(NgQualityGood, radius = 5f, center = latest)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PingStatChip("Min", "$minPing ms", NgQualityGood)
                        PingStatChip("Avg", "$avgPing ms", NgQualityExcellent)
                        PingStatChip("Max", "$maxPing ms", NgQualityFair)
                        PingStatChip("Loss", "$lossPct%", if (lossPct > 0) NgQualityPoor else NgTextSecondary)
                    }

                    if (pingSamples.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(NgBackground)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            pingSamples.takeLast(4).reversed().forEach { s ->
                                Text(
                                    text = if (s.success) "seq=${s.seq}  reply from $pingTarget  time=${s.latencyMs} ms"
                                    else "seq=${s.seq}  request timed out ($pingTarget)",
                                    fontSize = 11.sp,
                                    color = if (s.success) NgQualityGood else NgQualityPoor
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (isPinging) {
                                isPinging = false
                                if (pingSamples.isNotEmpty()) {
                                    savePingHistoryRecord(context, pingTarget, avgPing, lossPct)
                                }
                            } else {
                                pingSamples = emptyList()
                                isPinging = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPinging) Color(0xFFEF4444) else Color(0xFF3B82F6)
                        )
                    ) {
                        Text(
                            text = if (isPinging) "Stop Ping & Save History" else "Start Continuous Ping",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 3. DNS LOOKUP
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
                    Text("DNS Lookup", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("google.com", "cloudflare.com", "github.com").forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (lookupDomain == preset) Color(0xFF3B82F6) else NgElevated)
                                    .clickable { lookupDomain = preset; copiedNotice = false }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(preset, fontSize = 11.sp, color = if (lookupDomain == preset) Color.White else NgTextSecondary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = lookupDomain,
                            onValueChange = { lookupDomain = it; copiedNotice = false },
                            placeholder = { Text("google.com", color = NgTextMuted, fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = {
                                if (!isLookingUp) {
                                    scope.launch {
                                        isLookingUp = true
                                        copiedNotice = false
                                        lookupResult = runDnsLookup(lookupDomain, lookupType)
                                        isLookingUp = false
                                    }
                                }
                            },
                            enabled = !isLookingUp,
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                        ) {
                            Text(if (isLookingUp) "..." else "Lookup", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("A", "AAAA", "CNAME", "MX", "TXT", "NS").forEach { type ->
                            val selected = lookupType == type
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color(0xFF3B82F6) else NgElevated)
                                    .clickable { lookupType = type }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(type, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else NgTextSecondary)
                            }
                        }
                    }

                    lookupResult?.let { res ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NgElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${res.domain} (${res.recordType}) • ${res.latencyMs} ms",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NgQualityExcellent
                                )
                                if (res.records.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(res.records.joinToString("\n")))
                                            copiedNotice = true
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = NgTextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (res.error != null) {
                                Text(res.error, fontSize = 12.sp, color = NgQualityPoor)
                            } else {
                                res.records.forEach { rec ->
                                    Text("• $rec", fontSize = 12.sp, color = NgTextPrimary)
                                }
                                if (copiedNotice) {
                                    Text("Copied to clipboard.", fontSize = 11.sp, color = NgQualityGood)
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
private fun PingStatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = NgTextMuted)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
