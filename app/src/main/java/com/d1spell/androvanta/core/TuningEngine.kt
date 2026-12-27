package com.d1spell.androvanta.core

import android.content.Context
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
    private const val LOW_POWER = "low_power"
    private const val UNSET = "__NULL__"

    private val animationKeys = listOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale"
    )
    private val trackedKeys = animationKeys + LOW_POWER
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
        profile.batterySaver?.let { targets[LOW_POWER] = if (it) "1" else "0" }
        return applyTargets(context, profile.preferenceValue, targets)
    }

    fun setAnimationScale(context: Context, scale: String): TuningOperationResult {
        if (scale !in allowedAnimationScales) {
            return TuningOperationResult(TuningResultCode.APPLY_FAILED, "Unsupported animation preset.")
        }
        return applyTargets(context, "custom", animationTargets(scale))
    }

    fun setBatterySaver(context: Context, enabled: Boolean): TuningOperationResult =
        applyTargets(context, "custom", mapOf(LOW_POWER to if (enabled) "1" else "0"))

    fun restore(context: Context): TuningOperationResult {
        if (RootAccess.probe() !is RootProbeResult.Granted) {
            return TuningOperationResult(TuningResultCode.ROOT_REQUIRED)
        }

        val prefs = preferences(context)
        val keys = trackedKeys.filter { prefs.contains(snapshotKey(it)) }
        if (keys.isEmpty()) {
            return TuningOperationResult(TuningResultCode.NO_RESTORE_POINT)
        }

        val originalValues = keys.associateWith { key ->
            prefs.getString(snapshotKey(key), null) ?: return TuningOperationResult(
                TuningResultCode.STORAGE_FAILED,
                "The saved restore point is incomplete."
            )
        }
        val currentValues = readValues(keys) ?: return TuningOperationResult(
            TuningResultCode.READ_FAILED,
            "Could not read the current Android settings."
        )

        val restoreFailure = writeAndVerifyAll(originalValues)
        if (restoreFailure != null) {
            val rollbackOk = writeAndVerifyAll(currentValues) == null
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

        val currentValues = readValues(targets.keys) ?: return TuningOperationResult(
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

        val failure = writeAndVerifyAll(targets)
        if (failure != null) {
            val rollbackOk = writeAndVerifyAll(currentValues) == null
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
            val rollbackOk = writeAndVerifyAll(currentValues) == null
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

    private fun readValues(keys: Collection<String>): Map<String, String>? {
        val values = linkedMapOf<String, String>()
        for (key in keys) {
            val value = if (key == LOW_POWER) readBatterySaverMode() else readGlobalSetting(key)
            if (value == null) return null
            values[key] = value
        }
        return values
    }

    private fun readGlobalSetting(key: String): String? {
        if (key !in animationKeys) return null
        val command = runRootCommand("settings get global $key") ?: return null
        if (command.exitCode != 0) return null
        val value = command.output.lineSequence().firstOrNull()?.trim().orEmpty()
        if (value.isBlank() || value.contains("Error:", ignoreCase = true)) return null
        return if (value == "null") UNSET else value
    }

    private fun readBatterySaverMode(): String? {
        val command = runRootCommand("settings get global $LOW_POWER") ?: return null
        if (command.exitCode != 0) return null
        return when (command.output.lineSequence().firstOrNull()?.trim()) {
            "1", "true" -> "1"
            "0", "false", "null" -> "0"
            else -> null
        }
    }

    private fun writeAndVerifyAll(values: Map<String, String>): TuningOperationResult? {
        for ((key, value) in values) {
            val failure = writeAndVerify(key, value)
            if (failure != null) return failure
        }
        return null
    }

    private fun writeAndVerify(key: String, value: String): TuningOperationResult? {
        val command = when {
            key == LOW_POWER && value in setOf("0", "1") -> "cmd power set-mode $value"
            key == LOW_POWER -> return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                "Invalid Battery Saver state."
            )
            key in animationKeys && value in allowedAnimationScales ->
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
        if (commandResult.exitCode != 0) {
            return TuningOperationResult(
                TuningResultCode.APPLY_FAILED,
                commandResult.output.ifBlank { "Android rejected the settings operation." }
            )
        }

        val actual = if (key == LOW_POWER) readBatterySaverMode() else readGlobalSetting(key)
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
