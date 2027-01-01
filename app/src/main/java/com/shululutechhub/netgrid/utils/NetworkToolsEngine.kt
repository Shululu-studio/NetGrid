package com.shululutechhub.netgrid.utils

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.compose.ui.graphics.Color
import com.shululutechhub.netgrid.models.LanDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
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

// ==================== SESSION CACHE (VIFAA VISIPOTEE UKIBADILISHA TAB) ====================

object NetGridSessionCache {
    var lanDevices: List<LanDevice> = emptyList()
    var hasScannedOnce: Boolean = false
    var nearbyWifis: List<NearbyWifiNetwork> = emptyList()
}

// ==================== CUSTOM DEVICE NICKNAMES ====================

fun saveCustomDeviceName(context: Context, ip: String, customName: String) {
    val prefs = context.getSharedPreferences("netgrid_custom_names", Context.MODE_PRIVATE)
    if (customName.isBlank()) {
        prefs.edit().remove(ip).apply()
    } else {
        prefs.edit().putString(ip, customName.trim()).apply()
    }
}

fun getCustomDeviceName(context: Context, ip: String): String? {
    val prefs = context.getSharedPreferences("netgrid_custom_names", Context.MODE_PRIVATE)
    return prefs.getString(ip, null)?.takeIf { it.isNotBlank() }
}

// ==================== TANZANIA ISP BRAND DETECTOR ====================

data class IspBrandInfo(
    val shortLogo: String,
    val displayTitle: String,
    val bgColor: Color,
    val accentColor: Color
)

fun detectTanzanianIsp(ispCode: String, displayName: String, carrierName: String): IspBrandInfo {
    val combined = "$ispCode $displayName $carrierName".lowercase()
    return when {
        combined.contains("vodacom") || combined.contains("voda") -> IspBrandInfo(
            shortLogo = "VODA",
            displayTitle = "Vodacom",
            bgColor = Color(0xFFE60000),
            accentColor = Color.White
        )
        combined.contains("yas") || combined.contains("tigo") || combined.contains("mic tanzania") || combined.contains("honora") -> IspBrandInfo(
            shortLogo = "Yas",
            displayTitle = "Yas (Tigo)",
            bgColor = Color(0xFFFFD100),
            accentColor = Color(0xFF0033A0)
        )
        combined.contains("airtel") -> IspBrandInfo(
            shortLogo = "airtel",
            displayTitle = "Airtel",
            bgColor = Color(0xFFED1C24),
            accentColor = Color.White
        )
        combined.contains("halotel") || combined.contains("viettel") -> IspBrandInfo(
            shortLogo = "HALO",
            displayTitle = "Halotel",
            bgColor = Color(0xFFFF6B00),
            accentColor = Color.White
        )
        combined.contains("ttcl") || combined.contains("tanzania telecommunications") -> IspBrandInfo(
            shortLogo = "TTCL",
            displayTitle = "TTCL",
            bgColor = Color(0xFF005BAC),
            accentColor = Color(0xFFFFD100)
        )
        combined.contains("zantel") -> IspBrandInfo(
            shortLogo = "ZAN",
            displayTitle = "Zantel",
            bgColor = Color(0xFF16A34A),
            accentColor = Color.White
        )
        else -> {
            val clean = displayName.ifBlank { carrierName.ifBlank { "ISP" } }
            IspBrandInfo(
                shortLogo = clean.take(4).uppercase(),
                displayTitle = clean,
                bgColor = Color(0xFF2563EB),
                accentColor = Color.White
            )
        }
    }
}

// ==================== WIFI SSID & NEARBY WIFI ====================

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

data class NearbyWifiNetwork(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val band: String,
    val isSecured: Boolean
)

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
fun scanNearbyWifiNetworks(context: Context): List<NearbyWifiNetwork> {
    return try {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return emptyList()
        try {
            wm.startScan()
        } catch (_: Exception) {
        }
        val results = wm.scanResults ?: emptyList()
        val mapped = results
            .filter { !it.SSID.isNullOrBlank() }
            .groupBy { it.SSID }
            .map { (ssid, list) ->
                val best = list.maxByOrNull { it.level }!!
                val band = if (best.frequency >= 5000) "5 GHz" else "2.4 GHz"
                val secured = best.capabilities.contains("WPA", true) || best.capabilities.contains("WEP", true)
                NearbyWifiNetwork(ssid, best.BSSID ?: "", best.level, band, secured)
            }
            .sortedByDescending { it.rssiDbm }
        NetGridSessionCache.nearbyWifis = mapped
        mapped
    } catch (_: Exception) {
        NetGridSessionCache.nearbyWifis
    }
}

