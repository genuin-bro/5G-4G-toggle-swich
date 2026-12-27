package com.samajit.nettoggle

import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import rikka.shizuku.Shizuku

class NetworkToggleTileService : TileService() {
    private val prefsName = "net_toggle_prefs"
    private val keyMode = "network_mode"
    private val keyCallActive = "call_active"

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

        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val currentMode = prefs.getInt(keyMode, NetworkModeController.MODE_AUTO)
        val nextMode = (currentMode + 1) % 3

        // During a call the phone stays on Auto. Let the user change the
        // preferred mode; it will be applied when the call ends.
        if (prefs.getBoolean(keyCallActive, false)) {
            prefs.edit().putInt(keyMode, nextMode).apply()
            updateTile(nextMode)
            return
        }

        NetworkModeController.applyMode(this, nextMode) { success ->
            if (success) {
                prefs.edit().putInt(keyMode, nextMode).apply()
                updateTile(nextMode)
            } else {
                qsTile.subtitle = "Network change failed"
                qsTile.updateTile()
            }
        }
    }

    private fun updateTile(mode: Int) {
        when (mode) {
            NetworkModeController.MODE_NR_ONLY -> {
                qsTile.state = Tile.STATE_ACTIVE
                qsTile.label = "5G Only"
                qsTile.subtitle = "NR only"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_5g)
            }
            NetworkModeController.MODE_WITHOUT_NR -> {
                qsTile.state = Tile.STATE_INACTIVE
                qsTile.label = "Without NR"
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

        if (getSharedPreferences(prefsName, MODE_PRIVATE).getBoolean(keyCallActive, false)) {
            qsTile.subtitle = "Auto during call; restores after"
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
