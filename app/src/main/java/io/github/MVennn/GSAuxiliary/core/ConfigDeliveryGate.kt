package io.github.MVennn.GSAuxiliary.core

/**
 * 配置分发闸：只有持有当前开启代次 token 的 drain 才能在锁内执行回调。
 * close 会在同一把锁上等待正在执行的回调退出，并让旧 token 永远失效；
 * reopen 产生新代次，旧 drain 即使在此刻才拿到锁也无法回调。
 */
internal class ConfigDeliveryGate {
    private val lock = Any()
    private var open = false
    private var generation = 0L

    fun open() {
        synchronized(lock) {
            open = true
            generation++
        }
    }

    fun close() {
        synchronized(lock) {
            open = false
            generation++
        }
    }

    fun isOpen(): Boolean = synchronized(lock) { open }

    /** drain 在读取前捕获的代次；已经关闭时返回 null。 */
    fun begin(): Long? = synchronized(lock) { if (open) generation else null }

    /** 校验代次并在锁内交付；close 必须等待正在交付的回调结束。 */
    fun deliver(token: Long, block: () -> Unit): Boolean = synchronized(lock) {
        if (!open || token != generation) return false
        block()
        true
    }
}