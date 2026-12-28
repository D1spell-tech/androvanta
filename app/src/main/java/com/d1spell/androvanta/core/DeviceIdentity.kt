package com.d1spell.androvanta.core

import android.os.Build
import java.util.concurrent.TimeUnit

data class DeviceIdentity(
    val displayName: String,
    val model: String,
    val codename: String,
    val hyperOsVersion: String? = null
) {
    companion object {
        fun read(): DeviceIdentity {
            val marketName = listOf(
                "ro.product.marketname",
                "ro.product.vendor.marketname",
                "ro.product.odm.marketname",
                "ro.vivo.market.name",
                "ro.oppo.market.name",
                "ro.vendor.oplus.market.enname",
                "ro.vendor.oplus.market.name"
            ).firstNotNullOfOrNull(::readProperty)

            val manufacturer = Build.MANUFACTURER
                .takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
            val fallbackName = listOfNotNull(manufacturer, Build.MODEL.takeIf(String::isNotBlank))
                .joinToString(" ")
                .ifBlank { Build.MODEL.ifBlank { "Android device" } }

            val hyperOsVersion = listOf("ro.mi.os.version.name", "ro.miui.ui.version.name")
                .firstNotNullOfOrNull { name ->
                    readProperty(name, allowLongValue = true)?.takeIf {
                        it.startsWith("OS", ignoreCase = true) ||
                            it.startsWith("HyperOS", ignoreCase = true)
                    }
                }

            return DeviceIdentity(
                displayName = marketName ?: fallbackName,
                model = Build.MODEL.ifBlank { "Unknown" },
                codename = Build.DEVICE.ifBlank { "Unknown" },
                hyperOsVersion = hyperOsVersion
            )
        }

        private fun readProperty(name: String, allowLongValue: Boolean = false): String? {
            return try {
                val process = ProcessBuilder("getprop", name)
                    .redirectErrorStream(true)
                    .start()
                if (!process.waitFor(2, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    return null
                }
                if (process.exitValue() != 0) return null
                process.inputStream.bufferedReader().use { it.readText().trim() }
                    .takeIf { value ->
                        value.isNotBlank() &&
                            !value.equals("unknown", ignoreCase = true) &&
                            (allowLongValue || !value.matches(Regex("[A-Za-z0-9._-]{9,}")))
                    }
            } catch (_: Exception) {
                null
            }
        }
    }
}
