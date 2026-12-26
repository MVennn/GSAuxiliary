package io.github.MVennn.GSAuxiliary.feature.watchlist

import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WatchlistAdaptersSnapshotTest {
    @Test
    fun `snapshotKeys never throws while another thread adds adapters`() {
        val map = Collections.synchronizedMap(WeakHashMap<Any, Boolean>())
        val retained = Collections.synchronizedList(ArrayList<Any>())
        val failure = AtomicReference<Throwable?>(null)
        val writer = Thread {
            try { repeat(40_000) { val key = Any(); retained.add(key); map[key] = true } }
            catch (t: Throwable) { failure.compareAndSet(null, t) }
        }
        val reader = Thread {
            try { repeat(40_000) { snapshotAdapterKeys(map) } }
            catch (t: Throwable) { failure.compareAndSet(null, t) }
        }
        writer.start(); reader.start(); writer.join(); reader.join()
        assertNull(failure.get())
        assertTrue(snapshotAdapterKeys(map).isNotEmpty())
    }
}