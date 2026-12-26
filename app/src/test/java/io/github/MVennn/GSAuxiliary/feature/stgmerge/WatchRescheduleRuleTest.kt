package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WatchRescheduleRuleTest {
    @Test
    fun `current registered watch may rearm but cleared watch must not`() {
        val current = Any()
        val old = Any()
        assertTrue(shouldRearmWatch(current, current))
        assertFalse(shouldRearmWatch(old, current))
        assertFalse(shouldRearmWatch(old, null))
        assertFalse(shouldRearmWatch(null, current))
    }
}