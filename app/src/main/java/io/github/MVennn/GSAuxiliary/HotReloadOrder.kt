package io.github.MVennn.GSAuxiliary

/**
 * 热重载的固定顺序：在主线程任务里先旧实例 teardown，再摘旧钩子，最后才安装新实例。
 * [onMain] 负责把整段任务排到主线程；调用方需保证它返回时该任务已经执行完毕，
 * 否则调用方可能在旧清理还在队列里时继续做别的事。
 */
internal fun runHotReloadOrdered(
    onMain: ((() -> Unit) -> Unit),
    oldTeardown: () -> Unit,
    oldUnhook: () -> Unit,
    installNew: () -> Unit,
) {
    onMain {
        oldTeardown()
        oldUnhook()
        installNew()
    }
}