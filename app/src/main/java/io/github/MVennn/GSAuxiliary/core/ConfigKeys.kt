package io.github.MVennn.GSAuxiliary.core

import io.github.MVennn.GSAuxiliary.core.zxcopy.ZxCopyRuleStore

/**
 * 配置键与默认值。
 *
 * **刻意不引用任何 Xposed / Android 框架类**：目标进程侧与模块 App 侧都引用它，
 * 保证模块 App 不会因为加载它而意外触发 Xposed 类的加载。
 *
 * 配置分两类：
 *  - **功能开关**（[ENABLED] / [COLOR] / [SCOPE_STRATEGY]）：目标进程要读，
 *    必须同步进 [ConfigSnapshot]，并通过 `ConfigSource.read()` 读取。
 *  - **模块设置**（[LOG_LEVEL] / [DESKTOP_ICON] / [LIQUID_GLASS] / [GLASS_EFFECT] /
 *    [LANGUAGE] / [THEME] / [PREDICTIVE_BACK]）：只有模块 App 自己的进程消费，
 *    **不进 ConfigSnapshot** —— 目标进程不需要知道底栏长什么样、桌面图标显不显示。
 *    （[LOG_LEVEL] 是例外：它同时被目标进程用于控制日志等级，已在 snapshot 中。）
 */
object ConfigKeys {

    /**
     * remote preferences 的分组名。
     *
     * 现代 API 的 `getRemotePreferences(group)` 与模块 App 侧的
     * `XposedService.getRemotePreferences(group)` 用同一个名字，
     * 框架负责在两个进程之间同步（含变更推送）。
     */
    const val GROUP = "config"

    // ---------------------------------------------------------------- 功能开关

    /** 总开关：自选股高亮 */
    const val ENABLED = "enabled"

    /** 高亮色（ARGB int）——老版本的**唯一**高亮色，现在是分档配色为空时的回落值 */
    const val COLOR = "color"

    /**
     * 分档配色：涨 / 跌 / 平 三档各用一个高亮色（JSON 字符串，结构见
     * [io.github.MVennn.GSAuxiliary.core.WatchlistColorStore]）。
     *
     * 空串 = 三档同色、颜色取 [COLOR] —— 出厂配置与「升级上来的老配置」都是这个形态，
     * 所以升级后看到的颜色与升级前完全一致，不需要一次性迁移。
     */
    const val WATCHLIST_COLORS = "watchlist_colors"

    /**
     * 自选股名称**加粗**（策略详情页）。
     *
     * 与 [ENABLED]（自选股高亮）是**两个独立开关** —— 用户可能只想加粗不要颜色，
     * 也可能只要颜色不要加粗。
     *
     * ⚠️ 它们**共用同一个 Feature**（`WatchlistFeature`）—— 所以
     * `FeatureManager` 里**只登记一次**，而 `isEnabled` 的 or 链必须
     * **同时**覆盖这两个位（漏一个就是「界面上有开关、底下不装钩子」的假开关，
     * 见 `docs/EXTENDING.md` §3 第 4 步）。
     */
    const val WATCHLIST_BOLD = "watchlist_bold"

    /**
     * 自选页右上角的「编辑」（铅笔）按钮换成「复制」按钮。
     *
     * 点一下把**当前显示分组**里的全部股票按「名称 代码」一行一只复制到剪贴板，
     * 例：`金山办公 688111`。原「自选管理」入口随之不再出现。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.zxcopy.ZxGroupCopyFeature]。
     */
    const val ZX_GROUP_COPY = "zx_group_copy"

    /**
     * 自选复制按钮的**长按动作菜单**：长按弹出「复制 / 分享文本 / 导出图片 / 导出 PDF」。
     *
     * 这是 [ZX_GROUP_COPY] 下面的**子参数**（与 [STG_QUOTE_SWIPE] 同类），
     * 归 [FEATURE_PARAM_KEYS]，默认开启；关掉后长按不弹菜单，短按仍按默认规则复制。
     */
    const val ZX_COPY_MENU = "zx_copy_menu"

    /**
     * 自选复制的**规则数据**（JSON 字符串，结构见
     * [io.github.MVennn.GSAuxiliary.core.zxcopy.ZxCopyRuleStore]）。
     *
     * 归 [FEATURE_PARAM_KEYS]（重置 = 恢复出厂规则），不归 [FEATURE_KEYS] ——
     * 它是数据不是开关。目标进程要读它，所以进 [ConfigSnapshot]。
     */
    const val ZX_COPY_RULES = "zx_copy_rules"

    /**
     * 是否已阅读并同意免责声明。
     *
     * 只用于模块自己的界面（首次启动的同意弹窗）。
     *
     * **三个「不进」**（都别改，改任何一个都会重现 bug）：
     *  - 不进 [ConfigSnapshot]：目标进程不关心这件事；
     *  - 不进 [ALL_KEYS] / [DEFAULTS]：它不是模块配置，不该被备份 / 恢复 / 重置带着走；
     *  - **不走 remote preferences**：必须用
     *    [io.github.MVennn.GSAuxiliary.app.ModulePreferences.getLocalBoolean] /
     *    [io.github.MVennn.GSAuxiliary.app.ModulePreferences.setLocalBoolean] 读写本机文件。
     *    走 remote 会因后端异步切换导致「启动先读到 false、随后翻成 true」，
     *    弹窗闪一下就没；而且「清除应用数据」也清不掉它。
     *
     * 它**不在** [FEATURE_KEYS] / [FEATURE_PARAM_KEYS] 里，所以「重置模块」
     * 不会把同意状态清掉（重置完还要再点一次同意太折腾）；
     * 卸载 / 重装 / 清除应用数据会清掉它，于是重新弹窗 —— 这正是期望行为。
     */
    const val DISCLAIMER_ACCEPTED = "disclaimer_accepted"

