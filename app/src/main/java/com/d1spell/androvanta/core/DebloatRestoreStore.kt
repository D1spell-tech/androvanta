package com.d1spell.androvanta.core

import android.content.Context

/** Tracks only packages disabled by AndroVanta's Debloat presets. */
class DebloatRestoreStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "androvanta_debloat_restore",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun packages(): Set<String> =
        preferences.getStringSet(KEY_PACKAGES, emptySet())?.toSet().orEmpty()

    @Synchronized
    fun add(packageName: String) {
        val updated = packages() + packageName
        preferences.edit().putStringSet(KEY_PACKAGES, updated).apply()
    }

    @Synchronized
    fun remove(packageName: String) {
        val updated = packages() - packageName
        val editor = preferences.edit()
        if (updated.isEmpty()) editor.remove(KEY_PACKAGES)
        else editor.putStringSet(KEY_PACKAGES, updated)
        editor.apply()
    }

    companion object {
        private const val KEY_PACKAGES = "disabled_by_androvanta"
    }
}
