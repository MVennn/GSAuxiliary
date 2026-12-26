package io.github.MVennn.GSAuxiliary.feature

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeatureInstallSuccessTest {
    @Test
    fun `zero new hooks is a failed install even when no exception was thrown`() {
        assertFalse(isInstallSuccessful(bagSizeBefore = 12, bagSizeAfter = 12))
    }

    @Test
    fun `adding at least one hook is a successful install`() {
        assertTrue(isInstallSuccessful(bagSizeBefore = 12, bagSizeAfter = 13))
    }

    @Test
    fun `lost hooks are not success either`() {
        assertFalse(isInstallSuccessful(bagSizeBefore = 12, bagSizeAfter = 11))
    }
}