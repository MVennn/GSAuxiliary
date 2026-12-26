package io.github.MVennn.GSAuxiliary.feature.watchlist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WatchlistFailureVisibilityTest {
    @Test
    fun `adapter hooks are required independently of lifecycle hooks`() {
        assertFalse(hasWatchlistAdapterEntry(0))
        assertTrue(hasWatchlistAdapterEntry(1))
    }

    @Test
    fun `failed resource id lookup is cached as minus one and never returned as usable`() {
        assertEquals(-1, markWatchlistIdLookup(0))
        assertEquals(42, markWatchlistIdLookup(42))
        assertNull(watchlistIdOrNull(-1))
        assertNull(watchlistIdOrNull(0))
        assertEquals(42, watchlistIdOrNull(42))
    }
}