    /** 作用域开关：是否作用于「我的策略 → 策略详情」 */
    const val SCOPE_STRATEGY = "scope_strategy"

    /**
     * 策略详情页「直达标准行情」：在策略详情点股票，直接进个股详情页，
     * 不再经过中间页 `AIStkDetailFragAct`。
     */
    const val STG_DIRECT_QUOTE = "stg_direct_quote"

    /**
     * 「直达」时把整张策略股票列表一起送进个股详情页，从而支持左右滑动切换。
     * 关掉则退化为原版行为（只进单只、不可滑动）。
     */
    const val STG_QUOTE_SWIPE = "stg_quote_swipe"

    /**
     * 策略详情页「多选栏全选」：在「勾选加入自选股 → 取消」的多选栏里，
     * 于「取消」左侧注入一个「全选」按钮，一键勾选该页全部股票。
     *
     * 运行时视图注入实现，不改目标 App 源码；见
     * [io.github.MVennn.GSAuxiliary.feature.strategyselect.StgSelectAllFeature]。
     */
    const val STG_SELECT_ALL = "stg_select_all"

    /**
     * 策略详情页「截图并添加」：在多选态底部「确认添加」左侧注入一颗按钮，
     * 按勾选顺序打开个股详情页逐页截图并存入相册，随后自动触发宿主的
     * 「确认添加」→「选择分组」。
     *
     * 运行时视图注入 + 真实页面截屏；见
     * [io.github.MVennn.GSAuxiliary.feature.stgsnap.StgSnapAddFeature]。
     */
    const val STG_SNAP_ADD = "stg_snap_add"

    /**
     * 策略详情页「筛选股票」：在右上角三点菜单（「修改名称」/「删除策略」）里
     * 注入一个「筛选股票」项，点开一个**复用目标 App 自带筛选面板 UI** 的筛选页，
     * 提供「涨幅 / 跌幅 / 自选」三个开关，筛掉不匹配的股票行。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.stgfilter.StgStockFilterFeature]。
     *
     * ⚠️ 三个开关的**取值本身不在这里** —— 它们由目标进程写入目标 App 自己的
     * `SharedPreferences`（`gsaux_stg_filter`）。原因：remote preferences 在目标进程里
     * 是**只读**的，筛选状态必须在目标进程里落盘，所以只能存在目标 App 侧。
     * 这里只留「功能总开关」。
     */
    const val STG_STOCK_FILTER = "stg_stock_filter"

    /**
     * 策略详情页「筛选股票」的子选项：**每个策略（以及每个聚合组）各记各的筛选条件**。
     *
     * 关着（出厂默认）：所有策略页共用同一份筛选状态 —— 就是历史行为，
     * 筛选值仍存在目标 App 的 `gsaux_stg_filter` 里那 8 个全局键上。
     *
     * 打开后：按页面身份分槽落盘（键名 `filter_<行>@<作用域>`，见
     * [io.github.MVennn.GSAuxiliary.feature.filter.StockFilterScopes]）——
     * 普通策略页按 `stg:<策略 id>` 记，聚合页按 `grp:<聚合组 id>` 记
     * （聚合期间宿主会把 `m_stg.id` 临时换成成员 id，只有组 id 是稳定身份）。
     * 某个策略第一次进来没有记忆时用**出厂值**（= 不筛），不回灌全局那份。
     *
     * 归 [FEATURE_PARAM_KEYS]（子选项，同 [STG_QUOTE_SWIPE]）：重置 = 回到「共用一份」
     * 而不是把功能关掉。
     */
    const val STG_FILTER_PER_STRATEGY = "stg_filter_per_strategy"

    /**
     * 策略详情页「策略合并」的**总开关**。
     *
     * 打开后按 [STG_MERGE_GROUPS] 里配置的聚合组，把同一组内的股票视作同一只处理；
     * 组数据模型与 JSON 编解码见 [StrategyMergeStore]。
     *
     * 出厂默认关（功能总开关，同 [DEFAULT_ENABLED]）—— 合并会改变用户看到的行，
     * 必须由用户自己按需打开。
     */
    const val STG_MERGE = "stg_merge"

    /**
     * 策略合并的**聚合组数据**（JSON 字符串，v1 结构见 [StrategyMergeStore]）。
     *
     * 归 [FEATURE_PARAM_KEYS]（重置 = 恢复出厂空配置，**组会被清空**），**不归** [FEATURE_KEYS]
     * —— 它是数据不是开关：重置按「恢复出厂」处理它，不是把它「关掉」。
     * 目标进程要读它，所以进 [ConfigSnapshot]。
     *
     * 出厂值是**合法空配置** `{"v":1,"groups":[]}` 而不是空串：
     * [StrategyMergeStore.decode] 对空串也会回落空配置，但那是「坏数据」路径；
     * 用合法空配置能让每次读配置都走零日志的成功路径。
     */
    const val STG_MERGE_GROUPS = "stg_merge_groups"

    /**
     * 聚合并集**定格后**自动重取一轮行情的间隔（秒）。
     *
     * 为什么需要：宿主在策略详情页只重跑本页那条策略，聚合组里其它成员的行情**不会再**
     * 被推进来；不在本页时价格就停在聚合开始那一刻。定格后过一段时间主动重取一轮，
     * 把成员行情刷新到当下（实测 28 成员一轮约 4–8 秒）。
     *
     * 取值：0 = 不重取（只信首次聚合）；30–7200 之间按秒算。写死 3 分钟在
     * 2026-11-25 之前是常量 REFRESH_TICK_MS，这里改成可配置。
     */
    const val STG_MERGE_REFRESH_SEC = "stg_merge_refresh_sec"

