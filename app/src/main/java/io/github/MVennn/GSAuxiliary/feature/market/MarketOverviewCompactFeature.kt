package io.github.MVennn.GSAuxiliary.feature.market

import android.app.Activity
import android.view.View
import io.github.MVennn.GSAuxiliary.core.ConfigSnapshot
import io.github.MVennn.GSAuxiliary.core.GLog
import io.github.MVennn.GSAuxiliary.feature.FeatureEnv
import io.github.MVennn.GSAuxiliary.feature.uiclean.IdCache
import io.github.MVennn.GSAuxiliary.feature.uiclean.UiClean
import io.github.MVennn.GSAuxiliary.feature.uiclean.UiCleanFeature
import java.lang.ref.WeakReference

/**
 * 功能：**行情市场页的「市场概览」整体压矮，柱状图高度一并压缩**。
 *
 * ## 做什么
 *
 * 「市场概览」那一块里的**图表区**整体压矮，里面的**柱状图**高度一并压缩。
 * 图表区变矮之后，下面的滚动横幅 / 快捷入口 / 板块顺势上移。
 *
 * ## 真机实测（见 [MarketTargets]）：只压图表那一份，不整块等比
 *
 * ```
 * [行2] 市场概览块（696px）
 *   ├ 标题行「市场概览 + 成交额」            111px
 *   ├ 三张指标卡（涨跌分布 / 主力净流入 / 大盘股>小盘股）  161px
 *   └ FrameLayout #fl_content  图表区         411px  ← 压这一块
 *       └ ZdfbChartView #zdfb_chart_view      268px  ← 柱状图，也压
 *          涨 / 跌 比例条 + 涨停 / 跌停 行       143px
 * ```
 *
 * 为什么**不**把整块等比压到 0.6：标题行与三张指标卡里是两三行文字
 * （「涨 430 跌 5108」这种），等比压只会把字裁掉一半，看着像坏了。
 * 所以压缩量全部来自图表区：
 *
 * ```
 * 图表区新高度 = 柱状图 × factor + 图表区其余部分（原样）
 * ```
 *
 * 这样柱状图明显变矮、比例条与涨跌停行不被裁，整块自然跟着矮一截。
 *
 * ## 「压哪些视图」
 *
 * 概览区里三张图（涨跌分布 / 大盘股 / 净流入）**轮流占位，同时只有一张可见**，
 * 各自是宿主自绘的图表控件，id 分别是 `zdfb_chart_view` / `dxpg_chart_view` /
 * `jlr_chart_view` —— 三张都压一遍，用户切到哪张都是矮的。
 *
 * **只认 id，不做结构兜底**：首轮真机测试里那条「类名像图表 / 自绘 + 够宽」的兜底
 * 在首页命中了 `AppBarLayout`、`CollapsingToolbarLayout`、快捷入口网格、广告图
 * 乃至 `DecorView`，一共压坏 8 个视图。这种「长得像就压」的判据风险太大，
 * 认不到 id 就什么都不做（并由 [MarketTargets.onMarketPage] 保证不在别的页面乱跑）。
 */
class MarketOverviewCompactFeature : UiCleanFeature() {

    override val id = "market_overview_compact"
    override val title = "行情市场概览高度优化"

    override val pages = MarketTargets.PAGES

    override fun switchedOn(cfg: ConfigSnapshot): Boolean = cfg.marketOverviewCompact

    /** 预热用：本功能会查的全部 id 名（在进入任意页面时提前解析，见 [UiCleanFeature.idNames]） */
    override val idNames = MarketTargets.PAGE_ANCHOR_ID_CANDIDATES +
        MarketTargets.OVERVIEW_CHART_ID_CANDIDATES +
        arrayOf(MarketTargets.OVERVIEW_CHART_AREA_ID)

    /** 当前处理的图表区及原始高度；切图后仍以它作为基线，不被上一次压缩结果反推 */
    private var areaRef: WeakReference<View>? = null
    private var areaBaseHeight = 0
    /** 已经见过的图表 → 压缩前原始高度；ViewPatcher 恢复空表后也随之清空重来 */
    private val chartOriginalHeight = java.util.WeakHashMap<View, Int>()

