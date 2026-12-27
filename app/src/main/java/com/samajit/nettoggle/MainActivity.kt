package com.samajit.nettoggle

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {
    private val requestCodeShizuku = 100
    private val requestCodePhoneState = 101
    private lateinit var txtStatus: TextView
    private lateinit var txtCurrentMode: TextView
    private lateinit var txtModeDescription: TextView
    private lateinit var modeButtons: List<Button>
    private lateinit var callAutomationSwitch: SwitchCompat
    private var latestModeRequest = 0

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        refreshDashboard(if (grantResult == PackageManager.PERMISSION_GRANTED)
            "Shizuku permission granted." else "Shizuku permission denied.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        txtStatus = findViewById(R.id.txtStatus)
        txtCurrentMode = findViewById(R.id.txtCurrentMode)
        txtModeDescription = findViewById(R.id.txtModeDescription)
        modeButtons = listOf(findViewById(R.id.btnAuto), findViewById(R.id.btn5g), findViewById(R.id.btn4g))
        callAutomationSwitch = findViewById(R.id.switchCallAutomation)

        modeButtons[0].setOnClickListener { selectMode(NetworkModeController.MODE_AUTO) }
        modeButtons[1].setOnClickListener { selectMode(NetworkModeController.MODE_NR_ONLY) }
        modeButtons[2].setOnClickListener { selectMode(NetworkModeController.MODE_WITHOUT_NR) }
        findViewById<Button>(R.id.btnGrantPermission).setOnClickListener { connectShizuku() }

        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        callAutomationSwitch.isChecked = prefs.getBoolean("call_automation_enabled", true)
        callAutomationSwitch.setOnCheckedChangeListener { _, enabled ->
            prefs.edit().putBoolean("call_automation_enabled", enabled).apply()
        }
        Shizuku.addRequestPermissionResultListener(permissionListener)
        refreshDashboard()
    }

    private fun selectMode(mode: Int) {
        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        val previous = prefs.getInt("network_mode", NetworkModeController.MODE_AUTO)
        if (!isShizukuReady()) {
            txtStatus.text = "Start Shizuku and grant SignalSwitch permission first."
            return
        }
        prefs.edit().putInt("network_mode", mode).apply()
        renderMode(mode)
        if (prefs.getBoolean("call_active", false)) {
            txtStatus.text = "Call in progress — Auto stays active. ${modeName(mode)} will be restored after the call."
            return
        }
        val requestId = ++latestModeRequest
        txtStatus.text = "Switching network to ${modeName(mode)}…"
        NetworkModeController.applyMode(this, mode) { success ->
            runOnUiThread {
                if (requestId != latestModeRequest) return@runOnUiThread
                if (!success) {
                    prefs.edit().putInt("network_mode", previous).apply()
                    renderMode(previous)
                    txtStatus.text = "Network change failed. Check Shizuku, SIM and carrier support."
                } else {
                    txtStatus.text = "Network mode command sent successfully."
                }
            }
        }
    }

    private fun connectShizuku() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), requestCodePhoneState)
            return
        }
        if (!Shizuku.pingBinder()) {
            txtStatus.text = "Shizuku is not running. Open Shizuku and start its service."
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            refreshDashboard("All permissions are ready.")
        } else {
            Shizuku.requestPermission(requestCodeShizuku)
        }
    }

    private fun isShizukuReady(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    private fun refreshDashboard(message: String? = null) {
        val phonePermission = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        txtStatus.text = message ?: when {
            !phonePermission -> "Phone permission needed for automatic call switching."
            !Shizuku.pingBinder() -> "Shizuku is not running. Start it to enable network controls."
            !isShizukuReady() -> "Shizuku is connected. Tap Connect to grant app permission."
            else -> "Connected to Shizuku. Network controls are ready."
        }
        val mode = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
            .getInt("network_mode", NetworkModeController.MODE_AUTO)
        renderMode(mode)
    }

    private fun renderMode(mode: Int) {
        val names = listOf("Auto", "5G only", "4G")
        val descriptions = listOf(
            "Auto selects all network types supported by your phone and carrier.",
            "5G NR-only. Some NSA 5G networks need LTE as an anchor and may lose service in this mode.",
            "LTE and legacy networks. 5G NR is disabled."
        )
        txtCurrentMode.text = names.getOrElse(mode) { "Auto" }
        txtModeDescription.text = descriptions.getOrElse(mode) { descriptions[0] }
        modeButtons.forEachIndexed { index, button ->
            button.alpha = if (index == mode) 1f else 0.62f
            button.isSelected = index == mode
        }
    }

    private fun modeName(mode: Int): String = when (mode) {
        NetworkModeController.MODE_NR_ONLY -> "5G"
        NetworkModeController.MODE_WITHOUT_NR -> "4G"
        else -> "Auto"
    }

    @Deprecated("Retained for compatibility with this Activity permission flow")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestCodePhoneState) refreshDashboard()
    }

    override fun onResume() {
        super.onResume()
        if (::txtStatus.isInitialized) refreshDashboard()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }
}