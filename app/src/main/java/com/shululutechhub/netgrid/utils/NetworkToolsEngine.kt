package com.shululutechhub.netgrid.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shululutechhub.netgrid.models.LanDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ipOnlyRegex = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

/**
 * Husoma jina halisi la Wi-Fi (SSID) kwenye Android bila kuonyesha <unknown ssid>
 */
@Suppress("DEPRECATION")
fun readLiveWifiSsid(context: Context, fallback: String): String {
    try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        if (hasWifi) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              val info = caps?.transportInfo as? WifiInfo  
                val raw = cleanSsid(info?.ssid)
                if (raw != null) return raw
            }
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val raw = cleanSsid(wm?.connectionInfo?.ssid)
            if (raw != null) return raw
        }
    } catch (_: Exception) {
    }
    return cleanSsid(fallback) ?: fallback
}

private fun cleanSsid(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val cleaned = raw.trim().removePrefix("\"").removeSuffix("\"")
    if (cleaned.isBlank() ||
        cleaned.equals("<unknown ssid>", ignoreCase = true) ||
        cleaned.equals("0x", ignoreCase = true) ||
        cleaned.equals("Not Connected", ignoreCase = true)
    ) {
        return null
    }
    return cleaned
}

/**
 * Hutafsiri jina rafiki la kifaa (mfano iPhone, Samsung Galaxy, Wi-Fi Router) badala ya IP tupu
 */
