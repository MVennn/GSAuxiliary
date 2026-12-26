package io.github.MVennn.GSAuxiliary.feature.market

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketFilterRestoreRuleTest {
    @Test
    fun `offscreen rows still force restore when hadHiddenRows is false`() {
        assertTrue(shouldRestoreDirectionRows(patcherSize = 2, hadHiddenRows = false))
    }

    @Test
    fun `legacy flag still restores when patcher reports zero`() {
        assertTrue(shouldRestoreDirectionRows(patcherSize = 0, hadHiddenRows = true))
    }

    @Test
    fun `no snapshots and no hidden rows needs no restore`() {
        assertFalse(shouldRestoreDirectionRows(patcherSize = 0, hadHiddenRows = false))
    }
}