// ==================== DUAL SIM CELLULAR INFO ====================

data class SimCellularInfo(
    val slotLabel: String,
    val carrierName: String,
    val networkType: String,
    val signalLabel: String
)

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
fun readDualSimCellularInfo(
    context: Context,
    fallbackCarrier: String,
    fallbackType: String,
    fallbackDbm: Int
): List<SimCellularInfo> {
    val result = mutableListOf<SimCellularInfo>()
    try {
        val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val telMgr = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val subs = subMgr?.activeSubscriptionInfoList ?: emptyList()

        subs.sortedBy { it.simSlotIndex }.forEach { sub ->
            val slot = "SIM ${sub.simSlotIndex + 1}"
            val carrier = (sub.carrierName?.toString()?.takeIf { it.isNotBlank() }
                ?: sub.displayName?.toString()?.takeIf { it.isNotBlank() }
                ?: "Mobile Network")
            val simTel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                telMgr?.createForSubscriptionId(sub.subscriptionId)
            } else telMgr

            val netType = try {
                val t = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    simTel?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
                } else {
                    simTel?.networkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
                }
                when (t) {
                    TelephonyManager.NETWORK_TYPE_NR -> "5G"
                    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                    TelephonyManager.NETWORK_TYPE_HSPAP,
                    TelephonyManager.NETWORK_TYPE_HSPA,
                    TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
                    TelephonyManager.NETWORK_TYPE_EDGE,
                    TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
                    else -> if (sub.simSlotIndex == 0 && fallbackType.isNotBlank()) fallbackType else "Standby"
                }
            } catch (_: Exception) {
                if (sub.simSlotIndex == 0) fallbackType else "Standby"
            }

            val sigDbm = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val strength = simTel?.signalStrength?.cellSignalStrengths?.firstOrNull()?.dbm
                    if (strength != null && strength in -140..-40) "$strength dBm"
                    else if (sub.simSlotIndex == 0 && fallbackDbm < 0) "$fallbackDbm dBm"
                    else "Active"
                } else {
                    if (sub.simSlotIndex == 0 && fallbackDbm < 0) "$fallbackDbm dBm" else "Active"
                }
            } catch (_: Exception) {
                if (sub.simSlotIndex == 0 && fallbackDbm < 0) "$fallbackDbm dBm" else "Active"
            }

            result.add(SimCellularInfo(slot, carrier, netType, sigDbm))
        }
    } catch (_: Exception) {
    }

    if (result.isEmpty()) {
        result.add(
            SimCellularInfo(
                slotLabel = "SIM 1",
                carrierName = fallbackCarrier.ifBlank { "No SIM" },
                networkType = fallbackType.ifBlank { "--" },
                signalLabel = if (fallbackDbm < 0) "$fallbackDbm dBm" else "--"
            )
        )
    }
    return result
}

// ==================== JOINED TIME TRACKER ====================

fun recordAndFormatJoinedAgo(context: Context, deviceKey: String): String {
    val prefs = context.getSharedPreferences("netgrid_device_seen", Context.MODE_PRIVATE)
    val now = System.currentTimeMillis()
    val saved = prefs.getLong(deviceKey, 0L)
    val firstSeen = if (saved > 0L) {
        saved
    } else {
        prefs.edit().putLong(deviceKey, now).apply()
        now
    }
    val diffSec = ((now - firstSeen) / 1000L).coerceAtLeast(0L)
    val diffMin = diffSec / 60L
    val diffHr = diffMin / 60L
    val diffDays = diffHr / 24L
    return when {
        diffMin < 1L -> "Joined just now"
        diffMin < 60L -> "Joined $diffMin min ago"
        diffHr < 24L -> "Joined ${diffHr}h ${diffMin % 60}m ago"
        else -> "Joined ${diffDays}d ago"
    }
}

