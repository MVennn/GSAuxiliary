package io.github.MVennn.GSAuxiliary.feature.stgsnap

import kotlin.test.Test
import kotlin.test.assertEquals

class SnapReadinessCacheTest {
    @Test
    fun `failed title id lookup gets a negative sentinel while valid id is preserved`() {
        assertEquals(-1, normalizeSnapTitleIdLookup(0))
        assertEquals(-1, normalizeSnapTitleIdLookup(-1))
        assertEquals(42, normalizeSnapTitleIdLookup(42))
    }
}