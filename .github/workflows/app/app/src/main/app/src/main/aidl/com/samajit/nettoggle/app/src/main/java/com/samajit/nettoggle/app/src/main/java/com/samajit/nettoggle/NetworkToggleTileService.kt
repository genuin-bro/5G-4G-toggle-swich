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

    private val PREFS = "net_toggle_prefs"
    private val KEY_MODE = "network_mode" // 0 = Auto, 1 = 5G, 2 = 4G

    private val MASK_AUTO = "11001111101111111111" // All protocols (Normal)
    private val MASK_5G = "10000000000000000000"   // NR Only
    private val MASK_4G = "01001111101111111111"   // All except NR

    override fun onStartListening() {
        super.onStartListening()
        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.label = "5G Toggle"
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }
        val currentMode = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_MODE, 0)
        updateTile(currentMode)
    }

    override fun onClick() {
        super.onClick()
        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val currentMode = prefs.getInt(KEY_MODE, 0)
        val nextMode = (currentMode + 1) % 3
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        val mask = when (nextMode) {
            1 -> MASK_5G
            2 -> MASK_4G
            else -> MASK_AUTO
        }
        val cmd = "cmd phone set-allowed-network-types-for-users -s $subId $mask"

        val args = Shizuku.UserServiceArgs(ComponentName(packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(false)
            .version(1)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val service = IShellService.Stub.asInterface(binder)
                val ok = try {
                    service.runCommand(cmd)
                } catch (e: Exception) {
                    false
                }
                if (ok) {
                    prefs.edit().putInt(KEY_MODE, nextMode).apply()
                    updateTile(nextMode)
                }
                try {
                    Shizuku.unbindUserService(args, this, true)
                } catch (_: Exception) {}
            }

            override fun onServiceDisconnected(name: ComponentName?) {}
        }

        Shizuku.bindUserService(args, connection)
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

    private fun isShizukuReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }
}
