package io.github.MVennn.GSAuxiliary.feature.stgsnap

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SnapshotCancelPolicyTest {
    @Test
    fun `cancelled task never starts a save`() {
        assertFalse(shouldStartSnapshotSave(cancelled = true))
        assertTrue(shouldStartSnapshotSave(cancelled = false))
    }

    @Test
    fun `a save that completed after cancel is discarded`() {
        assertTrue(shouldDiscardLateSnapshotSave(cancelled = true, saved = true))
        assertFalse(shouldDiscardLateSnapshotSave(cancelled = true, saved = false))
        assertFalse(shouldDiscardLateSnapshotSave(cancelled = false, saved = true))
    }
}