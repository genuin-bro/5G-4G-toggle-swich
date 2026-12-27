package com.samajit.nettoggle

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.telephony.SubscriptionManager
import rikka.shizuku.Shizuku

class NetworkToggleTileService : TileService() {
    private val prefsName = "net_toggle_prefs"
    private val keyMode = "network_mode"

    // Android's cmd phone command expects a binary NETWORK_TYPES_BITMASK.
    private val maskAuto = "11001111101111111111"
    private val mask5G = "10000000000000000000"
    private val mask4G = "01001111101111111111"

    override fun onStartListening() {
        super.onStartListening()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.label = "5G Toggle"
            qsTile.subtitle = "Requires Android 13+"
            qsTile.updateTile()
            return
        }
        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.label = "5G Toggle"
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }
        updateTile(getSharedPreferences(prefsName, MODE_PRIVATE).getInt(keyMode, 0))
    }

    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = "Requires Android 13+"
            qsTile.updateTile()
            return
        }

        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }

        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (!SubscriptionManager.isValidSubscriptionId(subId)) {
            qsTile.subtitle = "No active data SIM"
            qsTile.updateTile()
            return
        }

        // The -s argument is a SIM SLOT index, not a subscription ID.
        val slotIndex = SubscriptionManager.getSlotIndex(subId)
        if (slotIndex == SubscriptionManager.INVALID_SIM_SLOT_INDEX) {
            qsTile.subtitle = "Could not find SIM slot"
            qsTile.updateTile()
            return
        }

        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val currentMode = prefs.getInt(keyMode, 0)
        val nextMode = (currentMode + 1) % 3
        val mask = when (nextMode) {
            1 -> mask5G
            2 -> mask4G
            else -> maskAuto
        }
        val command = "cmd phone set-allowed-network-types-for-users -s $slotIndex $mask"
        val args = Shizuku.UserServiceArgs(ComponentName(packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(false)
            .version(1)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val service = binder?.let { IShellService.Stub.asInterface(it) }
                val success = try {
                    service?.runCommand(command) == true
                } catch (_: Exception) {
                    false
                }

                if (success) {
                    prefs.edit().putInt(keyMode, nextMode).apply()
                    updateTile(nextMode)
                } else {
                    qsTile.subtitle = "Network change failed"
                    qsTile.updateTile()
                }

                try {
                    Shizuku.unbindUserService(args, this, true)
                } catch (_: Exception) {
                    // The user service may already have disconnected.
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                // The next tile interaction will bind a fresh service.
            }
        }

        try {
            Shizuku.bindUserService(args, connection)
        } catch (_: Exception) {
            qsTile.subtitle = "Shizuku service error"
            qsTile.updateTile()
        }
    }

    private fun updateTile(mode: Int) {
        when (mode) {
            1 -> {
                qsTile.state = Tile.STATE_ACTIVE
                qsTile.label = "5G Only"
                qsTile.subtitle = "NR only"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_5g)
            }
            2 -> {
                qsTile.state = Tile.STATE_INACTIVE
                qsTile.label = "4G Mode"
                qsTile.subtitle = "LTE and legacy networks"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_4g)
            }
            else -> {
                qsTile.state = Tile.STATE_ACTIVE
                qsTile.label = "Auto"
                qsTile.subtitle = "5G/4G/3G/2G"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_auto)
            }
        }
        qsTile.updateTile()
    }

    private fun isShizukuReady(): Boolean = try {
        Shizuku.pingBinder() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }
}
