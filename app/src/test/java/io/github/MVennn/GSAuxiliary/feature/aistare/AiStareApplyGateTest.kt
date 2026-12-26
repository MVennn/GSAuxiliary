package io.github.MVennn.GSAuxiliary.feature.aistare

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiStareApplyGateTest {
    @Test
    fun `a newer apply makes the previous token stale`() {
        val gate = AiStareApplyGate()
        val old = gate.begin()
        val new = gate.begin()
        assertFalse(gate.isCurrent(old))
        assertTrue(gate.isCurrent(new))
    }

    @Test
    fun `page reload or disabling invalidates the active token`() {
        val gate = AiStareApplyGate()
        val token = gate.begin()
        gate.invalidate()
        assertFalse(gate.isCurrent(token))
    }

    @Test
    fun `a new request after invalidation can proceed`() {
        val gate = AiStareApplyGate()
        gate.invalidate()
        val token = gate.begin()
        assertTrue(gate.isCurrent(token))
        assertFalse(gate.isCurrent(token - 1))
    }
}