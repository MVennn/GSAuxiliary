package io.github.MVennn.GSAuxiliary.feature.market

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarketOverviewTargetHeightTest {
    private val factor = 0.666f

    @Test
    fun `target uses original area minus original chart plus scaled chart`() {
        assertEquals(411 - 268 + (268 * factor).toInt(), overviewTargetHeight(411, 268, factor))
    }

    @Test
    fun `switching between equal-height charts returns the same target`() {
        val first = overviewTargetHeight(411, 268, factor)
        val second = overviewTargetHeight(411, 268, factor)
        assertEquals(first, second)
        assertTrue(second < 411)
    }

    @Test
    fun `taller replacement chart recalculates from the original area baseline`() {
        val shortChart = overviewTargetHeight(411, 268, factor)
        val tallChart = overviewTargetHeight(411, 310, factor)
        assertTrue(tallChart < shortChart)
        assertTrue(tallChart < 411)
    }
}