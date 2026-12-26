package io.github.MVennn.GSAuxiliary.feature

import java.util.concurrent.atomic.AtomicLong

/** PageSync 延后同步的代次：detach 时 invalidate，旧 Runnable 即使在新一轮 attach 后才执行也被丢弃。 */
internal class DeferredSyncEpoch {
    private val sequence = AtomicLong(0)
    fun current(): Long = sequence.get()
    fun invalidate() { sequence.incrementAndGet() }
    fun isCurrent(token: Long): Boolean = sequence.get() == token
}