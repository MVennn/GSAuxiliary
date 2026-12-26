package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StrategyMergeBridgeBusyTest {
    @Test
    fun `busy is isolated per page owner`() {
        val a = Any()
        val b = Any()
        try {
            StrategyMergeBridge.setBusy(a, true)
            StrategyMergeBridge.setBusy(b, true)
            StrategyMergeBridge.setBusy(a, false)
            assertFalse(StrategyMergeBridge.isBusy(a))
            assertTrue(StrategyMergeBridge.isBusy(b))

            StrategyMergeBridge.setBusy(a, true)
            StrategyMergeBridge.setBusy(b, false)
            assertTrue(StrategyMergeBridge.isBusy(a))
            assertFalse(StrategyMergeBridge.isBusy(b))
        } finally {
            StrategyMergeBridge.setBusy(a, false)
            StrategyMergeBridge.setBusy(b, false)
        }
    }

    @Test
    fun `unknown owner is never reported busy`() {
        val a = Any()
        val other = Any()
        try {
            StrategyMergeBridge.setBusy(a, true)
            assertFalse(StrategyMergeBridge.isBusy(other))
            assertFalse(StrategyMergeBridge.isBusy(null))
        } finally {
            StrategyMergeBridge.setBusy(a, false)
        }
    }

    @Test
    fun `clear snapshot keeps an owner busy flag intact`() {
        val a = Any()
        try {
            StrategyMergeBridge.setBusy(a, true)
            StrategyMergeBridge.clear()
            assertTrue(StrategyMergeBridge.isBusy(a))
        } finally {
            StrategyMergeBridge.setBusy(a, false)
        }
    }
}