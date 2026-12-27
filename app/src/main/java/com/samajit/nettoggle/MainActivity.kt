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
    private var dashboardVisible = false
    private var latestModeRequest = 0

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED && isShizukuGranted()) {
            showDashboard()
        } else {
            showSetup("Permission not granted. Please allow SignalSwitch in the Shizuku prompt.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        if (isShizukuGranted()) showDashboard() else showSetup()
    }

    private fun isShizukuGranted(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    private fun showSetup(message: String? = null) {
        dashboardVisible = false
        setContentView(R.layout.activity_setup)
        val status = findViewById<TextView>(R.id.txtSetupStatus)
        val button = findViewById<Button>(R.id.btnSetupShizuku)
        updateSetupStatus(status, message)
        button.setOnClickListener {
            if (!Shizuku.pingBinder()) {
                updateSetupStatus(status, "Shizuku is not running. Open the Shizuku app, start its service, then return here.")
                return@setOnClickListener
            }
            try {
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    showDashboard()
                } else {
                    button.isEnabled = false
                    button.text = "Waiting for permission…"
                    Shizuku.requestPermission(requestCodeShizuku)
                }
            } catch (_: Exception) {
                updateSetupStatus(status, "Couldn't contact Shizuku. Restart its service and try again.")
            }
        }
    }

    private fun updateSetupStatus(view: TextView, message: String? = null) {
        val running = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        val granted = isShizukuGranted()
        view.text = message ?: when {
            granted -> "✓  Shizuku permission granted"
            running -> "Shizuku is running. Tap below to grant SignalSwitch permission."
            else -> "Shizuku service not detected. Start Shizuku to continue."
        }
        view.setTextColor(getColor(if (granted) android.R.color.holo_green_light else android.R.color.white))
    }

    private fun showDashboard() {
        if (dashboardVisible) return
        dashboardVisible = true
        setContentView(R.layout.activity_main)

        val status = findViewById<TextView>(R.id.txtStatus)
        val currentMode = findViewById<TextView>(R.id.txtCurrentMode)
        val description = findViewById<TextView>(R.id.txtModeDescription)
        val buttons = listOf(findViewById<Button>(R.id.btnAuto), findViewById(R.id.btn5g), findViewById(R.id.btn4g))
        val callSwitch = findViewById<SwitchCompat>(R.id.switchCallAutomation)

        buttons[0].setOnClickListener { selectMode(NetworkModeController.MODE_AUTO, status, currentMode, description, buttons) }
        buttons[1].setOnClickListener { selectMode(NetworkModeController.MODE_NR_ONLY, status, currentMode, description, buttons) }
        buttons[2].setOnClickListener { selectMode(NetworkModeController.MODE_WITHOUT_NR, status, currentMode, description, buttons) }

        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        callSwitch.isChecked = prefs.getBoolean("call_automation_enabled", true)
        callSwitch.setOnCheckedChangeListener { _, enabled ->
            prefs.edit().putBoolean("call_automation_enabled", enabled).apply()
        }
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), requestCodePhoneState)
        }
        status.text = "● Shizuku connected · Network controls ready"
        renderMode(prefs.getInt("network_mode", NetworkModeController.MODE_AUTO), currentMode, description, buttons)
    }

    private fun selectMode(
        mode: Int,
        status: TextView,
        currentMode: TextView,
        description: TextView,
        buttons: List<Button>
    ) {
        if (!isShizukuGranted()) {
            status.text = "Shizuku connection lost. Reopen the app to reconnect."
            return
        }
        val prefs = getSharedPreferences("net_toggle_prefs", MODE_PRIVATE)
        val previous = prefs.getInt("network_mode", NetworkModeController.MODE_AUTO)
        prefs.edit().putInt("network_mode", mode).apply()
        renderMode(mode, currentMode, description, buttons)

        if (prefs.getBoolean("call_active", false)) {
            status.text = "Call active · ${modeName(mode)} will be restored after the call."
            return
        }
        val requestId = ++latestModeRequest
        status.text = "Applying ${modeName(mode)}…"
        NetworkModeController.applyMode(this, mode) { success ->
            runOnUiThread {
                if (requestId != latestModeRequest) return@runOnUiThread
                if (success) {
                    status.text = "✓  ${modeName(mode)} command sent successfully"
                } else {
                    prefs.edit().putInt("network_mode", previous).apply()
                    renderMode(previous, currentMode, description, buttons)
                    status.text = "Switch failed. Check Shizuku, SIM and carrier support."
                }
            }
        }
    }

    private fun renderMode(mode: Int, title: TextView, description: TextView, buttons: List<Button>) {
        val names = listOf("Auto", "5G only", "4G")
        val descriptions = listOf(
            "Automatically use all network types supported by your phone and carrier.",
            "5G NR-only. Some NSA networks require LTE as an anchor and may lose service.",
            "LTE and legacy networks. 5G NR is disabled."
        )
        title.text = names.getOrElse(mode) { "Auto" }
        description.text = descriptions.getOrElse(mode) { descriptions[0] }
        buttons.forEachIndexed { index, button ->
            button.alpha = if (index == mode) 1f else 0.58f
            button.isSelected = index == mode
        }
    }

    private fun modeName(mode: Int) = when (mode) {
        NetworkModeController.MODE_NR_ONLY -> "5G"
        NetworkModeController.MODE_WITHOUT_NR -> "4G"
        else -> "Auto"
    }

    override fun onResume() {
        super.onResume()
        if (!isShizukuGranted()) {
            if (dashboardVisible) showSetup("Shizuku permission is missing. Grant it to continue.")
            else if (!isFinishing) {
                val status = findViewById<TextView?>(R.id.txtSetupStatus)
                if (status != null) updateSetupStatus(status)
            }
        } else if (!dashboardVisible) {
            showDashboard()
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }
}