package io.github.MVennn.GSAuxiliary.feature.uiclean

import java.lang.ref.WeakReference

/**
 * 记录 moveToEnd 的先后顺序。还原时必须从最后移动的视图开始、反序放回原下标；
 * WeakHashMap 的迭代序不是移动序，不能直接按下标逐个插回。
 */
internal class MoveOrderLog<T : Any> {
    private data class Entry<T : Any>(val ref: WeakReference<T>, val from: Int)
    private val entries = ArrayList<Entry<T>>()

    /** 已有记录时返回首次记录的 from（语义与原 getOrPut 相同），否则登记并返回 from。 */
    @Synchronized
    fun record(view: T, from: Int): Int {
        val existing = entries.firstOrNull { it.ref.get() === view }
        if (existing != null) return existing.from
        entries.add(Entry(WeakReference(view), from))
        return from
    }

    /** 取走全部记录，按移动时间反序返回（最后移的最先还原）。 */
    @Synchronized
    fun drainReversed(): List<Pair<T, Int>> {
        val out = ArrayList<Pair<T, Int>>(entries.size)
        for (i in entries.indices.reversed()) {
            val view = entries[i].ref.get() ?: continue
            out.add(view to entries[i].from)
        }
        entries.clear()
        return out
    }
}