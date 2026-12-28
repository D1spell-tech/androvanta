package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebloatPlannerTest {
    private val now = 2_000_000_000L

    @Test
    fun minimalSelectsOnlyRecommendedApprovedPackages() {
        val apps = listOf(
            app("com.miui.analytics", "r"),
            app("com.google.android.partnersetup", "a", listCode = "g"),
            app("com.miui.securitycenter", "u"),
            app("com.example.not_in_profile", "r")
        )

        val candidates = DebloatPlanner.candidates(
            apps,
            DebloatPreset.MINIMAL,
            includeGoogle = false,
            now = now
        )

        assertEquals(
            listOf("com.miui.analytics"),
            candidates.filter { it.selectedByDefault }.map { it.app.packageName }
        )
        assertFalse(candidates.any { it.app.packageName == "com.miui.securitycenter" })
        assertFalse(candidates.any { it.app.packageName == "com.example.not_in_profile" })
    }

    @Test
    fun aggressivePreselectsAdvancedButGoogleRemainsOptIn() {
        val apps = listOf(
            app("com.miui.analytics", "r"),
            app("com.google.android.partnersetup", "a", listCode = "g"),
            app("com.android.wallpaper.livepicker", "a")
        )

        val candidates = DebloatPlanner.candidates(
            apps,
            DebloatPreset.AGGRESSIVE,
            includeGoogle = DebloatPreset.AGGRESSIVE.includeGoogleByDefault,
            now = now
        )

        assertTrue(candidates.first { it.app.packageName == "com.miui.analytics" }.selectedByDefault)
        assertTrue(candidates.first { it.app.packageName == "com.android.wallpaper.livepicker" }.selectedByDefault)
        val google = candidates.first { it.app.packageName == "com.google.android.partnersetup" }
        assertFalse(google.selectable)
        assertFalse(google.selectedByDefault)
    }

    @Test
    fun customPresetStartsWithNothingSelected() {
        val candidates = DebloatPlanner.candidates(
            listOf(
                app("com.miui.analytics", "r"),
                app("com.android.wallpaper.livepicker", "a")
            ),
            DebloatPreset.CUSTOM,
            includeGoogle = false,
            now = now
        )

        assertTrue(candidates.isNotEmpty())
        assertTrue(candidates.none { it.selectedByDefault })
        assertTrue(candidates.all { it.reason == DebloatCandidateReason.MANUAL_SELECTION })
    }

    @Test
    fun recentlyUsedAndRequiredPackagesCannotBeAutoSelected() {
        val recentlyUsed = app(
            "com.miui.analytics",
            "r",
            lastUsed = now - 2L * 24L * 60L * 60L * 1000L
        )
        val dependent = app("com.facebook.services", "r")
        val required = app(
            "com.miui.systemAdSolution",
            "r",
            neededBy = listOf(dependent.packageName)
        )

        val candidates = DebloatPlanner.candidates(
            listOf(recentlyUsed, dependent, required),
            DebloatPreset.AGGRESSIVE,
            includeGoogle = false,
            now = now
        )

        val recentCandidate = candidates.first { it.app.packageName == recentlyUsed.packageName }
        assertFalse(recentCandidate.selectedByDefault)
        assertTrue(recentCandidate.selectable)

        val requiredCandidate = candidates.first { it.app.packageName == required.packageName }
        assertFalse(requiredCandidate.selectedByDefault)
        assertFalse(requiredCandidate.selectable)
        assertEquals(DebloatCandidateReason.REQUIRED_BY_INSTALLED_APP, requiredCandidate.reason)
    }

    @Test
    fun googlePackagesBecomeSelectableOnlyAfterOptIn() {
        val google = app("com.google.android.partnersetup", "a", listCode = "g")

        val excluded = DebloatPlanner.candidates(
            listOf(google),
            DebloatPreset.BALANCED,
            includeGoogle = false,
            now = now
        ).single()
        assertFalse(excluded.selectable)
        assertFalse(excluded.selectedByDefault)

        val included = DebloatPlanner.candidates(
            listOf(google),
            DebloatPreset.BALANCED,
            includeGoogle = true,
            now = now
        ).single()
        assertTrue(included.selectable)
        assertFalse(included.selectedByDefault)
    }

    @Test
    fun disableOnlyRegistryEntriesAreNeverPreselected() {
        val app = app("com.xiaomi.tsmclient", "r")
        val candidate = DebloatPlanner.candidates(
            listOf(app),
            DebloatPreset.AGGRESSIVE,
            includeGoogle = false,
            now = now
        ).single()

        assertFalse(candidate.selectedByDefault)
        assertTrue(candidate.selectable)
        assertEquals(DebloatCandidateReason.DISABLE_ONLY, candidate.reason)
    }

    @Test
    fun packageWithoutUadMetadataIsManualOnly() {
        val app = app("com.miui.browser", "r").copy(uad = null)
        val candidate = DebloatPlanner.candidates(
            listOf(app),
            DebloatPreset.AGGRESSIVE,
            includeGoogle = false,
            now = now
        ).single()

        assertFalse(candidate.selectedByDefault)
        assertTrue(candidate.selectable)
        assertEquals("", candidate.removalCode)
        assertEquals(DebloatCandidateReason.MANUAL_SELECTION, candidate.reason)
    }

    @Test
    fun profileMatchesTheCuratedRegistryActionSets() {
        assertEquals(11, DebloatDeviceProfile.safeToDisablePackages.size)
        assertEquals(11, DebloatDeviceProfile.manualReviewPackages.size)
        assertTrue(DebloatDeviceProfile.safeToDisablePackages.intersect(DebloatDeviceProfile.manualReviewPackages).isEmpty())
        assertFalse(DebloatDeviceProfile.supportedPackages.contains("com.miui.securitycenter"))
        assertFalse(DebloatDeviceProfile.supportedPackages.contains("com.google.android.gms"))
    }

    @Test
    fun deviceProfileOnlyMatchesTheVerifiedModelAndPlatform() {
        assertTrue(
            DebloatDeviceProfile.isSupported(
                manufacturer = "Xiaomi",
                model = "2406APNFAG",
                codename = "degas",
                sdk = 36,
                hyperOsVersion = "OS3.0.304.0.WNERUXM"
            )
        )
        assertFalse(
            DebloatDeviceProfile.isSupported(
                manufacturer = "Xiaomi",
                model = "2406APNFAG",
                codename = "degas",
                sdk = 35,
                hyperOsVersion = "OS3.0.304.0.WNERUXM"
            )
        )
        assertFalse(
            DebloatDeviceProfile.isSupported(
                manufacturer = "Samsung",
                model = "2406APNFAG",
                codename = "degas",
                sdk = 36,
                hyperOsVersion = "OS3.0.304.0.WNERUXM"
            )
        )
    }

    private fun app(
        packageName: String,
        code: String,
        listCode: String = "o",
        neededBy: List<String> = emptyList(),
        lastUsed: Long? = now - 60L * 24L * 60L * 60L * 1000L
    ) = InstalledApp(
        label = packageName.substringAfterLast('.'),
        packageName = packageName,
        isSystem = true,
        enabled = true,
        classification = PackageClassification.classify(packageName, true),
        uad = UadPackageInfo(listCode, code, "test entry", neededBy = neededBy),
        lastUsedTime = lastUsed
    )
}
