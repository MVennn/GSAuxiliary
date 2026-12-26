package io.github.MVennn.GSAuxiliary.feature.watchlist

import io.github.MVennn.GSAuxiliary.core.WatchlistTier
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WatchlistTierRefreshPolicyTest {
    @Test
    fun `visible text wins over a stale zdf snapshot`() {
        val shown = WatchlistTier.ofText("+2.34%")
        assertEquals(shown, chooseWatchlistTier("+2.34%", BigDecimal("-1.20")))
    }

    @Test
    fun `field is only a fallback when visible text cannot be parsed`() {
        assertNull(WatchlistTier.ofText("--"))
        assertEquals(WatchlistTier.ofZdf(BigDecimal("-1.20")), chooseWatchlistTier("--", BigDecimal("-1.20")))
        assertEquals(WatchlistTier.FLAT, chooseWatchlistTier(null, null))
    }

    @Test
    fun `ticker is enabled only when feature is enabled and tiers differ`() {
        assertFalse(shouldRunWatchlistTicker(enabled = false, distinctTiers = 3))
        assertFalse(shouldRunWatchlistTicker(enabled = true, distinctTiers = 1))
        assertTrue(shouldRunWatchlistTicker(enabled = true, distinctTiers = 2))
    }
}