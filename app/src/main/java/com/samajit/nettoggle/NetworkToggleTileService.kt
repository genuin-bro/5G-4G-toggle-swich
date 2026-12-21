package com.samajit.nettoggle

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.IBinder
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.telephony.SubscriptionManager
import rikka.shizuku.Shizuku

class NetworkToggleTileService : TileService() {
    private val prefsName = "net_toggle_prefs"
    private val keyMode = "network_mode"

    private val maskAuto = "11001111101111111111"
    private val mask5G = "10000000000000000000"
    private val mask4G = "01001111101111111111"

    override fun onStartListening() {
        super.onStartListening()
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
        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }

        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val currentMode = prefs.getInt(keyMode, 0)
        val nextMode = (currentMode + 1) % 3
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        val mask = when (nextMode) {
            1 -> mask5G
            2 -> mask4G
            else -> maskAuto
        }
        val command = "cmd phone set-allowed-network-types-for-users -s $subId $mask"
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
                    qsTile.subtitle = "Could not change network mode"
                    qsTile.updateTile()
                }
                try {
                    Shizuku.unbindUserService(args, this, true)
                } catch (_: Exception) {
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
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
                qsTile.subtitle = "NR Only"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_5g)
            }
            2 -> {
                qsTile.state = Tile.STATE_INACTIVE
                qsTile.label = "4G Mode"
                qsTile.subtitle = "No NR"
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
