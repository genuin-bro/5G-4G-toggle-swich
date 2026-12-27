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
                if (callActive) return

                // Keep the user's selected mode unchanged; Auto is only temporary.
                prefs.edit().putBoolean(KEY_CALL_ACTIVE, true).apply()
                val pending = goAsync()
                NetworkModeController.applyMode(
                    context.applicationContext,
                    NetworkModeController.MODE_AUTO
                ) {
                    pending.finish()
                }
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (!callActive) return

                // Restore the latest mode selected in Quick Settings during the call.
                val selectedMode = prefs.getInt(
                    "network_mode",
                    NetworkModeController.MODE_AUTO
                )
                val pending = goAsync()
                NetworkModeController.applyMode(context.applicationContext, selectedMode) {
                    prefs.edit().putBoolean(KEY_CALL_ACTIVE, false).apply()
                    pending.finish()
                }
            }
        }
    }

    private companion object {
        const val KEY_CALL_ACTIVE = "call_active"
    }
}
