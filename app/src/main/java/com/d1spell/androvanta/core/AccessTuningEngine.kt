package com.d1spell.androvanta.core

import android.content.Context
import android.os.PowerManager
import com.d1spell.androvanta.core.access.PrivilegedShell
import com.d1spell.androvanta.core.access.ShellResult

enum class TuningToggle(val preferenceKey: String, val namespace: String) {
    WINDOW_BLURS("disable_window_blurs", "global"),
    MOBILE_DATA_ALWAYS_ON("mobile_data_always_on", "global"),
    WIFI_SCAN_ALWAYS_ENABLED("wifi_scan_always_enabled", "global"),
    BLE_SCAN_ALWAYS_ENABLED("ble_scan_always_enabled", "global"),
    HIGH_CONTRAST_TEXT("high_text_contrast_enabled", "secure"),
    DISABLE_HW_OVERLAYS("disable_hw_overlays", "global"),
    ALWAYS_FINISH_ACTIVITIES("always_finish_activities", "global")
}

enum class MaintenanceAction {
    TRIM_CACHES,
    STORAGE_IDLE_MAINTENANCE,
    BACKGROUND_DEXOPT
}

/**
 * Applies an explicit allowlist through the currently approved Root or Shizuku shell.
 * Every persistent setting is snapshotted before its first write and read back.
 * No arbitrary command, setting key, sysfs path, CPU clock or thermal node is accepted.
 */
object AccessTuningEngine {
    private const val PREFS_NAME = "androvanta_tuning"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private const val KEY_SNAPSHOT_PREFIX = "original_"
    private const val BATTERY_SAVER = "battery_saver"
    private const val LOW_POWER_TRIGGER_LEVEL = "low_power_trigger_level"
    private const val DYNAMIC_POWER_SAVINGS_ENABLED = "dynamic_power_savings_enabled"
    private const val UNSET = "__NULL__"

