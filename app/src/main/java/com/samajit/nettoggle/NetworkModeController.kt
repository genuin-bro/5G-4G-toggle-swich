package com.samajit.nettoggle

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.SubscriptionManager
import rikka.shizuku.Shizuku
import java.util.ArrayDeque
import java.util.concurrent.Executors

/**
 * Keeps one Shizuku UserService connection alive and serializes radio commands.
 * Rebinding a UserService for every tap was adding noticeable latency.
 */
object NetworkModeController {
    const val MODE_AUTO = 0
    const val MODE_NR_ONLY = 1
    const val MODE_WITHOUT_NR = 2

    private const val MASK_AUTO = "11001111101111111111"
    private const val MASK_NR_ONLY = "10000000000000000000"
    private const val MASK_WITHOUT_NR = "01001111101111111111"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val pending = ArrayDeque<Pair<String, (Boolean) -> Unit>>()
    private var service: IShellService? = null
    private var binding = false
    private var appContext: Context? = null

    private val serviceArgs: Shizuku.UserServiceArgs
        get() = Shizuku.UserServiceArgs(
            ComponentName(requireNotNull(appContext).packageName, ShellService::class.java.name)
        ).daemon(true).processNameSuffix("shell_service").debuggable(false).version(2)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            synchronized(this@NetworkModeController) {
                service = binder?.let { IShellService.Stub.asInterface(it) }
                binding = false
            }
            drainQueue()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            synchronized(this@NetworkModeController) {
                service = null
                binding = false
            }
        }
    }

    fun applyMode(context: Context, mode: Int, onComplete: (Boolean) -> Unit) {
        val ready = try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
        if (!ready) {
            onComplete(false)
            return
        }

        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (!SubscriptionManager.isValidSubscriptionId(subId)) {
            onComplete(false)
            return
        }
        val slot = SubscriptionManager.getSlotIndex(subId)
        if (slot == SubscriptionManager.INVALID_SIM_SLOT_INDEX) {
            onComplete(false)
            return
        }

        val mask = when (mode) {
            MODE_NR_ONLY -> MASK_NR_ONLY
            MODE_WITHOUT_NR -> MASK_WITHOUT_NR
            else -> MASK_AUTO
        }
        val command = "cmd phone set-allowed-network-types-for-users -s $slot $mask"

        synchronized(this) {
            appContext = context.applicationContext
            pending.addLast(command to onComplete)
            if (service == null && !binding) {
                binding = true
                try {
                    Shizuku.bindUserService(serviceArgs, connection)
                } catch (_: Exception) {
                    binding = false
                    service = null
                    val failed = pending.removeLast()
                    mainHandler.post { failed.second(false) }
                }
            } else if (service != null) {
                drainQueue()
            }
        }
    }

    private fun drainQueue() {
        val shell: IShellService
        synchronized(this) {
            shell = service ?: return
            if (pending.isEmpty()) return
        }
        worker.execute {
            while (true) {
                val task = synchronized(this) {
                    if (pending.isEmpty() || service == null) null else pending.removeFirst()
                } ?: break
                val success = try { shell.runCommand(task.first) } catch (_: Exception) { false }
                mainHandler.post { task.second(success) }
            }
        }
    }
}