    override fun applyTo(env: FeatureEnv, activity: Activity): Boolean {
        val root = runCatching { activity.window?.decorView }.getOrNull() ?: return true
        val ids = UiClean.idsFor(activity, MarketTargets.TARGET_PKG)

        // 页面门禁：不在行情市场页就什么都不做（也不报告）
        if (!MarketTargets.onMarketPage(root, ids)) return true

        // 只认 id：结构兜底在首轮真机测试里把首页的 AppBarLayout / 快捷入口网格 /
        // 广告图乃至 DecorView 都当成了「概览图表」，压坏了 8 个视图 —— 已删除。
        val area = findChartArea(root, ids) ?: return false
        if (areaRef?.get() !== area || patcher.size == 0) {
            areaRef = WeakReference(area)
            areaBaseHeight = 0
            chartOriginalHeight.clear()
        }
        return compact(area, ids)
    }

    // ------------------------------------------------------------------ 定位

    /** 概览图表区：只按 id（实测 `#fl_content`） */
    private fun findChartArea(root: View, ids: IdCache): View? {
        val byId = ids.of(MarketTargets.OVERVIEW_CHART_AREA_ID)
        if (byId == 0) return null
        val v = root.findViewById<View>(byId)
        return if (v != null && v.isShown) v else null
    }

    /** [area] 子树里**可见且量得出高度**的图表控件（三个 id，取可见的那个） */
    private fun chartsOf(area: View, ids: IdCache): List<View> =
        MarketTargets.OVERVIEW_CHART_ID_CANDIDATES
            .map { ids.of(it) }
            .filter { it != 0 }
            .mapNotNull { area.findViewById<View>(it) }
            .filter { it.isShown && UiClean.heightOf(it) > 0 }

    // ------------------------------------------------------------------ 压缩

    /**
     * 压缩图表区。返回 `false` = 还没量出高度（**别打「已处理」标记**），
     * `true` = 处理完了（含「认得出但形状不认识」这种放弃情形）。
     */
    private fun compact(area: View, ids: IdCache): Boolean {
        val areaH = UiClean.heightOf(area)
        if (areaH <= 0) return false
        if (areaBaseHeight <= 0) areaBaseHeight = areaH

        val charts = chartsOf(area, ids).filter { UiClean.heightOf(it) > 0 }
        if (charts.isEmpty()) {
            GLog.i("$id：图表区里没找到量得出高度的图表控件，本页跳过")
            return true
        }

        var newlyScaled = 0
        var originalVisible = 0
        for (c in charts) {
            val known = chartOriginalHeight[c]
            val original = known ?: UiClean.heightOf(c).also { chartOriginalHeight[c] = it }
            originalVisible += original
            // 只在第一次见这张图时压；重复调用会从已缩小的高度再乘 factor，产生复合缩放。
            if (known == null && patcher.scaleHeight(c, MarketTargets.OVERVIEW_HEIGHT_FACTOR, "概览图表")) {
                newlyScaled++
            }
        }

        // 以第一次见到的图表区高度为基线；切到另一张图时即便宿主把新图按原高显示，
        // 也按「当前可见图的原始高度*factor + 其余部分」重新算，不从上轮已压缩高度再减。
        val target = overviewTargetHeight(areaBaseHeight, originalVisible, MarketTargets.OVERVIEW_HEIGHT_FACTOR)
        if (target > 0 && target != areaH) patcher.setHeight(area, target, "概览图表区")

        GLog.i("$id：概览图表区 ${areaH}px -> ${target}px（本次新压 ${newlyScaled} 张，可见 ${charts.size} 张）")
        return true
    }
}

/** 图表区目标高度 = 原始区高 − 可见图原始高度 + 可见图原始高度 × factor。 */
internal fun overviewTargetHeight(baseArea: Int, visibleChartOriginal: Int, factor: Float): Int =
    (baseArea - visibleChartOriginal + (visibleChartOriginal * factor).toInt()).coerceAtLeast(0)
