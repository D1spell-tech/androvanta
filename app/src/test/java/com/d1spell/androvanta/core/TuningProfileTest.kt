package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TuningProfileTest {
    @Test
    fun balancedProfileChangesOnlyAnimationScales() {
        assertEquals("0.5", TuningProfile.BALANCED.animationScale)
        assertEquals(null, TuningProfile.BALANCED.batterySaver)
    }

    @Test
    fun batteryProfileEnablesBuiltInPowerSaver() {
        assertEquals("0.5", TuningProfile.BATTERY.animationScale)
        assertEquals(true, TuningProfile.BATTERY.batterySaver)
    }

    @Test
    fun performanceProfileDisablesAnimationsAndPowerSaver() {
        assertEquals("0.0", TuningProfile.PERFORMANCE.animationScale)
        assertEquals(false, TuningProfile.PERFORMANCE.batterySaver)
    }

    @Test
    fun operationResultOnlyReportsAppliedOrRestoredAsSuccess() {
        assertTrue(TuningOperationResult(TuningResultCode.APPLIED).succeeded)
        assertTrue(TuningOperationResult(TuningResultCode.RESTORED).succeeded)
        assertFalse(TuningOperationResult(TuningResultCode.ROOT_REQUIRED).succeeded)
        assertFalse(TuningOperationResult(TuningResultCode.VERIFY_FAILED).succeeded)
    }
}
