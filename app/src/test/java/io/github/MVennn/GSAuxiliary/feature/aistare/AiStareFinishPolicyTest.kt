package io.github.MVennn.GSAuxiliary.feature.aistare

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiStareFinishPolicyTest {
    @Test
    fun `only an AIStare top page is eligible to be dismissed`() {
        assertTrue(isAistareTopClassName("com.guosen.quotation.aistare.ui.AIStareIndexAct"))
        assertTrue(isAistareTopClassName("com.guosen.quotation.aistare.ui.PriceAct"))
        assertFalse(isAistareTopClassName("com.guosen.quotation.ui.StockFragAct"))
        assertFalse(isAistareTopClassName("com.guosen.android.ui.HomeAct"))
        assertFalse(isAistareTopClassName(null))
    }
}