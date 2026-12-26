package io.github.MVennn.GSAuxiliary.core

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfigDeliveryGateTest {
    @Test
    fun `close waits for the callback already inside deliver`() {
        val gate = ConfigDeliveryGate()
        gate.open()
        val token = gate.begin()!!
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val delivered = AtomicBoolean(false)
        val closed = AtomicBoolean(false)

        val deliverThread = Thread {
            delivered.set(gate.deliver(token) {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
            })
        }
        deliverThread.start()
        assertTrue(entered.await(5, TimeUnit.SECONDS))

        val closeThread = Thread {
            gate.close()
            closed.set(true)
        }
        closeThread.start()
        closeThread.join(200)
        assertFalse(closed.get(), "close returned while a callback was still running")

        release.countDown()
        deliverThread.join(5000)
        closeThread.join(5000)
        assertTrue(delivered.get())
        assertTrue(closed.get())
        assertFalse(gate.deliver(token) { error("delivered after close") })
    }

    @Test
    fun `closing invalidates a token captured before close`() {
        val gate = ConfigDeliveryGate()
        gate.open()
        val token = gate.begin()!!
        gate.close()
        assertFalse(gate.deliver(token) { error("stale token delivered") })
        assertNull(gate.begin())
    }

    @Test
    fun `reopen increments generation and rejects the old drain token`() {
        val gate = ConfigDeliveryGate()
        gate.open()
        val old = gate.begin()!!
        gate.close()
        gate.open()
        val current = gate.begin()!!
        assertTrue(current != old)
        assertFalse(gate.deliver(old) { error("old generation delivered after reopen") })
        assertTrue(gate.deliver(current) { })
    }
}