// ==================== DEEP LAN SCANNER ====================

@Suppress("DEPRECATION")
suspend fun deepScanLanDevices(
    context: Context,
    gatewayIp: String,
    localIp: String,
    localDeviceLabel: String
): List<LanDevice> = withContext(Dispatchers.IO) {
    val baseIp = localIp.takeIf { it.count { c -> c == '.' } == 3 }
        ?: gatewayIp.takeIf { it.count { c -> c == '.' } == 3 }
        ?: return@withContext NetGridSessionCache.lanDevices
    val subnet = baseIp.substringBeforeLast(".")

    val found = mutableListOf<LanDevice>()
    val nowStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    if (localIp.contains(".")) {
        found.add(
            LanDevice(
                name = localDeviceLabel.ifBlank { Build.MODEL ?: "This Phone" },
                ip = localIp,
                mac = "LOCAL-PHONE",
                type = "Mobile",
                status = "Online",
                firstSeenUtc = nowStr
            )
        )
    }

    val scanned = coroutineScope {
        (1..254).filter { "$subnet.$it" != localIp }.chunked(32).flatMap { batch ->
            batch.map { host ->
                async(Dispatchers.IO) {
                    val ip = "$subnet.$host"
                    val isGw = ip == gatewayIp || host == 1
                    val probe = probeHostQuick(ip, isGw)
                    if (!probe.alive) return@async null

                    val savedCustom = getCustomDeviceName(context, ip)
                    val resolvedName = savedCustom ?: resolveHostRealName(ip, isGw, probe.openPorts)
                    val devType = inferDeviceType(resolvedName, isGw, probe.openPorts)
                    LanDevice(
                        name = resolvedName,
                        ip = ip,
                        mac = if (isGw) "GATEWAY-LAN" else "LAN-${ip.substringAfterLast(".")}",
                        type = devType,
                        status = "Online",
                        firstSeenUtc = nowStr
                    )
                }
            }.awaitAll().filterNotNull()
        }
    }

    found.addAll(scanned)
    val finalList = found.distinctBy { it.ip }.sortedBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 999 }
    NetGridSessionCache.lanDevices = finalList
    NetGridSessionCache.hasScannedOnce = true
    finalList
}

private data class QuickHostProbe(val alive: Boolean, val openPorts: List<Int>)

private fun probeHostQuick(ip: String, isGateway: Boolean): QuickHostProbe {
    val open = mutableListOf<Int>()
    var alive = false

    try {
        if (InetAddress.getByName(ip).isReachable(180)) {
            alive = true
        }
    } catch (_: Exception) {
    }

    val portsToCheck = if (isGateway) {
        listOf(80, 443, 53, 8080)
    } else {
        listOf(62078, 445, 80, 443, 5353, 5555, 8080, 9100, 139)
    }

    for (port in portsToCheck) {
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), 160)
                alive = true
                open.add(port)
            }
        } catch (_: ConnectException) {
            alive = true
        } catch (_: Exception) {
        }
        if (alive && open.size >= 2) break
    }

    return QuickHostProbe(alive, open)
}

private fun resolveHostRealName(ip: String, isGateway: Boolean, openPorts: List<Int>): String {
    if (isGateway) {
        sniffHttpTitle(ip)?.let { if (it.isNotBlank()) return "Router ($it)" }
        return "Wi-Fi Router"
    }

    queryNetBiosName(ip)?.let { if (it.isNotBlank()) return it }

    try {
        val addr = InetAddress.getByName(ip)
        val host = addr.canonicalHostName
        if (!host.isNullOrBlank() && host != ip && !ipOnlyRegex.matches(host)) {
            return host.removeSuffix(".local").removeSuffix(".lan").removeSuffix(".home")
        }
    } catch (_: Exception) {
    }

    if (80 in openPorts || 8080 in openPorts) {
        sniffHttpTitle(ip)?.let { if (it.isNotBlank()) return it }
    }

    val suffix = ip.substringAfterLast(".")
    return when {
        62078 in openPorts -> "Apple iPhone / iPad (#$suffix)"
        445 in openPorts || 139 in openPorts -> "Windows PC / Laptop (#$suffix)"
        9100 in openPorts -> "Network Printer (#$suffix)"
        5555 in openPorts -> "Android Device (#$suffix)"
        80 in openPorts || 443 in openPorts || 8080 in openPorts -> "Smart Device (#$suffix)"
        else -> "Wi-Fi Device (#$suffix)"
    }
}

