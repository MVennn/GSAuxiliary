package io.github.MVennn.GSAuxiliary.feature.aistare

import java.util.concurrent.atomic.AtomicLong

/** 一次 apply 的会话代号：新请求、页面重新加载或关闭功能都让旧代号过期。 */
internal class AiStareApplyGate {
    private val generation = AtomicLong(0)

    fun begin(): Long = generation.incrementAndGet()

    fun invalidate() {
        generation.incrementAndGet()
    }

    fun isCurrent(token: Long): Boolean = generation.get() == token
}