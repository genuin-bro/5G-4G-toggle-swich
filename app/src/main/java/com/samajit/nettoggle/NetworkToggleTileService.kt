package com.samajit.nettoggle

import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.os.Handler
import android.os.Looper
import rikka.shizuku.Shizuku

class NetworkToggleTileService : TileService() {
    private val prefsName = "net_toggle_prefs"
    private val keyMode = "network_mode"
    private val keyCallActive = "call_active"
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.label = "Network"
            qsTile.subtitle = "Requires Android 13+"
            qsTile.updateTile()
            return
        }
        if (!isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.label = "Network"
            qsTile.subtitle = "Start Shizuku"
            qsTile.updateTile()
            return
        }
        renderMode(getSharedPreferences(prefsName, MODE_PRIVATE).getInt(keyMode, 0))
    }

    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isShizukuReady()) {
            qsTile.state = Tile.STATE_UNAVAILABLE
            qsTile.subtitle = if (Build.VERSION.SDK_INT < 33) "Requires Android 13+" else "Start Shizuku"
            qsTile.updateTile()
            return
        }

        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val current = prefs.getInt(keyMode, NetworkModeController.MODE_AUTO)
        val next = (current + 1) % 3

        // The tile responds immediately; radio switching continues asynchronously.
        prefs.edit().putInt(keyMode, next).apply()
        renderMode(next)
        if (prefs.getBoolean(keyCallActive, false)) return

        NetworkModeController.applyMode(this, next) { success ->
            mainHandler.post {
                val latestMode = prefs.getInt(keyMode, NetworkModeController.MODE_AUTO)
                if (!success && latestMode == next) {
                    prefs.edit().putInt(keyMode, current).apply()
                    renderMode(current)
                    qsTile.subtitle = "Change failed — tap to retry"
                    qsTile.updateTile()
                } else {
                    renderMode(prefs.getInt(keyMode, NetworkModeController.MODE_AUTO))
                }
            }
        }
    }

    private fun renderMode(mode: Int) {
        when (mode) {
            NetworkModeController.MODE_NR_ONLY -> {
                qsTile.state = Tile.STATE_ACTIVE
                qsTile.label = "5G"
                qsTile.subtitle = "NR only"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_5g)
            }
            NetworkModeController.MODE_WITHOUT_NR -> {
                qsTile.state = Tile.STATE_INACTIVE
                qsTile.label = "4G"
                qsTile.subtitle = "LTE + legacy"
                qsTile.icon = Icon.createWithResource(this, R.drawable.ic_4g)
            }
            else -> {
                qsTile.state = Tile.STATE_ACTIVE
                qsTile.label = "Auto"
                qsTile.subtitle = "All supported networks"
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
    } catch (_: Exception) { false }
}
