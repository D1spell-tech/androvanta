package com.d1spell.androvanta.ui

import android.content.Context

enum class AppLanguage(val preferenceValue: String, val localeTag: String?) {
    SYSTEM("system", null),
    ENGLISH("en", "en"),
    RUSSIAN("ru", "ru");

    companion object {
        fun fromPreference(value: String?): AppLanguage =
            entries.firstOrNull { it.preferenceValue == value } ?: SYSTEM
    }
}

enum class ThemeMode(val preferenceValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    AMOLED("amoled");

    companion object {
        fun fromPreference(value: String?): ThemeMode =
            entries.firstOrNull { it.preferenceValue == value } ?: SYSTEM
    }
}

enum class AccentPalette(val preferenceValue: String) {
    ANDROVANTA("androvanta"),
    COLORFUL("colorful"),
    MATERIAL_YOU("material_you"),
    CUSTOM("custom");

    companion object {
        fun fromPreference(value: String?): AccentPalette =
            entries.firstOrNull { it.preferenceValue == value } ?: ANDROVANTA
    }
}

/**
 * Small, local-only preference store.
 *
 * No account, network access or backup is required for language and appearance.
 */
data class CustomPaletteHex(
    val primary: String = "#79E0CE",
    val secondary: String = "#B7A7FF",
    val tertiary: String = "#FFB68C",
    val background: String = "#0B1014",
    val surface: String = "#121A20"
) {
    fun isValid(): Boolean = listOf(primary, secondary, tertiary, background, surface)
        .all { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) }
}

object AppPreferences {
    private const val FILE_NAME = "androvanta_preferences"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_PALETTE = "accent_palette"
    private const val KEY_CUSTOM_PRIMARY = "custom_primary"
    private const val KEY_CUSTOM_SECONDARY = "custom_secondary"
    private const val KEY_CUSTOM_TERTIARY = "custom_tertiary"
    private const val KEY_CUSTOM_BACKGROUND = "custom_background"
    private const val KEY_CUSTOM_SURFACE = "custom_surface"

    private fun preferences(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun language(context: Context): AppLanguage =
        AppLanguage.fromPreference(preferences(context).getString(KEY_LANGUAGE, "system"))

    fun themeMode(context: Context): ThemeMode =
        ThemeMode.fromPreference(preferences(context).getString(KEY_THEME, "system"))

    fun accentPalette(context: Context): AccentPalette =
        AccentPalette.fromPreference(preferences(context).getString(KEY_PALETTE, "androvanta"))

    fun setLanguage(context: Context, value: AppLanguage) {
        preferences(context).edit().putString(KEY_LANGUAGE, value.preferenceValue).commit()
    }

    fun setThemeMode(context: Context, value: ThemeMode) {
        preferences(context).edit().putString(KEY_THEME, value.preferenceValue).apply()
    }

    fun setAccentPalette(context: Context, value: AccentPalette) {
        preferences(context).edit().putString(KEY_PALETTE, value.preferenceValue).apply()
    }

    fun customPalette(context: Context): CustomPaletteHex {
        val prefs = preferences(context)
        return CustomPaletteHex(
            primary = prefs.getString(KEY_CUSTOM_PRIMARY, "#79E0CE") ?: "#79E0CE",
            secondary = prefs.getString(KEY_CUSTOM_SECONDARY, "#B7A7FF") ?: "#B7A7FF",
            tertiary = prefs.getString(KEY_CUSTOM_TERTIARY, "#FFB68C") ?: "#FFB68C",
            background = prefs.getString(KEY_CUSTOM_BACKGROUND, "#0B1014") ?: "#0B1014",
            surface = prefs.getString(KEY_CUSTOM_SURFACE, "#121A20") ?: "#121A20"
        )
    }

    fun setCustomPalette(context: Context, palette: CustomPaletteHex): Boolean {
        if (!palette.isValid()) return false
        return preferences(context).edit()
            .putString(KEY_CUSTOM_PRIMARY, palette.primary.uppercase())
            .putString(KEY_CUSTOM_SECONDARY, palette.secondary.uppercase())
            .putString(KEY_CUSTOM_TERTIARY, palette.tertiary.uppercase())
            .putString(KEY_CUSTOM_BACKGROUND, palette.background.uppercase())
            .putString(KEY_CUSTOM_SURFACE, palette.surface.uppercase())
            .putString(KEY_PALETTE, AccentPalette.CUSTOM.preferenceValue)
            .commit()
    }
}
