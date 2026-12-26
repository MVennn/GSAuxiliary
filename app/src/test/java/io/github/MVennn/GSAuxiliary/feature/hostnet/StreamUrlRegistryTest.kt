package io.github.MVennn.GSAuxiliary.feature.hostnet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreamUrlRegistryTest {
    @Test
    fun `url is scoped to the exact stream not the thread`() {
        val registry = StreamUrlRegistry()
        val body = Any()
        val other = Any()
        registry.associate(body, "https://broker.example/order")
        assertEquals("https://broker.example/order", registry.urlFor(body))
        assertNull(registry.urlFor(other))
    }

    @Test
    fun `forgetting one stream does not clear another stream`() {
        val registry = StreamUrlRegistry()
        val first = Any()
        val second = Any()
        registry.associate(first, "https://broker.example/first")
        registry.associate(second, "https://broker.example/second")
        registry.forget(first)
        assertNull(registry.urlFor(first))
        assertEquals("https://broker.example/second", registry.urlFor(second))
        assertEquals(1, registry.trackedCount())
    }

    @Test
    fun `reassociating a stream updates its url and clear releases all`() {
        val registry = StreamUrlRegistry()
        val stream = Any()
        registry.associate(stream, "https://broker.example/old")
        registry.associate(stream, "https://broker.example/new")
        assertEquals("https://broker.example/new", registry.urlFor(stream))
        registry.clear()
        assertNull(registry.urlFor(stream))
        assertEquals(0, registry.trackedCount())
    }
}