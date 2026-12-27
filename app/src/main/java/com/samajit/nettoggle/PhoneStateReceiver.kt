package com.samajit.nettoggle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prefs = context.getSharedPreferences("net_toggle_prefs", Context.MODE_PRIVATE)
        val callActive = prefs.getBoolean(KEY_CALL_ACTIVE, false)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING,
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (!prefs.getBoolean(KEY_CALL_AUTOMATION, true) || callActive) return
                prefs.edit().putBoolean(KEY_CALL_ACTIVE, true).apply()
                val pendingResult = goAsync()
                NetworkModeController.applyMode(context.applicationContext, NetworkModeController.MODE_AUTO) { success ->
                    if (!success) prefs.edit().putBoolean(KEY_CALL_ACTIVE, false).apply()
                    pendingResult.finish()
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (!callActive) return
                val selectedMode = prefs.getInt("network_mode", NetworkModeController.MODE_AUTO)
                val pendingResult = goAsync()
                NetworkModeController.applyMode(context.applicationContext, selectedMode) {
                    prefs.edit().putBoolean(KEY_CALL_ACTIVE, false).apply()
                    pendingResult.finish()
                }
            }
        }
    }

    private companion object {
        const val KEY_CALL_ACTIVE = "call_active"
        const val KEY_CALL_AUTOMATION = "call_automation_enabled"
    }
}