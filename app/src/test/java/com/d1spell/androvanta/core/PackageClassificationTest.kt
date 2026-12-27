package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PackageClassificationTest {
    @Test
    fun coreAndroidPackagesAreProtected() {
        assertEquals(
            PackageClass.PROTECTED,
            PackageClassification.classify("com.android.systemui", isSystem = true)
        )
        assertEquals(
            PackageClass.PROTECTED,
            PackageClassification.classify("com.android.providers.telephony", isSystem = true)
        )
    }

    @Test
    fun ordinarySystemPackagesAreNotCalledSafe() {
        assertEquals(
            PackageClass.SYSTEM,
            PackageClassification.classify("com.vendor.optional", isSystem = true)
        )
    }

    @Test
    fun userPackagesAreIdentifiedSeparately() {
        assertEquals(
            PackageClass.USER,
            PackageClassification.classify("com.example.app", isSystem = false)
        )
    }
}