    /**
     * 个股详情页底栏快捷入口：在「自选」与「更多」之间注入按钮，把原本埋在「更多」
     * 弹层里的面板项提到一级位置。
     *
     * **这个键是总开关**（出厂关）；具体提哪几项在 [STOCK_BAR_ITEMS] 里。老版本的
     * 「智能盯盘入口」只有这一位布尔，升级后它同时充当**迁移源**：
     * [STOCK_BAR_ITEMS] 没写过（空串）时，本键为真等价于「只提智能盯盘」（见
     * `StockBarItemStore.decode`），老用户升级后表现不变。
     *
     * 运行时视图注入实现，不改目标 App 源码；见
     * [io.github.MVennn.GSAuxiliary.feature.stockbar.StockDetailBarFeature]。
     */
    const val STOCK_BAR_ENTRY = "stock_bar_entry"

    /**
     * 详情页底栏**提哪几项**（JSON 字符串，v1：`{"v":1,"items":["aistare","range"]}`）。
     *
     * 归 [FEATURE_PARAM_KEYS] 而不是 [FEATURE_KEYS]：它是 [STOCK_BAR_ENTRY] 的**数据**，
     * 重置时该回到「只提智能盯盘」，不是被当成开关关掉。
     *
     * 出厂值是**空串**而不是 `{"v":1,"items":[]}`：空串表示「这条键从没被写过」，
     * 读取侧才能回落到老布尔键 [STOCK_BAR_ENTRY] 做迁移（见 `StockBarItemStore.decode`）。
     */
    const val STOCK_BAR_ITEMS = "stock_bar_items"

    /**
     * 底栏入口自定义：主界面底栏的若干格可以隐藏，其余入口重新均分整行。
     *
     * **这个键是总开关**（出厂关）；具体藏哪几格在 [DOCK_ENTRIES] 里。老版本的
     * 「隐藏理财入口」只有这一位布尔，升级后它同时充当**迁移源**：
     * [DOCK_ENTRIES] 没写过（空串）时，本键为真等价于「藏理财」（见
     * `DockEntryStore.decode`），老用户升级后表现不变。
     *
     * 运行时视图实现（只改可见性与边距，不删 Tab、不动索引），见
     * [io.github.MVennn.GSAuxiliary.feature.dock.DockCleanFeature]。
     */
    const val DOCK_CLEAN = "dock_clean"

    /**
     * 底栏**藏哪几格**（JSON 字符串，v1：`{"v":1,"hidden":["money"]}`）。
     *
     * 归 [FEATURE_PARAM_KEYS] 而不是 [FEATURE_KEYS]：它是 [DOCK_CLEAN] 的**数据**，
     * 重置时该回到「一个都不藏」，不是被当成开关关掉。
     *
     * 出厂值是**空串**而不是 `{"v":1,"hidden":[]}`：空串表示「这条键从没被写过」，
     * 读取侧才能回落到老布尔键 [DOCK_CLEAN] 做迁移（见 `DockEntryStore.decode`）。
     */
    const val DOCK_ENTRIES = "dock_entries"

    /**
     * 首页：隐藏首页快捷入口下方的那条横幅。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.home.HomeBannerFeature]。
     */
    const val HOME_BANNER_HIDE = "home_banner_hide"

    /**
     * 行情市场：隐藏「市场概览图」下方的滚动横幅（跑马灯快讯）与它下方的快捷入口。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.market.MarketBannerFeature]。
     */
    const val MARKET_BANNER_HIDE = "market_banner_hide"

    /**
     * 行情市场：板块由六项压缩为三项。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.market.MarketSectorCompactFeature]。
     */
    const val MARKET_SECTOR_COMPACT = "market_sector_compact"

    /**
     * 行情市场：顶部的「指数概览」整块收起（上证 / 深证 / 北证50 那一行）。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.market.MarketIndexHideFeature]。
     */
    const val MARKET_INDEX_HIDE = "market_index_hide"

    /**
     * 行情市场：市场概览区整体压矮，柱状图高度一并压缩。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.market.MarketOverviewCompactFeature]。
     */
    const val MARKET_OVERVIEW_COMPACT = "market_overview_compact"

    /**
     * 行情市场：「沪深京A」筛选面板里增加「涨跌与自选」三行，并按它们筛排行榜。
     *
     * 面板是宿主自己的（`FilterDiaglog`），我们只往里追加三行（涨家股票 / 跌家股票 /
     * 自选股票）—— 与策略详情页那颗面板共用同一份状态；
     * 排行榜里被筛掉的行**收起**（高度归零 + GONE，见 `ViewPatcher.collapse`）。
     *
     * ⚠️ 与 [STG_STOCK_FILTER] 一样，三个开关的**取值本身不在这里** ——
     * 它们由目标进程写进目标 App 自己的 `SharedPreferences`（`gsaux_stg_filter`）。
     * 这里只留「功能总开关」。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.market.MarketFilterFeature]。
     */
    const val MARKET_STOCK_FILTER = "market_stock_filter"

    /**
     * 手势导航条（小白条）区域填充与紧邻界面一致的颜色。
     *
     * 宿主 targetSdk 30、全程非沉浸，导航条那一块由 `DecorView` 按
     * `window.navigationBarColor` 自己填（解析不出就落回主题 `windowBackground`，
     * 于是深色模式下是一条纯黑、浅色模式下是一条纯白）。本功能把那一块换成
     * **从紧邻界面取下来的颜色**，让它融进去。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.navbar.NavBarBlendFeature]。
     */
    const val NAV_BAR_BLEND = "nav_bar_blend"

