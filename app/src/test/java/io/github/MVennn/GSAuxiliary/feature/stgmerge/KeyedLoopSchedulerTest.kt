package io.github.MVennn.GSAuxiliary.feature.stgmerge

import kotlin.test.Test
import kotlin.test.assertEquals

class KeyedLoopSchedulerTest {
    @Test
    fun `repeated kick keeps one pending loop and one tick per interval`() {
        val queue = FakeQueue()
        val scheduler = KeyedLoopScheduler<String>(queue::schedule, queue::cancel)
        var ticks = 0

        scheduler.start("list", 50L, 800L) { ticks++ }
        queue.advanceTo(50L)
        assertEquals(1, ticks)

        queue.advanceTo(100L)
        scheduler.start("list", 50L, 800L) { ticks++ }
        assertEquals(1, queue.pendingCount)

        queue.advanceTo(850L)
        assertEquals(2, ticks)
        assertEquals(1, queue.pendingCount)
        queue.advanceTo(900L)
        assertEquals(3, ticks)
        assertEquals(1, queue.pendingCount)
        assertEquals(1, scheduler.trackedCount())
    }

    @Test
    fun `stop cancels pending tick and restart uses first delay again`() {
        val queue = FakeQueue()
        val scheduler = KeyedLoopScheduler<String>(queue::schedule, queue::cancel)
        var ticks = 0

        scheduler.start("list", 50L, 800L) { ticks++ }
        queue.advanceTo(50L)
        assertEquals(1, ticks)
        scheduler.stop("list")
        assertEquals(0, queue.pendingCount)
        queue.advanceTo(5_000L)
        assertEquals(1, ticks)

        scheduler.start("list", 50L, 800L) { ticks++ }
        queue.advanceTo(5_049L)
        assertEquals(1, ticks)
        queue.advanceTo(5_050L)
        assertEquals(2, ticks)
    }

    @Test
    fun `stop inside tick does not reschedule and stopAll clears every key`() {
        val queue = FakeQueue()
        lateinit var scheduler: KeyedLoopScheduler<String>
        scheduler = KeyedLoopScheduler(queue::schedule, queue::cancel)
        var ticks = 0

        scheduler.start("one-shot", 10L, 100L) { key ->
            ticks++
            scheduler.stop(key)
        }
        queue.advanceTo(1_000L)
        assertEquals(1, ticks)
        assertEquals(0, queue.pendingCount)
        assertEquals(0, scheduler.trackedCount())

        scheduler.start("a", 10L, 100L) { ticks++ }
        scheduler.start("b", 10L, 100L) { ticks++ }
        scheduler.stopAll()
        queue.advanceTo(2_000L)
        assertEquals(1, ticks)
        assertEquals(0, queue.pendingCount)
    }

    private class FakeQueue {
        private data class Message(val at: Long, val sequence: Long, val task: Runnable)

        private val pending = ArrayList<Message>()
        private var now = 0L
        private var sequence = 0L

        val pendingCount: Int get() = pending.size

        fun schedule(task: Runnable, delayMs: Long) {
            pending.add(Message(now + delayMs, sequence++, task))
        }

        fun cancel(task: Runnable) {
            pending.removeAll { it.task === task }
        }

        fun advanceTo(target: Long) {
            while (true) {
                val next = pending.filter { it.at <= target }
                    .minWithOrNull(compareBy<Message> { it.at }.thenBy { it.sequence }) ?: break
                pending.remove(next)
                now = next.at
                next.task.run()
            }
            now = target
        }
    }
}