package io.github.MVennn.GSAuxiliary.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReflectFieldReaderTest {
    private open class Parent { @JvmField var zdf: Any? = "parent" }
    private class Child : Parent()
    private class Fallback { @JvmField var first: Any? = null; @JvmField var second: Any? = "fallback" }

    @Test
    fun `reader returns first non-null candidate like readField`() {
        val reader = Reflect.fieldReader("first", "second")
        val pair = Fallback()
        assertEquals("fallback", reader.read(pair))
        pair.first = "hot"
        assertEquals("hot", reader.read(pair))
    }

    @Test
    fun `reader caches fields per class and follows inherited fields`() {
        val reader = Reflect.fieldReader("zdf")
        assertEquals("parent", reader.read(Parent()))
        assertEquals("parent", reader.read(Child()))
        assertEquals("parent", reader.read(Child()))
    }

    @Test
    fun `reader returns null for null target or missing field`() {
        assertNull(Reflect.fieldReader("zdf").read(null))
        assertNull(Reflect.fieldReader("missing").read(Fallback()))
    }
}