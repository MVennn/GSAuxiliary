package io.github.MVennn.GSAuxiliary.feature.stgmerge

import android.os.SystemClock
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap

/**
 * 「聚合结果」从 [StrategyMergeFeature] 流向其它功能的只读通道。
 *
 * ## 为什么需要它
 *
 * 聚合把策略详情页的列表换成了「组内多个策略的并集」，但别的功能仍按
 * `adapter.data` / 宿主自己那份列表取值：
 *
 *  - 「直达标准行情 + 左右滑动」翻页列表来自适配器数据，聚合后应该能滑到并集里的每一只，
 *    而不是滑到某个单策略的全集；
 *  - 「多选全选」、「截图并添加」按下标回读同一份列表，聚合后下标口径也变了。
 *
 * 通道只放"结果"，不放行为：聚合侧发布，消费侧读取，两边互不依赖对方的实现
 * （照 `feature/stgfilter/StgFilterBridge.kt` 的形态）。
 *
 * ## 元素身份
 *
 * [Snapshot.merged] 里放的是**宿主自己的** `StockInfo` 实例（没有包装、没有复制成自建类），
 * 所以匹配一律用 `===` 而不是 `equals` —— 数据项是宿主 model，不保证 `equals` 的语义。
 *
 * ## 快照必须绑定到「算出它的那一页」
 *
 * 这个 object 是**进程级单例**，多个已聚合的详情页可能同时存活。宿主会在多个策略页之间
 * 复用同一批 `StockInfo` 对象，只按元素身份匹配会把上一页的聚合结果套到这一页上。
 * 所以快照按 owner（页面 Activity）分别用弱键保存；[publish] 必须带上 owner，
 * [mergedFor] / [keepOnly] / [clearFor] 只认这一页，对不上就当作「没有聚合」。
 *
 * ## 一律弱引用
 *
 * 单例里强引用页面 Activity 和宿主的 `StockInfo`，等于「离开策略页后整棵 View 树还被吊着」——
 * 用户看到的就是切来切去内存只涨不降。所以 `owner` / `merged` / `source` 全存 [WeakReference]：
 * 页面还在、适配器 data 还握着并集时照常读得到；真被 GC 收走就退化成「本页没有聚合」，
 * 消费侧按单策略处理，不会拿错数据。
 */
object StrategyMergeBridge {

    /** 一次聚合的结果快照 */
    class Snapshot internal constructor(
        /** 聚合后的并集，保序；元素是宿主自己的 `StockInfo` 实例 */
        merged: List<Any>,
        /** 这份结果写回适配器用的**列表实例**（身份绑定，防止快照串页） */
        source: List<*>,
        /** 算出这份结果的页面（Activity），消费者做归属校验用 */
        owner: Any?,
        /** 页面原本那条策略的 stId（聚合是在它的详情页上做的） */
        val pageStId: String,
        /** 参与聚合的全部成员 stId，含 [pageStId]，顺序即组内顺序 */
        val memberStIds: List<String>,
        /** 有成员超时 / 取数失败时为 true（界面照常渲染，只代表并集不完整） */
        val degraded: Boolean,
    ) {
        private val mergedRef = WeakReference<List<Any>>(merged)
        private val sourceRef = WeakReference<List<*>>(source)
        private val ownerRef = owner?.let { WeakReference<Any>(it) }

        /** 并集；被 GC 收走返回 null（调用方按「没聚合」处理） */
        val merged: List<Any>? get() = mergedRef.get()

        /** 写回适配器的列表实例；被回收返回 null */
        val source: List<*>? get() = sourceRef.get()

        /** 算出这份结果的页面；页面销毁后被回收则返回 null */
        val owner: Any? get() = ownerRef?.get()

        /** 并集实例还在不在 */
        fun isAlive(): Boolean = mergedRef.get() != null
    }

    /** 每个已聚合详情页各存一份；Activity 是弱键，页面销毁不会拖住其它页面或整份快照。 */
    private val snapshots = Collections.synchronizedMap(WeakHashMap<Any, Snapshot>())

    /** 最近一次发布的页面，仅用于兼容 snapshot()/hasSnapshot() 调试读取。 */
    @Volatile
    private var latestOwner: WeakReference<Any>? = null

    /**
     * 聚合侧调用：渲染成功后传并集、写回适配器的列表实例与页面；关功能 / 回滚时传 null。
     *
     * [source] 不是可选装饰：缺了它就只能按元素身份匹配，跨页会套错数据。
     * 因此 merged 非空而 source 为空时按「没有聚合」处理（宁可退化成单策略，也不套错页面）。
     */
    fun publish(
        merged: List<Any>?,
        source: List<*>?,
        owner: Any?,
        pageStId: String,
        memberStIds: List<String>,
        degraded: Boolean = false,
    ) {
        owner ?: return
        if (merged.isNullOrEmpty() || source == null) {
            clearFor(owner)
            return
        }
        snapshots[owner] = Snapshot(merged, source, owner, pageStId, memberStIds, degraded)
        latestOwner = WeakReference(owner)
    }

