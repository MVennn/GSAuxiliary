package io.github.MVennn.GSAuxiliary.feature.zxcopy

import kotlin.test.Test
import kotlin.test.assertEquals

class ZxGroupStocksPhasesTest {
    private class Stock(
        @JvmField var stkName: String?,
        @JvmField var m_stkCode: String?,
        @JvmField var m_stkMarket: String?,
    )

    @Test
    fun `build formats captured items without touching UI`() {
        val stock = Stock("平安银行", "000001", "SZ")
        val snap = ZxGroupStocks.build(
            ZxGroupStocks.Captured("自选", listOf<Any?>(stock), emptyMap(), emptyMap())
        )
        assertEquals("自选", snap.groupName)
        assertEquals(1, snap.rows.size)
        assertEquals("平安银行", snap.rows[0].value("name"))
        assertEquals("000001", snap.rows[0].value("code"))
    }

    @Test
    fun `build applies name and code fallbacks captured on the main thread`() {
        val stock = Stock(null, null, "SH")
        val snap = ZxGroupStocks.build(
            ZxGroupStocks.Captured(
                "自选", listOf<Any?>(stock), mapOf(0 to "贵州茅台"), mapOf(0 to "600519")
            )
        )
        val row = snap.rows.single()
        assertEquals("贵州茅台", row.value("name"))
        assertEquals("600519", row.value("code"))
    }

    @Test
    fun `build skips rows without code and duplicate code plus market`() {
        val a = Stock("A", "600000", "SH")
        val b = Stock("B", "600000", "SH")
        val c = Stock("C", null, "SH")
        val snap = ZxGroupStocks.build(
            ZxGroupStocks.Captured("自选", listOf<Any?>(a, b, c), emptyMap(), emptyMap())
        )
        assertEquals(1, snap.rows.size)
        assertEquals("A", snap.rows[0].value("name"))
    }
}