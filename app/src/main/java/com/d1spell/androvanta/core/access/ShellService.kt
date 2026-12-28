/*
 * Portions adapted from cyb3rl00m/prune-debloater (GPL-3.0):
 * https://github.com/cyb3rl00m/prune-debloater
 *
 * AndroVanta modifications Copyright (C) 2026 D1spell-tech.
 * SPDX-License-Identifier: GPL-3.0-only
 * Source history and attribution: THIRD_PARTY_NOTICES.md.
 * Full distribution license: LICENSE.
 */

package com.d1spell.androvanta.core.access

import android.os.Bundle
import android.os.Process
import com.d1spell.androvanta.IShellService
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/** Executes fixed argv lists in the Shizuku user-service process (shell UID or root UID). */
class ShellService : IShellService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun uid(): Int = Process.myUid()

    override fun exec(argv: Array<out String>, timeoutMillis: Long): Bundle {
        val result = Bundle()
        if (argv.isEmpty()) {
            result.putInt(KEY_EXIT, -1)
            result.putString(KEY_ERR, "Empty command.")
            return result
        }
        val command = argv.toMutableList()
        if (!command[0].startsWith("/")) {
            listOf("/system/bin/", "/system/xbin/", "/vendor/bin/")
                .map { File(it + command[0]) }
                .firstOrNull(File::exists)
                ?.let { command[0] = it.absolutePath }
        }
        try {
            val process = ProcessBuilder(command).start()
            process.outputStream.close()
            val out = StringBuilder()
            val err = StringBuilder()
            val outThread = thread(name = "AndroVanta-shizuku-out") {
                runCatching { out.append(process.inputStream.bufferedReader().readText()) }
            }
            val errThread = thread(name = "AndroVanta-shizuku-err") {
                runCatching { err.append(process.errorStream.bufferedReader().readText()) }
            }
            val finished = process.waitFor(timeoutMillis.coerceIn(1_000, MAX_TIMEOUT_MS), TimeUnit.MILLISECONDS)
            if (!finished) process.destroyForcibly()
            outThread.join(2_000)
            errThread.join(2_000)
            result.putInt(KEY_EXIT, if (finished) process.exitValue() else -2)
            result.putString(KEY_OUT, out.toString().take(MAX_OUTPUT))
            result.putString(
                KEY_ERR,
                if (finished) err.toString().take(MAX_OUTPUT) else "Timed out after ${timeoutMillis / 1000} s."
            )
        } catch (error: Throwable) {
            result.putInt(KEY_EXIT, -3)
            result.putString(KEY_ERR, error.message ?: error.toString())
        }
        return result
    }

    companion object {
        const val KEY_EXIT = "exit"
        const val KEY_OUT = "out"
        const val KEY_ERR = "err"
        const val MAX_OUTPUT = 200_000
        private const val MAX_TIMEOUT_MS = 30 * 60 * 1000L
    }
}
