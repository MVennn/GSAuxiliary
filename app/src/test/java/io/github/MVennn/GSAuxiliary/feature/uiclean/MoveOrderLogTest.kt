package io.github.MVennn.GSAuxiliary.feature.uiclean

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoveOrderLogTest {
    private val original = listOf("home", "quotes", "watchlist", "trade", "wealth", "account")

    private fun moveToEnd(items: MutableList<String>, log: MoveOrderLog<String>, value: String) {
        val from = items.indexOf(value)
        if (from < 0 || from == items.lastIndex) return
        if (log.record(value, from) != from) return
        items.removeAt(from)
        items.add(value)
    }

    private fun restore(items: MutableList<String>, log: MoveOrderLog<String>) {
        for ((value, index) in log.drainReversed()) {
            items.remove(value)
            items.add(index.coerceAtMost(items.size), value)
        }
    }

    @Test
    fun `adjacent move-to-end calls restore original tab order`() {
        val items = original.toMutableList()
        val log = MoveOrderLog<String>()
        moveToEnd(items, log, "home")
        moveToEnd(items, log, "quotes")
        assertEquals(listOf("watchlist", "trade", "wealth", "account", "home", "quotes"), items)

        restore(items, log)
        assertEquals(original, items)
    }

    @Test
    fun `every two-cell hide combination restores original order`() {
        for (i in original.indices) for (j in i + 1 until original.size) {
            val items = original.toMutableList()
            val log = MoveOrderLog<String>()
            moveToEnd(items, log, original[i])
            moveToEnd(items, log, original[j])
            restore(items, log)
            assertEquals(original, items, "original [$i,$j] moved order")
        }
    }

    @Test
    fun `repeating the same view keeps its first recorded position`() {
        val log = MoveOrderLog<String>()
        assertEquals(0, log.record("home", 0))
        assertEquals(0, log.record("home", 3))
        assertEquals(listOf("home" to 0), log.drainReversed())
        assertTrue(log.drainReversed().isEmpty())
    }
}