private fun sniffHttpTitle(ip: String): String? {
    return try {
        val conn = (URL("http://$ip").openConnection() as HttpURLConnection).apply {
            connectTimeout = 300
            readTimeout = 300
            instanceFollowRedirects = true
        }
        val html = conn.inputStream.bufferedReader().use { it.readText().take(2048) }
        conn.disconnect()
        val regex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val title = regex.find(html)?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()
        title?.takeIf { it.length in 2..28 && !it.equals("index", true) && !it.equals("login", true) }
    } catch (_: Exception) {
        null
    }
}

private fun queryNetBiosName(ip: String): String? {
    return try {
        val query = byteArrayOf(
            0x82.toByte(), 0x28, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x20, 0x43, 0x4b, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x00, 0x00, 0x21, 0x00, 0x01
        )
        DatagramSocket().use { socket ->
            socket.soTimeout = 250
            val address = InetAddress.getByName(ip)
            socket.send(DatagramPacket(query, query.size, address, 137))
            val buf = ByteArray(512)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            if (resp.length > 57) {
                val count = buf[56].toInt() and 0xFF
                if (count > 0 && resp.length >= 57 + 18) {
                    val name = String(buf, 57, 15).trim()
                    if (name.isNotBlank() && name.all { it.code in 32..126 }) {
                        return name
                    }
                }
            }
        }
        null
    } catch (_: Exception) {
        null
    }
}

private fun inferDeviceType(name: String, isGateway: Boolean, openPorts: List<Int>): String {
    if (isGateway) return "Router"
    val lower = name.lowercase()
    return when {
        lower.contains("iphone") || lower.contains("galaxy") || lower.contains("android") ||
            lower.contains("pixel") || lower.contains("xiaomi") || lower.contains("tecno") ||
            62078 in openPorts || 5555 in openPorts -> "Mobile"
        lower.contains("hp") || lower.contains("dell") || lower.contains("lenovo") ||
            lower.contains("macbook") || lower.contains("laptop") || lower.contains("desktop") ||
            lower.contains("windows") || 445 in openPorts -> "Laptop"
        lower.contains("tv") || lower.contains("printer") || 9100 in openPorts -> "IoT"
        else -> "Mobile"
    }
}

// ==================== DEVICE DETAILS PROBE ====================

data class DeviceDetailProbe(
    val pingMs: Int?,
    val reachable: Boolean,
    val openServices: List<String>,
    val hostName: String?
)

suspend fun probeDeviceDetails(ip: String): DeviceDetailProbe = withContext(Dispatchers.IO) {
    val serviceMap = listOf(
        80 to "HTTP (80)",
        443 to "HTTPS (443)",
        62078 to "Apple iOS Sync (62078)",
        445 to "Windows SMB (445)",
        139 to "NetBIOS (139)",
        22 to "SSH (22)",
        53 to "DNS (53)",
        8080 to "Web Alt (8080)",
        5555 to "Android ADB (5555)",
        9100 to "Printer (9100)"
    )

    val t0 = System.nanoTime()
    var alive = try {
        InetAddress.getByName(ip).isReachable(800)
    } catch (_: Exception) {
        false
    }
    var pingMs = if (alive) ((System.nanoTime() - t0) / 1_000_000.0).roundToInt().coerceAtLeast(1) else null

    val openServices = mutableListOf<String>()
    for ((port, label) in serviceMap) {
        val sStart = System.nanoTime()
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), 260)
                alive = true
                openServices.add(label)
                if (pingMs == null) {
                    pingMs = ((System.nanoTime() - sStart) / 1_000_000.0).roundToInt().coerceAtLeast(1)
                }
            }
        } catch (_: ConnectException) {
            alive = true
            if (pingMs == null) {
                pingMs = ((System.nanoTime() - sStart) / 1_000_000.0).roundToInt().coerceAtLeast(1)
            }
        } catch (_: Exception) {
        }
    }

    val host = queryNetBiosName(ip) ?: try {
        val h = InetAddress.getByName(ip).canonicalHostName
        if (h != ip && !ipOnlyRegex.matches(h)) h else null
    } catch (_: Exception) {
        null
    }

    DeviceDetailProbe(pingMs, alive, openServices, host)
}