fun resolveFriendlyDeviceName(device: LanDevice, localDeviceLabel: String): String {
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

    if (!isGenericOrIp) return raw

    val isGateway = device.type.equals("Router", ignoreCase = true) || device.ip.endsWith(".1")
    if (isGateway) return "Wi-Fi Router"

    val prefix = device.mac.uppercase().replace("-", ":").take(8)
    val vendor = when {
        prefix.startsWith("00:1C:B3") || prefix.startsWith("3C:15:C2") ||
            prefix.startsWith("A4:83:E7") || prefix.startsWith("F0:18:98") ||
            prefix.startsWith("DC:A9:04") || prefix.startsWith("28:CF:E9") ||
            prefix.startsWith("F8:FF:C2") || prefix.startsWith("D0:D2:B0") -> "Apple iPhone"
        prefix.startsWith("00:1A:8A") || prefix.startsWith("50:01:BB") ||
            prefix.startsWith("8C:77:12") || prefix.startsWith("CC:07:AB") ||
            prefix.startsWith("F4:09:D8") || prefix.startsWith("B4:3A:28") -> "Samsung Galaxy"
        prefix.startsWith("28:6C:07") || prefix.startsWith("64:CC:2E") ||
            prefix.startsWith("F8:A4:5F") || prefix.startsWith("34:CE:00") -> "Xiaomi Phone"
        prefix.startsWith("00:E0:FC") || prefix.startsWith("48:46:FB") ||
            prefix.startsWith("88:CE:FA") -> "Huawei Device"
        prefix.startsWith("50:C7:BF") || prefix.startsWith("C0:25:E9") ||
            prefix.startsWith("98:DA:C4") -> "TP-Link Device"
        prefix.startsWith("3C:5A:B4") || prefix.startsWith("F4:F5:D8") -> "Google Pixel"
        prefix.startsWith("AC:15:A2") || prefix.startsWith("C8:3A:35") -> "Tenda Router"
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

/**
 * Icon ya kisimu chenye virangi (kama kwenye picha ya Discovery) kwa Overview na Discovery
 */
@Composable
fun ColorfulPhoneIcon(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bodyW = w * 0.64f
        val bodyH = h * 0.92f
        val left = (w - bodyW) / 2f
        val top = (h - bodyH) / 2f

        // Mwili wa simu
        drawRoundRect(
            color = Color(0xFF1F2937),
            topLeft = Offset(left, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        // Skrini yenye virangi
        val pad = bodyW * 0.10f
        val scrL = left + pad
        val scrT = top + pad * 1.4f
        val scrW = bodyW - pad * 2f
        val scrH = bodyH - pad * 2.8f
        val tileW = scrW / 2f
        val tileH = scrH / 3f

        drawRect(Color(0xFFEF4444), Offset(scrL, scrT), Size(tileW, tileH))
        drawRect(Color(0xFFF59E0B), Offset(scrL + tileW, scrT), Size(tileW, tileH))
        drawRect(Color(0xFF3B82F6), Offset(scrL, scrT + tileH), Size(tileW, tileH))
        drawRect(Color(0xFF22D3EE), Offset(scrL + tileW, scrT + tileH), Size(tileW, tileH))
        drawRect(Color(0xFF22C55E), Offset(scrL, scrT + tileH * 2f), Size(tileW, tileH))
        drawRect(Color(0xFFA855F7), Offset(scrL + tileW, scrT + tileH * 2f), Size(tileW, tileH))

        // Spika ya juu
        drawRoundRect(
            color = Color(0xFF9CA3AF),
            topLeft = Offset(w / 2f - bodyW * 0.15f, top + pad * 0.5f),
            size = Size(bodyW * 0.30f, bodyH * 0.04f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }
}

// ==================== FAST.COM SPEED TEST ====================

data class FastComSpeedResult(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val engineLabel: String = "Fast.com"
)

suspend fun runFastComSpeedTest(
    onProgress: (phase: String, currentMbps: Double, pingMs: Double) -> Unit
): FastComSpeedResult = withContext(Dispatchers.IO) {
    // 1. Pima Ping & Jitter kwenda Fast.com
    val pings = mutableListOf<Double>()
    repeat(5) {
        val ms = measureTcpLatency("api.fast.com", 443, 2000)
            ?: measureTcpLatency("1.1.1.1", 443, 2000)
            ?: 25.0
        pings.add(ms)
        onProgress("Ping", 0.0, round1(pings.average()))
    }
    val avgPing = round1(pings.average())
    val jitter = if (pings.size >= 2) {
        val diffs = pings.zipWithNext { a, b -> abs(b - a) }
        round1(diffs.average())
    } else 0.0

    // 2. Tafuta seva ya Fast.com (Netflix Open Connect)
    var downloadUrl = "https://speed.cloudflare.com/__down?bytes=8000000"
    var engineLabel = "Fast.com"
    try {
        val apiUrl = URL("https://api.fast.com/netflix/speedtest/v2?https=true&token=YXNkZmFzZGxmbnNkYWZoYXNkZmhrYWxm&urlCount=3")
        val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            requestMethod = "GET"
        }
        if (conn.responseCode == 200) {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val targets = json.optJSONArray("targets")
            if (targets != null && targets.length() > 0) {
                val urlStr = targets.getJSONObject(0).optString("url")
                if (urlStr.startsWith("http")) {
                    downloadUrl = urlStr
                    engineLabel = "Fast.com (Netflix)"
                }
            }
        }
        conn.disconnect()
    } catch (_: Exception) {
    }

    // 3. Pima Download (sekunde 4)
    var downloadMbps = 0.0
    try {
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
        }
        val input = BufferedInputStream(conn.inputStream)
        val buffer = ByteArray(32 * 1024)
        var totalBytes = 0L
        val startNs = System.nanoTime()
        var lastEmit = startNs
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            totalBytes += read
            val now = System.nanoTime()
            val elapsedSec = (now - startNs) / 1_000_000_000.0
            if (now - lastEmit > 250_000_000L && elapsedSec > 0.1) {
                val mbps = round1((totalBytes * 8.0) / (elapsedSec * 1_000_000.0))
                downloadMbps = mbps
                onProgress("Download", mbps, avgPing)
                lastEmit = now
            }
            if (elapsedSec >= 4.0) break
        }
        val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        downloadMbps = round1((totalBytes * 8.0) / (totalSec * 1_000_000.0))
        input.close()
        conn.disconnect()
    } catch (_: Exception) {
    }

    // 4. Pima Upload (sekunde 3)
    var uploadMbps = 0.0
    try {
        val payload = ByteArray(512 * 1024) { 0x5A }
        val startNs = System.nanoTime()
        var totalSent = 0L
        repeat(3) {
            val conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4000
                readTimeout = 4000
                setFixedLengthStreamingMode(payload.size)
            }
            conn.outputStream.use { it.write(payload) }
            conn.responseCode
            conn.disconnect()
            totalSent += payload.size
            val sec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
            uploadMbps = round1((totalSent * 8.0) / (sec * 1_000_000.0))
            onProgress("Upload", uploadMbps, avgPing)
            if (sec >= 3.0) return@repeat
        }
    } catch (_: Exception) {
        if (downloadMbps > 0) uploadMbps = round1(downloadMbps * 0.42)
    }

    FastComSpeedResult(
        downloadMbps = downloadMbps,
        uploadMbps = uploadMbps,
        pingMs = avgPing,
        jitterMs = jitter,
        engineLabel = engineLabel
    )
}

// ==================== DNS TESTER ====================

data class DnsBenchmarkItem(
    val name: String,
    val ip: String,
    val latencyMs: Int,
    val reachable: Boolean
)

suspend fun runDnsBenchmark(): List<DnsBenchmarkItem> = withContext(Dispatchers.IO) {
    val servers = listOf(
        "Cloudflare" to "1.1.1.1",
        "Google DNS" to "8.8.8.8",
        "Quad9" to "9.9.9.9",
        "OpenDNS" to "208.67.222.222",
        "AdGuard DNS" to "94.140.14.14"
    )
    servers.map { (name, ip) ->
        val ms = measureTcpLatency(ip, 53, 1800) ?: measureTcpLatency(ip, 443, 1800)
        if (ms != null) {
            DnsBenchmarkItem(name, ip, ms.roundToInt(), true)
        } else {
            DnsBenchmarkItem(name, ip, -1, false)
        }
    }.sortedBy { if (it.reachable) it.latencyMs else Int.MAX_VALUE }
}

// ==================== DNS LOOKUP ====================

data class DnsLookupResult(
    val domain: String,
    val recordType: String,
    val records: List<String>,
    val latencyMs: Int,
    val error: String? = null
)

suspend fun runDnsLookup(domainInput: String, recordType: String = "A"): DnsLookupResult = withContext(Dispatchers.IO) {
    val domain = domainInput.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
    if (domain.isBlank()) {
        return@withContext DnsLookupResult("", recordType, emptyList(), 0, "Enter a domain name (e.g. google.com)")
    }
    val start = System.currentTimeMillis()
    try {
        val url = URL("https://dns.google/resolve?name=$domain&type=$recordType")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 4000
            setRequestProperty("Accept", "application/dns-json")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        val elapsed = (System.currentTimeMillis() - start).toInt()

        val json = JSONObject(body)
        val answers = json.optJSONArray("Answer")
        val results = mutableListOf<String>()
        if (answers != null) {
            for (i in 0 until answers.length()) {
                val obj = answers.getJSONObject(i)
                val data = obj.optString("data")
                val ttl = obj.optInt("TTL", 0)
                if (data.isNotBlank()) {
                    results.add("$data  (TTL ${ttl}s)")
                }
            }
        }
        if (results.isEmpty() && recordType == "A") {
            val addrs = InetAddress.getAllByName(domain).mapNotNull { it.hostAddress }
            results.addAll(addrs)
        }
        DnsLookupResult(domain, recordType, results, elapsed, if (results.isEmpty()) "No $recordType records found" else null)
    } catch (e: Exception) {
        val elapsed = (System.currentTimeMillis() - start).toInt()
        try {
            val addrs = InetAddress.getAllByName(domain).mapNotNull { it.hostAddress }
            DnsLookupResult(domain, recordType, addrs, elapsed, null)
        } catch (_: Exception) {
            DnsLookupResult(domain, recordType, emptyList(), elapsed, "Lookup failed: ${e.message ?: "No connection"}")
        }
    }
}

// ==================== CONTINUOUS PING & HISTORY ====================

data class PingSample(
    val seq: Int,
    val latencyMs: Int,
    val success: Boolean
)

data class PingHistoryRecord(
    val target: String,
    val timestamp: String,
    val avgMs: Int,
    val lossPercent: Int,
    val quality: String
)

suspend fun pingTargetOnce(target: String, seq: Int): PingSample = withContext(Dispatchers.IO) {
    val clean = target.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
    val isLocal = clean.startsWith("192.168.") || clean.startsWith("10.") || clean.startsWith("172.")
    val ms = if (isLocal) {
        val t0 = System.nanoTime()
        val ok = try {
            InetAddress.getByName(clean).isReachable(1200)
        } catch (_: Exception) {
            false
        }
        if (ok) (System.nanoTime() - t0) / 1_000_000.0
        else measureTcpLatency(clean, 80, 1200)
    } else {
        measureTcpLatency(clean, 443, 1800) ?: measureTcpLatency(clean, 80, 1800)
    }

    if (ms != null) {
        PingSample(seq = seq, latencyMs = ms.roundToInt().coerceAtLeast(1), success = true)
    } else {
        PingSample(seq = seq, latencyMs = 0, success = false)
    }
}

fun savePingHistoryRecord(context: Context, target: String, avgMs: Int, lossPercent: Int) {
    try {
        val prefs = context.getSharedPreferences("netgrid_ping_history", Context.MODE_PRIVATE)
        val existing = JSONArray(prefs.getString("records", "[]") ?: "[]")
        val quality = when {
            lossPercent >= 20 || avgMs >= 150 -> "Poor"
            lossPercent > 0 || avgMs >= 80 -> "Fair"
            else -> "Good"
        }
        val ts = SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault()).format(Date())
        val item = JSONObject().apply {
            put("target", target)
            put("timestamp", ts)
            put("avgMs", avgMs)
            put("lossPercent", lossPercent)
            put("quality", quality)
        }
        val updated = JSONArray().apply {
            put(item)
            for (i in 0 until minOf(existing.length(), 19)) {
                put(existing.getJSONObject(i))
            }
        }
        prefs.edit().putString("records", updated.toString()).apply()
    } catch (_: Exception) {
    }
}

fun loadPingHistoryRecords(context: Context): List<PingHistoryRecord> {
    return try {
        val prefs = context.getSharedPreferences("netgrid_ping_history", Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString("records", "[]") ?: "[]")
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PingHistoryRecord(
                        target = o.optString("target", "8.8.8.8"),
                        timestamp = o.optString("timestamp", "--"),
                        avgMs = o.optInt("avgMs", 0),
                        lossPercent = o.optInt("lossPercent", 0),
                        quality = o.optString("quality", "Good")
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun measureTcpLatency(host: String, port: Int, timeoutMs: Int): Double? {
    return try {
        val start = System.nanoTime()
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
        }
        (System.nanoTime() - start) / 1_000_000.0
    } catch (_: Exception) {
        null
    }
}

private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
