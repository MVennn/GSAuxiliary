package io.github.MVennn.GSAuxiliary.feature.market

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketFilterRowCacheTest {
    @Test
    fun `same code and percent objects are a cache hit including absent percent`() {
        val code = Any()
        val pct = Any()
        assertTrue(isRowViewsCacheHit(code, pct, code, pct))
        assertTrue(isRowViewsCacheHit(code, null, code, null))
    }

    @Test
    fun `a new TextView object is a miss even when the old weak reference is still alive`() {
        val oldCode = Any()
        val newCode = Any()
        assertFalse(isRowViewsCacheHit(oldCode, null, newCode, null))
    }

    @Test
    fun `replaced percent view or missing current code is a miss`() {
        val code = Any()
        val pct = Any()
        assertFalse(isRowViewsCacheHit(code, pct, code, Any()))
        assertFalse(isRowViewsCacheHit(code, null, code, pct))
        assertFalse(isRowViewsCacheHit(null, pct, code, pct))
        assertFalse(isRowViewsCacheHit(code, null, null, null))
    }
}