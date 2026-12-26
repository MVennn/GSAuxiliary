package io.github.MVennn.GSAuxiliary.feature.stgmerge

import java.util.WeakHashMap

/**
 * 按 key 维护唯一一条可续期的延迟循环。
 *
 * 同一 key 再次 start 时先撤销旧的一条待执行消息，再立刻执行现有 Runnable；
 * 否则旧 delay 仍在队列里，每次执行又会各自 postDelayed，循环会随 start 次数叠加。
 * schedule/cancel 接到调用方的主线程 Handler；tick 和生命周期回调都应在主线程调用。
 */
internal class KeyedLoopScheduler<K : Any>(
    private val schedule: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
) {
    private val lock = Any()
    private val loops = WeakHashMap<K, Runnable>()

    fun start(key: K, firstDelayMs: Long, intervalMs: Long, tick: (K) -> Unit) {
        synchronized(lock) {
            val existing = loops[key]
            if (existing != null) {
                cancel(existing)
                schedule(existing, 0L)
                return
            }
            val task = object : Runnable {
                override fun run() {
                    if (!isCurrent(key, this)) return
                    try {
                        tick(key)
                    } finally {
                        synchronized(lock) {
                            if (loops[key] === this) schedule(this, intervalMs)
                        }
                    }
                }
            }
            loops[key] = task
            schedule(task, firstDelayMs)
        }
    }

    fun stop(key: K) {
        val task = synchronized(lock) { loops.remove(key) }
        if (task != null) cancel(task)
    }

    fun stopAll() {
        val tasks = synchronized(lock) {
            val snapshot = loops.values.toList()
            loops.clear()
            snapshot
        }
        tasks.forEach(cancel)
    }

    internal fun trackedCount(): Int = synchronized(lock) { loops.size }

    private fun isCurrent(key: K, task: Runnable): Boolean = synchronized(lock) { loops[key] === task }
}