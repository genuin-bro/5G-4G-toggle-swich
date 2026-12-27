package com.samajit.nettoggle

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.telephony.SubscriptionManager
import rikka.shizuku.Shizuku

object NetworkModeController {
    const val MODE_AUTO = 0
    const val MODE_NR_ONLY = 1
    const val MODE_WITHOUT_NR = 2

    private const val MASK_AUTO = "11001111101111111111"
    private const val MASK_NR_ONLY = "10000000000000000000"
    private const val MASK_WITHOUT_NR = "01001111101111111111"

    fun applyMode(context: Context, mode: Int, onComplete: (Boolean) -> Unit) {
        val shizukuReady = try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
        if (!shizukuReady) {
            onComplete(false)
            return
        }

        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (!SubscriptionManager.isValidSubscriptionId(subId)) {
            onComplete(false)
            return
        }

        val slotIndex = SubscriptionManager.getSlotIndex(subId)
        if (slotIndex == SubscriptionManager.INVALID_SIM_SLOT_INDEX) {
            onComplete(false)
            return
        }

        val mask = when (mode) {
            MODE_NR_ONLY -> MASK_NR_ONLY
            MODE_WITHOUT_NR -> MASK_WITHOUT_NR
            else -> MASK_AUTO
        }
        val command = "cmd phone set-allowed-network-types-for-users -s $slotIndex $mask"
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(false)
            .version(1)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val success = try {
                    binder?.let { IShellService.Stub.asInterface(it) }
                        ?.runCommand(command) == true
                } catch (_: Exception) {
                    false
                }

                try {
                    Shizuku.unbindUserService(args, this, true)
                } catch (_: Exception) {
                    // The user service may already have disconnected.
                }
                onComplete(success)
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }

        try {
            Shizuku.bindUserService(args, connection)
        } catch (_: Exception) {
            onComplete(false)
        }
    }
}
