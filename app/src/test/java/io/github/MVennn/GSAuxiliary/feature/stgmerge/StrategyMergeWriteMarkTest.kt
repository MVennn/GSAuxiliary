package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StrategyMergeWriteMarkTest {
    @Test
    fun `unchanged count does not record a fresh write`() {
        assertFalse(shouldMarkMergeWrite("策略个股212只", "策略个股212只", written = true))
    }

    @Test
    fun `changed and written count records a write`() {
        assertTrue(shouldMarkMergeWrite("策略个股212只", "策略个股213只", written = true))
    }

    @Test
    fun `failed write does not record a write even if text differs`() {
        assertFalse(shouldMarkMergeWrite("策略个股212只", "策略个股213只", written = false))
    }
}