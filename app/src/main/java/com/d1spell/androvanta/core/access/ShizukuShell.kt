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

import android.content.ComponentName
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.d1spell.androvanta.BuildConfig
import com.d1spell.androvanta.IShellService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import java.io.File
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Shizuku execution adapted from Prune's two-backend design:
 * 1. Preferred Shizuku user service.
 * 2. Shizuku remote-process API fallback when UserService cannot bind on a ROM.
 *
 * The command is always passed as argv; UI input is never evaluated by a shell.
 */
class ShizukuShell(private val packageName: String) : PrivilegedShell {
    override val kind = AccessKind.SHIZUKU
    @Volatile
    override var uid: Int = 2000
        private set

    @Volatile
    var backendLabel: String? = null
        private set

    @Volatile
    var userServiceError: String? = null
        private set

    @Volatile
    private var service: IShellService? = null
    @Volatile
    private var userServiceFailed = false

    private val bindLock = Mutex()
    private var connection: ServiceConnection? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, com.d1spell.androvanta.core.access.ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private suspend fun ensureService(): IShellService {
        service?.takeIf { it.asBinder().isBinderAlive }?.let { return it }
        return bindLock.withLock {
            service?.takeIf { it.asBinder().isBinderAlive }?.let { return@withLock it }
            withTimeout(BIND_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                            val connected = binder?.takeIf { it.pingBinder() }?.let { IShellService.Stub.asInterface(it) }
                            service = connected
                            if (connected != null) {
                                uid = runCatching { connected.uid() }.getOrDefault(2000)
                                if (continuation.isActive) continuation.resume(connected)
                            } else if (continuation.isActive) {
                                continuation.resumeWithException(IllegalStateException("Shizuku returned an invalid user-service binder."))
                            }
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            service = null
                        }
                    }
                    connection = conn
                    Handler(Looper.getMainLooper()).post {
                        runCatching { Shizuku.bindUserService(userServiceArgs, conn) }
                            .onFailure { error ->
                                if (continuation.isActive) continuation.resumeWithException(error)
                            }
                    }
                    continuation.invokeOnCancellation { releaseConnection() }
                }
            }
        }
    }

    override suspend fun run(argv: List<String>, timeoutMs: Long): ShellResult = withContext(Dispatchers.IO) {
        require(argv.isNotEmpty()) { "Command argv must not be empty." }

        if (!userServiceFailed) {
            val connected = runCatching { ensureService() }.getOrElse { error ->
                userServiceFailed = true
                userServiceError = error.message ?: error.toString()
                releaseConnection()
                null
            }
            if (connected != null) {
                val result: Bundle = connected.exec(argv.toTypedArray(), timeoutMs)
                backendLabel = "UserService"
                return@withContext ShellResult(
                    exitCode = result.getInt(ShellService.KEY_EXIT, -1),
                    stdout = result.getString(ShellService.KEY_OUT).orEmpty(),
                    stderr = result.getString(ShellService.KEY_ERR).orEmpty()
                )
            }
        }

        val fallback = runRemoteProcess(argv, timeoutMs)
        if (fallback.exitCode != ERROR_NO_BACKEND) backendLabel = "Shizuku process"
        fallback
    }

    private fun runRemoteProcess(argv: List<String>, timeoutMs: Long): ShellResult {
        val method = newProcessMethod ?: return ShellResult(
            ERROR_NO_BACKEND,
            "",
            "Shizuku process API is unavailable. UserService error: ${userServiceError ?: "unknown"}"
        )
        val command = argv.toMutableList()
        if (!command[0].startsWith("/")) {
            listOf("/system/bin/", "/system/xbin/", "/vendor/bin/")
                .map { File(it + command[0]) }
                .firstOrNull(File::exists)
                ?.let { command[0] = it.absolutePath }
        }
        return try {
            val process = method.invoke(null, command.toTypedArray(), null, null) as Process
            runCatching { process.outputStream.close() }
            val out = StringBuilder()
            val err = StringBuilder()
            val outThread = thread(name = "AndroVanta-shizuku-fallback-out") {
                runCatching { out.append(process.inputStream.bufferedReader().readText()) }
            }
            val errThread = thread(name = "AndroVanta-shizuku-fallback-err") {
                runCatching { err.append(process.errorStream.bufferedReader().readText()) }
            }
            var exitCode: Int? = null
            val waiter = thread(name = "AndroVanta-shizuku-fallback-wait") {
                exitCode = runCatching { process.waitFor() }.getOrNull()
            }
            waiter.join(timeoutMs.coerceIn(1_000, MAX_TIMEOUT_MS))
            val finished = exitCode != null
            if (!finished) runCatching { process.destroy() }
            outThread.join(2_000)
            errThread.join(2_000)
            ShellResult(
                exitCode = exitCode ?: -2,
                stdout = out.toString().take(ShellService.MAX_OUTPUT),
                stderr = if (finished) err.toString().take(ShellService.MAX_OUTPUT) else "Timed out after ${timeoutMs / 1000} s."
            )
        } catch (error: Exception) {
            val cause = (error as? java.lang.reflect.InvocationTargetException)?.targetException ?: error
            ShellResult(ERROR_NO_BACKEND, "", cause.message ?: cause.toString())
        }
    }

    private fun releaseConnection() {
        connection?.let { runCatching { Shizuku.unbindUserService(userServiceArgs, it, true) } }
        connection = null
        service = null
    }

    fun release() {
        releaseConnection()
        userServiceFailed = false
        userServiceError = null
        backendLabel = null
    }

    companion object {
        const val BIND_TIMEOUT_MS = 10_000L
        const val ERROR_NO_BACKEND = -5
        private const val MAX_TIMEOUT_MS = 30 * 60 * 1000L

        private val newProcessMethod by lazy {
            runCatching {
                Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                ).apply { isAccessible = true }
            }.getOrNull()
        }
    }
}
