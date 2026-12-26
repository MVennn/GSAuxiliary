package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StrategyMergeBridgeSnapshotTest {
    @Test
    fun `two aggregated pages keep independent snapshots`() {
        val a = Any()
        val b = Any()
        val mergedA = listOf(Any())
        val mergedB = listOf(Any())
        StrategyMergeBridge.clear()
        StrategyMergeBridge.publish(mergedA, mergedA, a, "a", listOf("a"))
        StrategyMergeBridge.publish(mergedB, mergedB, b, "b", listOf("b"))
        assertSame(mergedA, StrategyMergeBridge.mergedFor(a))
        assertSame(mergedB, StrategyMergeBridge.mergedFor(b))
        assertTrue(StrategyMergeBridge.isFor(a))
        assertTrue(StrategyMergeBridge.isFor(b))
        StrategyMergeBridge.clear()
    }

    @Test
    fun `destroying one page only clears that pages snapshot`() {
        val a = Any()
        val b = Any()
        val mergedA = listOf(Any())
        val mergedB = listOf(Any())
        StrategyMergeBridge.clear()
        StrategyMergeBridge.publish(mergedA, mergedA, a, "a", listOf("a"))
        StrategyMergeBridge.publish(mergedB, mergedB, b, "b", listOf("b"))
        StrategyMergeBridge.clearFor(b)
        assertNull(StrategyMergeBridge.mergedFor(b))
        assertFalse(StrategyMergeBridge.isFor(b))
        assertSame(mergedA, StrategyMergeBridge.mergedFor(a))
        assertTrue(StrategyMergeBridge.isFor(a))
        StrategyMergeBridge.clear()
    }

    @Test
    fun `missing owner never falls back to another pages snapshot`() {
        val a = Any()
        val mergedA = listOf(Any())
        StrategyMergeBridge.clear()
        StrategyMergeBridge.publish(mergedA, mergedA, a, "a", listOf("a"))
        assertNull(StrategyMergeBridge.mergedFor(null))
        assertFalse(StrategyMergeBridge.isFor(null))
        assertNull(StrategyMergeBridge.keepOnly(null, mergedA))
        StrategyMergeBridge.publish(emptyList<Any>(), emptyList<Any>(), a, "a", listOf("a"))
        assertNull(StrategyMergeBridge.mergedFor(a))
        StrategyMergeBridge.clear()
    }
}