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

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AccessState(
    val shizukuInstalled: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuPermission: Boolean = false,
    val shizukuTooOld: Boolean = false,
    val shizukuDenied: Boolean = false,
    val shizukuUid: Int? = null,
    val rootGranted: Boolean = false,
    val preferRoot: Boolean = true
) {
    val active: AccessKind
        get() = when {
            preferRoot && rootGranted -> AccessKind.ROOT
            shizukuRunning && shizukuPermission -> AccessKind.SHIZUKU
            rootGranted -> AccessKind.ROOT
            else -> AccessKind.NONE
        }

    val privileged: Boolean get() = active != AccessKind.NONE

    val accessDescription: String
        get() = when (active) {
            AccessKind.ROOT -> "Root · UID 0"
            AccessKind.SHIZUKU -> if (shizukuUid == 0) "Shizuku · UID 0 (root mode)" else "Shizuku · UID 2000 (ADB level)"
            AccessKind.NONE -> "No privileged access"
        }
}

class AccessManager(context: Context) {
    private val appContext = context.applicationContext
    private val rootShell = RootShell()
    private val shizukuShell = ShizukuShell(appContext.packageName)
    private val mutableState = MutableStateFlow(AccessState())
    val state: StateFlow<AccessState> = mutableState.asStateFlow()

    private val binderReceived = Shizuku.OnBinderReceivedListener {
        shizukuShell.release()
        refresh()
    }
    private val binderDead = Shizuku.OnBinderDeadListener {
        shizukuShell.release()
        refresh()
    }
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }

    init {
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        refresh()
    }

    fun refresh() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val tooOld = running && runCatching { Shizuku.isPreV11() }.getOrDefault(true)
        val permission = running && !tooOld &&
            runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        val uid = if (running) runCatching { Shizuku.getUid() }.getOrNull() else null
        val denied = running && !permission && !tooOld &&
            runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
        mutableState.value = mutableState.value.copy(
            shizukuInstalled = isShizukuInstalled(),
            shizukuRunning = running,
            shizukuPermission = permission,
            shizukuTooOld = tooOld,
            shizukuDenied = denied,
            shizukuUid = uid
        )
    }

    fun requestShizukuPermission() {
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false) &&
            runCatching { Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        ) {
            runCatching { Shizuku.requestPermission(REQUEST_CODE) }
        }
    }

    suspend fun requestRoot(): Boolean = withContext(Dispatchers.IO) {
        val granted = RootShell.request()
        mutableState.value = mutableState.value.copy(rootGranted = granted)
        granted
    }

    fun setPreferRoot(prefer: Boolean) {
        mutableState.value = mutableState.value.copy(preferRoot = prefer)
    }

    fun shell(): PrivilegedShell? = when (mutableState.value.active) {
        AccessKind.ROOT -> rootShell
        AccessKind.SHIZUKU -> shizukuShell
        AccessKind.NONE -> null
    }

    fun close() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceived) }
        runCatching { Shizuku.removeBinderDeadListener(binderDead) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResult) }
        shizukuShell.release()
    }

    private fun isShizukuInstalled(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.packageManager.getPackageInfo(
                SHIZUKU_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        }
        true
    }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val REQUEST_CODE = 4711
    }
}
