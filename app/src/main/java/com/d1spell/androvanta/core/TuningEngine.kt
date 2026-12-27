package com.d1spell.androvanta.core

import android.content.Context
import android.os.PowerManager
import java.util.concurrent.TimeUnit

enum class TuningProfile(
    val preferenceValue: String,
    val animationScale: String,
    val batterySaver: Boolean?
) {
    BALANCED("balanced", "0.5", null),
    BATTERY("battery", "0.5", true),
    PERFORMANCE("performance", "0.0", false)
}

enum class TuningResultCode {
    APPLIED,
    RESTORED,
    NO_RESTORE_POINT,
    ROOT_REQUIRED,
    READ_FAILED,
    BATTERY_SAVER_CONFLICT,
    APPLY_FAILED,
    VERIFY_FAILED,
    ROLLBACK_FAILED,
    STORAGE_FAILED
}

data class TuningOperationResult(
    val code: TuningResultCode,
    val detail: String? = null
) {
    val succeeded: Boolean
        get() = code == TuningResultCode.APPLIED || code == TuningResultCode.RESTORED
}

data class SavedTuningState(
    val activeProfile: String?,
    val canRestore: Boolean
)

/**
 * Applies a deliberately small allowlist of reversible Android settings.
 *
 * The app never accepts a shell command, setting key, package name or arbitrary
 * value from the UI. Every command is assembled from constants and validated
 * presets below. A root grant is required before any system write.
 */
object TuningEngine {
    private const val PREFS_NAME = "androvanta_tuning"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private const val KEY_SNAPSHOT_PREFIX = "original_"
    private const val BATTERY_SAVER = "battery_saver"
    private const val LOW_POWER_TRIGGER_LEVEL = "low_power_trigger_level"
    private const val DYNAMIC_POWER_SAVINGS_ENABLED = "dynamic_power_savings_enabled"
    private const val UNSET = "__NULL__"

