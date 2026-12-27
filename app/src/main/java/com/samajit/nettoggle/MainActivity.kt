package com.samajit.nettoggle

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

private val Night = Color(0xFF080E1C)
private val Panel = Color(0xFF121F35)
private val PanelAlt = Color(0xFF192944)
private val Cyan = Color(0xFF39D8F2)
private val Violet = Color(0xFF9A7BFF)
private val Mint = Color(0xFF55E6A5)
private val TextMain = Color(0xFFF4F7FF)
private val TextMuted = Color(0xFF9EAFCA)

class MainActivity : ComponentActivity() {
    private val shizukuGranted = mutableStateOf(false)
    private val shizukuRunning = mutableStateOf(false)
    private val setupMessage = mutableStateOf<String?>(null)
    private val dashboardStatus = mutableStateOf("Your network is ready.")
    private val selectedMode = mutableIntStateOf(NetworkModeController.MODE_AUTO)
    private val callAutomation = mutableStateOf(true)
    private var latestModeRequest = 0
    private val permissionRequestCode = 100
    private val phonePermissionRequestCode = 101

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        refreshShizukuState()
        if (result == PackageManager.PERMISSION_GRANTED && shizukuGranted.value) {
            setupMessage.value = null
            dashboardStatus.value = "Shizuku connected · Network controls ready"
        } else {
            setupMessage.value = "Permission wasn't granted. Allow SignalSwitch in the Shizuku prompt."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        selectedMode.intValue = prefs.getInt("network_mode", NetworkModeController.MODE_AUTO)
        callAutomation.value = prefs.getBoolean("call_automation_enabled", true) &&
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        refreshShizukuState()

        setContent {
            SignalSwitchTheme {
                SignalSwitchApp(
                    granted = shizukuGranted.value,
                    running = shizukuRunning.value,
                    setupMessage = setupMessage.value,
                    status = dashboardStatus.value,
                    selectedMode = selectedMode.intValue,
                    callAutomation = callAutomation.value,
                    onConnect = ::connectShizuku,
                    onModeSelected = ::selectMode,
                    onCallAutomationChanged = { enabled ->
                        if (!enabled) {
                            callAutomation.value = false
                            prefs.edit().putBoolean("call_automation_enabled", false).apply()
                            dashboardStatus.value = "Call automation is off."
                        } else if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                            callAutomation.value = true
                            prefs.edit().putBoolean("call_automation_enabled", true).apply()
                            dashboardStatus.value = "Call automation enabled."
                        } else {
                            requestPermissions(
                                arrayOf(Manifest.permission.READ_PHONE_STATE),
                                phonePermissionRequestCode
                            )
                        }
                    }
                )
            }
        }
    }

    private fun refreshShizukuState() {
        shizukuRunning.value = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        shizukuGranted.value = try {
            shizukuRunning.value && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
    }

    private fun connectShizuku() {
        refreshShizukuState()
        if (!shizukuRunning.value) {
            setupMessage.value = "Shizuku isn't running yet. Open Shizuku, start its service, then return here."
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshShizukuState()
                setupMessage.value = null
            } else {
                Shizuku.requestPermission(permissionRequestCode)
            }
        } catch (_: Exception) {
            setupMessage.value = "Couldn't contact Shizuku. Restart its service and try again."
        }
    }

    private fun selectMode(mode: Int) {
        refreshShizukuState()
        if (!shizukuGranted.value) {
            dashboardStatus.value = "Shizuku connection lost. Reconnect to continue."
            return
        }
        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        val previous = selectedMode.intValue
        selectedMode.intValue = mode
        prefs.edit().putInt("network_mode", mode).apply()

        if (prefs.getBoolean("call_active", false)) {
            dashboardStatus.value = "Call active · ${modeName(mode)} will be restored when it ends."
            return
        }

        val requestId = ++latestModeRequest
        dashboardStatus.value = "Applying ${modeName(mode)}…"
        NetworkModeController.applyMode(this, mode) { success ->
            runOnUiThread {
                if (requestId != latestModeRequest) return@runOnUiThread
                if (success) {
                    dashboardStatus.value = "✓  ${modeName(mode)} command sent successfully"
                } else {
                    selectedMode.intValue = previous
                    prefs.edit().putInt("network_mode", previous).apply()
                    dashboardStatus.value = "Switch failed. Check Shizuku, SIM and carrier support."
                }
            }
        }
    }

    private fun modeName(mode: Int) = when (mode) {
        NetworkModeController.MODE_NR_ONLY -> "5G"
        NetworkModeController.MODE_WITHOUT_NR -> "4G"
        else -> "Auto"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == phonePermissionRequestCode) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            callAutomation.value = granted
            getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
                .edit().putBoolean("call_automation_enabled", granted).apply()
            dashboardStatus.value = if (granted) {
                "Call automation enabled · Auto will be used during calls."
            } else {
                "Phone permission denied · call automation remains off."
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshShizukuState()
        val phoneGranted = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (!phoneGranted && callAutomation.value) {
            callAutomation.value = false
            getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
                .edit().putBoolean("call_automation_enabled", false).apply()
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }
}

@Composable
private fun SignalSwitchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Violet,
            secondary = Cyan,
            background = Night,
            surface = Panel,
            onPrimary = Night,
            onBackground = TextMain,
            onSurface = TextMain
        ),
        content = content
    )
}

