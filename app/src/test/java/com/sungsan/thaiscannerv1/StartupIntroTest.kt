package com.sungsan.thaiscannerv1

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupIntroTest {
    @Test
    fun freshRootLaunchShowsTheIntro() {
        assertTrue(shouldShowStartupIntro(restored = false, taskRoot = true, motionEnabled = true))
    }

    @Test
    fun restoredAndSecondaryActivitiesSkipTheIntro() {
        assertFalse(shouldShowStartupIntro(restored = true, taskRoot = true, motionEnabled = true))
        assertFalse(shouldShowStartupIntro(restored = false, taskRoot = false, motionEnabled = true))
    }

    @Test
    fun reducedMotionSkipsTheIntro() {
        assertFalse(shouldShowStartupIntro(restored = false, taskRoot = true, motionEnabled = false))
    }
}