    private val animationKeys = listOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale"
    )
    private val trackedKeys = animationKeys + BATTERY_SAVER
    private val readableGlobalKeys = animationKeys + setOf(
        LOW_POWER_TRIGGER_LEVEL,
        DYNAMIC_POWER_SAVINGS_ENABLED
    )
    private val allowedAnimationScales = setOf("1.0", "0.5", "0.0")

    fun savedState(context: Context): SavedTuningState {
        val prefs = preferences(context)
        return SavedTuningState(
            activeProfile = prefs.getString(KEY_ACTIVE_PROFILE, null),
            canRestore = trackedKeys.any { prefs.contains(snapshotKey(it)) }
        )
    }

    fun applyProfile(context: Context, profile: TuningProfile): TuningOperationResult {
        val targets = animationTargets(profile.animationScale).toMutableMap()
        profile.batterySaver?.let { targets[BATTERY_SAVER] = if (it) "1" else "0" }
        return applyTargets(context, profile.preferenceValue, targets)
    }

    fun setAnimationScale(context: Context, scale: String): TuningOperationResult {
        if (scale !in allowedAnimationScales) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Unsupported animation preset.")
        }
        return applyTargets(context, "custom", animationTargets(scale))
    }

    fun setBatterySaver(context: Context, enabled: Boolean): TuningOperationResult =
        applyTargets(context, "custom", mapOf(BATTERY_SAVER to if (enabled) "1" else "0"))

    fun restore(context: Context): TuningOperationResult {
        if (RootAccess.probe() !is RootProbeResult.Granted) {
            return TuningOperationResult(TuningResultCode.ROOT_REQUIRED)
        }

        val prefs = preferences(context)
        val keys = trackedKeys.filter { prefs.contains(snapshotKey(it)) }
        if (BATTERY_SAVER in keys) {
            batterySaverGuard()?.let { return it }
        }
        if (keys.isEmpty()) {
            return TuningOperationResult(TuningResultCode.NO_RESTORE_POINT)
        }

        val originalValues = keys.associateWith { key ->
            prefs.getString(snapshotKey(key), null) ?: return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "The saved restore point is incomplete."
            )
        }
        val currentValues = readValues(context, keys) ?: return TuningOperationResult(
            TuningResultCode.READ_FAILED,
            "Could not read the current Android settings."
        )

        val restoreFailure = writeAndVerifyAll(context, originalValues)
        if (restoreFailure != null) {
            val rollbackOk = writeAndVerifyAll(context, currentValues) == null
            return if (rollbackOk) {
                TuningOperationResult(restoreFailure.code, restoreFailure.detail)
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
                "Settings were restored, but the local restore point could not be cleared."
            )
        }
        return TuningOperationResult(TuningResultCode.RESTORED)
    }

    private fun applyTargets(
        context: Context,
        profileValue: String,
        targets: Map<String, String>
    ): TuningOperationResult {
        if (RootAccess.probe() !is RootProbeResult.Granted) {
            return TuningOperationResult(TuningResultCode.ROOT_REQUIRED)
        }

        if (BATTERY_SAVER in targets) {
            batterySaverGuard()?.let { return it }
        }

        val currentValues = readValues(context, targets.keys) ?: return TuningOperationResult(
            TuningResultCode.READ_FAILED,
            "Could not read the current Android settings. Nothing was changed."
        )
        val prefs = preferences(context)
        val editor = prefs.edit()
        var needsCommit = false

        // Save each setting only once, before its first modification. This keeps
        // repeated profile switches from replacing the true original values.
        targets.keys.forEach { key ->
            val snapshotKey = snapshotKey(key)
            if (!prefs.contains(snapshotKey)) {
                editor.putString(snapshotKey, currentValues.getValue(key))
                needsCommit = true
            }
        }
        if (needsCommit && !editor.commit()) {
            return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "Could not persist the restore point. Nothing was changed."
            )
        }

        val failure = writeAndVerifyAll(context, targets)
        if (failure != null) {
            val rollbackOk = writeAndVerifyAll(context, currentValues) == null
            return if (rollbackOk) {
                failure
            } else {
                TuningOperationResult(
                    TuningResultCode.ROLLBACK_FAILED,
                    "An operation failed and automatic rollback was not fully verified. Use Restore after checking the device."
                )
            }
        }

        if (!prefs.edit().putString(KEY_ACTIVE_PROFILE, profileValue).commit()) {
            val rollbackOk = writeAndVerifyAll(context, currentValues) == null
            return if (rollbackOk) {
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

    private fun animationTargets(scale: String): Map<String, String> =
        animationKeys.associateWith { scale }

    private fun isSafeAnimationScale(value: String): Boolean {
        val numeric = value.toFloatOrNull() ?: return false
        return numeric.isFinite() && numeric in 0.0f..1000.0f
    }

    private fun readValues(context: Context, keys: Collection<String>): Map<String, String>? {
        val values = linkedMapOf<String, String>()
        for (key in keys) {
            val value = if (key == BATTERY_SAVER) readBatterySaverMode(context) else readGlobalSetting(key)
            if (value == null) return null
            values[key] = value
        }
        return values
    }

    private fun readGlobalSetting(key: String): String? {
        if (key !in readableGlobalKeys) return null
        val command = runRootCommand("settings get global $key") ?: return null
        if (command.exitCode != 0) return null
        val value = command.output.lineSequence().firstOrNull()?.trim().orEmpty()
        if (value.isBlank() || value.contains("Error:", ignoreCase = true)) return null
        return if (value == "null") UNSET else value
    }

    private fun readBatterySaverMode(context: Context): String? {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return null
        return if (powerManager.isPowerSaveMode) "1" else "0"
    }

    /**
     * Manually toggling Battery Saver while its automatic trigger is configured can
     * snooze that automatic policy. Avoid changing that hidden state because it
     * cannot be reliably reconstructed by a simple on/off restore point.
     */
    private fun batterySaverGuard(): TuningOperationResult? {
        val triggerValue = readGlobalSetting(LOW_POWER_TRIGGER_LEVEL)
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Could not inspect the automatic Battery Saver trigger. Nothing was changed."
            )
        val triggerLevel = if (triggerValue == UNSET) 0 else triggerValue.toIntOrNull()
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "The automatic Battery Saver trigger has an unreadable value. Nothing was changed."
            )

        val dynamicValue = readGlobalSetting(DYNAMIC_POWER_SAVINGS_ENABLED)
            ?: return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Could not inspect Dynamic Power Savings. Nothing was changed."
            )
        val dynamicEnabled = when (dynamicValue) {
            "1", "true" -> true
            "0", "false", UNSET -> false
            else -> return TuningOperationResult(
                TuningResultCode.READ_FAILED,
                "Dynamic Power Savings has an unreadable value. Nothing was changed."
            )
        }

        return if (triggerLevel > 0 || dynamicEnabled) {
            TuningOperationResult(
                TuningResultCode.BATTERY_SAVER_CONFLICT,
                "Automatic Battery Saver or Dynamic Power Savings is configured. Disable that automatic mode in Android settings before applying or restoring this Battery Saver tweak."
            )
        } else {
            null
        }
    }

    private fun writeAndVerifyAll(context: Context, values: Map<String, String>): TuningOperationResult? {
        for ((key, value) in values) {
            val failure = writeAndVerify(context, key, value)
            if (failure != null) return failure
        }
        return null
    }

    private fun writeAndVerify(context: Context, key: String, value: String): TuningOperationResult? {
        val command = when {
            key == BATTERY_SAVER && value in setOf("0", "1") -> "cmd power set-mode $value"
            key == BATTERY_SAVER -> return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                "Invalid Battery Saver state."
            )
            key in animationKeys && isSafeAnimationScale(value) ->
                "settings put global $key $value"
            key in animationKeys && value == UNSET ->
                "settings delete global $key"
            else -> return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                "The requested setting is not on the allowlist."
            )
        }

        val commandResult = runRootCommand(command) ?: return TuningOperationResult(
            TuningResultCode.APPLY_FAILED,
            "Could not start the privileged settings operation."
        )
        if (commandResult.exitCode != 0 ||
            commandResult.output.contains("Error:", ignoreCase = true) ||
            commandResult.output.contains("Unknown command", ignoreCase = true)
        ) {
            return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                commandResult.output.ifBlank { "Android rejected the settings operation." }
            )
        }

        val actual = if (key == BATTERY_SAVER) readBatterySaverMode(context) else readGlobalSetting(key)
        if (actual == null || actual != value) {
            return TuningOperationResult(
                TuningResultCode.VERIFY_FAILED,
                "Verification failed for $key (expected $value, got ${actual ?: "unavailable"})."
            )
        }
        return null
    }

    private fun runRootCommand(command: String): CommandResult? {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return CommandResult(124, "Root command timed out.")
            }
            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            CommandResult(process.exitValue(), output)
        } catch (_: Exception) {
            null
        }
    }

    private fun snapshotKey(key: String): String = KEY_SNAPSHOT_PREFIX + key

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private data class CommandResult(val exitCode: Int, val output: String)
}
