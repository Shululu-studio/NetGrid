package com.shululutechhub.netgrid.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.models.LanDevice
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.utils.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import kotlinx.coroutines.launch

private data class ScannedBluetoothItem(
    val name: String,
    val address: String,
    val rssi: Int?,
    val isPaired: Boolean
)

@SuppressLint("MissingPermission")
@Composable
fun PairingScreen(
    state: NetGridUiState,
    onScanDevices: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }
    val localDeviceLabel = remember {
        prefs.getString("device_label", Build.MODEL ?: "This Phone") ?: (Build.MODEL ?: "This Phone")
    }

    var selectedMode by remember { mutableStateOf("WiFi") }
    var reverseSort by remember { mutableStateOf(false) }

    // Wi-Fi Discovery states
    var nearbyWifis by remember { mutableStateOf<List<NearbyWifiNetwork>>(emptyList()) }
    var deepDevices by remember { mutableStateOf<List<LanDevice>>(emptyList()) }
    var isScanningWifi by remember { mutableStateOf(false) }

    // Bluetooth Discovery states (ndani ya app)
    val btAdapter = remember {
        try {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        } catch (_: Exception) {
            null
        }
    }
    var btEnabled by remember { mutableStateOf(btAdapter?.isEnabled == true) }
    var isScanningBt by remember { mutableStateOf(false) }
    var pairedBtList by remember { mutableStateOf<List<ScannedBluetoothItem>>(emptyList()) }
    var nearbyBtList by remember { mutableStateOf<List<ScannedBluetoothItem>>(emptyList()) }

    fun loadPairedBluetooth() {
        btEnabled = try { btAdapter?.isEnabled == true } catch (_: Exception) { false }
        if (!btEnabled) {
            pairedBtList = emptyList()
            return
        }
        pairedBtList = try {
            btAdapter?.bondedDevices.orEmpty().map { d ->
                ScannedBluetoothItem(
                    name = d.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
                    address = d.address ?: "--",
                    rssi = null,
                    isPaired = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun startBluetoothScanInApp() {
        loadPairedBluetooth()
        if (!btEnabled) return
        try {
            nearbyBtList = emptyList()
            if (btAdapter?.isDiscovering == true) btAdapter.cancelDiscovery()
            val started = btAdapter?.startDiscovery() == true
            isScanningBt = started
        } catch (_: Exception) {
            isScanningBt = false
        }
    }

    // Receiver ya Bluetooth Discovery ndani ya app
    DisposableEffect(selectedMode) {
        if (selectedMode != "Bluetooth") {
            onDispose { }
        } else {
            loadPairedBluetooth()
            val receiver = object : BroadcastReceiver() {
                @Suppress("DEPRECATION")
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        BluetoothDevice.ACTION_FOUND -> {
                            val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                            val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                                .takeIf { it != Short.MIN_VALUE }?.toInt()
                            val addr = dev.address ?: return
                            val name = try { dev.name?.takeIf { it.isNotBlank() } } catch (_: Exception) { null } ?: "Bluetooth Device"
                            val item = ScannedBluetoothItem(name, addr, rssi, isPaired = false)
                            if (nearbyBtList.none { it.address == addr }) {
                                nearbyBtList = nearbyBtList + item
                            }
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            isScanningBt = false
                        }
                        BluetoothAdapter.ACTION_STATE_CHANGED -> {
                            loadPairedBluetooth()
                        }
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    context.registerReceiver(receiver, filter)
                }
            } catch (_: Exception) {
            }
            onDispose {
                try {
                    btAdapter?.cancelDiscovery()
                } catch (_: Exception) {
                }
                try {
                    context.unregisterReceiver(receiver)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun triggerWifiRefresh() {
        onScanDevices()
        nearbyWifis = scanNearbyWifiNetworks(context)
        if (!isScanningWifi) {
            scope.launch {
                isScanningWifi = true
                try {
                    deepDevices = deepScanLanDevices(
                        context = context,
                        gatewayIp = state.wifiFactors.gatewayIp,
                        localIp = state.wifiFactors.localIp,
                        localDeviceLabel = localDeviceLabel
                    )
                } finally {
                    isScanningWifi = false
                }
            }
        }
    }

    LaunchedEffect(selectedMode) {
        if (selectedMode == "WiFi") {
            nearbyWifis = scanNearbyWifiNetworks(context)
            if (deepDevices.isEmpty() && state.wifiFactors.localIp.contains(".")) {
                triggerWifiRefresh()
            }
        }
    }

    fun openWifiConnectPanel() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    fun openBluetoothEnable() {
        try {
            context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    val mergedLanDevices = remember(deepDevices, state.devices, reverseSort) {
        val byIp = LinkedHashMap<String, LanDevice>()
        state.devices.forEach { byIp[it.ip] = it }
        deepDevices.forEach { d ->
            val existing = byIp[d.ip]
            if (existing == null || existing.name == existing.ip || existing.name.startsWith("Device ")) {
                byIp[d.ip] = d
            }
        }
        val list = byIp.values.sortedBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 999 }
        if (reverseSort) list.reversed() else list
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NgBackground)
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(Modifier.height(12.dp))

            // Swichi ya WiFi / Bluetooth
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NgSurface),
                border = BorderStroke(1.dp, NgBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(5.dp)) {
                    DiscoveryModeToggle(
                        label = "WiFi",
                        icon = Icons.Default.Wifi,
                        selected = selectedMode == "WiFi",
                        onClick = { selectedMode = "WiFi" },
                        modifier = Modifier.weight(1f)
                    )
                    DiscoveryModeToggle(
                        label = "Bluetooth",
                        icon = Icons.Default.Bluetooth,
                        selected = selectedMode == "Bluetooth",
                        onClick = { selectedMode = "Bluetooth" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedMode == "Bluetooth") {
                if (!btEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Devices,
                            contentDescription = null,
                            tint = NgQualityExcellent.copy(alpha = 0.55f),
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(Modifier.height(20.dp))
                        Text("Bluetooth Disabled", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Enable Bluetooth to scan and list nearby devices directly inside NetGrid.",
                            fontSize = 14.sp,
                            color = NgTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(28.dp))
                        Button(
                            onClick = { openBluetoothEnable() },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                        ) {
                            Text("Enable Bluetooth", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                } else {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { startBluetoothScanInApp() },
                        enabled = !isScanningBt,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                    ) {
                        Icon(Icons.Default.BluetoothSearching, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isScanningBt) "Scanning Bluetooth..." else "Scan Nearby Bluetooth",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    if (isScanningBt) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                            color = NgQualityExcellent,
                            trackColor = NgElevated
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            Text("Nearby Devices (${nearbyBtList.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                            Spacer(Modifier.height(6.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = NgSurface),
                                border = BorderStroke(1.dp, NgBorder),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (nearbyBtList.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (isScanningBt) "Listening for nearby Bluetooth devices..." else "Tap Scan Nearby Bluetooth above.",
                                            fontSize = 13.sp,
                                            color = NgTextSecondary
                                        )
                                    }
                                } else {
                                    Column {
                                        nearbyBtList.forEachIndexed { idx, item ->
                                            BluetoothDeviceRow(item)
                                            if (idx < nearbyBtList.lastIndex) {
                                                HorizontalDivider(color = NgBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text("Paired Devices (${pairedBtList.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                            Spacer(Modifier.height(6.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = NgSurface),
                                border = BorderStroke(1.dp, NgBorder),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (pairedBtList.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                                        Text("No paired Bluetooth devices found.", fontSize = 13.sp, color = NgTextSecondary)
                                    }
                                } else {
                                    Column {
                                        pairedBtList.forEachIndexed { idx, item ->
                                            BluetoothDeviceRow(item)
                                            if (idx < pairedBtList.lastIndex) {
                                                HorizontalDivider(color = NgBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 86.dp)
                ) {
                    // Sehemu ya Ku-connect Wi-Fi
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
                                    Text("Available Wi-Fi (${nearbyWifis.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                                    Button(
                                        onClick = { openWifiConnectPanel() },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("Connect Wi-Fi", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }

                                if (nearbyWifis.isEmpty()) {
                                    Text("Tap Connect Wi-Fi to join or switch networks.", fontSize = 12.sp, color = NgTextMuted)
                                } else {
                                    nearbyWifis.take(5).forEachIndexed { idx, net ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { openWifiConnectPanel() }
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Wifi, contentDescription = null, tint = NgQualityGood, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(net.ssid, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = NgTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${net.band} • ${net.rssiDbm} dBm", fontSize = 11.sp, color = NgTextMuted)
                                            }
                                            Icon(
                                                imageVector = if (net.isSecured) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = null,
                                                tint = NgTextMuted,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        if (idx < minOf(nearbyWifis.size, 5) - 1) {
                                            HorizontalDivider(color = NgBorder.copy(alpha = 0.45f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Orodha ya vifaa kwenye Wi-Fi
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Devices (${mergedLanDevices.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)
                            IconButton(onClick = { reverseSort = !reverseSort }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Default.SwapVert, contentDescription = "Sort", tint = NgTextSecondary, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = NgSurface),
                            border = BorderStroke(1.dp, NgBorder),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (mergedLanDevices.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("Tap Searching Network below to discover devices.", fontSize = 13.sp, color = NgTextSecondary)
                                }
                            } else {
                                Column {
                                    mergedLanDevices.forEachIndexed { index, device ->
                                        val friendly = resolveFriendlyDeviceName(device, localDeviceLabel)
                                        DiscoveryDeviceRow(displayName = friendly, device = device)
                                        if (index < mergedLanDevices.lastIndex) {
                                            HorizontalDivider(color = NgBorder.copy(alpha = 0.55f), modifier = Modifier.padding(horizontal = 14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedMode == "WiFi") {
            val activeScan = isScanningWifi || state.isScanningLan
            Surface(
                onClick = { triggerWifiRefresh() },
                shape = RoundedCornerShape(50),
                color = NgElevated,
                border = BorderStroke(1.dp, NgBorder),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeScan) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.2.dp, color = NgQualityExcellent)
                    } else {
                        Icon(Icons.Default.Radar, contentDescription = null, tint = NgQualityExcellent, modifier = Modifier.size(18.dp))
                    }
                    Text("Searching Network...", fontSize = 14.sp, color = NgTextSecondary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun BluetoothDeviceRow(item: ScannedBluetoothItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Bluetooth,
            contentDescription = null,
            tint = if (item.isPaired) NgQualityExcellent else NgCyanAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NgTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.address, fontSize = 11.sp, color = NgTextMuted)
        }
        if (item.rssi != null) {
            Text("${item.rssi} dBm", fontSize = 12.sp, color = NgQualityGood, fontWeight = FontWeight.SemiBold)
        } else if (item.isPaired) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(NgQualityExcellent.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("Paired", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = NgQualityExcellent)
            }
        }
    }
}

@Composable
private fun DiscoveryModeToggle(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NgBackground else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) NgQualityExcellent else NgTextSecondary, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) NgQualityExcellent else NgTextSecondary
        )
    }
}

@Composable
private fun DiscoveryDeviceRow(displayName: String, device: LanDevice) {
    val isGateway = device.type.equals("Router", true) ||
        device.name.contains("Router", true) ||
        device.ip.endsWith(".1")
    val isMe = device.mac == "LOCAL-PHONE" || device.name.contains("This Phone", true)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = when {
                isMe -> Icons.Default.Smartphone
                isGateway -> Icons.Default.Router
                else -> Icons.Default.Devices
            },
            contentDescription = null,
            tint = if (isMe) NgQualityExcellent else if (isGateway) NgCyanAccent else NgTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = displayName,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = NgTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isGateway || isMe) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NgQualityExcellent.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isGateway) "Gateway" else "Me",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgQualityExcellent
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(device.ip, fontSize = 13.sp, color = NgTextSecondary)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NgTextMuted, modifier = Modifier.size(18.dp))
    }
}
