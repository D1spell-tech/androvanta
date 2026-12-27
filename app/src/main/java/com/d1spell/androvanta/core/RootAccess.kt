package com.d1spell.androvanta.core

import java.util.concurrent.TimeUnit

sealed interface RootProbeResult {
    data object NotChecked : RootProbeResult
    data object Checking : RootProbeResult
    data object Granted : RootProbeResult
    data object Denied : RootProbeResult
    data class Failed(val message: String) : RootProbeResult
}

/**
 * This class only checks whether a root shell can be opened.
 * It does not expose a generic command runner and does not change device state.
 */
object RootAccess {
    fun probe(timeoutSeconds: Long = 15): RootProbeResult {
        return try {
            val process = ProcessBuilder("su", "-c", "id -u")
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return RootProbeResult.Failed("Root request timed out.")
            }

            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            when {
                process.exitValue() == 0 && output == "0" -> RootProbeResult.Granted
                output.contains("denied", ignoreCase = true) -> RootProbeResult.Denied
                else -> RootProbeResult.Failed(
                    output.ifBlank { "The root manager did not return UID 0." }
                )
            }
        } catch (_: java.io.IOException) {
            RootProbeResult.Denied
        } catch (e: Exception) {
            RootProbeResult.Failed(e.message ?: "Unexpected root check error.")
        }
    }
}
