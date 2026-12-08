package com.sungsan.thaiscannerv1

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyenceScannerModelTest {
    @Test
    fun enablesTheSdkForTheModelReportedByThePhysicalHandheld() {
        assertTrue(isBtA500Model("BTA500"))
    }

    @Test
    fun recognizesTheProductNameAndBta500Variants() {
        assertTrue(isBtA500Model("BT-A500"))
        assertTrue(isBtA500Model("KEYENCE BT-A500GC"))
    }

    @Test
    fun leavesTheSdkOffOnTheEmulatorAndOtherModels() {
        assertFalse(isBtA500Model("sdk_gphone16k_x86_64"))
        assertFalse(isBtA500Model("BT-A700"))
    }
}
