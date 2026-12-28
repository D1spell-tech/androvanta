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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class RootShell : PrivilegedShell {
    override val kind = AccessKind.ROOT
    override val uid = 0

    override suspend fun run(argv: List<String>, timeoutMs: Long): ShellResult = withContext(Dispatchers.IO) {
        execute(listOf("su", "-c", ShellCommands.toShell(argv)), timeoutMs)
    }

    companion object {
        suspend fun request(): Boolean = withContext(Dispatchers.IO) {
            val result = execute(listOf("su", "-c", "id"), 30_000)
            result.exitCode == 0 && Regex("""uid=0(?:\D|$)""").containsMatchIn(result.stdout)
        }

        private fun execute(command: List<String>, timeoutMs: Long): ShellResult {
            return try {
                val process = ProcessBuilder(command).start()
                process.outputStream.close()
                val out = StringBuilder()
                val err = StringBuilder()
                val outThread = thread(name = "AndroVanta-root-stdout") {
                    runCatching { out.append(process.inputStream.bufferedReader().readText()) }
                }
                val errThread = thread(name = "AndroVanta-root-stderr") {
                    runCatching { err.append(process.errorStream.bufferedReader().readText()) }
                }
                val finished = process.waitFor(timeoutMs.coerceIn(1_000, 30 * 60_000), TimeUnit.MILLISECONDS)
                if (!finished) process.destroyForcibly()
                outThread.join(2_000)
                errThread.join(2_000)
                ShellResult(
                    exitCode = if (finished) process.exitValue() else -2,
                    stdout = out.toString().take(200_000),
                    stderr = if (finished) err.toString().take(200_000) else "Root command timed out."
                )
            } catch (error: Exception) {
                ShellResult(-3, "", error.message ?: error.toString())
            }
        }
    }
}
