package com.shululutechhub.netgrid

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SignalCellularAlt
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shululutechhub.netgrid.ui.screens.AnalyticsScreen
import com.shululutechhub.netgrid.ui.screens.DevicesScreen
import com.shululutechhub.netgrid.ui.screens.OverviewScreen
import com.shululutechhub.netgrid.ui.screens.PairingScreen
import com.shululutechhub.netgrid.ui.theme.*
import com.shululutechhub.netgrid.viewmodel.NetGridUiState
import com.shululutechhub.netgrid.viewmodel.NetGridViewModel

private enum class NetGridTab(val label: String, val icon: ImageVector) {
    Overview("Overview", Icons.Default.Home),
    Devices("Devices", Icons.Default.Devices),
    Analytics("Analytics", Icons.Default.BarChart),
    Pairing("Pairing", Icons.Default.Link)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashPrefs = getSharedPreferences("netgrid_crash", Context.MODE_PRIVATE)
        val previousCrash = crashPrefs.getString("last_crash", null)

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val stack = throwable.stackTraceToString().take(3000)
            crashPrefs.edit().putString("last_crash", stack).commit()
            defaultHandler?.uncaughtException(thread, throwable)
        }

        if (!previousCrash.isNullOrBlank()) {
            crashPrefs.edit().remove("last_crash").apply()
            showFallbackError("PREVIOUS CRASH LOG:\n\n$previousCrash")
            return
        }

        try {
            val viewModel = NetGridViewModel(applicationContext)
            setContent {
                NetGridTheme {
                    NetGridApp(viewModel = viewModel)
                }
            }
        } catch (e: Throwable) {
            showFallbackError("STARTUP CRASH:\n\n${e.stackTraceToString()}")
        }
    }

    private fun showFallbackError(message: String) {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(AndroidColor.parseColor("#0D1117"))
            setPadding(32, 64, 32, 32)
        }
        val tv = TextView(this).apply {
            text = message
            setTextColor(AndroidColor.parseColor("#F87171"))
            textSize = 13f
        }
        scroll.addView(tv)
        setContentView(scroll)
    }
}

@Composable
private fun NetGridApp(viewModel: NetGridViewModel) {
    val state by viewModel.uiState.collectAsState()
    var currentTab by remember { mutableStateOf(NetGridTab.Overview) }
    var showProfileSettings by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocalTelemetry(forceIsp = true)
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_PHONE_STATE
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = NgBackground,
            topBar = {
                NetGridSharedHeader(
                    state = state,
                    onProfileClick = { showProfileSettings = true },
                    onRefreshClick = { viewModel.refreshLocalTelemetry(forceIsp = true) },
                    onSearchClick = { currentTab = NetGridTab.Devices }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = NgSurface,
                    tonalElevation = 0.dp
                ) {
                    NetGridTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = NgQualityExcellent,
                                selectedTextColor = NgQualityExcellent,
                                unselectedIconColor = NgTextMuted,
                                unselectedTextColor = NgTextMuted,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (currentTab) {
                    NetGridTab.Overview -> OverviewScreen(
                        state = state,
                        onStartSpeedTest = { viewModel.startSpeedTest() }
                    )
                    NetGridTab.Devices -> DevicesScreen(
                        state = state,
                        onRefresh = { viewModel.refreshDevices() },
                        onBlock = { mac -> viewModel.blockDevice(mac) },
                        onUnblock = { mac -> viewModel.unblockDevice(mac) }
                    )
                    NetGridTab.Analytics -> AnalyticsScreen(state = state)
                    NetGridTab.Pairing -> PairingScreen(
                        state = state,
                        onEndpointChange = { viewModel.updateEndpoint(it) },
                        onCodeChange = { viewModel.updatePairingCode(it) },
                        onPairConnect = { viewModel.completePairing() },
                        onStartPairing = { viewModel.startPairing() },
                        onSyncStatus = { viewModel.syncAgentStatus() },
                        onScanDevices = { viewModel.refreshDevices() },
                        onUnpair = { viewModel.unpair() }
                    )
                }
            }
        }

        if (showProfileSettings) {
            UserProfileSettingsScreen(
                state = state,
                onClose = { showProfileSettings = false },
                onRefreshTelemetry = { viewModel.refreshLocalTelemetry(forceIsp = true) },
                onUnpair = { viewModel.unpair() }
            )
        }
    }
}

@Composable
private fun NetGridSharedHeader(
    state: NetGridUiState,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSearchClick: () -> Unit
) {
    val isWifi = state.wifiFactors.localIp.contains(".") &&
        state.wifiFactors.ssid != "Not Connected"
    val networkLabel = if (isWifi) state.wifiFactors.ssid else state.cellularFactors.carrierName

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NgBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(NgElevated)
                    .border(1.5.dp, NgQualityPoor.copy(alpha = 0.85f), CircleShape)
                    .clickable { onProfileClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile & Settings",
                    tint = NgTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onRefreshClick() }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isWifi) Icons.Default.Wifi else Icons.Default.SignalCellularAlt,
                    contentDescription = "Network",
                    tint = if (state.ispInfo.isOnline) NgQualityGood else NgTextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = networkLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = NgTextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        HorizontalDivider(color = NgBorder.copy(alpha = 0.6f), thickness = 1.dp)
    }
}

