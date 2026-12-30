package com.shululutechhub.netgrid

import android.Manifest
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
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

    Scaffold(
        containerColor = NgBackground,
        topBar = {
            NetGridSharedHeader(
                state = state,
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
}

@Composable
private fun NetGridSharedHeader(
    state: NetGridUiState,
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
                    .border(1.5.dp, NgQualityPoor.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile",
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
