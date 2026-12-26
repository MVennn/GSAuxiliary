package io.github.MVennn.GSAuxiliary.feature.hostnet

import java.util.WeakHashMap

/**
 * URL 归属到实际写出请求体的 OutputStream 实例；其他流不会命中。
 * 弱引用键在流不可达后可回收，写入钩子也会在首次写后主动 forget。
 */
internal class StreamUrlRegistry {
    private val byStream = WeakHashMap<Any, String>()

    fun associate(stream: Any, url: String) {
        synchronized(byStream) { byStream[stream] = url }
    }

    fun urlFor(stream: Any): String? = synchronized(byStream) { byStream[stream] }

    fun forget(stream: Any) {
        synchronized(byStream) { byStream.remove(stream) }
    }

    fun clear() {
        synchronized(byStream) { byStream.clear() }
    }

    internal fun trackedCount(): Int = synchronized(byStream) { byStream.size }
}