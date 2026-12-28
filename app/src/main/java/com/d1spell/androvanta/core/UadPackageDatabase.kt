package com.d1spell.androvanta.core

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * Offline community descriptions from the UAD-ng package dataset.
 * The compact l/r/d/dep/nb fields are retained from the upstream-generated database.
 * This data is explanatory only: it is not a device-specific removal recommendation.
 */
class UadPackageDatabase(context: Context) {
    private val entries: Map<String, UadPackageInfo> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching {
            val text = context.applicationContext.assets.open("packages_uad.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val root = JSONObject(text)
            val russianDescriptions = if (Locale.getDefault().language == "ru") {
                runCatching {
                    val localized = context.applicationContext.assets.open("packages_uad_ru.json")
                        .bufferedReader(Charsets.UTF_8).use { it.readText() }
                    JSONObject(localized)
                }.getOrNull()
            } else null
            buildMap(root.length()) {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val packageName = keys.next()
                    val value = root.optJSONObject(packageName) ?: continue
                    val sourceDescription = value.optString("d").trim()
                    val description = russianDescriptions?.optString(packageName)
                        ?.takeIf { it.isNotBlank() && it != "null" } ?: sourceDescription
                    if (description.isBlank()) continue
                    put(
                        packageName,
                        UadPackageInfo(
                            listCode = value.optString("l"),
                            removalCode = value.optString("r"),
                            description = description,
                            dependencies = value.optStringList("dep"),
                            neededBy = value.optStringList("nb")
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun find(packageName: String): UadPackageInfo? = entries[packageName]

    private fun JSONObject.optStringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return buildList(array.length()) {
            for (index in 0 until array.length()) {
                val value = array.optString(index).takeIf(String::isNotBlank) ?: continue
                add(value)
            }
        }
    }
}