    private val animationKeys = setOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale"
    )
    private val booleanSettingKeys = TuningToggle.entries.map { "${it.namespace}:${it.preferenceKey}" }.toSet()
    private val refreshRateKeys = setOf("system:peak_refresh_rate", "system:min_refresh_rate")
    private val trackedKeys = animationKeys + setOf(BATTERY_SAVER) + booleanSettingKeys + refreshRateKeys

    fun savedState(context: Context): SavedTuningState {
        val prefs = preferences(context)
        return SavedTuningState(
            activeProfile = prefs.getString(KEY_ACTIVE_PROFILE, null),
            canRestore = trackedKeys.any { prefs.contains(snapshotKey(it)) }
        )
    }

    suspend fun applyProfile(
        context: Context,
        shell: PrivilegedShell,
        profile: TuningProfile
    ): TuningOperationResult {
        val targets = animationKeys.associateWith { profile.animationScale }.toMutableMap()
        profile.batterySaver?.let { targets[BATTERY_SAVER] = if (it) "1" else "0" }
        return applyTargets(context, shell, profile.preferenceValue, targets)
    }

    suspend fun setAnimationScale(
        context: Context,
        shell: PrivilegedShell,
        scale: String
    ): TuningOperationResult {
        if (!isSafeAnimationScale(scale)) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Unsupported animation scale.")
        }
        return applyTargets(context, shell, "custom", animationKeys.associateWith { scale })
    }

    suspend fun setBatterySaver(
        context: Context,
        shell: PrivilegedShell,
        enabled: Boolean
    ): TuningOperationResult = applyTargets(
        context,
        shell,
        "custom",
        mapOf(BATTERY_SAVER to if (enabled) "1" else "0")
    )

    suspend fun setToggle(
        context: Context,
        shell: PrivilegedShell,
        toggle: TuningToggle,
        enabled: Boolean
    ): TuningOperationResult {
        val key = "${toggle.namespace}:${toggle.preferenceKey}"
        if (key !in booleanSettingKeys) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Setting is not on the allowlist.")
        }
        return applyTargets(context, shell, "custom", mapOf(key to if (enabled) "1" else "0"))
    }

    suspend fun setRefreshRate(
        context: Context,
        shell: PrivilegedShell,
        rateHz: Int?
    ): TuningOperationResult {
        if (rateHz != null && rateHz !in 30..240) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Refresh rate must be between 30 and 240 Hz.")
        }
        val value = rateHz?.toString() ?: UNSET
        return applyTargets(
            context,
            shell,
            "custom",
            mapOf(
                "system:peak_refresh_rate" to value,
                "system:min_refresh_rate" to value
            )
        )
    }

    suspend fun restore(context: Context, shell: PrivilegedShell): TuningOperationResult {
        val prefs = preferences(context)
        val keys = trackedKeys.filter { prefs.contains(snapshotKey(it)) }
        if (BATTERY_SAVER in keys) {
            batterySaverGuard(shell)?.let { return it }
        }
        if (keys.isEmpty()) return TuningOperationResult(TuningResultCode.NO_RESTORE_POINT)

        val originals = keys.associateWith { key ->
            prefs.getString(snapshotKey(key), null) ?: return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "The saved restore point is incomplete."
            )
        }
        val current = readValues(context, shell, keys) ?: return TuningOperationResult(
            TuningResultCode.READ_FAILED,
            "Could not read the current settings."
        )

        val failure = writeAndVerifyAll(context, shell, originals)
        if (failure != null) {
            return if (writeAndVerifyAll(context, shell, current) == null) {
                failure
            } else {
                TuningOperationResult(
                    TuningResultCode.ROLLBACK_FAILED,
                    "Restore failed and the previous state could not be fully reinstated."
                )
            }
        }

        val editor = prefs.edit()
        keys.forEach { editor.remove(snapshotKey(it)) }
        editor.remove(KEY_ACTIVE_PROFILE)
        if (!editor.commit()) {
            return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "Android settings were restored, but the local restore point could not be cleared."
            )
        }
        return TuningOperationResult(TuningResultCode.RESTORED)
    }

    suspend fun runMaintenance(
        shell: PrivilegedShell,
        action: MaintenanceAction
    ): ShellResult {
        val command = when (action) {
            MaintenanceAction.TRIM_CACHES -> listOf("pm", "trim-caches", "9999G")
            MaintenanceAction.STORAGE_IDLE_MAINTENANCE -> listOf("sm", "idle-maint", "run")
            MaintenanceAction.BACKGROUND_DEXOPT -> listOf("cmd", "package", "bg-dexopt-job")
        }
        return shell.run(command, timeoutMs = 20 * 60 * 1000L)
    }

    suspend fun readCurrentValues(
        context: Context,
        shell: PrivilegedShell,
        keys: Set<String>
    ): Map<String, String>? = readValues(context, shell, keys)

    suspend fun applyBatch(
        context: Context,
        shell: PrivilegedShell,
        values: Map<String, String>
    ): TuningOperationResult = applyTargets(context, shell, "custom", values)

    private suspend fun applyTargets(
        context: Context,
        shell: PrivilegedShell,
        profileValue: String,
        targets: Map<String, String>
    ): TuningOperationResult {
        if (targets.isEmpty() || targets.keys.any { it !in trackedKeys }) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "The request includes an unsupported setting.")
        }
        if (BATTERY_SAVER in targets) {
            batterySaverGuard(shell)?.let { return it }
        }
        for ((key, value) in targets) {
            if (!isAllowedValue(key, value)) {
                return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Invalid value for $key.")
            }
        }

        val current = readValues(context, shell, targets.keys) ?: return TuningOperationResult(
            TuningResultCode.READ_FAILED,
            "Could not read current Android settings. Nothing was changed."
        )
        val prefs = preferences(context)
        val editor = prefs.edit()
        var needsCommit = false
        targets.keys.forEach { key ->
            if (!prefs.contains(snapshotKey(key))) {
                editor.putString(snapshotKey(key), current.getValue(key))
                needsCommit = true
            }
        }
        if (needsCommit && !editor.commit()) {
            return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "Could not save the restore point. Nothing was changed."
            )
        }

        val failure = writeAndVerifyAll(context, shell, targets)
        if (failure != null) {
            return if (writeAndVerifyAll(context, shell, current) == null) {
                failure
            } else {
                TuningOperationResult(
                    TuningResultCode.ROLLBACK_FAILED,
                    "An operation failed and automatic rollback was not fully verified. Use Restore after checking the device."
                )
            }
        }

        if (!prefs.edit().putString(KEY_ACTIVE_PROFILE, profileValue).commit()) {
            return if (writeAndVerifyAll(context, shell, current) == null) {
                TuningOperationResult(
                    TuningResultCode.STORAGE_FAILED,
                    "The settings were reverted because the active profile could not be saved."
                )
            } else {
                TuningOperationResult(
                    TuningResultCode.ROLLBACK_FAILED,
                    "The profile could not be saved and rollback was not fully verified."
                )
            }
        }
        return TuningOperationResult(TuningResultCode.APPLIED)
    }

    private suspend fun batterySaverGuard(shell: PrivilegedShell): TuningOperationResult? {
        val trigger = readSetting(shell, "global", LOW_POWER_TRIGGER_LEVEL)
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Could not inspect the automatic Battery Saver trigger."
            )
        val triggerLevel = if (trigger == UNSET) 0 else trigger.toIntOrNull()
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "The automatic Battery Saver trigger has an unreadable value."
            )
        val dynamic = readSetting(shell, "global", DYNAMIC_POWER_SAVINGS_ENABLED)
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Could not inspect Dynamic Power Savings."
            )
        val dynamicEnabled = when (dynamic) {
            "1", "true" -> true
            "0", "false", UNSET -> false
            else -> return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Dynamic Power Savings has an unreadable value."
            )
        }
        return if (triggerLevel > 0 || dynamicEnabled) {
            TuningOperationResult(
                TuningResultCode.BATTERY_SAVER_CONFLICT,
                "Automatic Battery Saver or Dynamic Power Savings is configured. Disable it in Android settings before changing or restoring Battery Saver."
            )
        } else null
    }

    private suspend fun readValues(
        context: Context,
        shell: PrivilegedShell,
        keys: Collection<String>
    ): Map<String, String>? {
        val result = linkedMapOf<String, String>()
        for (key in keys) {
            val value = if (key == BATTERY_SAVER) {
                val manager = context.getSystemService(PowerManager::class.java) ?: return null
                if (manager.isPowerSaveMode) "1" else "0"
            } else {
                val (namespace, setting) = splitSettingKey(key) ?: return null
                readSetting(shell, namespace, setting) ?: return null
            }
            result[key] = value
        }
        return result
    }

    private suspend fun readSetting(shell: PrivilegedShell, namespace: String, key: String): String? {
        val result = runCatching { shell.run(listOf("settings", "get", namespace, key), 15_000) }.getOrNull()
            ?: return null
        if (!result.succeeded) return null
        val value = result.stdout.lineSequence().firstOrNull()?.trim().orEmpty()
        if (value.isBlank() || value.contains("Error:", ignoreCase = true)) return null
        return if (value == "null") UNSET else value
    }

    private suspend fun writeAndVerifyAll(
        context: Context,
        shell: PrivilegedShell,
        values: Map<String, String>
    ): TuningOperationResult? {
        for ((key, value) in values) {
            val failure = writeAndVerify(context, shell, key, value)
            if (failure != null) return failure
        }
        return null
    }

    private suspend fun writeAndVerify(
        context: Context,
        shell: PrivilegedShell,
        key: String,
        value: String
    ): TuningOperationResult? {
        if (!isAllowedValue(key, value)) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "The requested setting is not on the allowlist.")
        }
        val command = if (key == BATTERY_SAVER) {
            listOf("cmd", "power", "set-mode", value)
        } else {
            val (namespace, setting) = splitSettingKey(key)
                ?: return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Unknown setting key.")
            if (value == UNSET) {
                listOf("settings", "delete", namespace, setting)
            } else {
                listOf("settings", "put", namespace, setting, value)
            }
        }
        val result = runCatching { shell.run(command, 15_000) }.getOrElse {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, it.message ?: "Shell command failed.")
        }
        if (!result.succeeded || result.output.contains("Unknown command", ignoreCase = true)) {
            return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                result.output.ifBlank { "Android rejected the setting change." }
            )
        }

        val actual = if (key == BATTERY_SAVER) {
            val manager = context.getSystemService(PowerManager::class.java)
            manager?.let { if (it.isPowerSaveMode) "1" else "0" }
        } else {
            val (namespace, setting) = splitSettingKey(key) ?: return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                "Unknown setting key."
            )
            readSetting(shell, namespace, setting)
        }
        if (actual != value) {
            return TuningOperationResult(
                TuningResultCode.VERIFY_FAILED,
                "Verification failed for $key (expected $value, got ${actual ?: "unavailable"})."
            )
        }
        return null
    }

    private fun splitSettingKey(key: String): Pair<String, String>? {
        if (key in animationKeys) return "global" to key
        val split = key.split(':', limit = 2)
        if (split.size != 2) return null
        val (namespace, setting) = split
        return when {
            namespace == "global" && setting in TuningToggle.entries.filter { it.namespace == namespace }.map { it.preferenceKey } -> namespace to setting
            namespace == "secure" && setting in TuningToggle.entries.filter { it.namespace == namespace }.map { it.preferenceKey } -> namespace to setting
            namespace == "system" && setting in setOf("peak_refresh_rate", "min_refresh_rate") -> namespace to setting
            else -> null
        }
    }

    private fun isAllowedValue(key: String, value: String): Boolean = when {
        key == BATTERY_SAVER -> value in setOf("0", "1")
        key in animationKeys -> isSafeAnimationScale(value) || value == UNSET
        key in booleanSettingKeys -> value in setOf("0", "1", UNSET)
        key in refreshRateKeys -> value == UNSET || value.toFloatOrNull()?.let { it.isFinite() && it in 30f..240f } == true
        else -> false
    }

    private fun isSafeAnimationScale(value: String): Boolean {
        val number = value.toFloatOrNull() ?: return false
        return number.isFinite() && number in 0f..1000f
    }

    private fun snapshotKey(key: String) = KEY_SNAPSHOT_PREFIX + key
    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
