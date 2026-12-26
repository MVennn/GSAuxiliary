package io.github.MVennn.GSAuxiliary.feature

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeferredSyncEpochTest {
    @Test
    fun `detach invalidates a pending deferred token`() {
        val epoch = DeferredSyncEpoch()
        val pending = epoch.current()
        epoch.invalidate()
        assertFalse(epoch.isCurrent(pending))
    }

    @Test
    fun `reattaching after detach does not revive the old token`() {
        val epoch = DeferredSyncEpoch()
        val old = epoch.current()
        epoch.invalidate()
        val fresh = epoch.current()
        assertTrue(epoch.isCurrent(fresh))
        assertFalse(epoch.isCurrent(old))
    }

    @Test
    fun `a new schedule after detach is still valid`() {
        val epoch = DeferredSyncEpoch()
        epoch.invalidate()
        val token = epoch.current()
        assertTrue(epoch.isCurrent(token))
    }
}