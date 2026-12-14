package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkbenchBarsTest {
    @Test
    fun indicatorIsCenteredOnTheSelectedButtonAtBothSizes() {
        assertEquals(26f, tabIndicatorLeft(0, 160, 108), 0f)
        assertEquals(186f, tabIndicatorLeft(160, 160, 108), 0f)
        assertEquals(846f, tabIndicatorLeft(672, 672, 324), 0f)
    }

    @Test
    fun onlyPaneChangesAnimate() {
        assertFalse(animateTabChange(null, false, true))
        assertFalse(animateTabChange(false, false, true))
        assertFalse(animateTabChange(true, true, true))
        assertTrue(animateTabChange(true, false, true))
        assertTrue(animateTabChange(false, true, true))
    }

    @Test
    fun disabledMotionAlwaysSnapsToTheTarget() {
        assertFalse(animateTabChange(false, true, false))
        assertFalse(animateTabChange(true, false, false))
    }
}
