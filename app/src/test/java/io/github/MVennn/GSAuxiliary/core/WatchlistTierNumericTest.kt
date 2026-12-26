package io.github.MVennn.GSAuxiliary.core

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchlistTierNumericTest {
    @Test
    fun `BigDecimal zdf uses direct sign without string round trip`() {
        assertEquals(WatchlistTier.UP, WatchlistTier.ofZdf(BigDecimal("0.001")))
        assertEquals(WatchlistTier.DOWN, WatchlistTier.ofZdf(BigDecimal("-1.500")))
        assertEquals(WatchlistTier.FLAT, WatchlistTier.ofZdf(BigDecimal("0.000")))
    }

    @Test
    fun `other Number and non-finite handling is unchanged`() {
        assertEquals(WatchlistTier.UP, WatchlistTier.ofZdf(1))
        assertEquals(WatchlistTier.DOWN, WatchlistTier.ofZdf(-1.0))
        assertEquals(WatchlistTier.FLAT, WatchlistTier.ofZdf(0L))
        assertNull(WatchlistTier.ofZdf(Double.NaN))
        assertNull(WatchlistTier.ofZdf(Double.POSITIVE_INFINITY))
    }
}