fun resolveFriendlyDeviceName(
    device: LanDevice,
    localDeviceLabel: String,
    context: Context? = null
): String {
    if (context != null) {
        getCustomDeviceName(context, device.ip)?.let { return it }
    }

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

    val hostNum = device.ip.substringAfterLast(".", "0")
    return when (device.type.lowercase()) {
        "mobile", "phone" -> "Smartphone #$hostNum"
        "laptop" -> "Laptop / PC #$hostNum"
        "desktop", "pc" -> "Desktop PC #$hostNum"
        "router" -> "Wi-Fi Router"
        else -> "Wi-Fi Device #$hostNum"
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
        round1(pings.zipWithNext { a, b -> abs(b - a) }.average())
    } else 0.0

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
            val targets = JSONObject(body).optJSONArray("targets")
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

    FastComSpeedResult(downloadMbps, uploadMbps, avgPing, jitter, engineLabel)
}

// ==================== DNS TESTER, LOOKUP & PING ====================

data class DnsBenchmarkItem(
    val name: String,
    val ip: String,
    val latencyMs: Int,
    val reachable: Boolean
)

suspend fun runDnsBenchmark(gatewayIp: String = ""): List<DnsBenchmarkItem> = withContext(Dispatchers.IO) {
    val servers = mutableListOf(
        "Cloudflare" to "1.1.1.1",
        "Google DNS" to "8.8.8.8",
        "Quad9" to "9.9.9.9",
        "OpenDNS" to "208.67.222.222",
        "AdGuard DNS" to "94.140.14.14"
    )
    if (gatewayIp.contains(".")) {
        servers.add("Router / ISP DNS" to gatewayIp)
    }
    servers.map { (name, ip) ->
        val ms = measureTcpLatency(ip, 53, 1800) ?: measureTcpLatency(ip, 443, 1800)
        if (ms != null) DnsBenchmarkItem(name, ip, ms.roundToInt(), true)
        else DnsBenchmarkItem(name, ip, -1, false)
    }.sortedBy { if (it.reachable) it.latencyMs else Int.MAX_VALUE }
}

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
        val answers = JSONObject(body).optJSONArray("Answer")
        val results = mutableListOf<String>()
        if (answers != null) {
            for (i in 0 until answers.length()) {
                val obj = answers.getJSONObject(i)
                val data = obj.optString("data")
                val ttl = obj.optInt("TTL", 0)
                if (data.isNotBlank()) results.add("$data  (TTL ${ttl}s)")
            }
        }
        if (results.isEmpty() && recordType == "A") {
            results.addAll(InetAddress.getAllByName(domain).mapNotNull { it.hostAddress })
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

data class PingSample(val seq: Int, val latencyMs: Int, val success: Boolean)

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
        if (ok) (System.nanoTime() - t0) / 1_000_000.0 else measureTcpLatency(clean, 80, 1200)
    } else {
        measureTcpLatency(clean, 443, 1800) ?: measureTcpLatency(clean, 80, 1800)
    }
    if (ms != null) PingSample(seq, ms.roundToInt().coerceAtLeast(1), true)
    else PingSample(seq, 0, false)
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
            for (i in 0 until minOf(existing.length(), 19)) put(existing.getJSONObject(i))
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
                        o.optString("target", "8.8.8.8"),
                        o.optString("timestamp", "--"),
                        o.optInt("avgMs", 0),
                        o.optInt("lossPercent", 0),
                        o.optString("quality", "Good")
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
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        (System.nanoTime() - start) / 1_000_000.0
    } catch (_: Exception) {
        null
    }
}

private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
