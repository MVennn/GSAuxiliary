package io.github.MVennn.GSAuxiliary.feature.aistare

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiStareQuickConfigTargetsTest {
    @Test
    fun `real price page is accepted with query and trailing slash`() {
        assertTrue(AiStareQuickConfigTargets.isPricePage("https://goldsunsh.guosen.com.cn:1445/earlywarning/setStrategy/1?color_type=black&stockCode=600000.SH"))
        assertTrue(AiStareQuickConfigTargets.isPricePage("https://goldsunsh.guosen.com.cn:1445/earlywarning/setStrategy/1/"))
    }

    @Test
    fun `path in query or fragment does not make a price page`() {
        assertFalse(AiStareQuickConfigTargets.isPricePage("https://evil.example/x?next=/earlywarning/setStrategy/1"))
        assertFalse(AiStareQuickConfigTargets.isPricePage("https://evil.example/x#/earlywarning/setStrategy/1"))
    }

    @Test
    fun `scheme host and suffix must match`() {
        assertFalse(AiStareQuickConfigTargets.isPricePage("http://goldsunsh.guosen.com.cn:1445/earlywarning/setStrategy/1"))
        assertFalse(AiStareQuickConfigTargets.isPricePage("https://goldsunsh.guosen.com.cn.evil.example/earlywarning/setStrategy/1"))
        assertFalse(AiStareQuickConfigTargets.isPricePage("https://goldsunsh.guosen.com.cn:1445/earlywarning/setStrategy/12"))
        assertFalse(AiStareQuickConfigTargets.isPricePage("not a url"))
    }
}