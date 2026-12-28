package com.d1spell.androvanta.core

/**
 * Initial Android Debloat profile. The package list is intentionally copied from
 * registry/packages.tsv (safe_to_remove and disable_only only). Critical packages
 * are absent. Actions are always reversible disable/enable operations.
 */
object DebloatDeviceProfile {
    const val DISPLAY_NAME = "Xiaomi 14T (degas) · HyperOS 3 · Android 16"

    val safeToDisablePackages: Set<String> = setOf(
        "com.miui.analytics",
        "com.miui.browser",
        "com.miui.video",
        "com.facebook.appmanager",
        "com.facebook.services",
        "com.facebook.system",
        "com.android.wallpaper.livepicker",
        "com.xiaomi.appfinder",
        "com.miui.barrage",
        "com.miui.yellowpage",
        "com.android.browser"
    )

    val manualReviewPackages: Set<String> = setOf(
        "com.miui.systemAdSolution",
        "com.xiaomi.analytics",
        "com.miui.daemon",
        "com.google.android.partnersetup",
        "com.bsp.catchlog",
        "com.xiaomi.tsmclient",
        "com.xiaomi.vsimcore",
        "com.xiaomi.mi_connect_service",
        "com.xiaomi.market",
        "com.miui.msa.global",
        "com.miui.catchlog"
    )

    val supportedPackages: Set<String> = safeToDisablePackages + manualReviewPackages

    fun isSupported(
        manufacturer: String,
        model: String,
        codename: String,
        sdk: Int,
        hyperOsVersion: String?
    ): Boolean =
        manufacturer.equals("Xiaomi", ignoreCase = true) &&
            model.equals("2406APNFAG", ignoreCase = true) &&
            codename.equals("degas", ignoreCase = true) &&
            sdk == 36 &&
            hyperOsVersion?.startsWith("OS3", ignoreCase = true) == true
}

/** Prune-style presets using the bundled UAD-ng labels as explanatory metadata. */
enum class DebloatPreset(
    val maxLevel: Int,
    val preselectedMaxLevel: Int,
    val includeGoogleByDefault: Boolean
) {
    MINIMAL(1, 1, false),
    BALANCED(2, 1, false),
    AGGRESSIVE(2, 2, false),
    CUSTOM(2, 0, false)
}

enum class DebloatCandidateReason {
    GOOGLE_EXCLUDED,
    RECENTLY_USED,
    REQUIRED_BY_INSTALLED_APP,
    ADVANCED_CLASS,
    EXPERT_CLASS,
    MANUAL_SELECTION,
    DISABLE_ONLY
}

data class DebloatCandidate(
    val app: InstalledApp,
    val level: Int,
    val removalCode: String,
    val selectable: Boolean,
    val selectedByDefault: Boolean,
    val reason: DebloatCandidateReason?
)

object DebloatPlanner {
    private const val RECENT_USE_WINDOW_MS = 30L * 24L * 60L * 60L * 1000L

    fun candidates(
        apps: List<InstalledApp>,
        preset: DebloatPreset,
        includeGoogle: Boolean,
        now: Long = System.currentTimeMillis()
    ): List<DebloatCandidate> {
        val installedEnabled = apps.asSequence()
            .filter { it.enabled }
            .map { it.packageName }
            .toHashSet()

        return apps.mapNotNull { app ->
            if (app.packageName !in DebloatDeviceProfile.supportedPackages) return@mapNotNull null
            if (!app.isSystem || !app.enabled || PackageClassification.isProtected(app.packageName)) {
                return@mapNotNull null
            }

            val uad = app.uad
            val removalCode = uad?.removalCode?.trim()?.lowercase().orEmpty()
            val level = when (removalCode) {
                "r" -> 1
                "a" -> 2
                "" -> 2
                // Expert and Unsafe entries are never candidates in this device profile.
                else -> return@mapNotNull null
            }
            // A missing UAD entry is not equivalent to a Recommended entry.
            // Keep it manually selectable but never preselect it automatically.
            val disableOnly = app.packageName in DebloatDeviceProfile.manualReviewPackages
            val missingUadMetadata = uad == null || removalCode.isBlank()
            val manualReviewOnly = disableOnly || missingUadMetadata
            if (level > preset.maxLevel) return@mapNotNull null

            val isGoogle = uad?.listCode?.trim()?.lowercase()?.let { it == "g" || it == "google" } == true
            val googleExcluded = isGoogle && !includeGoogle
            val recentlyUsed = app.lastUsedTime?.let { lastUsed ->
                lastUsed > 0L && lastUsed <= now && now - lastUsed < RECENT_USE_WINDOW_MS
            } == true
            val requiredByInstalledApp = uad?.neededBy.orEmpty().any { dependency ->
                dependency in installedEnabled && dependency != app.packageName
            }

            val selectedByDefault = !manualReviewOnly &&
                !googleExcluded &&
                !requiredByInstalledApp &&
                !recentlyUsed &&
                level <= preset.preselectedMaxLevel
            val reason = when {
                googleExcluded -> DebloatCandidateReason.GOOGLE_EXCLUDED
                requiredByInstalledApp -> DebloatCandidateReason.REQUIRED_BY_INSTALLED_APP
                recentlyUsed -> DebloatCandidateReason.RECENTLY_USED
                disableOnly -> DebloatCandidateReason.DISABLE_ONLY
                missingUadMetadata -> DebloatCandidateReason.MANUAL_SELECTION
                level == 2 && preset.preselectedMaxLevel < 2 && preset != DebloatPreset.CUSTOM ->
                    DebloatCandidateReason.ADVANCED_CLASS
                preset == DebloatPreset.CUSTOM -> DebloatCandidateReason.MANUAL_SELECTION
                else -> null
            }

            DebloatCandidate(
                app = app,
                level = level,
                removalCode = removalCode,
                selectable = !googleExcluded && !requiredByInstalledApp,
                selectedByDefault = selectedByDefault,
                reason = reason
            )
        }.sortedWith(
            compareBy<DebloatCandidate>({ !it.selectedByDefault }, { it.level }, { it.app.label.lowercase() })
        )
    }
}
