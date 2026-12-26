package io.github.MVennn.GSAuxiliary.feature.dock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DockCleanWidthBaselineTest {
    @Test
    fun `orientation sized container change is detected`() {
        assertTrue(isDockContainerWidthChanged(1080, 1920))
        assertTrue(isDockContainerWidthChanged(1920, 1080))
    }

    @Test
    fun `equal tiny or unknown container widths do not reset the baseline`() {
        assertFalse(isDockContainerWidthChanged(1080, 1080))
        assertFalse(isDockContainerWidthChanged(1080, 1100))
        assertFalse(isDockContainerWidthChanged(0, 1920))
        assertFalse(isDockContainerWidthChanged(1080, 0))
    }

    @Test
    fun `baseline follows the container growth and keeps fixed row margins`() {
        assertEquals(1920, rescaledDockRowBaseline(1080, 1080, 1920))
        assertEquals(1840, rescaledDockRowBaseline(1000, 1080, 1920))
        assertEquals(900, rescaledDockRowBaseline(1000, 1080, 980))
        assertEquals(1000, rescaledDockRowBaseline(1000, 0, 1920))
        assertEquals(1, rescaledDockRowBaseline(10, 1080, 1))
    }
}