    /**
     * 智能盯盘「一键配置」的**方案数据**：用户搭好的取值方案列表，JSON 字符串。
     *
     * 目标进程要读它才能计算两个提醒价，所以走 remote preferences 并进
     * [ConfigSnapshot]。结构见
     * [io.github.MVennn.GSAuxiliary.feature.aistare.QuickConfigStore]。
     *
     * 归 [FEATURE_PARAM_KEYS]（重置时恢复出厂方案），**不归** [FEATURE_KEYS] ——
     * 它是数据不是开关，方案不能被「重置」一键清掉。
     */
    const val AISTARE_QUICK_CONFIG = "aistare_quick_config"

    /**
     * 智能盯盘「一键配置」的**总开关**：在价格页（H5）底部「保存」右侧注入
     * 「配置」按钮，点击后按方案把「最新涨到 / 最新跌到」两个输入框填上。
     *
     * 与 [AISTARE_QUICK_CONFIG]（方案数据）分开是刻意的：开关进 [FEATURE_KEYS]
     * （重置 = 关），方案进参数组（重置 = 恢复出厂方案），「重置模块」才能各归各位。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.aistare.AiStareQuickConfigFeature]。
     */
    const val AISTARE_QUICK_ENABLED = "aistare_quick_enabled"

    /**
     * 「无需确定保存」：保存成功不再弹「保存成功！」那种需要手动确认的弹窗，
     * 改成一条轻提示 + 自动返回。**默认关闭** —— 默认保持宿主原有交互。
     *
     * 生效范围：点「配置并保存」与宿主自己的「保存」都算（见 AiStareJs 的 `armSkip`）。
     */
    const val AISTARE_SKIP_SAVE_CONFIRM = "aistare_skip_save_confirm"
    const val DEFAULT_AISTARE_SKIP_SAVE_CONFIRM = false

    /**
     * 「数据为空时依旧可以保存」：价格页两个价都没填时，宿主的「保存」本来是灰的、
     * 连点击都没绑；打开后把它恢复成可点，点了就走宿主自己的保存 ——
     * 宿主对空槽提交的是 `eSub = 2`（取消该条提醒），于是这一步等价于
     * 「把这只股票从我的盯盘里删掉」，不用再绕去盯盘列表点垃圾桶。
     *
     * **默认关闭** —— 默认保持宿主原有交互（空着就是不让存）。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.aistare.AiStareJs] 的 `applyEmptySave`。
     */
    const val AISTARE_EMPTY_SAVE = "aistare_empty_save"
    const val DEFAULT_AISTARE_EMPTY_SAVE = false

    /**
     * 「我的盯盘」卡片直达个股详情：盯盘列表里的卡片（股票名 + 提醒描述 +
     * 右下角编辑 / 删除）本来没有任何通往个股详情页的入口，打开后点卡片
     * 空白处直接进该股的详情页。
     *
     * 右下角「编辑 / 删除」不受影响（子视图先消费点击），上方股票名行
     * 保持宿主原有点击。界面不加任何可见元素。
     *
     * 见 [io.github.MVennn.GSAuxiliary.feature.aistare.AiStareCardDetailFeature]。
     */
    const val AISTARE_CARD_DETAIL = "aistare_card_detail"
    const val DEFAULT_AISTARE_CARD_DETAIL = false

    /**
     * 保存成功后退回哪一层：`true` = 直接回个股详情页（把叠在上面的智能盯盘系列页面
     * 一起收掉），`false` = 只回上一页（策略列表）。
     *
     * 只在 [AISTARE_SKIP_SAVE_CONFIRM] 打开时有意义。
     */
    const val AISTARE_SAVE_BACK_TO_STOCK = "aistare_save_back_to_stock"
    const val DEFAULT_AISTARE_SAVE_BACK_TO_STOCK = true

    /**
     * 多套方案时是否弹「选择方案」层。关闭 = 点「配置并保存」直接用默认方案，
     * 不再多点一步。**默认开启**（保持原有交互）。
     */
    const val AISTARE_PICK_SCHEME = "aistare_pick_scheme"
    const val DEFAULT_AISTARE_PICK_SCHEME = true

    /**
     * 登录后不再弹出「今日新股申购提醒」弹窗。
     *
     * 该弹窗是宿主的 `com.guosen.commonui.dialog.IpoAlertDialog`，由
     * `MainAct.receiveBroadcast → MainBiz.getIPODialog → MainAct.showSgbDialog`
     * 这条链一路弹出来。本功能在**弹窗显示那一层**拦下它，
     * 不改宿主任何判断逻辑，见
     * [io.github.MVennn.GSAuxiliary.feature.ipoclean.IpoDialogCleanFeature]。
     */
    const val IPO_DIALOG_CLEAN = "ipo_dialog_clean"

    // ---------------------------------------------------------------- 模块设置

    /** 日志等级，取值见 [LogLevel] */
    const val LOG_LEVEL = "log_level"

    /** 桌面图标开关：是否在桌面显示本模块的入口图标 */
    const val DESKTOP_ICON = "desktop_icon"

    /**
     * 液态玻璃总开关：true = 顶栏与悬浮底栏都是液态玻璃，false = 两处都是纯色。
     *
     * 2.7.0 之前这个开关只管底栏形态（叫「Dock 变换」），现在一并管顶栏材质，
     * 所以常量名跟着改了。**键值仍是 `dock_liquid`** —— 改键值会让老用户的
     * 配置失效（读不到就回落默认值），没必要为了好看破坏兼容。
     */
    const val LIQUID_GLASS = "dock_liquid"

    /**
     * 液态玻璃的光效：模糊 / 折射 / 投影 / 内阴影，顶栏与底栏共用同一个值。
     * 键值沿用 `dock_effect`，理由同上。
     */
    const val GLASS_EFFECT = "dock_effect"

