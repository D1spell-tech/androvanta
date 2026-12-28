package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiOptimizationAdvisorTest {
    @Test
    fun onlyRecommendationsRelevantToObservedSettingsAreAllowed() {
        val settings = mapOf(
            "window_animation_scale" to "1.0",
            "transition_animation_scale" to "1.0",
            "animator_duration_scale" to "1.0",
            "global:disable_window_blurs" to "0",
            "global:mobile_data_always_on" to "1",
            "global:wifi_scan_always_enabled" to "1",
            "global:ble_scan_always_enabled" to "1",
            "system:peak_refresh_rate" to "120.0",
            "system:min_refresh_rate" to "60.0"
        )

        val allowed = GeminiOptimizationAdvisor.allowedActionIds(settings)

        assertEquals(
            setOf(
                "animations_half",
                "window_blur_off",
                "mobile_data_always_on_off",
                "wifi_scan_off",
                "ble_scan_off",
                "refresh_adaptive"
            ),
            allowed
        )
    }

    @Test
    fun animationSuggestionNeverRaisesAnAlreadyLowerScale() {
        val settings = mapOf(
            "window_animation_scale" to "0.0",
            "transition_animation_scale" to "1.0",
            "animator_duration_scale" to "1.0"
        )

        assertFalse(
            "The advisor must not raise a 0.0 scale to 0.5.",
            GeminiOptimizationAdvisor.allowedActionIds(settings).contains("animations_half")
        )
    }

    @Test
    fun emptyOrAlreadyOptimizedSettingsDoNotAllowSpeculativeActions() {
        assertTrue(GeminiOptimizationAdvisor.allowedActionIds(emptyMap()).isEmpty())

        val settings = mapOf(
            "window_animation_scale" to "0.5",
            "transition_animation_scale" to "0.5",
            "animator_duration_scale" to "0.5",
            "global:disable_window_blurs" to "1",
            "global:mobile_data_always_on" to "0",
            "global:wifi_scan_always_enabled" to "0",
            "global:ble_scan_always_enabled" to "0",
            "system:peak_refresh_rate" to "__NULL__",
            "system:min_refresh_rate" to "__NULL__"
        )

        assertTrue(GeminiOptimizationAdvisor.allowedActionIds(settings).isEmpty())
    }

    @Test
    fun parserRejectsUnknownActionsAndDuplicateRecommendations() {
        val json = """
            {
              "summary": "Only supported changes are listed.",
              "recommendations": [
                {"id": "animations_half", "rationale": "The current scale is 1.0."},
                {"id": "arbitrary_shell_command", "rationale": "Run a command."},
                {"id": "animations_half", "rationale": "Duplicate."},
                {"id": "window_blur_off", "rationale": "Not included in the observed allowlist."}
              ]
            }
        """.trimIndent()

        val result = GeminiOptimizationAdvisor.parseResponse(
            json,
            allowedActions = setOf("animations_half")
        )

        assertEquals("Only supported changes are listed.", result.summary)
        assertEquals(1, result.recommendations.size)
        assertEquals("animations_half", result.recommendations.single().actionId)
        assertFalse(GeminiOptimizationAdvisor.targetsFor("arbitrary_shell_command").isNotEmpty())
    }

    @Test
    fun everyAllowedActionMapsToFixedLocalTargets() {
        assertEquals(
            mapOf(
                "window_animation_scale" to "0.5",
                "transition_animation_scale" to "0.5",
                "animator_duration_scale" to "0.5"
            ),
            GeminiOptimizationAdvisor.targetsFor("animations_half")
        )
        assertEquals(
            mapOf("global:disable_window_blurs" to "1"),
            GeminiOptimizationAdvisor.targetsFor("window_blur_off")
        )
        assertTrue(GeminiOptimizationAdvisor.targetsFor("anything_else").isEmpty())
    }
}