@Composable
private fun UserProfileSettingsScreen(
    state: NetGridUiState,
    onClose: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onUnpair: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("netgrid_user_prefs", Context.MODE_PRIVATE) }

    var userName by remember { mutableStateOf(prefs.getString("user_name", "NetGrid Admin") ?: "NetGrid Admin") }
    var userEmail by remember { mutableStateOf(prefs.getString("user_email", "shululutechhub@gmail.com") ?: "") }
    var deviceLabel by remember { mutableStateOf(prefs.getString("device_label", Build.MODEL ?: "Android Phone") ?: "Android Phone") }
    var autoScan by remember { mutableStateOf(prefs.getBoolean("auto_scan", true)) }
    var newDeviceAlert by remember { mutableStateOf(prefs.getBoolean("new_device_alert", true)) }
    var savedNotice by remember { mutableStateOf(false) }

    fun openSettings(action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    fun openRouterPage() {
        val gw = state.wifiFactors.gatewayIp
        val url = if (gw.contains(".")) "http://$gw" else "http://192.168.1.1"
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = NgBackground
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Profile & Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NgTextPrimary
                )
                IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = NgTextSecondary)
                }
            }
            HorizontalDivider(color = NgBorder.copy(alpha = 0.6f), thickness = 1.dp)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = NgSurface),
                        border = BorderStroke(1.dp, NgBorder),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(NgElevated)
                                        .border(2.dp, NgQualityPoor.copy(alpha = 0.85f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = NgTextPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = userName.ifBlank { "NetGrid User" },
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NgTextPrimary
                                    )
                                    Text(
                                        text = userEmail.ifBlank { "Tap below to add email" },
                                        fontSize = 12.sp,
                                        color = NgTextSecondary
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = userName,
                                onValueChange = {
                                    userName = it
                                    savedNotice = false
                                },
                                label = { Text("Full Name", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )

                            OutlinedTextField(
                                value = userEmail,
                                onValueChange = {
                                    userEmail = it
                                    savedNotice = false
                                },
                                label = { Text("Email", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )

                            OutlinedTextField(
                                value = deviceLabel,
                                onValueChange = {
                                    deviceLabel = it
                                    savedNotice = false
                                },
                                label = { Text("Device Name", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )

                            Button(
                                onClick = {
                                    prefs.edit()
                                        .putString("user_name", userName.trim())
                                        .putString("user_email", userEmail.trim())
                                        .putString("device_label", deviceLabel.trim())
                                        .apply()
                                    savedNotice = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NgQualityExcellent)
                            ) {
                                Text("Save User Details", fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            if (savedNotice) {
                                Text(
                                    text = "User details saved.",
                                    fontSize = 12.sp,
                                    color = NgQualityGood,
                                    fontWeight = FontWeight.Medium
                                )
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
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("App Settings", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NgTextPrimary)

                            SettingsToggleRow(
                                title = "Auto-Scan Network",
                                subtitle = "Scan Wi-Fi devices automatically on open",
                                checked = autoScan,
                                onCheckedChange = {
                                    autoScan = it
                                    prefs.edit().putBoolean("auto_scan", it).apply()
                                }
                            )

                            HorizontalDivider(color = NgBorder.copy(alpha = 0.5f))

                            SettingsToggleRow(
                                title = "New Device Alerts",
                                subtitle = "Highlight newly detected devices on LAN",
                                checked = newDeviceAlert,
                                onCheckedChange = {
                                    newDeviceAlert = it
                                    prefs.edit().putBoolean("new_device_alert", it).apply()
                                }
                            )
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
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(
                                text = "Network & System",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = NgTextPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )

                            SettingsActionRow(
                                icon = Icons.Default.Wifi,
                                title = "Wi-Fi Settings",
                                subtitle = state.wifiFactors.ssid,
                                onClick = { openSettings(Settings.ACTION_WIFI_SETTINGS) }
                            )
                            HorizontalDivider(color = NgBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Default.Bluetooth,
                                title = "Bluetooth Settings",
                                subtitle = "Manage paired Bluetooth devices",
                                onClick = { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
                            )
                            HorizontalDivider(color = NgBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Default.Router,
                                title = "Open Router Admin",
                                subtitle = state.wifiFactors.gatewayIp,
                                onClick = { openRouterPage() }
                            )
                            HorizontalDivider(color = NgBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Default.Refresh,
                                title = "Refresh Network Telemetry",
                                subtitle = "${state.ispInfo.displayName} • ${state.ispInfo.publicIp}",
                                onClick = {
                                    onRefreshTelemetry()
                                    onClose()
                                }
                            )
                        }
                    }
                }

                if (state.isPaired) {
                    item {
                        OutlinedButton(
                            onClick = { onUnpair() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NgQualityPoor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NgQualityPoor)
                        ) {
                            Text("Unpair NetGrid Agent", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("NetGrid v1.0", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = NgTextSecondary)
                        Text("Shululu TechHub", fontSize = 11.sp, color = NgTextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = NgTextPrimary)
            Text(subtitle, fontSize = 11.sp, color = NgTextMuted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = NgQualityExcellent
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NgQualityExcellent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = NgTextPrimary)
            Text(subtitle, fontSize = 11.sp, color = NgTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NgTextMuted, modifier = Modifier.size(18.dp))
    }
}
