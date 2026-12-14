package com.sungsan.thaiscannerv1

import org.junit.Assert.assertEquals
import org.junit.Test

class LotPresentationTest {
    @Test fun stageFollowsTheExistingInputs() {
        assertEquals(LotStage.CARTON, lotStage(true, false, false, false, false))
        assertEquals(LotStage.REQUEST, lotStage(false, true, false, false, false))
        assertEquals(LotStage.LOT, lotStage(false, true, true, false, false))
        assertEquals(LotStage.WAIT, lotStage(false, false, true, true, false))
        assertEquals(LotStage.WAIT, lotStage(false, false, false, true, true))
        assertEquals(LotStage.DONE, lotStage(false, false, true, true, true))
    }

    @Test fun progressIsBoundedAndUsesTheDisplayedUnits() {
        assertEquals(0, lotProgress("", ""))
        assertEquals(0, lotProgress("0", "0"))
        assertEquals(0, lotProgress("1,000", "-2"))
        assertEquals(545, lotProgress("44,000", "24,000"))
        assertEquals(1000, lotProgress("200", "201"))
        assertEquals(1000, lotProgress("44,000", "44,000"))
        assertEquals(999, lotProgress("100,000", "99,999"))
    }

    @Test fun completionNeedsPositiveExactTotals() {
        assertEquals(false, lotTotalsMatch("0", "0"))
        assertEquals(false, lotTotalsMatch("", ""))
        assertEquals(false, lotTotalsMatch("100", "101"))
        assertEquals(true, lotTotalsMatch("1,200", "1,200"))
    }
}
