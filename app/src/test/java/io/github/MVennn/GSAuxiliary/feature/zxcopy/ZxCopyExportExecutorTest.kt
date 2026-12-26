package io.github.MVennn.GSAuxiliary.feature.zxcopy

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZxCopyExportExecutorTest {
    @Test
    fun `export executor is serial and lets its worker expire when idle`() {
        val executor = newIdleExportExecutor(keepAlive = 50L, unit = TimeUnit.MILLISECONDS)
        try {
            assertEquals(1, executor.maximumPoolSize)
            assertTrue(executor.allowsCoreThreadTimeOut())
            val ran = CountDownLatch(1)
            executor.execute { ran.countDown() }
            assertTrue(ran.await(2, TimeUnit.SECONDS))
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            while (executor.poolSize > 0 && System.nanoTime() < deadline) Thread.sleep(20)
            assertEquals(0, executor.poolSize)
        } finally {
            executor.shutdownNow()
        }
    }
}