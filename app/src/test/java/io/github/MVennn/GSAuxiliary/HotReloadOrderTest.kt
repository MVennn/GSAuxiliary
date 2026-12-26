package io.github.MVennn.GSAuxiliary

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HotReloadOrderTest {
    @Test
    fun `new install runs only after main thread executes old teardown and unhook`() {
        val events = ArrayList<String>()
        var queued: (() -> Unit)? = null

        runHotReloadOrdered(
            onMain = { block -> queued = block },
            oldTeardown = { events += "teardown" },
            oldUnhook = { events += "unhook" },
            installNew = { events += "install" },
        )

        assertTrue(events.isEmpty())
        queued!!.invoke()
        assertEquals(listOf("teardown", "unhook", "install"), events)
    }

    @Test
    fun `teardown failure prevents install and unhook`() {
        val events = ArrayList<String>()
        var queued: (() -> Unit)? = null

        runHotReloadOrdered(
            onMain = { block -> queued = block },
            oldTeardown = { events += "teardown"; error("old teardown failed") },
            oldUnhook = { events += "unhook" },
            installNew = { events += "install" },
        )

        try {
            queued!!.invoke()
            error("expected teardown failure")
        } catch (expected: IllegalStateException) {
            assertEquals(listOf("teardown"), events)
        }
    }
}