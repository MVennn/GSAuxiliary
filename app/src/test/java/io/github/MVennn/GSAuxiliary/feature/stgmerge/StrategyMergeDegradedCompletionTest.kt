package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StrategyMergeDegradedCompletionTest {
    @Test
    fun `degraded run with a larger cache is eligible for the cache-keep branch`() {
        assertTrue(shouldStampDegradedCompletion(degraded = true, cachedSize = 212, uniqueSize = 100))
    }

    @Test
    fun `non-degraded or non-larger cache must not take the cache-keep branch`() {
        assertFalse(shouldStampDegradedCompletion(degraded = false, cachedSize = 212, uniqueSize = 100))
        assertFalse(shouldStampDegradedCompletion(degraded = true, cachedSize = 100, uniqueSize = 100))
        assertFalse(shouldStampDegradedCompletion(degraded = true, cachedSize = 0, uniqueSize = 100))
    }
}