@Composable
private fun SignalSwitchApp(
    granted: Boolean,
    running: Boolean,
    setupMessage: String?,
    status: String,
    selectedMode: Int,
    callAutomation: Boolean,
    onConnect: () -> Unit,
    onModeSelected: (Int) -> Unit,
    onCallAutomationChanged: (Boolean) -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Night) {
        AnimatedContent(
            targetState = granted,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "permission-dashboard"
        ) { hasPermission ->
            if (hasPermission) {
                DashboardScreen(selectedMode, status, callAutomation, onModeSelected, onCallAutomationChanged)
            } else {
                SetupScreen(running, setupMessage, onConnect)
            }
        }
    }
}

@Composable
private fun SetupScreen(running: Boolean, message: String?, onConnect: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF101D35), Night, Color(0xFF101426)))
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(70.dp))
            BrandMark(size = 116)
            Spacer(Modifier.height(22.dp))
            Text("SIGNALSWITCH", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.height(12.dp))
            Text("Take control of\nyour network.", color = TextMain, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("A smarter way to switch between Auto, 5G and 4G.", color = TextMuted, fontSize = 15.sp)
            Spacer(Modifier.height(34.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(22.dp)) {
                    Text("ONE-TIME SETUP", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NetworkCell, contentDescription = null, tint = Cyan, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Connect Shizuku", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("SignalSwitch needs Shizuku permission to apply network-mode changes. Start Shizuku, then grant access below.", color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(20.dp))
                    StatusPill(
                        text = when {
                            message != null -> message
                            running -> "Shizuku is running · permission required"
                            else -> "Shizuku service not detected"
                        },
                        positive = running && message == null
                    )
                    Spacer(Modifier.height(18.dp))
                    GradientButton(text = if (running) "Grant Shizuku permission" else "Check Shizuku connection", onClick = onConnect)
                    Spacer(Modifier.height(12.dp))
                    Text("No root required. Shizuku must remain active while you use network controls.", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("PRIVATE BY DESIGN  •  NO ROOT  •  NETWORK CONTROL", color = TextMuted, fontSize = 10.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun DashboardScreen(
    selectedMode: Int,
    status: String,
    callAutomation: Boolean,
    onModeSelected: (Int) -> Unit,
    onCallAutomationChanged: (Boolean) -> Unit
) {
    val modes = listOf(
        Triple(NetworkModeController.MODE_AUTO, "AUTO", "All supported networks"),
        Triple(NetworkModeController.MODE_NR_ONLY, "5G", "NR-only"),
        Triple(NetworkModeController.MODE_WITHOUT_NR, "4G", "LTE + legacy")
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1930), Night)))
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(size = 48)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("SignalSwitch", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("SMART NETWORK CONTROL", color = TextMuted, fontSize = 9.sp, letterSpacing = 1.5.sp)
            }
            StatusPill("SHIZUKU READY", true)
        }
        Spacer(Modifier.height(30.dp))
        Text("Your network.\nYour control.", color = TextMain, fontSize = 33.sp, lineHeight = 39.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Switch your preferred mobile network in one tap.", color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(26.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("CURRENT MODE", color = TextMuted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (selectedMode) {
                            NetworkModeController.MODE_NR_ONLY -> "5G"
                            NetworkModeController.MODE_WITHOUT_NR -> "4G"
                            else -> "Auto"
                        },
                        color = TextMain, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0x2239D8F2)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Cyan, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(status, color = if (status.startsWith("✓")) Mint else TextMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(26.dp))
        SectionLabel("CHOOSE NETWORK")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            modes.forEach { (mode, title, subtitle) ->
                ModeCard(
                    modifier = Modifier.weight(1f),
                    title = title,
                    subtitle = subtitle,
                    selected = selectedMode == mode,
                    onClick = { onModeSelected(mode) }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = Violet)
                    Spacer(Modifier.width(9.dp))
                    Text("CALL AUTOMATION", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use Auto during calls", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Restore your selected mode after the call.", color = TextMuted, fontSize = 12.sp)
                    }
                    Switch(checked = callAutomation, onCheckedChange = onCallAutomationChanged)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PanelAlt)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("QUICK SETTINGS TILE", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Text("Add SignalSwitch to your Quick Settings panel for instant access without opening the app.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("5G NR-only may lose service on NSA networks that require an LTE anchor.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun ModeCard(modifier: Modifier, title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val accent = if (selected) Cyan else TextMuted
    Column(
        modifier = modifier.clip(RoundedCornerShape(22.dp))
            .background(if (selected) Color(0xFF17354B) else Panel)
            .border(1.dp, if (selected) Cyan.copy(alpha = 0.75f) else Color(0xFF263650), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick).padding(vertical = 18.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = Mint, modifier = Modifier.size(18.dp))
        else Spacer(Modifier.height(18.dp))
        Spacer(Modifier.height(7.dp))
        Text(title, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = TextMuted, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun BrandMark(size: Int) {
    Box(
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(size.dp * 0.28f))
            .background(Brush.linearGradient(listOf(Color(0xFF164A73), Color(0xFF432D78), Color(0xFF0D2038))))
            .border(1.dp, Cyan.copy(alpha = 0.5f), RoundedCornerShape(size.dp * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.NetworkCell, contentDescription = "SignalSwitch network mark", tint = Cyan, modifier = Modifier.size(size.dp * 0.58f))
        Box(Modifier.align(Alignment.BottomEnd).padding((size * 0.13f).dp).size((size * 0.20f).dp).clip(CircleShape).background(Violet))
    }
}

@Composable
private fun StatusPill(text: String, positive: Boolean) {
    val color = if (positive) Mint else Color(0xFFFFC36B)
    Row(
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(50)).padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = TextMuted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun GradientButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color(0xFF100D22))
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