    /**
     * 聚合刚写过列表 / 计数的时间点。
     *
     * 为什么要这个：聚合与「筛选」两边都在同一个 ListView + 同一个「策略个股N只」控件上写，
     * 而且都靠适配器的 notify 互相触发 —— 聚合写并集 → 宿主 notify → 筛选重筛并写计数 →
     * 又一次 notify → 聚合再写回，两边来回打乒乓（真机 2026-11-25 19:29 抓到 150ms 内几十个来回）。
     * 结果就是用户看到的「定格数据」是错的：列表被筛成几行、宿主按可见行重算了日涨跌幅。
     * 所以聚合每次写完打一个点，筛选侧看到「刚写过」就避让一轮。
     */
    @Volatile
    private var lastWriteAt = 0L

    /** 聚合侧：写完列表 / 计数时打点（只打点，不做任何写入） */
    fun noteWrite() {
        lastWriteAt = SystemClock.uptimeMillis()
    }

    /** 聚合侧最近 [withinMs] 毫秒内写过没有（消费侧据此避让，防乒乓） */
    fun wroteRecently(withinMs: Long): Boolean {
        val at = lastWriteAt
        return at != 0L && SystemClock.uptimeMillis() - at < withinMs
    }

    /**
     * 聚合是否正处在「一轮取数中」（对应 state.running）。
     *
     * 为什么筛选侧也要知道：一轮聚合每到位一个成员就重写一次列表与计数，列表行数会在
     * 「成员列表」和「并集」之间来回跳（2026-11-25 真机日志：全量 7 只 / 全量 5 只 / 并集 48 只
     * 交替出现）。筛选此时按行数判口径，会把成员列表当成并集筛一遍，宿主再按筛后的可见行
     * 重算日涨跌幅 —— 这正是「定格数据错」的来源之一。取数期间筛选一律让路，等定稿再筛。
     */
    // 一个页面的一轮取数只阻塞它自己的筛选；不能用进程级单布尔：
    // A 页在取数时 B 页结束/取消会把全局 busy 清掉，A 页筛选就误判并算错并集。
    private val busyOwners = Collections.newSetFromMap(WeakHashMap<Any, Boolean>())

    /** 聚合侧：某页一轮取数开始 / 结束时按 owner 记录 busy。 */
    fun setBusy(owner: Any, value: Boolean) {
        synchronized(busyOwners) {
            if (value) busyOwners.add(owner) else busyOwners.remove(owner)
        }
    }

    /** 某页是否有聚合取数正在进行（其它页的 busy 不影响本页） */
    fun isBusy(owner: Any?): Boolean = owner != null &&
        synchronized(busyOwners) { busyOwners.contains(owner) }

    /** 关功能时清空全部页的快照；不代替各 owner 解除自己的 busy。 */
    fun clear() {
        snapshots.clear()
        latestOwner = null
        lastWriteAt = 0L
    }

    /** 只清 [owner] 的快照，别的已聚合详情页不受影响（回滚/页面销毁时用）。 */
    fun clearFor(owner: Any?) {
        if (owner == null) return
        snapshots.remove(owner)
        if (latestOwner?.get() === owner) latestOwner = null
    }

    private fun snapshotFor(owner: Any?): Snapshot? {
        if (owner == null) return null
        val snap = snapshots[owner] ?: return null
        return snap.takeIf { it.owner === owner && it.isAlive() }
    }

    /** 是否还有任一页的聚合快照生效（并集实例已被回收也算没有）。 */
    fun hasSnapshot(): Boolean = snapshot() != null

    /** 最近一份仍有效的快照（调试通道 / 消费侧自查用；生产消费请按 owner 查）。 */
    fun snapshot(): Snapshot? {
        snapshotFor(latestOwner?.get())?.let { return it }
        synchronized(snapshots) {
            for (snap in snapshots.values) if (snap.isAlive()) return snap
        }
        return null
    }

    /** 这份快照是不是 [owner]（页面 Activity）算出来的 */
    fun isFor(owner: Any?): Boolean = snapshotFor(owner) != null

    /** 本页的聚合并集；没聚合 / 快照不属于本页 / 并集已被回收返回 null */
    fun mergedFor(owner: Any?): List<Any>? = snapshotFor(owner)?.merged


    /**
     * 从宿主手里的列表里，按聚合结果挑出该留下的条目（保序）。
     *
     * 消费侧（直达行情的翻页列表）拿到的是宿主复制过的一份列表，所以按「同一个实例，
     * 或内容逐项 `===` 的副本」认；对不上就返回 null，调用方按「没聚合」处理。
     */
    fun keepOnly(owner: Any?, source: List<*>?): List<Any>? {
        val snap = snapshotFor(owner) ?: return null
        val merged = snap.merged ?: return null
        val published = snap.source ?: return null
        if (source.isNullOrEmpty()) return null
        if (!sameContents(published, source)) return null

        val ids = IdentityHashMap<Any, Boolean>(merged.size * 2)
        for (e in merged) ids[e] = true

        val out = ArrayList<Any>(merged.size)
        for (e in source) if (e != null && ids.containsKey(e)) out.add(e)
        return out.ifEmpty { null }
    }

    /** 两个列表是不是「同一份内容」：长度相同且逐项 `===`（允许宿主复制列表实例） */
    private fun sameContents(a: List<*>, b: List<*>): Boolean {
        if (a === b) return true
        if (a.size != b.size) return false
        for (i in a.indices) if (a[i] !== b[i]) return false
        return true
    }
}