    /** 界面语言，取值见 [LANGUAGE_VALUES] */
    const val LANGUAGE = "language"

    /** 深色模式，取值见 [THEME_VALUES] */
    const val THEME = "theme"

    /**
     * 可预测返回（Android 13+ Predictive Back）。
     * 关闭时二级页只用普通返回动画，不跟随手势实时预览。
     */
    const val PREDICTIVE_BACK = "predictive_back"

    // ---------------------------------------------------------------- 语言取值

    /** 跟随系统 */
    const val LANGUAGE_SYSTEM = "system"
    const val LANGUAGE_ZH = "zh"
    const val LANGUAGE_EN = "en"

    /** 语言下拉框的取值顺序（与 `R.array.language_labels` 一一对应） */
    val LANGUAGE_VALUES = arrayOf(LANGUAGE_SYSTEM, LANGUAGE_ZH, LANGUAGE_EN)

    // ---------------------------------------------------------------- 深色模式取值

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    /** 深色模式下拉框的取值顺序（与 `R.array.theme_labels` 一一对应） */
    val THEME_VALUES = arrayOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK)

    /**
     * **功能开关一律默认关闭**（2.11.2 起）。
     *
     * 功能菜单里的「功能」是**侵入目标 App 行为**的增强，装完模块不等于用户同意
     * 改动他的行情页 —— 默认全关，由用户自己按需打开，是唯一说得通的默认状态。
     *
     * 与之相对，功能**二级菜单里的参数**（[SCOPE_STRATEGY] / [STG_QUOTE_SWIPE] / [COLOR]）
     * 仍然是「默认开启 / 默认值」：二级菜单只有在总开关打开后才进得去，
     * 此刻它里面的子项当然应该是「已经配好」的状态，不该让用户进去再逐个打开。
     *
     * 注意这**不是**「写回默认值」能不能关掉开关的问题 —— 见
     * [io.github.MVennn.GSAuxiliary.app.ModulePreferences.resetAllFeatures] 的注释，
     * 那里仍然显式写 `false`，不依赖本默认值。
     */
    const val DEFAULT_ENABLED = false

    // ---------------------------------------------------------------- 默认值

    /** 与原版行情页黄名完全一致 */
    const val DEFAULT_COLOR = 0xFFFF8000.toInt()

    /**
     * 分档配色的出厂值：**空串**（三档同色，都回落 [DEFAULT_COLOR]）。
     *
     * 不写成「三档都等于某个色值」的 JSON：那样用户之后改 [COLOR] 就不再影响分档表，
     * 而空串让「没配过分档」这件事一直可判。
     */
    const val DEFAULT_WATCHLIST_COLORS = ""

    /**
     * 作用域开关：是否作用于「我的策略 → 策略详情」。
     *
     * 二级菜单参数，默认开启（总开关关了看不出来，开关一开就该是全覆盖）。
     */
    const val DEFAULT_SCOPE_STRATEGY = true

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它同时是二级菜单里「直达」那一项的键 —— 因为二级入口**只在总开关打开后**
     * 才出现，所以能进到二级菜单时此项必然是 `true`，二级里看到的就是「开启」，
     * 与「参数保持开启」的约定一致，无需额外处理。
     */
    const val DEFAULT_STG_DIRECT_QUOTE = false

    /** 二级菜单参数，默认开启：像行情页一样左右滑动换股 */
    const val DEFAULT_STG_QUOTE_SWIPE = true

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 与 [DEFAULT_STG_DIRECT_QUOTE] 同理：它是「全选」功能的总开关，
     * 出厂默认关，由用户自己按需打开。
     */
    const val DEFAULT_STG_SELECT_ALL = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是「截图并添加」的总开关：按钮只在多选态出现，出厂默认关。
     */
    const val DEFAULT_STG_SNAP_ADD = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 三个筛选开关不在这里：它们由目标进程写目标 App 自己的 prefs
     * （见 [STG_STOCK_FILTER]），`DEFAULTS` 里也就不该有它们的键。
     */
    const val DEFAULT_STG_STOCK_FILTER = false

    /**
     * 默认关闭：所有策略页共用同一份筛选状态（历史行为）。
     *
     * 它是 [STG_STOCK_FILTER] 的子选项而不是功能开关，所以归
     * [FEATURE_PARAM_KEYS] —— 重置时回到 false（＝共用一份），功能本身不受影响。
     */
    const val DEFAULT_STG_FILTER_PER_STRATEGY = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）——「策略合并」的总开关。
     */
    const val DEFAULT_STG_MERGE = false

    /**
     * 出厂聚合组：**合法但为空**的 v1 结构（一个组都没有，合并自然不生效）。
     *
     * 用 `const val` 而不是 `StrategyMergeStore.encode(...)`：结构就是一行 JSON，
     * 常量让「出厂值」在源码里一眼可见；两者必须保持一致（测试会比对）。
     */
    const val DEFAULT_STG_MERGE_GROUPS = """{"v":1,"groups":[]}"""

    /**
     * 定格后自动重取的出厂值：600 秒（= 10 分钟）。
     *
     * 2026-12-02 真机实测：一轮 28 个成员固定 3.4 秒、全部是宿主回合，模块自己几乎不花时间；
     * 180 秒一档等于每 3 分钟把整组重切一遍（并伴随 28 次列表重绘、筛选整轮让路）。
     * 这些成员行情只在宿主自己刷新本页策略时才更新，10 分钟一轮足够；要更勤或更懒都能在设置里改。
     */
    const val DEFAULT_STG_MERGE_REFRESH_SEC = 600

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是「底栏智能盯盘入口」的总开关，出厂默认关，由用户自己按需打开。
     */
    const val DEFAULT_STOCK_BAR_ENTRY = false

    /** 出厂「只提智能盯盘」＝**空串**（见 [STOCK_BAR_ITEMS] 的迁移说明） */
    const val DEFAULT_STOCK_BAR_ITEMS = ""

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 以下五项是 2.15.0 新增的「界面精简」系列：底栏去「理财」、首页去横幅、
     * 行情市场去滚动横幅与快捷入口、板块六项压三项、市场概览压矮。
     * 出厂一律默认关，由用户自己按需打开。
     */
    const val DEFAULT_DOCK_CLEAN = false

    /** 出厂「一个都不藏」＝**空串**（见 [DOCK_ENTRIES] 的迁移说明） */
    const val DEFAULT_DOCK_ENTRIES = ""
    const val DEFAULT_HOME_BANNER_HIDE = false
    const val DEFAULT_MARKET_BANNER_HIDE = false
    const val DEFAULT_MARKET_SECTOR_COMPACT = false
    const val DEFAULT_MARKET_INDEX_HIDE = false
    const val DEFAULT_WATCHLIST_BOLD = false
    const val DEFAULT_MARKET_OVERVIEW_COMPACT = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是「自选分组复制」的总开关：打开后自选页的编辑按钮才换成复制按钮。
     */
    const val DEFAULT_ZX_GROUP_COPY = false

    /**
     * 子参数，默认开启：长按复制按钮弹动作菜单。
     *
     * 与 [DEFAULT_STG_QUOTE_SWIPE] 同理 —— 它是功能打开后才有意义的子选项，
     * 重置时回到「开启」，而不是被关掉。
     */
    const val DEFAULT_ZX_COPY_MENU = true

    /**
     * 出厂复制规则：一条「默认」规则，字段 `名称 代码`、纯文本、剪贴板。
     *
     * 用 `val` 而不是 `const val`：JSON 由 [ZxCopyRuleStore] 生成，避免在源码里
     * 手写两份容易漂移的结构。
     */
    val DEFAULT_ZX_COPY_RULES: String = ZxCopyRuleStore.defaultJson()

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是 2.18.0 新增的行情筛选维度（涨跌与自选），出厂默认关。
     */
    const val DEFAULT_MARKET_STOCK_FILTER = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是「手势导航条同色」的总开关，出厂默认关，由用户自己按需打开。
     */
    const val DEFAULT_NAV_BAR_BLEND = false

    /**
     * 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）。
     *
     * 它是「新股申购提醒弹窗净化」的总开关，出厂默认关，由用户自己按需打开。
     */
    const val DEFAULT_IPO_DIALOG_CLEAN = false

    /**
     * 「一键配置」的出厂方案：用户举例的那个 ——「30 日高低」。
     * 涨到 = 30 日最高价，跌到 = 30 日最低价（方案文档 §4.2 的默认方案）。
     */
    const val DEFAULT_AISTARE_QUICK_CONFIG: String =
        "{\"v\":1,\"defaultId\":\"s1\",\"schemes\":[" +
            "{\"id\":\"s1\",\"name\":\"默认方案\",\"validity\":null,\"isDefault\":true," +
            "\"up\":{\"agg\":\"MAX\",\"terms\":[{\"source\":\"highN\",\"param\":{\"period\":\"30\"}}]}," +
            "\"down\":{\"agg\":\"MIN\",\"terms\":[{\"source\":\"lowN\",\"param\":{\"period\":\"30\"}}]}" +
            "}]}"

    /** 默认关闭（功能总开关，同 [DEFAULT_ENABLED]）——「一键配置」按钮的总开关。 */
    const val DEFAULT_AISTARE_QUICK_ENABLED = false

    const val DEFAULT_DESKTOP_ICON = true

    /** 默认「信息」档：`GLog.d` 的调试日志不输出，常规流程日志照记 */
    const val DEFAULT_LOG_LEVEL = LogLevel.INFO

    /** 默认开启液态玻璃（低版本系统自动降级为半透明胶囊 / 无模糊） */
    const val DEFAULT_LIQUID_GLASS = true

    /** 默认开启玻璃光效 */
    const val DEFAULT_GLASS_EFFECT = true
    const val DEFAULT_LANGUAGE = LANGUAGE_SYSTEM
    const val DEFAULT_THEME = THEME_SYSTEM

    /** 默认开启可预测返回（Android 13+ 跟手预览；低版本系统会自动退化为普通返回） */
    const val DEFAULT_PREDICTIVE_BACK = true

    /** 默认为「未同意」—— 首次启动必须弹出免责声明同意弹窗 */
    const val DEFAULT_DISCLAIMER_ACCEPTED = false

    // ---------------------------------------------------------------- 数据管理

    /** 会被备份 / 恢复 / 重置覆盖的全部配置键 */
    val ALL_KEYS = arrayOf(
        ENABLED, COLOR, WATCHLIST_COLORS, WATCHLIST_BOLD, SCOPE_STRATEGY, STG_DIRECT_QUOTE, STG_QUOTE_SWIPE,
        STG_SELECT_ALL,
        STG_SNAP_ADD, STG_STOCK_FILTER, STG_FILTER_PER_STRATEGY, STG_MERGE, STG_MERGE_GROUPS,
        STG_MERGE_REFRESH_SEC,
        STOCK_BAR_ENTRY, STOCK_BAR_ITEMS,
        DOCK_CLEAN, DOCK_ENTRIES, HOME_BANNER_HIDE, MARKET_BANNER_HIDE,
        MARKET_SECTOR_COMPACT, MARKET_OVERVIEW_COMPACT, MARKET_STOCK_FILTER, MARKET_INDEX_HIDE,
        NAV_BAR_BLEND, IPO_DIALOG_CLEAN,
        AISTARE_QUICK_ENABLED, AISTARE_QUICK_CONFIG,
        AISTARE_SKIP_SAVE_CONFIRM, AISTARE_SAVE_BACK_TO_STOCK, AISTARE_PICK_SCHEME,
        AISTARE_EMPTY_SAVE, AISTARE_CARD_DETAIL,
        ZX_GROUP_COPY, ZX_COPY_MENU, ZX_COPY_RULES,
        DESKTOP_ICON, LIQUID_GLASS, GLASS_EFFECT, LANGUAGE, THEME, PREDICTIVE_BACK,
        LOG_LEVEL,
    )

    /**
     * **功能开关键** —— 只属于「功能」这个范畴，不属于模块设置。
     *
     * 它们的出厂默认**全部是 `false`**（见 [DEFAULT_ENABLED]）。
     *
     * 「重置模块」只关闭这些开关（外加把功能参数恢复默认），
     * 不动桌面图标 / 底栏 / 语言 / 深色模式这类模块级设置。
     */
    val FEATURE_KEYS =
        arrayOf(
            ENABLED, WATCHLIST_BOLD, STG_DIRECT_QUOTE, STG_SELECT_ALL, STG_SNAP_ADD, STG_STOCK_FILTER, STG_MERGE,
            STOCK_BAR_ENTRY,
            DOCK_CLEAN, HOME_BANNER_HIDE, MARKET_BANNER_HIDE,
            MARKET_SECTOR_COMPACT, MARKET_OVERVIEW_COMPACT, MARKET_STOCK_FILTER, MARKET_INDEX_HIDE,
            NAV_BAR_BLEND, IPO_DIALOG_CLEAN,
            AISTARE_QUICK_ENABLED, AISTARE_SKIP_SAVE_CONFIRM, AISTARE_EMPTY_SAVE,
            AISTARE_CARD_DETAIL,
            ZX_GROUP_COPY,
        )

    /**
     * 功能自己的参数（不属于开关，但「重置模块」一并恢复默认）。
     *
     * [STG_QUOTE_SWIPE] 归这里而不是 [FEATURE_KEYS]：它是「直达」这个功能下面的
     * 子选项（与 [SCOPE_STRATEGY] 同类），重置时应回到默认值 true 而不是被关掉。
     *
     * [AISTARE_QUICK_CONFIG] 也归这里：它是方案**数据**，重置 = 恢复出厂方案
     * （「30 日高低」），不能被一键清空。
     *
     * [STG_MERGE_GROUPS] 同理：聚合组是**数据**，重置 = 恢复出厂空配置
     * （`{"v":1,"groups":[]}`），不是被关掉。
     *
     * [STG_FILTER_PER_STRATEGY] 也归这里：它是「筛选股票」下面的子选项，
     * 重置应回到「共用一份筛选」而不是被关掉。
     *
     * [DOCK_ENTRIES] 同理：它是「底栏入口自定义」的数据（藏哪几格），
     * 重置 = 一个都不藏（[DEFAULT_DOCK_ENTRIES] 的空串），而不是把功能关掉。
     *
     * [STOCK_BAR_ITEMS] 同理：它是「详情页底栏入口自定义」的数据（提哪几项），
     * 重置 = 只提智能盯盘（[DEFAULT_STOCK_BAR_ITEMS] 的空串 → 回落老键的默认项）。
     */
    val FEATURE_PARAM_KEYS = arrayOf(
        COLOR, WATCHLIST_COLORS, SCOPE_STRATEGY, STG_QUOTE_SWIPE, STG_FILTER_PER_STRATEGY, STG_MERGE_GROUPS,
        STG_MERGE_REFRESH_SEC,
        AISTARE_QUICK_CONFIG,
        AISTARE_SAVE_BACK_TO_STOCK, AISTARE_PICK_SCHEME,
        ZX_COPY_MENU, ZX_COPY_RULES, DOCK_ENTRIES, STOCK_BAR_ITEMS,
    )

    /**
     * **进配置快照的键** —— 目标进程真正会读的那些。
     *
     * 与 [ALL_KEYS] 的差集是「只属于模块 App 自己进程」的键
     * （桌面图标 / 液态玻璃 / 玻璃效果 / 语言 / 深色模式 / 可预测返回）：
     * 它们走同一个 remote preferences 分组，所以改一下也会给目标进程推一条变更通知，
     * 而目标进程**根本不需要知道**（`ConfigSnapshot` 里没有它们）。
     *
     * 用途：`ConfigSource` 收到变更通知时先用它挡一道 —— 不是快照键就直接返回，
     * 省掉一次「全量读 35 个远端键 + 构造快照 + 算指纹」（指纹里还有 O(n) 的方案 / 规则 /
     * 聚合组 JSON 哈希）。
     *
     * ⚠️ **只增不减**：新增配置键时，若它要进 [ConfigSnapshot]，必须同时加进这里，
     * 否则目标进程**收不到**它的变更（会被这道挡掉）。判定口径见 `docs/EXTENDING.md`：
     * 「[ConfigSnapshot] 只放目标进程要读的键」。
     */
    val SNAPSHOT_KEYS: Set<String> = setOf(
        ENABLED, COLOR, WATCHLIST_COLORS, WATCHLIST_BOLD, SCOPE_STRATEGY, LOG_LEVEL,
        STG_DIRECT_QUOTE, STG_QUOTE_SWIPE, STG_SELECT_ALL, STG_SNAP_ADD, STG_STOCK_FILTER,
        STG_FILTER_PER_STRATEGY, STG_MERGE, STG_MERGE_GROUPS, STG_MERGE_REFRESH_SEC,
        STOCK_BAR_ENTRY, STOCK_BAR_ITEMS,
        DOCK_CLEAN, DOCK_ENTRIES, HOME_BANNER_HIDE, MARKET_BANNER_HIDE,
        MARKET_SECTOR_COMPACT, MARKET_OVERVIEW_COMPACT, MARKET_STOCK_FILTER, MARKET_INDEX_HIDE,
        NAV_BAR_BLEND, IPO_DIALOG_CLEAN,
        AISTARE_QUICK_ENABLED, AISTARE_QUICK_CONFIG,
        AISTARE_SKIP_SAVE_CONFIRM, AISTARE_SAVE_BACK_TO_STOCK, AISTARE_PICK_SCHEME,
        AISTARE_EMPTY_SAVE, AISTARE_CARD_DETAIL,
        ZX_GROUP_COPY, ZX_COPY_MENU, ZX_COPY_RULES,
    )

    /** 全部配置键的出厂默认值；备份文件的 `defaults` 与「重置模块」都以此为准 */
    val DEFAULTS: Map<String, Any> = mapOf(
        ENABLED to DEFAULT_ENABLED,
        WATCHLIST_BOLD to DEFAULT_WATCHLIST_BOLD,
        COLOR to DEFAULT_COLOR,
        WATCHLIST_COLORS to DEFAULT_WATCHLIST_COLORS,
        SCOPE_STRATEGY to DEFAULT_SCOPE_STRATEGY,
        STG_DIRECT_QUOTE to DEFAULT_STG_DIRECT_QUOTE,
        STG_QUOTE_SWIPE to DEFAULT_STG_QUOTE_SWIPE,
        STG_SELECT_ALL to DEFAULT_STG_SELECT_ALL,
        STG_SNAP_ADD to DEFAULT_STG_SNAP_ADD,
        STG_STOCK_FILTER to DEFAULT_STG_STOCK_FILTER,
        STG_FILTER_PER_STRATEGY to DEFAULT_STG_FILTER_PER_STRATEGY,
        STG_MERGE to DEFAULT_STG_MERGE,
        STG_MERGE_GROUPS to DEFAULT_STG_MERGE_GROUPS,
        STG_MERGE_REFRESH_SEC to DEFAULT_STG_MERGE_REFRESH_SEC,
        STOCK_BAR_ENTRY to DEFAULT_STOCK_BAR_ENTRY,
        STOCK_BAR_ITEMS to DEFAULT_STOCK_BAR_ITEMS,
        DOCK_CLEAN to DEFAULT_DOCK_CLEAN,
        DOCK_ENTRIES to DEFAULT_DOCK_ENTRIES,
        HOME_BANNER_HIDE to DEFAULT_HOME_BANNER_HIDE,
        MARKET_BANNER_HIDE to DEFAULT_MARKET_BANNER_HIDE,
        MARKET_SECTOR_COMPACT to DEFAULT_MARKET_SECTOR_COMPACT,
        MARKET_INDEX_HIDE to DEFAULT_MARKET_INDEX_HIDE,
        MARKET_OVERVIEW_COMPACT to DEFAULT_MARKET_OVERVIEW_COMPACT,
        MARKET_STOCK_FILTER to DEFAULT_MARKET_STOCK_FILTER,
        NAV_BAR_BLEND to DEFAULT_NAV_BAR_BLEND,
        IPO_DIALOG_CLEAN to DEFAULT_IPO_DIALOG_CLEAN,
        AISTARE_QUICK_ENABLED to DEFAULT_AISTARE_QUICK_ENABLED,
        AISTARE_QUICK_CONFIG to DEFAULT_AISTARE_QUICK_CONFIG,
        AISTARE_SKIP_SAVE_CONFIRM to DEFAULT_AISTARE_SKIP_SAVE_CONFIRM,
        AISTARE_EMPTY_SAVE to DEFAULT_AISTARE_EMPTY_SAVE,
        AISTARE_CARD_DETAIL to DEFAULT_AISTARE_CARD_DETAIL,
        AISTARE_SAVE_BACK_TO_STOCK to DEFAULT_AISTARE_SAVE_BACK_TO_STOCK,
        AISTARE_PICK_SCHEME to DEFAULT_AISTARE_PICK_SCHEME,
        ZX_GROUP_COPY to DEFAULT_ZX_GROUP_COPY,
        ZX_COPY_MENU to DEFAULT_ZX_COPY_MENU,
        ZX_COPY_RULES to DEFAULT_ZX_COPY_RULES,
        DESKTOP_ICON to DEFAULT_DESKTOP_ICON,
        LIQUID_GLASS to DEFAULT_LIQUID_GLASS,
        GLASS_EFFECT to DEFAULT_GLASS_EFFECT,
        LANGUAGE to DEFAULT_LANGUAGE,
        THEME to DEFAULT_THEME,
        PREDICTIVE_BACK to DEFAULT_PREDICTIVE_BACK,
        LOG_LEVEL to DEFAULT_LOG_LEVEL,
    )

    // ---------------------------------------------------------------- 展示用

    /** 策略列表里名称的原始深色（原版 XML 默认值，用作兜底还原色） */
    const val FALLBACK_NORMAL_COLOR = 0xFF212634.toInt()

    /**
     * 可选高亮色（ARGB）。
     * 名称是**展示文本**（色块下方的标签），放在 `R.array.preset_color_names`
     * 里以便本地化，顺序与本数组一一对应。（2.17.2 起不再有说明数组 ——
     * 色块下写颜色名就够了。）
     */
    val PRESET_COLORS = intArrayOf(
        0xFFFF8000.toInt(),
        0xFFFFA000.toInt(),
        0xFFFF3B30.toInt(),
        0xFF3482FF.toInt(),
    )
}
