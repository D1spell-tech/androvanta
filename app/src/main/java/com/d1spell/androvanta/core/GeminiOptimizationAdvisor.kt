package com.d1spell.androvanta.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GeminiDeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val codename: String,
    val androidVersion: String,
    val sdk: Int,
    val totalRamMiB: Long,
    val supportedRefreshRates: List<Int>,
    val currentSettings: Map<String, String>
)

data class GeminiOptimizationRecommendation(
    val actionId: String,
    val rationale: String
)

data class GeminiOptimizationAnalysis(
    val summary: String,
    val recommendations: List<GeminiOptimizationRecommendation>
)

/**
 * Optional advisor. The model can only select IDs from a fixed action allowlist.
 * It cannot return shell commands, package names, setting names or arbitrary values.
 */
object GeminiOptimizationAdvisor {
    const val MODEL_ID = "gemini-3.8-flash"
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_ID:generateContent"

    val requiredSettingKeys: Set<String> = setOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale",
        "global:disable_window_blurs",
        "global:mobile_data_always_on",
        "global:wifi_scan_always_enabled",
        "global:ble_scan_always_enabled",
        "system:peak_refresh_rate",
        "system:min_refresh_rate"
    )

    private val actionTargets: Map<String, Map<String, String>> = mapOf(
        "animations_half" to mapOf(
            "window_animation_scale" to "0.5",
            "transition_animation_scale" to "0.5",
            "animator_duration_scale" to "0.5"
        ),
        "window_blur_off" to mapOf("global:disable_window_blurs" to "1"),
        "mobile_data_always_on_off" to mapOf("global:mobile_data_always_on" to "0"),
        "wifi_scan_off" to mapOf("global:wifi_scan_always_enabled" to "0"),
        "ble_scan_off" to mapOf("global:ble_scan_always_enabled" to "0"),
        "refresh_adaptive" to mapOf(
            "system:peak_refresh_rate" to "__NULL__",
            "system:min_refresh_rate" to "__NULL__"
        )
    )

    fun allowedActionIds(settings: Map<String, String>): Set<String> = buildSet {
        val animationValues = listOf(
            settings["window_animation_scale"],
            settings["transition_animation_scale"],
            settings["animator_duration_scale"]
        )
        val parsedAnimations = animationValues.mapNotNull { value ->
            value?.toFloatOrNull()?.takeIf { it.isFinite() }
        }
        if (parsedAnimations.size == 3 &&
            parsedAnimations.all { it >= 0.5f } &&
            parsedAnimations.any { it > 0.5f }
        ) add("animations_half")

        if (settings["global:disable_window_blurs"] == "0") add("window_blur_off")
        if (settings["global:mobile_data_always_on"] == "1") add("mobile_data_always_on_off")
        if (settings["global:wifi_scan_always_enabled"] == "1") add("wifi_scan_off")
        if (settings["global:ble_scan_always_enabled"] == "1") add("ble_scan_off")

        val peak = settings["system:peak_refresh_rate"]
        val minimum = settings["system:min_refresh_rate"]
        if (peak != null && minimum != null && (peak != "__NULL__" || minimum != "__NULL__")) {
            add("refresh_adaptive")
        }
    }

    fun targetsFor(actionId: String): Map<String, String> =
        actionTargets[actionId]?.toMap().orEmpty()

    suspend fun analyze(apiKey: String, device: GeminiDeviceSnapshot): GeminiOptimizationAnalysis =
        withContext(Dispatchers.IO) {
            require(apiKey.length in 20..512) { "The Gemini API key is missing or invalid." }
            val allowedActions = allowedActionIds(device.currentSettings)
            if (allowedActions.isEmpty()) {
                return@withContext GeminiOptimizationAnalysis(
                    summary = "The current settings do not expose any supported optimization that is safe to recommend.",
                    recommendations = emptyList()
                )
            }

            val prompt = buildPrompt(device, allowedActions)
            val payload = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.2)
                        .put("maxOutputTokens", 1400)
                        .put("responseMimeType", "application/json")
                        .put("responseJsonSchema", responseSchema(allowedActions))
                )

            val responseText = post(payload.toString(), apiKey)
            parseResponse(responseText, allowedActions)
        }

    internal fun parseResponse(json: String, allowedActions: Set<String>): GeminiOptimizationAnalysis {
        val root = JSONObject(json)
        val summary = root.optString("summary").trim().take(700)
        if (summary.isBlank()) throw IOException("Gemini returned an empty summary.")

        val source = root.optJSONArray("recommendations") ?: JSONArray()
        val seen = mutableSetOf<String>()
        val recommendations = buildList {
            for (index in 0 until minOf(source.length(), 12)) {
                val item = source.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val rationale = item.optString("rationale")
                    .replace(Regex("""[\p{Cntrl}&&[^\n\t]]"""), "")
                    .trim()
                    .take(600)
                if (id !in allowedActions || id in seen || rationale.isBlank()) continue
                if (targetsFor(id).isEmpty()) continue
                seen += id
                add(GeminiOptimizationRecommendation(id, rationale))
                if (size >= 5) break
            }
        }
        return GeminiOptimizationAnalysis(summary, recommendations)
    }

    private fun buildPrompt(device: GeminiDeviceSnapshot, allowedActions: Set<String>): String {
        val deviceJson = JSONObject()
            .put("manufacturer", device.manufacturer)
            .put("model", device.model)
            .put("codename", device.codename)
            .put("androidVersion", device.androidVersion)
            .put("sdk", device.sdk)
            .put("totalRamMiB", device.totalRamMiB)
            .put("supportedRefreshRatesHz", JSONArray(device.supportedRefreshRates))
            .put("currentAndroidSettings", JSONObject(device.currentSettings))
        val allowed = JSONArray(allowedActions.sorted())
        return """
            You are an Android settings advisor. Review this device snapshot and its current, explicitly read Android settings.
            Device context: $deviceJson
            Allowed recommendation IDs: $allowed

            Return JSON with keys "summary" and "recommendations".
            "recommendations" must contain only IDs from the allowed list and a short, device-specific explanation.
            Do not invent actions, commands, package names, setting keys, values, root operations, kernel changes or thermal changes.
            Do not suggest disabling security, Google Play Services, telephony, permission controllers or core system packages.
            Only recommend an action when the supplied current value makes that action relevant.
            Prefer no recommendation over a speculative change. Explain user-visible trade-offs.
            No change is applied by this advisor; the user must review a locally defined change plan.
        """.trimIndent()
    }

    private fun responseSchema(allowedActions: Set<String>): JSONObject {
        val recommendationSchema = JSONObject()
            .put("type", "object")
            .put("additionalProperties", false)
            .put("required", JSONArray().put("id").put("rationale"))
            .put(
                "properties",
                JSONObject()
                    .put(
                        "id",
                        JSONObject()
                            .put("type", "string")
                            .put("enum", JSONArray(allowedActions.sorted()))
                    )
                    .put("rationale", JSONObject().put("type", "string"))
            )

        return JSONObject()
            .put("type", "object")
            .put("additionalProperties", false)
            .put("required", JSONArray().put("summary").put("recommendations"))
            .put(
                "properties",
                JSONObject()
                    .put("summary", JSONObject().put("type", "string"))
                    .put(
                        "recommendations",
                        JSONObject()
                            .put("type", "array")
                            .put("items", recommendationSchema)
                    )
            )
    }

    private fun post(body: String, apiKey: String): String {
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            instanceFollowRedirects = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching {
                    JSONObject(response).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                throw IOException(message ?: "Gemini request failed with HTTP $status.")
            }
            if (response.toByteArray(Charsets.UTF_8).size > 512 * 1024) {
                throw IOException("Gemini returned an unexpectedly large response.")
            }
            val root = JSONObject(response)
            val candidates = root.optJSONArray("candidates") ?: JSONArray()
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IOException("Gemini did not return a usable response.")
            val text = (0 until parts.length())
                .mapNotNull { parts.optJSONObject(it)?.optString("text") }
                .firstOrNull { it.isNotBlank() }
                ?: throw IOException("Gemini returned no structured text.")
            return text.trim()
        } finally {
            connection.disconnect()
        }
    }
}
