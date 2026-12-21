package com.samajit.nettoggle

import kotlin.system.exitProcess

class ShellService : IShellService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun runCommand(command: String): Boolean {
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()

            // Read output before waitFor so the process cannot block on a full pipe.
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()

            // cmd phone can exit with code 0 even when it prints "failed".
            exitCode == 0 &&
                output.contains("completed", ignoreCase = true) &&
                !output.contains("failed", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }
}
