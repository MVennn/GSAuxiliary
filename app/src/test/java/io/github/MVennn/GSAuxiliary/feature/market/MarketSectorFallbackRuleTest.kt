package io.github.MVennn.GSAuxiliary.feature.market

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketSectorFallbackRuleTest {
    @Test
    fun `root is rejected even when the subtree looks like a grid`() {
        assertFalse(isFallbackGridCandidate(isRoot = true, isGroup = true, isShown = true, hasGrid = true))
    }

    @Test
    fun `local visible grid is accepted`() {
        assertTrue(isFallbackGridCandidate(isRoot = false, isGroup = true, isShown = true, hasGrid = true))
    }

    @Test
    fun `hidden non-grid or non-group candidates are rejected`() {
        assertFalse(isFallbackGridCandidate(isRoot = false, isGroup = true, isShown = false, hasGrid = true))
        assertFalse(isFallbackGridCandidate(isRoot = false, isGroup = true, isShown = true, hasGrid = false))
        assertFalse(isFallbackGridCandidate(isRoot = false, isGroup = false, isShown = true, hasGrid = true))
    }
}