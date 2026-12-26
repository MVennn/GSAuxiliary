# 更新日志

版本命名遵循 `docs/VERSIONING.md`：**有功能更新进次版本（+0.1.0），没有就进补丁版本（+0.0.1）**。
版本号在 `app/build.gradle.kts` 的 `versionName` / `versionCode` 中维护。

---

## [4.1.2] — 2026-12-26

> 本轮按国信金太阳 8.9.0 的稳定性/性能审查逐项收口：没有新增、删除或改变功能入口，按 `docs/VERSIONING.md` §1 进补丁版本。

### 更新、安装与页面生命周期

- 热重载顺序：`GszxModule.onHotReloaded` 把旧现场 teardown → 摘钩 → 重新安装放进同一个主线程同步事务，binder 回调等它结束，不再让旧清理跑到新安装之后。
- 配置回调竞态：`ConfigSource` 增加 `ConfigDeliveryGate`，close/open 递增 generation，关闭时等待已经进入的回调退出；重载后的旧配置回调不能覆盖新状态。
- 延时同步：`PageSyncFeature` 记下待执行的 delayed runnable，detach 用 `DeferredSyncEpoch` 使旧任务失效并 removeCallbacks，旧页面回调不再改新页面。
- 安装成功判定：`FeatureManager.installFeature` 要求本次至少新增一个钩子，否则回滚并明确报 E，不登记 installedIds；配置变化后仍可重试。
- 安装事务：初始安装、运行中补装共用 `installLock`，`onConfigChanged` 的指纹提交移入锁内；`Activity.onDestroy` 钩子纳入安装事务，任一步失败回滚全部钩子并恢复 installedIds。

### 策略聚合 / 我的策略

- 列表巡检叠加：改用 `KeyedLoopScheduler<Activity>` 保持每页唯一循环，重复 start 先取消旧 delay 再立即扫；onPause 提前停表，配置关闭 stopAll。
- 忙碌串页：`StrategyMergeBridge.busy` 从全局布尔改为按 Activity owner 的弱集合；一页聚合/筛选不再挡住另一页，`clear()` 不再抹掉其他页的 busy。
- 快照串页：聚合快照改按 owner 弱键保存；关闭/销毁一页只清自己的快照与状态，其他详情页的并集和筛选不受影响。
- 看门狗误刷写标记：只有文本确实变化且写入成功才 `noteWrite()`；无变化的 700ms 周期刷新不再反复挡住筛选重算。
- 定时重取停摆：degraded 且保留更大旧缓存时补写 `finishedAt`，使 refreshDue 仍能按周期触发下一轮。
- 看门狗清理：`clearState` 先 stopWatch；tick 续排前以 `shouldRearmWatch` 校验当前登记身份，关闭聚合或回滚后在途 tick 不再复活循环。

### 行情 / 自选与直达

- 板块压缩兜底：`MarketSectorCompactFeature` 只接受非根、已显示且有网格的 ViewGroup，不再把 DecorView 当板块容器误压整页。
- 概览切图：`MarketOverviewCompactFeature` 切换图表后重新应用目标高度，新加载的图不再漏压。
- 方向筛选还原与缓存：关闭筛选时 `patcher.restoreAll()` 恢复所有记录行（含已离屏/回收行）；重建宿主行时按当前 TextView identity 重新核对缓存。
- 底栏宽度：`DockCleanFeature` 记录 `refContainerW`，父容器可用宽度变化超过 5% 时用 `rescaledDockRowBaseline` 重算并重排，宿主复用行对象也不再沿用转屏前基准。
- 行情直达：`StgDirectQuoteFeature` 只给实际转换成功的源对象记映射，正常命中直接返回下标，未命中再由 `findConvertedIndex` 做保底扫描，不再每次点选前反射整张表。
- 自选高亮：加粗不再覆盖斜体，三档配色随行情原地刷新；刷新锁以真实适配器对象为 key，不再共用一个布尔，列表行数据只取一次，`BigDecimal` 直接取符号判断档位，候选字段按类缓存。
- 自选失败可见：adapter/getView 钩子单独计数，缺失或零新增会告警；资源 ID 查不到时缓存 -1 防止逐行重试，失效探测不再每行重复。
- 复制导出两阶段：`ZxGroupStocks` 拆为 `Captured` 主线程采集与纯数据 `build`；反射、格式化、排序值、去重放到现有 exporter 后台执行，再回主线程复制/分享/绘图，Activity 已销毁则丢弃结果；热重载时旧导出线程正确释放。

### AI 盯盘 / 截图

- 保存识别：`AiStareJs.armSkip` 首次全扫查看 `getClientRects` 与 computedStyle，排除 display:none / visibility:hidden / opacity:0，隐藏的旧成功提示不再误触发保存。
- 价格页守卫：`AiStareQuickConfigTargets.isPricePage` 用 `java.net.URI` 校验 https、官方 host 与指定 path，query / fragment 不能注入路径。
- 异步回填：AI 盯盘取数带请求代次 gate；点击、页面重载、关闭开关会使旧请求失效，worker 回包前复核 token、开关、Activity、URL 与股票代码，过期的 fill/save 被丢弃。
- 输入框归属：向上找输入框时按本节点的标签文本范围匹配，不再把相邻行/涨到跌到的标签串到别的输入框。
- 保存后收页：不再把 `ActivityThread.mActivities` 的 ArrayMap 迭代顺序当任务栈；只对真实前台、属于盯盘族的页 finish，再由真实栈顶轮询逐层返回。
- 截图取消：取消后把执行器与已排队保存任务一起去掉，排队任务不再在取消后落相册。
- 就绪轮询：标题资源 ID 失败也缓存 -1，可见区域判断复用 Rect，减少 48ms 轮询的重复查找和分配。

### 联网与诊断

- HostNet 地址归属：删掉 ThreadLocal pendingUrl，`StreamUrlRegistry` 按实际 `OutputStream` 弱键保存 URL；预先挂 `getOutputStream` 的返回流登记，写钩子只在对应流上读一次并 finally 清除，不再让同线程后续无关写入沾到旧 URL。

### 验证

- `:app:testReleaseUnitTest --no-daemon`：71 suites / 538 tests / 0 failures / 0 errors / 0 skipped；新增回归覆盖循环唯一性、按页 busy/快照、安装回滚、配置 gate、延时同步、AI 请求 gate、标题回退、筛选缓存与还原、底栏宽度、导出两阶段等。
- `:app:assembleDebug` BUILD SUCCESSFUL；`tools/hygiene.py`、`tools/ci/check_links.py`、`git diff --check` 全部 exit 0；MuMu 15 + 国信金太阳 8.9.0 覆盖安装日志：功能安装完成 20/20，共 70 个钩子。
- 已登录账号实机冒烟：首页/自选/行情/智能选股/智能盯盘可进入；自选复制实际成功 104 只，日志确认主线程采集 → 工作线程构建 → 主线程复制；临时策略 QA20261226 创建后已删除。聚合组实配、AI 盯盘规则保存、截图添加、转屏与部分导出菜单仍未覆盖。

---


## [4.1.1] — 2026-12-03

> 一轮全是「我的策略聚合」取数的提速与两处错显修复，功能页没有新增项，按 `docs/VERSIONING.md` §1 进补丁版本。

### 优化 聚合取数：28 成员一轮 4.2–4.8 秒 → 2.15 秒

- 轮询粒度 120ms → 40ms：单成员「请求 → 到位」由 120–125ms 降到 40–45ms，28 成员组的整轮取数随之从 4.2–4.8 秒降到 2.15 秒。
- 三维大组（144 成员）按「除最后一维以外的前缀」排序取数，同口径组合连续查，总耗时 23.2 秒 → 22.0 秒；成员集合与并集顺序规则都不变。
- 空结果确认窗 600ms → 300ms（收到 300ms 就放行），144 成员的大组省约 2 秒，并集只数不变。
- 定格后重取的出厂间隔 180 秒 → 600 秒（档位选项不变）；页面不可见时不重取，回到前台立刻补一轮。

### 修复 取数期间「策略个股」被重画成 0 只 / 6 只 / 2 只

- **现象**：聚合跑动中表头只数跟着当前成员跳，而列表明明已经是并集。
- **根因**：宿主按可见行重画表头，模块的早返回放在文本修复之前 —— 文本刚写完就被下一帧覆盖。
- **怎么避**：早返回挪到文本修复之后；取数期间只刷表头文本、不碰数据，进入 0.7 秒就显示当前并集只数。

### 修复 读配置失败把整份聚合配置回退成默认，聚合组卡片整个消失

- **根因**：读取失败直接走默认值路径，等于把上一份可用配置丢掉。
- **怎么避**：改沿用上一份可用快照；旧值 180 秒读到时映射成 600 秒，与新的出厂间隔对齐。

### 附带

- `finish` 一趟统计、`decorateListNow` 去反射、三行诊断日志、等价性对拍脚本。

### 验证

- 数字来自本版提交 `825e2e1` 与 [发版说明](docs/release-notes/4.1.1.md)（同源实测：28 成员 2.15 秒 / 144 成员 22.0 秒），本轮文档清查未重测。

---
## [4.1.0] — 2026-11-25

> 一轮围绕「聚合定格那一刻数据错」的定位与修复（三条独立成因），外加一个用户可调的
> 「定格后重取」档位。判据是功能页多出一行可配置项，按 `docs/VERSIONING.md` §2 进次版本。

### 修复 聚合定格之后头部与列表数据是错的

- 宿主会按**屏幕可见行**重算详情页头部「日涨跌幅」，模块写完并集后被覆盖：跑动期间屏上只有刚取回的那一只成员，
  于是同一份 48 只并集、家数 38/9 不变，头部在 +10.09% / +9.54% / +0.80% / +4.45% 之间跳。
  现在 `showGrowingUnion` 每写完并集就按并集等权平均回写这格，`reapplyIfNeeded` 快路早返回前再自检一次。
- 筛选与聚合**互相触发**（实测 150ms 内十几个来回，两边共用同一个「策略个股N只」TextView），筛选把成员列表筛成 1~5 行，
  放大上一条。现在聚合取数期间筛选直接让路（`StrategyMergeBridge.isBusy`，另留 600ms 写入静默窗），日志「本轮筛选没生效 —— 聚合正在取数」。
- 成员到达判据只看 `payloadGen`，宿主只推一行行情也会被当成成员响应，整轮串位。现在加内容指纹 `contentKey`：
  代数变了但列表内容没变不算到达；一直同内容时 600ms 后按「已并入放过」，不再白等 3000ms。
- `absorb` / `absorbPrices` 由「保留首见」改为覆盖更新（首见 = 冻结行情）；`sameContents` 改逐项比代码，看门狗慢路先用宿主新实例替换并集同一只票。
- 取数超时预算按成员数放大（每组 1.5s，上限 45s）；单包卡住不再拖满整轮。

### 新增 定格后重取（自动重取间隔）

- 二级页「我的策略聚合」顶部新增一行「定格后重取 → 自动重取间隔」：不重取 / 1 / 3 / 5 / 10 分钟，键 `stg_merge_refresh_sec`（默认 3 分钟）。
- 为什么需要：宿主只在本页重跑策略时才推成员行情，定格久了屏上还是老行情；到点主动重取一轮并集（实测 48 只重取 7.9 秒，期间头部与家数不漂）。
- 配置改动即时生效：改档位后不用退出页面，`onConfigChanged` 会把新节拍同步给活着的页面状态。

### 修复 顺带收掉的几处

- 勾选迁移只回写 0..count-1，行数变小时高位旧勾选残留 → 先 `clearChoices()` 再重放。
- 筛选的 600ms 复查 Runnable 不判页面销毁 → 先移除同一条待执行任务，`isDestroyed / isFinishing` 就不再排。
- 功能卸载时 `teardown` 与 `unhookAll` 分处主线程不同帧 → 合进同一个 `mainHandler.post`。
- 口径成员列表为空时只等一帧就按 0 只放过 → 要求「同一成员 + 隔 600ms 复看仍空」。
- 成员建策略临时策略清理移进 `try`，异常路径不再漏掉。

### 诊断

- 宿主改版后字段读不到时一次性打诊断（限 6 条）：「字段读不到：X{可读名}（宿主 包名/版本）；同类 List 字段：[mData=8]」，
  直接给出改版后的字段候选，省掉重下一次 dexdump。

### 验证

- MuMu 实例1 / Android 12 / 宿主 8.7.1：冷启动进详情 6.1 秒渲染 48 只（28 成员），头部 +2.12%、家数 38/9，2 分 30 秒采样无漂移。
- 档位即时生效：同一宿主进程 180000ms → 60000ms → 不重取 连续切换，页面未重建。

---
## [4.0.0] — 2026-11-14

> 两批改动：①四个功能从「单点开关」重构成「一族可配置项」（功能页 4 个条目改名换形态、
> 新增 2 个二级页与 3 个参数键）；②性能 / 内存 / 健壮性整轮整理（行为不变，含 6 处底层缺陷修复）。
> 进位说明：功能页结构成批变化，按 `docs/VERSIONING.md` §2 走主版本；
> 旧配置全部向后兼容（三个新键空串时回落老键行为），升级无需迁移。

### 新增 四个开关升级成「一族可配置项」

- `隐藏 理财 入口` → `自定义 底栏 入口`：底栏六格逐格可藏，至少留一格；二级页「底栏入口设置」六个开关。
  参数键 `dock_entries`（`{"v":1,"hidden":["trade","mine"]}`），空串时回落老开关 `dock_clean` 的行为，老配置不用迁。
- `自选股高亮` → 涨 / 跌 / 平三档各自配色：二级页「高亮颜色设置」三行选择行，入口副标题按「已分 N 种颜色」现算。
  参数键 `watchlist_colors`，空串时三档仍共用老的颜色键。
- `增加 智能盯盘 入口` → `自定义 详情页底栏 入口`：个股详情页「更多」面板七项里最多外提两项到底栏（图标与点击一并搬）。
  参数键 `stock_bar_items`，满额时其余行置灰并说明「仍在更多里·底栏最多两个入口」。
- `自选分组复制` 增加「适用分组」：每条规则可选只对某个分组生效（任何分组 / 全部 / 自选 / 持仓股），
  同分组命中的规则优先，没有就回落默认规则。写进 `zx_copy_rules` 的 `rules[].groups`，不新增键、格式版本仍是 1。
- 只升这四个、其余十八条为什么不升：判据 P1–P4 与逐条结论在 `docs/FEATURE-UPGRADE-ROADMAP.md`；
  底栏族的定位 / 重排推导在 `docs/FEATURE-DOCK-ENTRIES.md`。
- 文件：`core/DockEntryStore.kt`、`core/WatchlistColorStore.kt`、`core/StockBarItemStore.kt`、`core/zxcopy/ZxCopyGroups.kt`（新），
  `ui/DockEntriesScreen.kt`、`ui/StockBarEntriesScreen.kt`（新），`ui/FeatureCatalog.kt`、`ui/FeatureTab.kt`、`ui/Routing.kt`、
  `ui/WatchlistDetail.kt`、`ui/ZxCopyRuleEditScreen.kt`、`core/zxcopy/ZxCopyRuleStore.kt`、`feature/dock/DockCleanFeature.kt`、
  `feature/stockbar/StockDetailBarFeature.kt`、`feature/watchlist/WatchlistFeature.kt`、`feature/zxcopy/ZxGroupCopyFeature.kt`。

### 提速 配置变更合流（一次重置不再跑 30 多趟全量读盘）

- 旧行为：`ConfigSource` 每收到一条 remote prefs 变更就整份 `read()`（33 个取值 + 33 字段快照 + 3 个 JSON 的 O(n) `hashCode`）
  再往主线程 post 一趟。恢复备份 / 重置一次连写 32 键 → 32 趟重复工作。
- 现在：变更只置脏位，40ms 合流窗口里攒够一次再跑；`close()` 同时取消挂起的回调，热重载不会把旧实例的 `onChanged` 唤醒。
- `FeatureManager.onConfigChanged` 增加指纹短路：值没动就直接返回，20 个功能不再整趟空转。
- 文件：`core/ConfigSource.kt`、`feature/FeatureManager.kt`。

### 提速 自选高亮每行少两把锁、少两次反射

- 原来每行无条件读一次 `textColors`、再查两张 `synchronizedMap(WeakHashMap)`（颜色 / 字重各一次锁 + 条目分配），
  还要拼 `代码.市场` 再在 `ZxWatchlist` 内部二次拼串。
- 现在：原色 / 原字重只记在 View 自己的 tag 上（tag 跨实例、跨热重载照样可信）；`textColors` 每行只读一次；
  `ZxWatchlist` 新增吃单串的重载；行级判定加 `WatchlistMembership`（2s / 512 条 TTL 缓存，进页面 `invalidate`）。
- 文件：`feature/watchlist/WatchlistFeature.kt`、`ZxWatchlist.kt`、`WatchlistMembership.kt`（新）、`core/BoundedTtlCache.kt`（新）。

### 内存 日 K 缓存从「满了整张清空」改成真 LRU + 根数预算

- 旧实现：两个行情通道各一张 `HashMap`，`if (size >= 16) clear()` —— 满一次扔掉 15 条热数据；只按只数不按根数，
  上限约 8.3 MB / 通道。
- 现在：`KlineCache` 按访问顺序淘汰、老的先走，并同时受「16 只 / 8000 根（≈2 MB）」双预算约束。
- 文件：`feature/aistare/quote/KlineCache.kt`（新）、`PublicQuoteSource.kt`、`EastmoneyQuoteSource.kt`。

### 提速 日志落盘队列改为有界（1024 条 + CallerRunsPolicy）

- 旧实现 `newSingleThreadExecutor` = 无界队列：某个钩子被高频触发或页面脚本狂刷 `gsaux.diag` 时，日志全堆在堆里，
  磁盘有 512 KB 硬顶、内存没有。
- 现在队列有界，满了在调用线程就地写 —— 不丢行，`flush()` 的等待标记也不会被丢弃策略吃掉（否则导出干等 2s 超时）。
- 文件：`core/LogStore.kt`。

### 修补 网络探针不再把凭据与个股代码写进日志

- 旧实现：每个 socket 写都先造一个最多 16 KB 的字符串（即使不需要抓会话）；INFO 级直接打完整 URL 与请求头
  （含 `Cookie` / `Authorization` / `openapi_sign`），凭据落进 512 KB 滚动日志，还能被「导出日志」带走；
  线程本地的 `pendingUrl` 在纯 GET 路径上不清。
- 现在：先在**字节层**找 `openapi_sign=`，命中才解码；INFO 只留脱敏后的方法与地址，正文 / 请求头降级到 DEBUG；
  `pendingUrl` 在 `finally` 里无条件清；`LogMask.secrets()` 同时抹凭据取值与 `stockCode=` 这类 6 位代码（保留前两位认票）。
- 文件：`feature/hostnet/HostNetProbeFeature.kt`、`core/LogMask.kt`。

### 修补 策略清单广播与调试通道的输入边界

- 广播接收侧：API 34+ 校验发送方 uid 必须是宿主；条目数 / 名称 / id / 标签长度全部封顶（此前任意 App 能发一份大包把主线程拖住）。
- 调试通道（`DebugConfigProvider`）：两列 JSON 字符串加 96 KB 上限；非整数写进整数列时打日志而不是静默丢键。
- 文件：`app/HostStgCatalogReceiver.kt`、`app/HostStgCatalog.kt`、`core/StgCatalogBroadcast.kt`、`app/DebugConfigProvider.kt`。

### 修补 H5 侧 JS 桥只认自己挂的那个 WebView

- 旧实现：桥挂在**所有** WebView 上，守卫却读全局 `currentWebView`（只在价格页 `onPageFinished` 赋值、离开不清），
  于是任意 H5 页面都能调 `gsaux.saved()` / `manage()` / `toast()`，触发「关页面 / 拉设置页 / 拉起个股详情」。
- 现在：`Bridge` 构造时绑定自己的 `WeakReference<WebView>`，守卫与 `parseStockCode` 都问这个引用。
- 文件：`feature/aistare/AiStareQuickConfigFeature.kt`。

### 修补 配置读写不再因一份脏备份整片失效

- 旧实现：备份 JSON 里把 `"enabled"` 写成 `"true"`（字符串）就能让设置页 CCE；宿主侧 `read()` 抛异常后整份快照回落默认，
  22 个功能一起静默失效。
- 现在：三个 getter 包 `runCatching` 并记日志；`putAll` 按 `ConfigKeys.DEFAULTS` 的期望类型归一，归不了的跳过并说明；
  本地→远程迁移加一次性 marker 且只迁 `ALL_KEYS` 白名单。
- 文件：`app/ModulePreferences.kt`。

### 修补 其它并发面

- `HostSession` 六字段改成一次性发布的不可变快照（此前可能读到「新 session + 旧 sign」，服务端只回业务错误码）。
- 日志导出的 `StringBuilder` 换 `StringBuffer` 并封顶 4 MB（读线程写、主线程 join 超时后 `toString()` 会越界）。
- 策略组合取数读响应体封顶 4 MB（与 `HttpTransport` 同口径）。
- `SnapStorage` 文件名自净（去掉 `/`、`..` 与控制字符），避免截图跳出 `Pictures/GSAuxiliary`。
- `AiStareJs` 的转义补齐换行与 U+2028/U+2029（方案名带换行会让整段 init 脚本语法错误，页面表现是按钮消失）。
- 文件：`core/HostSession.kt`、`core/LogExporter.kt`、`feature/stgmerge/StrategyComboClient.kt`、`feature/stgsnap/SnapStorage.kt`、`feature/aistare/AiStareJs.kt`。

### 搭桥 行层与计数文案的共用底座

- `feature/stgrow/RowCode.kt`：代码串解析收成一个入口，宽松 / 推导 / 严格三种口径显式命名。
  原先筛选、全选、聚合、截图四套各自一份，`CodeMarketParts` / `StgSelectAllPlan` / `StgSnapPlan` 已全部改调它。
- `feature/stgrow/StgCountBar.kt`：左上角 `#tv_stg_res_num` 的格式串与正则收成唯一口径，筛选与聚合两侧都调它，
  不再靠「两边注释说逐字一致」维持（真机 2026-11-12 因为这件事出现过「列表 36 行、数字 212 只」）。
- `StgFilterBridge` 增加 `epoch`：发布顺序前移到「装完代理」之后、「搬勾选」之前 —— 搬勾选会触发宿主重写计数，
  全选侧原先会拿上一轮的下标表点行。
- 文件：`feature/stgrow/RowCode.kt`（新）、`StgCountBar.kt`（新）、`StgFilterBridge.kt`、`StgStockFilterFeature.kt`。

### 验证 整轮整理

- 单测：`gradlew :app:testDebugUnitTest` → 38 个测试类 / 415 例 / 0 failures（新增 `BoundedTtlCacheTest`、`KlineCacheTest`、
  `RowCodeTest`、`StgCountBarTest`、`ZxWatchlistCamTest`，`LogMaskTest` 补 3 例）。
- 构建：`gradlew :app:assembleRelease` exit 0，产物 1,716,044 B；dex 内可检出新的计数格式串与 `gszx-log-writer` 线程名。
- 门禁：`tools/ci/check_links.py` exit 0（74 篇 / 351 链接 / 0 断链）、`tools/hygiene.py` exit 0。
- 真机（MuMu 12 / Android 12，宿主 8.7.1 / LSPosed 2.2.1 api 102，2026-11-14）逐项过：
  - 合流窗口：单键 `配置已更新（color，合流 1 条）指纹=1742424271`；双键 `配置已更新（color,watchlist_bold，合流 2 条）指纹=-583183107`。
  - 计数栏：`策略个股 19/27`（筛选态）与 `策略个股 114/141`（聚合态）各自成立，写序不互相覆盖。
  - 全选：聚合页筛选态 114 只一趟点完 `耗时 147ms，失败 0，宿主计数 114 → 0`；再点一次 `反选` 回到「已选 0 只股票」。
  - 自选高亮：`重绘 8 行（筛选=true，首个映射 0→0）` —— tag 记原色 + TTL 缓存这条路径确实走到了。
  - 脱敏：`log_level=3` 逛行情 / 自选 / 策略详情，`session=` / `openapi_sign=` / `token=` / `cookie` / 手机号命中 0；勾选日志里代码打成 `30****`。
  - 回退路径：`nav_bar_blend` 解析不出主题底色时改走像素取色 `#68A6FC`，同色结果一致。
- 真机踩到的坑（已写进 `docs/TROUBLESHOOTING.md` §3 原因 C 与 `docs/BUILD.md`）：`install -r` 覆盖安装模块包后，
  模块 App 进程手里的框架 binder 已失效，值写进 remote prefs 却不推给宿主 —— 必须
  `am force-stop io.github.MVennn.GSAuxiliary` 让 `FrameworkBridge` 重新绑定。
- 未做：手机端（非模拟器）观感复核；`docs/ARCHITECTURE.md` 已同步新增文件与 `util/ViewIds.kt`、`core/LogStore.kt` 的口径变化。

### 验证 四族（MuMu 12 / Android 12 / 宿主 8.7.1 / LSPosed 2.2.1 api 102）

- 单测：`gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --no-build-cache` → 42 个测试类 / 461 例 / 0 failures
  （新增 `DockEntryStoreTest` 12 例、`WatchlistColorStoreTest`、`WatchlistTierTest`、`StockBarItemStoreTest`、`ZxCopyGroupsTest` 5 例，`ZxCopyRuleStoreTest` 补 6 例）。
- 构建：`:app:assembleRelease` exit 0，产物 1.66 MB；`:app:assembleDebug` 同口径。
- 门禁：`tools/ci/check_links.py` 76 篇 / 373 链接 / 0 断链 / 0 孤儿，`tools/hygiene.py` exit 0。
- 底栏：藏「交易」「账户」两格后宿主底栏 6 格 → 4 格、每格 720/4=180px 均分；只剩一格时那一行置灰、副标题「显示中·底栏至少保留一个入口」。
- 高亮：三档分别设色后进策略详情页，名称按档位染色；入口副标题「已分 3 种颜色」。
- 复制：自选页右上角编辑按钮换成复制，点击 Toast「已复制「自选」24 只股票」；规则绑「自选」后预览串变「仅 自选 · …」。
- 详情页底栏：外提「智能盯盘」「交易明细」两颗进底栏，图标采集成功、点击分别打开 `AIStareWebView` 与 `TradeLoginAct`；
  「更多」面板七项照旧；改配置当场重建（换成「区间统计」后底栏立刻跟着变）。
- 真机踩到的坑（已写进 `docs/BUILD.md`）：`install -r` 覆盖安装模块包后 LSPosed 可能把模块的 `enabled` 置 0，
  表现是宿主进程里一条模块日志都没有；改回 1 之后必须重启模拟器，只 force-stop 宿主不够（zygote 里那张模块表不重读）。

---

## [3.8.12] — 2026-11-13

> 补丁版本。修「手机上随机提示已在该组合」：全选提交链上有三处静默放弃。

### 修复 手机随机「已在该组合」，模拟器正常（提交包校正链三处放弃）

- 现象：全选后点「确认添加」，分组页对每个分组都显示「已在该组合」，实际一只都没加进去；
  同一个 APK 在模拟器上正常，手机上随机失败，全选里含自选股时更容易撞上。
- 根因：`fixGroupIntentCodes` 这一条链上有三处「读不到就走开」，任何一处命中都让宿主自己构造的
  空集 / 错批原样进分组页（`ChooseGroupAct` 把「空集 ⊆ 每个分组」判成「都已经在组里」）：
  ① `resolveConfirmList()` 为 null 就 return —— 手机上宿主常先 `finish` 详情页再起分组页，列表已摘挂；
  ② 捕获超过 8 s 就 return —— 「确认添加」自带触摸监听时我们不抢，捕获只能来自全选途中的旧时点；
  ③ 某一行 `market` 为空就整组作废 —— 宿主 `StockInfo.codeAndMarket` 是构造后才填的，自选票常见
   「只有代码、没有市场号」的中间态，一行没有就把 527 只全部放弃。
- 修法：
  - 「按下确认添加」那一刻的捕获**页面摘挂也照用**，只有非触摸来源才要求列表还在；
  - 没有捕获就现场按屏幕重捕一次，两条都不成立才放弃，并把「过期 N ms / 列表已摘挂」写进日志；
  - 市场号缺失按代码前缀推（`StgSelectAllPlan.splitCodeMarket`，与筛选 / 勾选态通道同一口径）；
  - 坐标权威（`screenWins`）与页面类型（`pageKind`）改在捕获那一刻定死，不再回头问已经摘挂的列表；
  - 去掉「用过即焚」——Activity 重建再进一次 `onCreate` 时旧代码已无捕获可用，而改写本身幂等。
- 验证：单测 32 类 366 例全绿（新增 4 例覆盖市场号推导）；check_links / hygiene / check-secrets / verify_apk 均 exit 0。
- MuMu 真机（聚合组1 筛选态 121/139）：全选 121 只 → `捕获屏幕勾选 121 只（聚合页+筛选态，按下确认添加）`
  → `提交包核对（聚合页+筛选态，宿主 6 只 / 屏幕 121 只）` → `已按屏幕勾选校正（121 只，原 6 只）`；
  选空分组 t527 后宿主真发 `POST /securities-group/add-securities/2.0` 并关闭分组页；同一流程再走一遍，
  该分组显示「已在该组合」= 文案如实。宿主自己的提交包只有 6 只（`m_stkList` 残值），这就是不校正时的错批来源。
## [3.8.11] — 2026-11-13

> 补丁版本。修「进页面首屏筛错、手点一次确定才对」：动态重算的节拍器从来没启动过。

### 修复 节拍器被 `liveAdapter` 判空一起跳过（首屏错筛再也翻不了案）

- 现象：进策略详情页，首屏列表里既有自选票又有跌幅票（筛选条件明明生效）；手点一次面板「确定」立刻正确。
  logcat 里从来没有 `筛选股票：动态重算已启动` 这一行。
- 根因：`onActivityResumed` / `onFilterApplied` / `onConfigChanged` 三处都写成
  `val a = liveAdapter(activity) ?: return` 之后才 `startPercentTicker(env, activity)`。
  进页面那一瞬宿主还没 `setAdapter`，`liveAdapter` 返回 `null` → `return` 把节拍器一起带走。
  宿主行情是原地刷行内文案、不发通知，所以「首屏在字段就绪前跑出的错筛」唯一的纠正路径（500ms 节拍器 +
  每 10 拍无条件全量重算）一次都没生效。
- 修法：三处都先 `startPercentTicker` 再判 `liveAdapter`；列表晚到由 `tickOnce` 每拍
  `trackedList.get()?.get() ?: findListView(act)` 重新找，找到之前那一拍静默跳过。
  同时在 `liveAdapter` 为 null 时打一行 `筛选股票：onResume 时列表还没就绪（节拍器已启动，列表到位后自动对齐）`，
  以后一眼能看出是「列表没到」还是「钩子没装」。
- 第二道坎（同一轮查出来的）：`startPercentTicker` 自己开头还判 `filtersBy(env, act).active`，
  而 `onActivityResumed` 刚调过 `StockFilterScopes.forgetStrategyId` —— 那一刻 scope 还没认回来、`active` 是 false，
  位置改对了照样不启动。现在只判功能开关；`tickOnce` 里「条件没就绪」改成**空转一拍、不停表**
  （停表后没有任何路径会把它再拉起来）。停表只剩三种：功能关闭 / 页面结束 / 页面切走。
- 第三道坎：`startPercentTicker` 里 `val h = act.window?.decorView?.handler ?: return` ——
  onResume 那一瞬 decorView 常常还没挂，照样一次不启动。现在退回 `android.os.Handler(Looper.getMainLooper())`。
- 新增诊断日志 `筛选股票：onResume 命中策略详情页（筛选生效=true|false）`，用来区分
  「onResume 钩子没触发」与「触发了但条件不满足」。

### 验证结果

- `gradlew.bat :app:assembleRelease --offline` → BUILD SUCCESSFUL；app-release.apk 1,716,044 B。
- MuMu 真机（金太阳 8.7.1，聚合组1，13:59）：进页面依次出现
  `onResume 命中策略详情页（筛选生效=true）` → `动态重算已启动（每 500ms 采集一次可见行涨跌幅）` →
  `屏幕采集已就绪（3 行带标记，不依赖列表位置）`；首屏 `策略个股 3/140`，静置 13 s 不漂移。

---

## [3.8.10] — 2026-11-13

> 补丁版本。撤掉 3.8.9 的时间闸门（它把「节拍器自我纠正」这条兜底一起掐了，首屏筛错反而更严重），
> 改成「屏幕文案按行视图标记采集」：每行自己记着绑的是哪只票，采集不做任何位置换算。

### 修复 采集行内涨跌幅不再按位置反推（回滚 3.8.9 的闸门）

- 现象（用户报，两次同源）：勾「涨家」不勾「自选」，首屏自动应用后列表里多出自选票 / 跌幅票；
  手动点一次「确定」有时多一只、有时又筛得太狠（真机复现到 `策略个股 1/138`）。
- 根因：`sweepVisiblePercents` 用 `firstVisiblePosition + i - header` 经 `keptIndices` 反推全量下标再取
  `codeAndMarket`。换行集合那几帧里「屏幕布局」与「下标表」不是同一次，反推必然把 A 股的文案记到 B 股名下。
  3.8.9 加了一道 1200ms 的静默闸门去遮它 —— 闸门同时挡住了节拍器下一拍的自我纠正，首屏一旦采错就再也翻不了案。
- 修法：宿主 `getView` 时把这行绑的票记进 `rowCams`（`WeakHashMap<View, String>`，键是「代码.市场」）；
  节拍器扫屏幕只读这个标记，`firstVisiblePosition` / `keptIndices` / `headerViewsCount` 全部不再参与运算。
  同一个 view 复用来显示别的票时标记当场覆盖，所以标记永远等于「这行此刻显示的那只票」。
  没标记就跳过（首屏第一帧还没 bind 过），不猜。
- 删除 `feature/stgfilter/StgSweepGate.kt` 与 `StgSweepGateTest.kt`，连同 `rowsChangedAt` / `sweepPaused` 两个字段。

### 验证结果

- `gradlew.bat :app:testReleaseUnitTest :app:assembleRelease --offline` → BUILD SUCCESSFUL；
  32 个测试类 **362 例 / 0 failures / 0 errors**（删除 `StgSweepGateTest` 7 例）。
- MuMu 真机（金太阳 8.7.1，720×1280，13:43）：聚合组1（138 只）勾「涨家 + 自选」→ `策略个股 121/138`，
  连点三次「确定」计数**不漂移**；取消「自选」→ `策略个股 1/138`，再连点两次仍不漂移。
  日志只有一条重算记录（其余走早退），说明结果稳定、没有回头改判。
- 文档：`docs/FEATURE-STG-FILTER.md` 原「行集合变更后必须停采屏幕文案」一节重写为
  「屏幕文案必须按行视图标记采集，不能按位置反推」。

---

## [3.8.9] — 2026-11-13（已被 3.8.10 取代）

> 补丁版本。修「手动点一次筛选确定，列表反而多/少一只」：行集合变更后节拍器仍在采旧布局的
> 屏幕文案，把一只票的涨跌幅记到另一只票名下。现在换行集合后静默两拍再采集。

### 修复 行集合变更后停采屏幕文案，避免涨跌幅样本记到别的股票上

- 现象（用户报）：勾「涨家」不勾「自选」，进页面自动应用是对的；手动点开面板再点一次「确定」，
  列表里会多出一只不该在的票，过几次行情刷新又自己消失。
- 根因：节拍器用 `snap.keptIndices` 把「屏幕第 i 行」翻译成全量下标再取 `codeAndMarket`；
  但 `proxy.update(rows)` 换掉行集合之后，`ListView` 要等下一轮 measure-layout 才重新 bind，
  而节拍器 500ms 就醒 —— 这段窗口里 `firstVisiblePosition` / `childCount` 还是旧布局、`rows` 已是新表，
  屏幕第 i 行的文案被记到**另一只股票**名下。`PercentTimeline` 按「代码.市场」存样本，分不清是谁的，
  下一拍 `resolve` 就按错样本判涨跌，于是多留一只。与判定规则无关，纯粹是采样时序。
- 修法：新增 `feature/stgfilter/StgSweepGate.kt`（纯逻辑），行集合变更后静默 `SETTLE_MS = 1200ms`
  （覆盖 500ms / 1000ms 两拍）再恢复采集。两个写入点：① `applyFilter0` 读完 `full` 时 `!sameList(prevFull, full)`
  （data 整份换过）；② 换下标表前 `snap == null || !rows.contentEquals(snap.keptIndices)`（含首次装代理）。
  停采只跳过这段新样本，已采样本仍按代码存着，不影响「跌转涨能回补」。
- 日志：`筛选股票：行集合刚换过，暂停采集屏幕文案 1200ms（等列表重新布局）` / `筛选股票：恢复采集屏幕文案`。

### 验证结果

- `gradlew.bat :app:testReleaseUnitTest :app:assembleRelease --offline` → BUILD SUCCESSFUL；
  33 个测试类 **369 例 / 0 failures / 0 errors**（新增 `StgSweepGateTest` 7 例）。
- 文档：`docs/FEATURE-STG-FILTER.md` 新增「#### ⚠️ 行集合变更后必须停采屏幕文案」一节。
- 真机待验：点「确定」后日志应出现「暂停 → 恢复」成对两行。

---

## [3.8.8] — 2026-11-13

> 补丁版本。修「勾涨家、不勾自选」时列表仍残留自选股（要手动再筛一次才干净）：自选判定改为按代码集合，
> 不再依赖宿主尚未补齐的市场号。

### 修复 筛选的自选判定改为「自选代码集合」，缺市场号不再漏判

- 现象（用户报）：聚合组详情页勾「涨家股票」、不勾「自选股票」，列表里仍残留 2 只自选票；
  手动再点一次「筛选股票 → 确定」就正常了。
- 根因：宿主 `StockInfo.codeAndMarket` 是**构造后填充**的，存在「只有代码、没有市场号」的中间态；
  而 `ZxWatchlist.isInWatchlist(code, market)` 第一行就 `if (code.isNullOrEmpty() || market.isNullOrEmpty()) return false`，
  那一刻自选票被判成「非自选」，按 `Category.UP` 保留 → 页面残留。第二趟筛选时市场号已补齐，于是「再筛一次就好」。
- 修法：新增 `ZxWatchlist.snapshotCodes()` —— 直接读 `ZXManager.m_stkGrpMap` 的键、取点前的代码，
  一趟筛选只读一次（原来每行一次跨类反射，754 只 = 754 次）；命中即自选。表为空 / 反射失败返回 `null`，
  调用方回落逐只判定，且回落那一路补了 `StockTypes.marketOf(code)` 推导市场号，两条路都不再漏。
- 连带修：`StgRowSelection.keyOf(code, market)` 在市场号为空时按代码前缀推导，避免同一只票在「补齐前 / 补齐后」
  算成两个键、迁移时把勾选丢掉。
- 摘要日志新增路标：`；自选表 N 只` / `自选表读不出（逐只判定）`。
- 单测：`ZxWatchlistKeyTest`（5 例，键解析）+ `StgRowSelectionTest` 补齐「缺市场号按代码补」「推不出才退化」两组；
  合计 32 个测试类 362 例全绿。纪要见 `docs/FEATURE-STG-FILTER.md`「#### ⚠️ 自选判定必须按代码集合」与
  `docs/FEATURE-ROW-SELECTION.md` §三 / §四之 3。
- 真机（MuMu / 金太阳 8.7.1(274) / 2026-11-13 13:11，条件 `up=true / down=false / zx=false`）：
  「筛选股票：全量 738 → 保留 270（涨 270 / 跌 251 / 自选 205 / 平盘 12 / …；自选表 223 只）」、
  「左上角计数 → 策略个股 270/738」—— 270 恰等于涨家数，205 只自选全部被排除，且为进页面自动应用（未手动点确定）。
- 未验：用户本人手机上的复现路径（模拟器该路径未能复现原 bug，只能证明修法与判定口径成立）。

---

## [3.8.7] — 2026-11-13

> 补丁版本。数据准确度真机核对（535 行逐只 0 偏差），并顺带修掉头部涨跌家数取「成员累加值」的口径错误。

### 数据准确度核对：行级行情是纯透传，535 行逐只 0 偏差

- 样本：聚合组2（24 个成员、并集 754 只），筛选勾「涨家 + 自选（须涨）」，屏幕保留 535 行。
- 结果：代码 / 名称 / 最新价 / 涨跌幅 535 行**逐只**对腾讯 `qt.gtimg.cn`，`missing=0 bad_price=0 bad_zdf=0`，名称差异 0。
- 计数文案「策略个股 535/754」与日志「全量 754 → 保留 535」一致；535 = 334 普通涨 + 201 自选里涨，
  筛掉 219 = 201 普通跌 + 10 自选里跌 + 8 平盘，算术闭合 —— 不是丢数据。
- 头部日涨跌幅 +1.00% 是**整份并集 754 只的等权平均**（`writeMergedZdf`），不是 535 只平均（+2.573%），差 1.57 个百分点属口径差。
- 新增 `tools/audit/compare_quotes.py` 把这次比对固化下来（腾讯批量 60 只、价容差 0.011 元、涨跌幅容差 0.02 个百分点）。
- 未验：盘中刷新及时性（本次在午休冻结时段抓，只证「值对不对」）。纪要见 `docs/FEATURE-STRATEGY-MERGE.md` §8.9（数据准确度）。

### 修复 头部涨跌家数改为「并集重数优先」

- 现象：并集 778 只，头部写「涨 581 / 跌 259」，581 + 259 = 840 > 778（真机 11:32 抓到）。
- 根因：原逻辑只在「累加值 < 并集只数」时才重数，成员之间有重叠时累加值必然偏大，于是一直沿用偏大值；
  且缓存里的偏大值会被「并集没变就沿上次的」继续沿用。
- 修法：`StrategyMergeTargets.countTier()` 三档 —— 重数（覆盖 ≥80%）优先，缓存次之，成员累加兜底。
- 单测 `StrategyMergeCountsTest` 7 例；日志「家数按并集重数：X/Y（成员累加 A/B，并集 N 只）」，每轮都打。纪要见 §33。
- 真机（2026-11-13 12:36，MuMu / 金太阳 8.7.1 / 聚合组2）：「家数按并集重数：535/211（成员累加 535/211，并集 754 只）」，535 + 211 ≤ 754 差 8 只平盘，口径闭合。

## [3.8.6] — 2026-11-13

> 补丁版本。只动开发期工具，不进 APK：新增一键登录脚本，并修掉 `tools/env.sh` 的 python 探测踩坑。

### 新增 tools/login.sh —— 一键登录金太阳

- 目的：真机验收每次都要手点账号密码，太慢。凭据只留本机：`tools/login.local.env`（已 gitignore）
  或环境变量 `GS_USER` / `GS_PASS`；日志里只打账号与密码位数。
- 输入通路是实测出来的：`input text` 与 AdbIME 的 `ADB_INPUT_TEXT` **都进不去**（App 屏蔽 commitText）。
  手机号走 `input keyevent`（数字键码 0→7 … 9→16）；密码只能点国信安全键盘
  `gs_keyboard`（`etPwd` 是自绘 View，text 恒空）。
- 配套 `tools/uixml.py`：`--center` / `--value` / `--checked` / `--map` / `--has` / `--texts`。
- 弹窗矩阵：`运行环境存在风险`、`登录信息已失效` 点 `btn_dialog_right`；隐私协议是双按钮，点 `btn_dialog_left`。
- 已验证：`bash tools/login.sh` 用真凭据端到端跑通 —— `typed=7/7`、`登录成功，已进入 com.guosen.app.goldsun.ui.MainAct`。

### 新增 tools/gskeys.py —— 密码改为 python 逐字符键入

- 现象：真凭据跑完脚本显示「密码已填（7 位）」，点登录后 30 秒仍在 `LoginNewAct`；手工再点登录两次，
  界面**毫无变化**，无错误提示、无 toast。
- 根因：原 `press_char()` 用 bash + awk 比较安全键盘的中文 content-desc（`切换数字键盘` / `大小写切换`），
  实测匹配不上 → 字符被**静默丢弃** → 密码不完整；而 App 对空密码或短密码既不提示也不提交，
  所以表现为「点登录没反应」。
- 修法：新建 `tools/gskeys.py`（python 内解析 `uiautomator` XML，全程 UTF-8）—— 先点 `ivClearPwd` 清空、
  再点 `etPwd`、逐字符点键（数字切数字页、字母切 `ABC` / `大小写切换`）；`login.sh` 里删掉整块 `press_char()`。
  退出码 0 全中 / 1 有字符没敲进去 / 2 环境问题 / 3 键盘不支持的字符。
- 顺带修：登录态判据从 `*MainAct*` 放宽到 `*MainAct*|*com.guosen.quotation.*` —— `force-stop` 后重开，
  栈顶常是 `StockFragAct`，原判据会误报「等不到登录页」。
- 实测键位（720×1280）：数字页只有 11 个可点键（0-9 + `ABC`），字母页 29 个；**两页都没有「退格」「完成」的 desc**。
- 输入探针：登录页 `ivClearPwd` 只在密码框有内容时出现在控件树里，不靠截图就能判定输入是否生效
  （本机模拟器 `screencap` 恒出 0 字节）。

### 修复 tools/env.sh 选到 Microsoft Store 的 python stub

- 现象：`PYTHON` 落到 `WindowsApps/python3`，执行只 return 49 并提示去商店安装 —— `uiautomator` 控件树读不出来，
  上层脚本表现为「等不到登录页（栈顶: 空）」。
- 修法：候选路径排除 `*/WindowsApps/*`，并实跑 `-c 'import sys'` 验证可用才采用。

### 文档

- `tools/README.md` 新增「login.sh + uixml.py」一节（输入通路对照表、键盘操作、退出码、弹窗矩阵）。

### 新增 凭据不得入库的硬守护（本仓是 PUBLIC）

- `tools/check-secrets.py` 增加一条铁律：`tools/login.local.env` 只要出现在 git 索引里就判失败。
  `.gitignore` 只能拦未跟踪文件，`git add -f` 能绕过，这条堵的就是那个口子。
- 新增 `docs/SECRETS.md`：凭据清单、三道防线、误推后的处置与自查命令。

---

## [3.8.5] — 2026-11-13

> 本版为补丁版本（3.8.4 → 3.8.5）：修的是 3.8.4 那条修复**本身**的两处硬伤，
> 并把「策略详情页上是谁在改勾选」收敛成一条跨功能通道（正本
> `docs/FEATURE-ROW-SELECTION.md`）。没有新增用户可见功能。

### 修复 勾选迁移读到全量同下标的另一只票（聚合页点一行连错两趟）

- 现象：3.8.4 之后聚合组里**手工逐只勾选**仍会错 —— 勾 A 结算成 B；筛完再确认添加，
  分组里加进去的不是屏幕上那几只。全选路径因为有自己的逐个校验，反而看不出问题。
- 根因：迁移时用 `liveOld.getItem(position)` 问「这一行是哪只票」，而旁路帧
  （`runWithRemapBypassed`）里的 `FilteredAdapter.getItem` 会把 `position` 当**全量**下标解释 ——
  读到的是全量列表同下标的**另一只票**。聚合页点一行会连跑两趟迁移（宿主回填单策略 data + 聚合
  写回并集，各触发一次），每趟都读错、都写错。
- 修法：一律「用旧 `keptIndices` 换回全量下标，再问 base 适配器」（`camOfRow(base, rows, position)`）；
  `restoreCheckedCodes` 的「读到一半读不出就 return」改为**先整趟读全再写**，不再留半截迁移；
  对齐键从纯代码改为 **`代码@市场`**（同代码不同市场不再互相认领）。

### 新增 跨功能勾选通道 `feature/stgrow/`

- `StgRowSelection`：进程级「刚算出来的勾选结论」通道 —— `keyOf` / `keyOfCam` / `publish` /
  `freshOf`（8 s 新鲜期）/ `rowEpoch` / `bumpRowEpoch`。空集合等于撤回。
- `StgRowChecked`：**按代码读写勾选的唯一实现**（`keysOf` / `applyChecked`），
  筛选、聚合两处共用，坐标一律 `header + i`。
- 四处接入：
  1. 筛选 `applyFilter0`：换代理前读、换之后按新下标表对齐，随后 `publish` + `bumpRowEpoch`；
  2. 聚合 `reapplyIfNeeded`：`writeListInPlace` 前按代码读、`notifyAdapter` 后写回；
     **挂过滤代理时不接手**（交给筛选，避免两趟互相覆盖）；读不出来就不写；
  3. 全选 `clickOneRow`：每行前比 `rowEpoch`，变了就重开一轮（补 `run.full == null` 时的零校验盲区）；
  4. 截图并添加 `readFromHostModel`：读宿主 `checkCodes` 前加 `modelTrusted(codes, 底部计数)`，
     对不上就是残值，回落按 checked states 判。
- 3.8.4 里那三个函数 `checkedCodesOf` / `restoreCheckedCodes` / `codeOfRow` 已由上面两个类取代
  （3.8.4 段落里的名字是当时的事实，保留不改）。

### 文档

- 新增 `docs/FEATURE-ROW-SELECTION.md`（跨功能勾选态**唯一正本**：三个坐标谁写谁读、
  通道 API、四条硬规矩、时序图、四个接入点、真机验收）；`docs/DOC-RULES.md` 正本映射表与
  `docs/README.md` 索引同步登记；
- `docs/FEATURE-STG-FILTER.md` 的「勾选态必须按代码迁移」一节按新实现改写（含旁路帧读错行的坑）；
  `docs/FEATURE-SELECT-ALL.md` 新增 §2.3.6（`rowEpoch` 重开一轮）；
  `docs/FEATURE-STRATEGY-MERGE.md` 新增 §8 现状稿；`docs/FEATURE-SNAP-ADD.md` 新增 §2.4。

### 验证结果

- `:app:testReleaseUnitTest :app:assembleRelease --offline` → BUILD SUCCESSFUL；
  30 个测试类 **349 例** / 0 failures / 0 errors（新增 `StgRowSelectionTest` 14 例）；
- `tools/ci/check_links.py` / `tools/hygiene.py` / `tools/ci/verify_apk.py --reject-debug-cert` 全过；
- 产物 `app/build/outputs/apk/release/app-release.apk` **1,716,044 B**。
- **真机待验**：三步见 `docs/FEATURE-ROW-SELECTION.md` §七。

## [3.8.4] — 2026-11-13

> 本版为补丁版本（3.8.3 → 3.8.4）：**没有新增功能**，修的是 3.8.3 那条修复带出来的回归 ——
> 「我的策略聚合」与「筛选股票」叠加时勾选漂移、确认添加加错票（进位依据见 `docs/VERSIONING.md` §1）。

### 修复 聚合 × 筛选叠加时的勾选漂移与「筛选不准」（2026-11-13）

- 现象：聚合组策略详情页里筛完股票，勾选会**飘到别的行**上；接着「全选 / 确认添加」，
  分组里少的 / 错的正是屏上勾的那几只。它往往**自己会好** —— 下一轮筛选重算把列表刷回去，
  所以看着像「一闪而过的不准」。
- 根因有两条，叠在一起：
  1. `AbsListView.mCheckStates` 是按**适配器位置**存的，而过滤代理只换 `indices`（子集 ↔ 全量）。
     `proxy.update(newRows)` 换了行集合却没动 checked states → 位置 i 上坐的已经是另一只票，
     「勾着 A，结算成 B」；`lv.adapter = 新代理` 同理（`hasStableIds()` 恒 false，没有 id 表可反查）。
     聚合页每轮把并集写回 data 再 notify，行集合变化比平时勤，把这条放大成常态。
  2. 3.8.3 把「确认添加」的判据放宽成「长度不等就按屏幕覆盖」，在**普通详情页**上过了头：
     宿主组提交包时读的是它自己那份**全量** model，屏外还勾着票时长度天然比屏幕子集长 ——
     一律裁成屏幕勾选就把屏外那批票丢掉了。
- 修法：
  - `StgStockFilterFeature.applyFilter`：换 / 更新代理前后各做一次**按代码**的勾选态对齐
    （新增 `checkedCodesOf` / `restoreCheckedCodes` / `codeOfRow`）。只在多选态做；**任一行读不出
    代码就整体放弃**（迁移错比不迁移更坏）；写回是全量对齐（勾着的留下、没勾的去掉），不是只追加拿；
    日志 `筛选股票：勾选态按代码迁移 N 行`；
  - `StgSelectAllPlan.needsGroupFix` 加第三参 `screenWins`：长度不等时**只有聚合页或筛选态**才按
    屏幕覆盖，普通全量页保留宿主那份；`hostCodes` 为 `null` / 空数组仍然一律补上（那是「宿主一只都
    没构造出来」，不补就是 3.8.3 那个「已在该组合」）；
  - `fixGroupIntentCodes` 判定前打一行 `策略全选：提交包核对（聚合页 / 筛选态 / 聚合页+筛选态 /
    全量页，宿主 N 只 / 屏幕 M 只）`，便于贴日志定位走的是哪一支。
- 单测：`StgSelectAllPlanTest` 补 3 例（普通页长度不等不裁 / 聚合或筛选态长度不等覆盖 / 空数组补上），
  共 41 例。
- 验证：`gradlew :app:testReleaseUnitTest :app:assembleRelease` BUILD SUCCESSFUL；全部 332+3 = 335 例
  0 失败；`tools/ci/check_links.py` 0 断链、`tools/hygiene.py` exit 0、`tools/ci/verify_apk.py
  --reject-debug-cert` 通过。**真机待验**（验收步骤见 `docs/FEATURE-STG-FILTER.md` 新节与
  `docs/FEATURE-SELECT-ALL.md` §2.3.5）。

## [3.8.1] — 2026-11-12

> 本版为补丁版本（3.8.0 → 3.8.1）：**没有新增功能**，修的是 3.8.0 上线后暴露的
> 四个聚合 bug（吃本页策略 / 入口卡外显 / 标签叹号 / 表头与日涨跌幅）与三处稳态问题
> （进位依据见 `docs/VERSIONING.md` §1）。

## [3.8.3] — 2026-11-13

> 本版为补丁版本（3.8.2 → 3.8.3）：**没有新增功能**，修的是聚合组策略详情页
> 「全选 → 确认添加」一只都加不进去、分组页却提示「已在该组合」的聚合 bug
> （进位依据见 `docs/VERSIONING.md` §1）。

### 修复 聚合组「全选 → 确认添加」什么也没加（2026-11-13）

- 现象：聚合成员并集的策略详情页里点「全选」，屏上全勾、底部「已选 N 只」正常，再点「确认添加」——
  「我的分组」里**每个分组都显示「已在该组合」**，点进去一只都没有。
- 根因：宿主按「列表第 N 行 == 它自己 `m_stkList` 的第 N 只」组提交包。聚合只写适配器数据
  （`adapter.data` = 并集），宿主那份 `m_stkList` 在聚合态是空的（写它会把宿主的
  `AIStkEmptyAdapter.convert` 搞崩，见 `StrategyMergeFeature.kt:3970` 的注释），于是提交包里
  `codes` 是 `null` / 空 / 残值。分组页拿**空集**去和每个分组比对 —— 空集是任何集合的子集，
  于是每个分组都被判成「都已在组里」，实际一只也没写进去。
- 为什么全选功能自己的校正没兜住：`captureSelection` 的闸门是「没有过滤代理就直接放弃」
  （只为筛选态设计），聚合页没有过滤代理 → 捕获恒空 → `fixGroupIntentCodes` 首行 return →
  提交包原样进分组页。
- 修法（不碰宿主 `m_stkList`，只纠提交包）：
  - `captureSelection` 放开闸门：无筛 / 聚合态也逐行读屏幕勾选；无筛时两套坐标本来就一致，
    捕获结果与宿主原包逐字相同，普通路径零影响；
  - `fixGroupIntentCodes` 判据放宽：`codes` 为 `null` / 长度不等 / 内容不同都按屏幕勾选覆盖，
    逐项**归一化**比较（`600000.1` 与 `600000` 视为同一只），一致时不动宿主原始格式；
  - `markets` 改为无条件跟着 `codes` 一起写（缺一个宿主按位置配对就错位），
    `codes` 已逐项一致但 `markets` 存在且长度不符时也照样重写；
  - `prices` 读不到而宿主那份长度对不上时直接 `removeExtra`，不让宿主拿旧数组按下标取；
  - 新增 `resolveConfirmList()`：聚合态宿主的「确认添加」若自带触摸监听（不抢是旧契约），
    捕获从未跑过、`confirmList` 为空 —— 改从最近 resume 的策略详情页按同一控件 id 找回
    `lvStks` 现场再捕一次；只在**本页还挂在窗口上**时生效，从自选 / 个股页打开的同名分组页不会被误改；
  - 捕获只认当次：`captureSelection` 先作废旧捕获（读不全都整组作废）并记下时刻，超过 8 s 的捕获
    不认、消费后立刻清空（用过即焚）—— 免得「点了一下又取消」或隔一会儿从自选页打开同名分组页时，
    被上一个页面的票张冠李戴。
- 判据抽成纯函数 `StgSelectAllPlan.needsGroupFix(hostCodes, selected)`，补 6 例单测。
- 验证：`gradlew :app:testReleaseUnitTest :app:assembleRelease` BUILD SUCCESSFUL；`StgSelectAllPlanTest`
  38 例 0 失败；`tools/ci/check_links.py` 0 断链、`tools/hygiene.py` exit 0。
- **真机已验证（2026-11-13，MuMu 6.8.8.0 / Android 12 / 金太阳 8.7.1(274) / 模块 3.8.2(61)）**：
  聚合组全选 527 只后，提交包由「宿主 0 只」被校正为「屏幕 527 只」，分组页不再出现「已在该组合」；
  5 只小样本点分组后正常入组（宿主发出 `add-securities/2.0`，自选页可见这 5 只）。
  同一页一次提交 527 只时宿主仍拒收（APK 内提示串「分组中股票数量超过限制,添加失败」），
  属宿主服务端容量限制，与提交包无关。逐条记录见 `docs/FEATURE-SELECT-ALL.md` §4（历史回归台账）。
- 文档：`docs/FEATURE-SELECT-ALL.md` 新增 §2.3.4（原理与修法）与 §4.9（真机验收三步），
  验收标准追加第 19 条。

### 构建 debug 包默认按性能构建（2026-11-13）

- 现象：同一份代码，debug 包装真机滚列表 / 全选明显掉帧，release 顺。
- 根因是构建开关不是代码：`android:debuggable=true` 让 ART 安装时只 verify、不做 AOT，并抬高
  JIT 阈值、压低优化等级；debug 又不开 R8，dex 26 553 个类，滚动中首次触达的类要现场校验 / 解析。
- 修法：`app/build.gradle.kts` 的 `debug { }` 改为 `isDebuggable=false` + 与 release 同一套
  R8 / keep 规则。要断点 / 可读混淆栈 / `run-as` 时加 `-Pgs.debuggable=true -Pgs.minifyDebug=false`。
- 连带：`BuildConfig.DEBUG` 随之变 `false`（AGP 让它跟 `isDebuggable` 走），新增
  `BuildConfig.DEV_BUILD` 作为「是不是 debug 变体」的判据，WebView 远程调试（`HostNetProbeFeature`）改判它。
- 实测：`app-debug.apk` 11 882 278 B → 1 716 828 B（−85.6%），dex 类数 26 553 → 3 468；
  debug / release 两个包 `verify_apk.py --reject-debug-cert` 全项通过。
- 文档：`docs/BUILD.md` 新增 §2.2；`docs/RELEASE.md` §0.1 订正「debug 包必须卸载重装」的旧说法
  （本机 `keystore.properties` 存在时 debug 也签 `gszx.keystore`，可直接覆盖安装）。

## [3.8.2] — 2026-11-12

> 本版为补丁版本（3.8.1 → 3.8.2）：**没有新增功能**，承接 3.8.1 发版后补做的一轮聚合审查 ——
> 两处会静默全废 / 直接崩溃的回归、聚合组里点股票没反应、遗留临时策略赖在「我的策略」里
> （进位依据见 `docs/VERSIONING.md` §1）。

### 修复 审查期间引入的两处崩溃级回归（2026-11-12）

- **20 个功能全部装不上**：反射缓存一度改用 `java.lang.ClassValue`，Android 的 libcore 里没有这个类，
  宿主进程启动即 `ClassNotFoundException: Didn't find class "java.lang.ClassValue"`，
  LSPosed 日志「功能安装完成：0/20，共 0 个钩子」，界面上所有增强静默失效（列表页连「聚合组」入口卡都不出来，
  只剩一条取数残留的临时策略）。改回「Class → 名字键 → 成员」的 `ConcurrentHashMap` 负缓存
  （`util/Reflect.kt`），复验「功能安装完成：20/20，共 64 个钩子」。
- **退出策略详情页闪崩**：把并集适配器塞回 `HeaderViewListAdapter` 内层时只改了 `mAdapter` 字段，
  `ListView` 的 `AdapterDataSetObserver` 还挂在旧内层上 —— 页面销毁时
  `AbsListView.onDetachedFromWindow` → `HeaderViewListAdapter.unregisterDataSetObserver` 顺着新内层转发，
  抛 `IllegalStateException: ... was not registered` 直接把宿主进程带走（真机 22:56:11 复现，
  栈顶 `android.database.Observable.unregisterObserver`）。新增 `swapHeaderInner`：换之前先向旧内层注销、
  换完再向新内层登记（观察者实例取自 `AbsListView.mDataSetObserver`）。
  复验：同一路径（日志「宿主把列表换成了空占位适配器，已把并集适配器装回去」）连续三轮进出详情页点股票，
  无崩溃、无 `IndexOutOfBounds`。

### 修复 聚合组里点股票没反应（2026-11-12）

- 根因 —— 宿主 `AIStkStgDetailAct.onItemClick`（`AIStkStgDetailAct.java:196`）范围校验用
  `adapter.getCount()`、取值却用**它自己那份** `m_stkList`；聚合期间那份被清成 0 只，于是
  `Index: 0, Size: 0` 越界。异常被筛选功能的行点击包装器 `runCatching` 吞掉，表现就是
  「点了页面一动不动」。铁证（旧进程 logcat）：`行点击 position=1 header=1 subset=0 mapped=1` →
  `转发行点击失败 java.lang.IndexOutOfBoundsException: Index: 0, Size: 0 at
  AIStkStgDetailAct.onItemClick(AIStkStgDetailAct.java:196)`。
- 新增 `feature/stgmerge/MergeClickFill.kt` —— 点下去那一刻把 Activity 与其 Model 上「元素类型与
  并集同类」的 List 字段临时换成并集副本，宿主读完立刻 `set` 回原引用；全程不 `notify`、不
  `requestLayout`，因此不会触发宿主重排、也不影响别处数据。空表按泛型实参认类型
  （`holdsSameType`），`checkCodes` / `checkPrices` / `m_bcList` 这类不再误灌。
- 新增 hook —— `StrategyMergeFeature.hookDetailItemClick` 给 `AIStkStgDetailAct.onItemClick` 装
  intercept，`chain.proceed()` 抛异常时只记「宿主行点击仍然失败（取值列表没补对？）」并吞掉，
  不把异常丢给宿主。启动日志相应改为「已挂 onResume×1、setAdapter×2、showStg×1、notify×1、onItemClick×1」。
- 真机验收（MuMu，宿主 8.7.1 / 630 只并集）—— 日志「行点击前临时补上宿主取值列表：
  AIStkStgDetailModel.m_stkList(0→630)」；点第 1 行进「菲沃泰 688371」、点第 5 行进
  「蓝色光标 300058」、滚动后再点进「同星科技 301252」，三次都落在点击的那一行上。
- 顺带堵掉同源隐患：写并集不再换 `adapter.data` 对象。`AbsListView` 在 `ACTION_UP` 分支里
  按「数据这一帧换没换过」决定丢不丢点击（`docs/FEATURE-STG-FILTER.md`:791），而看门狗每
  700ms 重套一次、原来每次都交新 `ArrayList`。新增 `StrategyMergeTargets.writeListInPlace`
  （`clear + addAll` 到同一个实例），五处写并集全部改调它；`captureOrigin` 的 `originalData`
  同步改成存副本，否则原地写会让回滚把并集还回去。
- 补验：滑到 4%~5% 段点 `mapped=64` → 国科军工 688543、`mapped=67` → 大普微-UW 301666 均正确；
  同一行连点 6 次（跨多个 700ms 看门狗窗口）6/6 全部进 `StockFragAct`，无一次被吞。

### 修复 遗留临时策略不再赖在「我的策略」里（2026-11-12）

- `StrategyComboClient.purgeLeftovers()` 原来只在「建临时策略撞上 code 4100（策略数不能超过 10 个）」
  时才跑，进程被杀 / 用户直接退出留下的 `GSZtmpXXXXXX` 会一直挂在「我的策略」列表里，
  名字还是一串英文，用户只能自己去删。新增 `purgeLeftoversOnce()`（`@Volatile` 标记，每进程最多扫一次），
  在 `TempSlot.ensure` 第一次建临时策略前调用：清失败只记日志，不影响这一轮取数。
- 连带修掉「删了当没删」：`delete()` 原来用 `runCatching` 吞掉服务端的业务拒绝，返回值也不看，
  `purgeLeftovers` 于是把「没删掉」也记成「清掉了」。业务码在 `result[0].code` 而不是顶层，
  现在统一交给 `ensureOk` 判定、失败打「组合取数：删临时策略没删掉…」并保留 id 下次再清。
- 真机验收：进聚合组前「我的策略」里有 `GSZtmp530601`，删完再进列表已无该卡；一轮聚合结束后
  列表也没有新的 `GSZtmp*` 残留，日志无「没删掉」。

### 修复 聚合组吃掉本页策略、入口卡外显、标签、表头（2026-11-12）

- 修复 并集混入本页策略 —— `MergeRun.start()` 调 `absorbSeed(seed)` 时没有校验本页
  `pageStId` 是否属于该组，点入口卡（stId 继承自被借用的策略卡）就把那条策略的 100 只
  并进并集；targets 排除 `pageStId` 只影响取数、不阻止种子吸收。改为先判
  `seedIsMember`，不是成员就打「本页不是组成员（stId=… name=…），不吃本页列表，直接按成员取」。
  铁证：旧进程 18:02「起点 stId=1638385366824128512：本页 100 只（去重后 100，新增 100）」，
  新进程同 stId 全为「不是组成员」、无「起点 stId」行。
- 修复 入口卡外显等于被借用的策略 —— `cloneCard` 浅拷全部字段、只改 `name`，涨跌幅 / 龙头股 /
  标签全是来源卡的。现在只写 id / name / tags，行情位留空（宿主渲染成 `--`）。
- 修复 标签挂感叹号 —— `mergeTagsJson` 合成的元素只写 `labelName`、缺 `labelId`，宿主按无效标签
  渲染。现在 `StrategyLabelTable.entryForDisplay` 反查档位补 `labelId`，跨档合成文本走 `spanEntry`
  按区间相交选档。
- 修复 页面上没有自建策略时聚合组不显示 —— 入口卡只能挂在现成策略卡上。新增
  `decorateEmptyList`：宿主把列表收成「未发现内容」时自建一张入口卡（`ENTRY_FAKE_ID_BASE = "90"`），
  并把 `rv` 恢复可见、`mTvNoData` 收起（两者同属 `mSrcollView` 子节点，藏滚动区会连列表一起藏）。
- 修复 定格后「名称 / 最新价 / 涨跌幅」消失 —— 宿主换 `AIStkEmptyAdapter` 时把 ListView header 里的
  `ll_top` 收成 GONE，并集装回后不自愈；新增 `restoreColTitle`（列表 0 只时不动），
  `colTitleId` 用 `-1` 未查 / `-2`（`COL_TITLE_ABSENT`）这页没有 / 正数为真实 id 三态。
- 修复 详情页「日涨跌幅」变 `--` —— 宿主算不出组合涨跌幅；新增 `mergedZdfText`（并集等权平均，
  `%+.2f%%`）+ `writeMergedZdf`，红绿从涨 / 跌家数的 `textColors` 抄。
- 调整 并集排序 —— `sortByPct` 按 `StrategyMergeTargets.pctOf` 降序（稳定排序），修「看着像各段拼接」。
- 调整 标签区间合并 —— `mergeTagNames` 重写为「前缀 + 量纲」分组、相接才并；解析器支持
  区间 / 单侧开区间 / 比较词 / 离散词四类写法，分隔符 `- — － ~ ～ 至`，金额跨量级同轴
  （`TAG_UNIT_SCALE`），比较词只在没被别的档位接上时保留（`cmpSpans`）。
- 修复 标签巡检每 800 毫秒重写 —— `writeCardTags` 拿 `want` 与卡上实际标签比，档位表查不到的
  条目永远不等；改为按「实际写进 JSON 的名单」判等。
- 修复 全跳过时把卡片标签写成空数组 —— `mergeTagsJson` 改为返回 `null`，调用方保持原样；
  只有两处自造入口卡（`clearWhenEmpty = true`）才写 `[]`。
- 修复 退出页面后延迟补写还在跑 —— `HEADER_RETRY_DELAYS` 三个 `postDelayed` 记进
  `PageState.headerRetries`，`clearState` 里 `removeCallbacks`，回调首行判 `applied` 与 `run`。
- 修复 找不到「日涨跌幅」节点时每跳扫树 —— `PageState.zdfNodeAbsent` 负缓存。
- 测试 —— 326 条（新增跨档合成、区间相接、单位不同不并、比较词保留、空数组入口卡等），
  常态断言「真实档位表每个维度的合成结果都能反查到档位」（parents=83 / shrunk=45 / cannotResolve=0）。
- 文档 —— `docs/FEATURE-STRATEGY-MERGE.md` 新增 §8.4（聚合标签合成）/ §8.9（数据准确度）。

## [3.8.0] — 2026-11-12

> 本版为次版本（3.7.0 → 3.8.0）：**有功能更新** —— 新增「我的策略聚合」，把几条自建策略
> 合成一张入口卡，点进去看并集；同时把筛选计数、涨跌家数、全选耗时一并修好
> （进位依据见 `docs/VERSIONING.md` §1）。

### 新增 我的策略聚合：几条策略合成一张入口卡（2026-11-11 ~ 11-12）

- 新增 聚合组 —— `core/StrategyMergeStore.kt` 落盘（`ModulePreferences` 键 `stg_merge_groups`，
  `FORMAT_VERSION = 1`，上限 `MAX_GROUPS = 20` / `MAX_MEMBERS = 16`），成员 `MergeMember(stId, name)`
  以「名称或 stId 至少一个非空」为有效判据 —— 早期版本 encode / decode 都会丢掉 stId 为空的成员，
  界面允许留空却写不进去，这是「点了确定没反应」的根因。
- 新增 入口卡 —— 列表装配把组套到页面上真实存在的策略卡上（`entryLabelOf` → `聚合 · 组名`），
  克隆一份 `tags` / `labelName` 写内存，不动宿主数据；停用或删除组，卡名立即回原名。
- 新增 并集详情 —— 成员逐条 create → query → delete 取数后按股票代码去重；
  `StrategyStgIndex` 让成员只填名称也能在目标进程里反查 stId。
- 新增 聚合缓存 —— `StrategyMergeCache` 记上一轮的成员 stId 与并集，再次进同一组先套缓存
  （日志「先用上次的 N 只（缓存 Xms 前）」），后台再校验一轮。
- 新增 收起成员卡 —— 成员策略卡在列表里不删、不隐藏，只是聚合组有自己的入口卡；
  一个组至少要两个成员才出现入口（`MergeMinMembers`）。
- 新增 纯条件组的入口卡 —— 组里全是档位 / 标签成员时宿主页上没有对应卡，借一张原生策略卡挂入口，
  停用或删除即还原原名（判据见 §21.3）。
- 新增 组状态落盘 —— 名称 → 策略编号的对照原来只活内存，切页或冷启就丢（页面切回只剩 47 只），
  现在落宿主私有目录的缓存。
- 修复 下拉刷新后聚合消失、同名卡越生越多 —— 巡检每轮再改一张卡、宿主又生成新卡（出现过三张
  「聚合 · 创新高20日」）；改为按名字幂等识别 + `stale` 卡认领，刷新后自动补回且只留一张。
- 修复 宿主刷新把并集换回单策略 —— 宿主自己重算列表会冲掉并集，模块检测到后自动再套回（§26）。
- 修复 入口卡绑错策略 —— 原来按页面顺序取第一张成员卡，点进去是别人的股票；现在按组内成员顺序挑，
  已被别组认领的卡不再复用（`claimed`）。
- 调整 条数口径 —— `StrategyComboCatalog.expandedCount` 统一算「展开后条数」：档位成员按组合数
  累加、其余按名称去重；列表卡、设置页摘要、详情页三处同一口径（§20）。
- 文档 —— `docs/FEATURE-STRATEGY-MERGE.md` §3–§8 记录选型、宿主事实、实现与真机验收。

### 新增 成员三种来源：策略名称 / 档位组合 / 宿主标签（2026-11-12）

- 新增 档位组合成员 —— `StrategyComboCatalog` 内置 7 档流通市值 × 8 档量比的 labelId，
  成员写 `combo:<bucket>|<市值>|<量比>`，取数时现场建临时策略查完即删；四个口径
  `mid-15-4` / `mid-4p` / `big-15-4` / `big-4p` 对应 12 / 3 / 4 / 1 条组合。
- 新增 标签成员 —— `StrategyLabelTable` 收宿主 `queryLabelList` 的 1119 条标签（5 个一级分组：
  技术指标 99 / 行情面 136 / 基本面 294 / 技术形态 56 / 股票范围 534），成员写 `label:<labelId>`；
  一级点分组、二级点档位，已加的档位标 ✓（`groups` / `tree` / `bandOf`）。
- 修复 标签表解析 —— 表体是制表符分隔，读取端一度写成 `split('\u0001')`，菜单渲染出 0 行；
  生成脚本另漏了末块 11 行（1108 → 1119）。两处都有单测锁住（`StrategyLabelTableTest` 7 条）。
- 新增 条件成员 —— 四步向导被换成一次平铺 + 勾选多选（`addCondition` 走 `ChoiceDialogSpec`），
  免去「一级菜单 → 二级菜单 → 三级菜单」的连环点。
- 新增 从金太阳导入 —— 宿主主动广播策略清单，模块只认「页面上真实存在的策略」；
  入口卡不会混进导入清单。

### 修复 并集残缺、家数跳变与两功能抢适配器（2026-11-12）

- 修复 并集被筛选代理压成几行 —— `ListView` 上挂的是模块自己的 `StgStockFilterFeature$FilteredAdapter`
  （`indices: IntArray` 决定可见行），并集写进 `base.data` 后代理仍按旧下标渲染，于是取数期间
  「顶住上一轮并集」看不见。`holdUnionWhileRunning` 写完数据再补一次 `notifyAdapter`，让代理
  按新全量重算（§26）。
- 修复 涨跌家数越进越多 —— `applySnapshot` 曾把响应的 upNum / downNum 写回聚合值，下一轮再累加，
  真机每进出一次详情页 +134/+29（174 → 576）。现在取数期间只写名称 / 计数栏 / 数字，家数由 `addStat()`
  校验（`u/d >= 0 && u + d <= size`）后累加；缓存命中但家数不同时沿上次的值，不重写列表（§18）。
- 修复 主线程死锁 —— 聚合与智能筛选互相「还原」对方的适配器包装，两次 `notifyDataSetChanged`
  互等（真机 ANR）。改为单槽轮转 + `ownAdapterWrite` 线程标记，写数据与还原不再交叉（§25、§24）。
- 修复 临时策略名额漏放 —— 取消一轮会漏掉一条临时策略，把宿主「最多 10 条策略」占死，
  之后建不出新策略；`cleanupTemps` 收尾兜底。
- 修复 收尾时主线程上千次异常 —— 收尾统计要对每行每个候选字段各试一次（700 只 × 11 个名字约 7700 次），
  界面明显一顿；`pctOf` 加反射缓存（按 class + field 名），主线程不再反复走 `getDeclaredField`。
- 修复 进页面「先缩后长」—— 并集用弱引用持有，被回收后退回逐格长大（1 → 12 → 624 只）；
  整轮改强引用，配缓存后第一眼就是完整并集。
- 修复 收尾瞬间头部 0/0 —— 家数先清空再写回的空帧，改为先抄家数再写回。
- 修复 等待与重试口径 —— 单成员 2s → 3s、整轮 8s → 16s、失败一轮重试一次；残缺结果不再覆盖
  上一次的完整结果。
- 优化 诊断常驻化 —— 主线程看门狗常驻（超阈值打印主线程栈，重活期间不再提前停表）；巡检与取数
  日志节流；删掉每轮跑的适配器接线探针与二次延时探针。
- 修复 档位成员算出「1 条组合」—— 空维度按 0 条算，不再拿空条件去建策略。
- 修复 入口卡克隆失败静默 —— `write(...)` 返回 false 时补日志，不再只留一句「已渲染」。

### 调整 筛选与计数：两个功能不再抢同一个 TextView（2026-11-12）

- 调整 计数栏 —— 筛选态写「策略个股 36/212」，未筛选写「策略个股212只」，格式与
  智能筛选的 `^策略个股 \d+/\d+$` 逐字对齐；`shownStockRows()` 剥掉 `HeaderViewListAdapter` 的头尾行，
  并按字段声明类型 `android.widget.ListAdapter` 认筛选代理（§19）。
- 新增 按策略保存筛选 —— 筛选条件按策略（含聚合组）分别持久化，切组不串台。
- 调整 涨跌幅裁决 —— 同一行前后涨跌幅变化时按最近一次变化判涨跌；勾了方向又勾自选时，
  读不到涨幅的自选股不再被算进涨/跌家数。
- 新增 「筛选条件保存设置」二级页 —— `StgFilterSettingsScreen`，只有「按策略保存筛选条件」一个开关
  （`ConfigKeys.STG_FILTER_PER_STRATEGY`，副标题「每个策略与聚合组各记一份」/「所有策略共用一份」，出厂关）；
  聚合页上的筛选记在「组」头上，成员策略自己那份不受影响，行情页漏斗恒为全局。
- 修复 筛选后计数被改回全量 —— 聚合的看门狗（每 700ms）原来按并集只数重写计数栏，
  把筛选结果盖掉；现在走同一个 `writeMergedResNum` 出口。
- 优化 筛选重算省电 —— `onPause` 即停表，退到后台不再每 500ms 唤醒主线程扫列表。

### 优化 全选 / 反选：1763ms → 429 / 346ms（2026-11-12）

- 优化 批量点击 —— 瓶颈不在点击本身，而在 `clickRow` 里每行调一次 `syncHostModel`（O(N) 全表校正
  + `captureSelection`），285 行就是 285 × O(285)。改为批量期间只落一次模型校正，
  真机 285 行 1763ms → 429ms（全选）/ 346ms（反选），`gfxinfo` 99th 从 1750ms 降到 60ms 内。
- 新增 分段诊断 —— `StgSelectAllFeature` 常驻打「造 View / 宿主点击 / 校正模型」三段耗时，
  后续再慢能直接看是哪一段。

### 调整 我的策略列表与入口卡（2026-11-12）

- 调整 入口卡名称去掉条数 —— 「聚合 · 组名」不再带「（N 条）」，条数在组内摘要看。
- 修复 组名以「聚合」开头时点卡不聚合 —— 裸组名（不带「聚合 · 」前缀）也纳入识别。
- 修复 成员数变化后卡名卡在旧数字 —— 新增 stale 卡识别：旧名的组名前缀命中即认领并改名。
- 调整 收起成员卡 —— 成员卡保持原名原标签，聚合成败不看成员卡是否被改。

### 调整 界面命名与空态（2026-11-12）

- 调整 功能名 —— 「我的策略整合」统一改叫「我的策略聚合」。
- 新增 入口副标题 —— 「聚合组设置」后面显示「N 个聚合组」，0 个组时不显示。
- 调整 三级页文案 —— 「修改组名」→「重命名聚合组」（附「只在本机显示，不影响宿主里的策略」），
  「启用这一组」→「参与聚合」，开关副标题「详情页显示本组全部股票 / 详情页只显示单个策略」。
- 修复 深色模式弹层输入框黑字 —— 输入框文字与背景同为深色、看着像空白；现在跟随主题前景色，
  全模块 5 处输入框一并修好。
- 移除 空列表引导句 —— 「还没有聚合组，先新建一个」「还没有成员，先添加一个」两句删掉，
  空表直接显示「＋ 新建聚合组」/「＋ 添加成员」。

### 修复 收尾自审：主线程反射异常与几处静默失败（2026-11-12）

- 修复 看门狗竞态 —— 卡顿诊断线程换代次（`watchdogGen`），重启后不会两条一起跑。
- 修复 正式包调试口子 —— WebView 远程调试只在 debug 变体打开（`BuildConfig.DEBUG`）。
- 修复 成员重复添加与超上限静默丢弃 —— 编辑页补「已经在本组」/「已到上限 16」提示。
- 调整 宿主网络探针 —— 回填宿主会话（`HostSession.capture` 认 `openapi_sign=`），采集策略清单与详情页字段；
  宿主契约清单补到 352 条（含 `CLS_EMPTY_ADAPTER` 与 11 个 `STOCK_PCT_FIELDS`）。
- 新增 静态广播接收器 —— 宿主广播「我的策略」清单（exported，按载荷签名串过滤，不读宿主配置），
  协议带版本号 v1。
- 调整 单测 —— 补「自选 + 方向 + 读不到涨幅要剔除」、空维度组合数、筛选键名三组用例。
- 升级说明 —— 无破坏性变更：包名 / 签名 / 权限 / 最低版本均未动，覆盖安装即可；配置只新增
  `stg_merge`（出厂 false）、`stg_merge_groups`（出厂 `{"v":1,"groups":[]}`）、`stg_filter_per_strategy`
  （出厂 false，关着时筛选键名与上一版一致）。
- 验证 —— `:app:testReleaseUnitTest` / `:app:assembleRelease` / `verify_apk --reject-debug-cert` /
  check_links / check_contract / check_dead_symbols / check_invariants / check_switches /
  check_disclaimer_sync / check_release_notes / check-secrets / hygiene 全过。

### 补记 3.6.0 / 3.7.0 发版后换包漏写的说明（2026-11-12）

- 实证 —— `58-3.7.0` 发布于 2026-11-10T13:19Z，但资产 `created_at` 是 14:46Z（事后重传）；
  `57-3.6.0` 发布于 11-05T03:17Z，资产却是 11-09T15:02Z（4 天后才补包）。两次换包带入的改动
  当时没写进说明。
- 补齐 —— `3.6.0.md` 补「截图并添加 文件名（名称 代码，去掉序号）」与「贴底弹窗贴左（水平居中）」；
  `3.7.0.md` 补「弹层让位时上下抖（等布局停稳、带 8px 死区）」。

## [3.7.0] — 2026-11-10

### 修复 贴底弹层被输入法顶飞（2026-11-10）

- 修复 页脚文字弹层被顶飞 —— 点「页脚文字」后输入法一弹开，卡片被顶到屏幕上半截、
  与键盘上沿之间空出一大段。根因是 `AppDialogHost` 直接拿 `WindowInsets.ime` 当让位量：
  宿主窗口是 `adjustResize`（窗口自己已经缩短一截），insets 仍报全量键盘高度，于是
  卡片既吃到窗口缩短、又再减一次键盘高 = 让两次位。模块自己的 `SettingsActivity` 是
  `enableEdgeToEdge()` 正好只让一次，所以这条一直藏在宿主页面里没暴露。
- 调整 让位量改由 `rememberKeyboardOverlapPx()` 量「键盘实际挡住窗口多少像素」
  （根视图高度 − 键盘顶在窗口坐标里的位置）：resize 时两者同步变矮自然抵消，只有真被
  盖住时才让位；`adjustPan` 与 edge-to-edge / 悬浮键盘同样正确。让位本身走 160ms
  `FastOutSlowInEasing` 动画，高度上限用目标值（动画期间不压扁卡片）。
- 规范 —— `docs/DESIGN-SYSTEM.md` 新增 5.3「键盘让位」，4.3 交互规定与 5.2 尺寸表同步改口径，
  WxPicLabe 副本逐字同步。
- 修复 让位在输入法动画期间上下来回弹 —— 全局布局回调在键盘滑入 / 滑出的**每一帧**都会触发，
  逐帧采纳量到的中间值会让让位目标连续变化，卡片跟着上下弹（表现为「有时好、有时抖」）。
  现在回调里只重置 90ms 计时器、等布局停下来再采纳终值一次，采纳时带 8px 死区，
  根视图高为 0（视图还没挂上窗口）时跳过，首帧仍同步量一次。
- 验证 —— `./gradlew :app:compileReleaseKotlin` 通过；真机（金太阳宿主）复看弹层与键盘。
### 调整 复制规则：页脚文字改成弹层输入（2026-11-10）

- 调整 页脚文字 —— 编辑页里那格常驻输入框撤掉，换成一个行入口：标题「页脚文字」+
  副标题（当前内容，为空时显示「还没有页脚文字」）+ 行尾箭头。点整行从屏幕底部弹出
  文本输入弹层，确定之后等收起动画播完再落配置（走 `DialogController.dismiss { }` 的
  afterDismiss，不同步写配置）；弹层一出来就聚焦并拉起键盘，输入框是真
  `TextField`，长按粘贴等系统行为都在。
- 新增 文本输入弹层 —— `TextInputDialogSpec` + `DialogController.showTextInput`，
  骨架照确认弹窗（标题 + 说明 + 输入框 + 取消 / 确定），贴底弹出，键盘弹出时卡片
  让到键盘之上（让位量按 5.3 的可见区重叠量算，见下方「修复 贴底弹层被输入法顶飞」）。
  校验不通过就地红字报错、弹层不关闭，改完能直接再点确定。
- 调整 页脚文字清空 —— 有内容时行尾多一颗 ✕，点了走贴底确认弹层，确认即清空
  （原来只有输入框，清空得手动删字）。
- 验证 —— `./gradlew :app:assembleRelease`、`python tools/ci/check_invariants.py`、
  `python tools/ci/check_links.py` 全绿。

### 新增 界面设计规范正本（2026-11-10）

- 新增 `docs/DESIGN-SYSTEM.md` —— 把 GSAuxiliary 15 页与 WxPicLabe 12 页的现有做法反向提炼成一套
  可执行规则：页面骨架与三种留白口径、九种行型的选型表与代码形态、可编辑字段三形态、五种弹层
  spec 与 200dp / 420dp 尺寸、行尾图标几何与箭头三档语义、副标题两类模板与长度、空态三件套、
  Toast 三档、危险动作着色三档、无障碍最小集、提交前 20 项自检表，另附两仓页面清单与专有形态。
- 调整 `docs/UI.md` 顶部加指针：跨仓共性条款以 `DESIGN-SYSTEM.md` 为准，本篇只留本仓文件职责与
  页面内容，避免同一规则两处各写一遍。
- 验证 —— `tools/ci/check_links.py`（67 篇 272 链接 0 断链）、`tools/ci/check_invariants.py`、
  `tools/hygiene.py` 全绿。

## [3.6.0] — 2026-11-05

> 本版为次版本（3.5.5 → 3.6.0）：**有功能更新** —— 「截图并添加」连续截图期间
> 屏幕常亮，并且允许切小窗 / 分屏 / 去别的 App 而不中止任务（进位依据见
> `docs/VERSIONING.md` §1）。

### 新增 截图并添加：连续截图期间屏幕常亮、可以去做别的事（2026-11-05）

- 新增 屏幕常亮 —— 任务开始给宿主窗口加 `FLAG_KEEP_SCREEN_ON`，完成 / 取消 /
  外部中止 / 失败四条收尾路径都撤掉；宿主 flags 里本来就有常亮时不动它。
  以前连续截几十只时屏幕会按系统超时熄灭，一灭窗口就不可见，任务只能断。
- 调整 中断规则 —— 删掉「详情页失去焦点即 `cancelExternal`」；`onActivityPaused`
  只在 `isFinishing`（页面真的在关）时中止，单纯退到后台只记一条 INFO。窗口仍可见
  （小窗 / 分屏，可能没有焦点）就照常逐页截，退到后台就挂起。
- 调整 挂起与续跑 —— 窗口不可见时每 200ms 探一次可见性；当前页不跳、不记失败、
  不计就绪超时，窗口回来立刻接着截。进度条在挂起态显示
  「已挂起 i/N · 名称（回来继续）」并转琥珀色。
- 修复 挂起期间的超时误判 —— 新增纯逻辑 `SnapPauseWindow`：就绪超时按「窗口可截的
  活跃时间」累计，挂起时长不计入。否则用户在别处待 10 秒回来，这一页会被判成
  「数据未就绪」跳过（数据其实早好了）。单测 `SnapPauseWindowTest` 5 条。
- 修复 不保存旧帧 —— `canCapture()` 只认窗口可见 + 已挂载；就绪到拍照之间窗口走了
  （含 PixelCopy 返回失败且窗口已不可截）一律挂起重试，绝不把上一页的旧帧存进相册。
- 调整 用户手动滑页 —— 截图过程中把页面滑到别的股票，最多拉回本页 3 次（间隔 400ms），
  不再让这一页直接超时失败。
- 验证 —— `:app:testReleaseUnitTest`（210 条）/ `:app:assembleRelease` /
  `verify_apk --reject-debug-cert` / check_links / check_contract / check_dead_symbols /
  check_invariants / check_switches / check_disclaimer_sync / check_release_notes /
  check-secrets / hygiene 全过。
- 文档 —— `docs/FEATURE-SNAP-ADD.md`：§0 结论表两行、§2 流程、新增 §2.3、§3 代码表、
  §5 验收 11/12、§6 排障两行。

### 修复 贴底弹窗水平不居中（2026-11-06）

- 修复 贴底弹窗贴左 —— `AppDialogHost` 的 `sheet` 分支原来写
  `x = if (cardW < cap) (width - cardW) / 2 else side`：卡片宽度顶到上限
  （`cardW == cap`）时走 `else` 落到左边距，确认 / 同意 / 图片预览这类贴底弹窗
  看起来「不居中」。改为水平一律 `(width - cardW) / 2`。
- 调整 截图并添加：文件名改为「名称 代码」，去掉序号前缀。

### 修复 关掉桌面图标后每次更新又自动出现（2026-11-09）

- 修复 设置里关掉「桌面图标」，覆盖安装 / 更新 APK 后图标又回到桌面：alias 在 manifest 改为 `android:enabled="false"`（全新安装默认隐藏），打开图标改走 `COMPONENT_ENABLED_STATE_ENABLED`；隐藏状态写进**独立**本地镜像 `launcher_icon_state`（缺省 false，不写 `ConfigKeys.GROUP`），由静态 `PackageReplacedReceiver`（`ACTION_MY_PACKAGE_REPLACED`，`exported=false`）+ `GszxApp.onCreate` 两路按镜像重放；设置页开关状态源改读同一份镜像。完整历史与踩坑见 `docs/UI-HISTORY.md` §12.5、界面摘要见 `docs/UI.md` §5.1。

---

## [3.5.5] — 2026-11-04

> 本版为补丁版本（3.5.4 → 3.5.5）：**无功能更新**，只修策略详情页「全选」的两个
> 观感 / 状态 bug（进位依据见 `docs/VERSIONING.md` §1）。

### 修复 策略详情页全选：一次性勾选 + 取消后对钩不消失（2026-11-04）

- 修复 手动取消后对钩不消失 —— 全选后点掉一行，底部「已选 N」确实 -1，但屏上那颗 √
  留着。根因是 8.7.0 起宿主 `checkCodes` 恒空、`paintVisibleRows()` 读到空模型直接
  `return`，而 AOSP `AbsListView.performItemClick` 只刷**行根** `Checkable`、
  不碰嵌套的 `#ct_item`，全选时写下的 `isChecked=true` 就没人再改写。
  现在模型不可用 / 不可信时按框架 checked states 把行根、`#ct_item`、`activated`
  三处一起刷，计数每变一次也补刷一次。
- 优化 全选改一次性 —— 首轮在同一帧内把待点行全部点完（主线程循环期间不布局 / 不重绑，
  行视图始终有效），屏幕只在最后一帧统一画勾，不再有「一行行往下勾」的动画；
  补点轮仍保留 40ms 逐行兜底。`StgSelectAllFeature.BATCH_CLICK = false` 可一键回退。
- 修复 取消后再点全选方向判错 —— 手动取消一只后宿主模型可能还没删（模型 N 项、
  计数 N-1），旧逻辑会判成「已全选」而变成全部取消。新增
  `StgSelectAllPlan.modelTrusted`：模型条数必须等于底部「已选 N」才信模型，
  对不上就按 checked states 判方向 / 画勾 / 刷文案。
- 验证 —— `:app:testReleaseUnitTest`（含新增 4 条模型可信判据单测）/
  `:app:assembleRelease` / `verify_apk --reject-debug-cert` /
  `check_invariants` / `check_dead_symbols` / `check_links` / `check_contract` /
  `check_switches` / `check_disclaimer_sync` 全过。真机（魅族 20 / Android 16 /
  宿主 8.7.0 / 模块 3.5.5，策略「量100」34 只）：录屏逐帧核对，点「全选」后
  **同一帧**（相邻两帧间隔 8ms）6 个可见行同时上勾、计数 0 → 34；手动点掉一行，
  **下一帧**对钩即消失、计数 → 33、按钮仍「全选」；再点「全选」只补回那一只、
  计数 → 34、按钮变「反选」；筛选态（`策略个股 6/34`）重复上述三条结果一致，
  确认添加的分组内容与屏幕逐只一致。详见 `docs/FEATURE-SELECT-ALL.md` §4（历史回归台账）。
- 文档 —— `docs/FEATURE-SELECT-ALL.md` §4 表 + §2.3.2 补真机验证记录。

### 工具链 门禁脚本 GBK 控制台自毁修复（2026-11-04）

- `tools/check-secrets.py` 与 `tools/ci/` 下六个检查脚本（check_contract / check_dead_symbols /
  check_invariants / check_release_notes / check_switches / mutants）的结论行
  `✓` / `✗` / `⚠` / `✅` / `❌` / `↔` 改 ASCII（`[OK]` / `[FAIL]` / `[!]` / `<->`）：Windows 中文
  控制台（cp936）下这些字符不在 GBK 码表，`print` 抛 `UnicodeEncodeError`，脚本即便检查全过也以
  **退出码 1** 结束；`python -I` 会忽略 `PYTHONIOENCODING` / `PYTHONUTF8`，只能改脚本本身。
- 入口补兜底 `if hasattr(sys.stdout, "reconfigure"): sys.stdout.reconfigure(errors="replace")`。
- 验证：`python -I` 逐个跑上述脚本 → 退出码 0、无 traceback；`mutants.py` 仍按设计在
  「工作树有未提交改动」时退出 1，与本修复无关。
- 缺陷机理记入 [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md) §11。

---

## [3.5.4] — 2026-11-02

> 本版为补丁版本（3.5.3 → 3.5.4）：**无功能更新**，只做批量截图速度与排障
> （进位依据见 `docs/VERSIONING.md` §1）。

### 优化 截图并添加：存盘与翻页并行（2026-11-02）

- 优化 批量截图 —— 原来 `next()` 只在 worker 存完盘后才被调用，PNG 编码 + MediaStore
  三次 IPC 完全串在关键路径上；现在 PixelCopy 拿到像素就把位图交给 worker，主线程立刻
  切下一页。在途上限 `MAX_INFLIGHT_SAVES = 2`（位图不能无限排队），满了暂停翻页、
  存完一张由 `afterSaveStep()` 接上；收尾改为「所有页翻完 + 在途清零」，不会丢最后几张。
- 优化 位图分配 —— 1080×2400 位图改为 2 张池化轮转（复用前 `eraseColor` 清底），
  去掉每页一次约 10.4MB 分配带来的 GC 抖动。
- 优化 就绪轮询 —— `READY_POLL_MS` 120ms → 48ms；门禁判据（标题含代码 + K 线
  `m_kxChartItems` 非空）与截图时机不变。
- 修复 排障日志 —— 每页记录 `切页 / 就绪 / 拷贝 / 存盘` 四段耗时：DEBUG 明细含
  native/Java 堆，收尾 INFO 打总耗时、页均与前 5 / 后 5 页均值，以后再报「越截越慢」
  能直接看拐在哪一段。
- 验证 —— `:app:compileReleaseKotlin` / `:app:testReleaseUnitTest`（201 条）/
  `:app:assembleRelease` 全过；`check_invariants` / `check_switches` / `check_contract` /
  `check_dead_symbols` / `hygiene all` / `check_links` / `verify_apk --reject-debug-cert`
  全过。真机（魅族 20 / Android 16 / 宿主 8.7.0，同一策略）：
  **99 只**串行版点击→最后一张落盘/回策略页约 **91~93s（0.93s/只）**，
  并行版点击→自动弹「选择分组」**54.87s（0.55s/只）**，99 张顺序与内容一致；
  **19 只**同口径 17.59s → 12.42s。两次 99 只的逐页节奏都是平的
  （串行 0.89~1.00、并行 0.44~0.56 s/页），**本次未复现「30 只以后越来越慢」**；
  能确认的是串行版每页成本恒定偏高。抽查第 1/20/99 张：无进度条、K 线与底栏完整。
- 文档 —— `docs/FEATURE-SNAP-ADD.md` §0/§2.2/§4/§5、`docs/ARCHITECTURE.md` 挂载表同步。

---

## [3.5.3] — 2026-11-01

> 本版为补丁版本（3.5.2 → 3.5.3）：**无功能更新**，只修 bug 与底层问题
> （进位依据见 `docs/VERSIONING.md` §1）。

### 加固 全选首轮点击链异常时解锁「确认添加」（2026-11-01）

- 加固 —— 策略详情 → 全选；首轮 `clickNext` 是同步调用，发生在「开跑前置位
  running、finally 只兜 `!started`」的窗口里 —— 一旦抛出，`running` 卡在 true、
  「确认添加」闸门不解（3.5.2 的 `8737c33` 引入的运行期锁一直挂着），按钮从此
  置灰直到换页 / 关开关。现在与 `postDelayed` 里两处异步调用同一待遇：
  `runCatching` 包住首轮点击，失败就地 `endRun()`（停轮、解锁、清列表引用），
  下一击即可重来。纯加固，不动正常路径（3.5.2 之后第五轮增量审查发现）。
- 维护 —— 宿主契约补登记 `PRICE_FIELDS` 五个候选字段（3.5.2 的 `264ebdc` 引入时
  漏登记，`check_contract` 一直报 5 条「未登记」；宿主改版后这批字段名无从对账）。
- 验证 —— 编译（54 / 3.5.3）/ 单测（201 条）/ 八项静态检查全绿；真机
  （魅族 20 / Android 16 / 宿主 8.7.0）：策略详情（50e，列表 17/23）→ 全选 →
  「已选 17」、可见 9 行对钩全画 → 确认添加 → 新建分组，分组内容与屏幕列表
  **17 只逐只一致、顺序一致**（`264ebdc` 的提交包校正无回归）；护栏异常分支
  难以人为触发，按纯加固口径以正常路径通过为准。证据 `.work/shots/r54-*.png`。

---

## [3.5.2] — 2026-10-28

> 本版为补丁版本（3.5.1 → 3.5.2）：**无功能更新**，只修 bug 与底层问题
> （进位依据见 `docs/VERSIONING.md` §1）。

### 修复筛选下「确认添加」提交的是另一批股票（2026-10-28）

- 修复 漏股票（真因）—— 策略详情 → 筛选 → 全选 / 手动勾选 → 确认添加；宿主组
  「选择分组」的提交包时，拿**适配器位置**去索引它自己的**全量列表**
  （`stockList[position - header]`）。筛选生效时列表上是模块的过滤代理，位置被压缩成
  子集下标 → 提交的是 `全量[子集下标]` 的另一只票。真机同一次操作实测：
  屏幕勾着 `605333,002683,603728,603583,000700,603160,601808,002129,300432…`，
  实际提交 `300006,301529,301550,300718,301275,603868,603626,002472,603337…`，
  **两串零重合** —— 用户看到的票一只都没进分组，重复确认只会得到「已在该组合」
  （宿主去重的是那批错票）。
  现在三处一起改：（1）计数为 0 但模型非空时清掉残值、按「一只没选」处理
  （旧守卫会整轮放弃，表现为「全选摁不动」）；（2）`syncHostModel` 在点击后 /
  计数变化（下一帧）/ 补点轮 / 按下确认添加 四个点逐项校正宿主模型 ——
  `全量[子集下标]` 的错票换成该行真实代码、未勾选行的错位项丢掉、无法解释的项
  原样保留（绝不乱删用户的选择）；（3）在 `ChooseGroupAct.onCreate` 消费之前就地改写
  提交包的 `codes` / `markets`（能读到行价格时连 `prices`），带「捕获选择的那张列表
  仍在窗口上」的存活校验，避免从自选 / 个股页打开同名分组页时误改。
  新增 `StgFilterBridge.sourceItemAt` 与 `StgSelectAllTargets.PRICE_FIELDS`。
- 修复 补点死循环 —— 拿错位模型逐轮核对，会一路点到补点上限（日志 `模型 0/N、表 N/N`
  反复出现）；与上一条同一处校正顺带解决。
- 修复 勾选显示不全 —— 屏上只画出一部分对钩、底部计数却已是全选，根因同上。
- 验证 —— 编译 / 单测（156 条）全过；真机（魅族 20 / Android 16 / 宿主 8.7.0）连做三批
  （8 / 11 / 7 只）：每批「全选 → 截图并添加 → 确认添加」都打出「提交代码已校正」，
  用户确认分组内容与屏幕一致。
- 排障手段（留档）—— 本机无 root 时读不到 LSPosed 日志：临时把 `GLog` 镜像到 logcat
  （tag `GSZXLive`），并 hook `Activity.onCreate` dump「选择分组」页的 Intent extras
  —— 提交的票只在 Intent 里，这是唯一能直接看到「加了哪几只」的口子。两处均为临时手段，已删除。

### 修复全选后只有一部分进自选（2026-10-28）

- 修复 竞态 —— 策略页「全选 → 确认添加」；全选是逐行异步合成点击（40ms/只），30 只就要
  一秒多，运行期间宿主「确认添加」完全可点。点早了宿主只快照到当时已点过的**前缀**：
  真机 72 只实测只进了 18 只，而屏幕稍后会把 72 行全部画上勾，看起来像"全选了却没全加进去"。
  现在跑第一行前把该按钮置灰禁用（只动 `enabled / clickable / alpha`，**不替换**宿主的
  点击监听），「已选 N」每变一次重新压一遍，收尾 / 中止 / 关开关 / 页面销毁时还原；
  id 解析失败时退化为旧行为并记一条日志。文档见 `docs/FEATURE-SELECT-ALL.md` §2.3.3 / §4.5。
- 验证 —— 编译 / 静态检查（invariants / contract / switches / dead_symbols）/ 单测全过。
  真机（魅族 20 / Android 16 / 宿主 8.7.0）：
  **修复前**正常流程 74 只全选 → 测试分组正好 74 只（确认基线），72 只全选后 0.7 秒点
  确认只进 18 只（复现）；**修复后** 79 只全选后 **0.5 秒**点确认**不进入**「选择分组」
  （按钮置灰），跑完计数 79/79、按钮恢复可点、再点正常进入「选择分组」。

---

## [3.5.1] — 2026-10-27

> 本版为补丁版本（3.5.0 → 3.5.1）：**无功能更新**，只修 bug 与底层问题
> （进位依据见 `docs/VERSIONING.md` §1）。

### 修复批量截图越截越慢（2026-10-27）

- 修复 内存累积 —— 个股详情页底栏「智能盯盘」入口；注入记账只在 `Activity.onDestroy`
  清，分页器销毁掉的页仍留一条过期记录。`Injected` 强持有 WeakHashMap 的 key（盒子），
  弱键永远不可达，盒子沿父链把**整页视图树**钉在内存里。「截图并添加」在同一个
  `StockFragAct` 里翻 90 页时，约 50 页开始 GC 抖动、90 页龟速。
  现在每趟 `sync()` 先按「盒子不在窗口上」清掉过期记账（判据与 `settled()` 的过期分支
  一致，只丢账、不还原），`needsFollowUp` 每次布局遍历的表也从 N 条压回 1~3 条。
  该泄漏同样影响普通自选列表长距离滑动，只是不易撞到上限。
- 验证 —— SDK 装到仓库内 `.work/android-sdk`（`local.properties` 已指过去，该文件被
  gitignore），`:app:compileReleaseKotlin` / `:app:testReleaseUnitTest`（200 条）/
  `:app:assembleRelease` 全过；`check_invariants` / `check_contract` / `check_switches` /
  `check_dead_symbols` / `verify_apk --reject-debug-cert` 全过。用户复测 90 只未再出现
  越截越慢；内存曲线因设备中途断开只采到一个点（PSS 359MB），未做完整对比。

### 修复全选的对钩显示（2026-10-27）

- 修复 显示缺勾 —— 策略页「全选 / 反选」；前两次只修了「点完那一刻」的显示
  （收尾刷一次 + 下一帧 pre-draw 再刷一次），宿主之后任何一次重新绑行
  （行情推送 / 筛选重算 / 从别的页面回来）都会由 `setupChild()` 按「适配器位置」
  重写行根，筛选下与全选写的「全量位置」错位，勾又消失。
  现在多选态期间在列表上常驻一个「绘制前」回调：每一帧按宿主 `checkCodes`
  把可见行画对（只写行根 `Checkable` / `#ct_item` / `activated`，不碰宿主模型和
  checked states），退出多选态 / 关开关 / 页面销毁即摘。行代码从过滤代理的
  `getItem` 取，彻底绕开两套坐标；未筛选时读不到代码退回 checked states，
  不再整行跳过。用户验收口径：勾只是给别人看的，计数 / 确认添加由宿主维护。
  另加一道硬护栏：模型非空但当前列表**一只都对不上**时整屏不画（记一条 WARN）——
  宿主换了字段 / 代码格式变了时，最多不帮忙，绝不会把已勾的行每帧刷回没勾。
- 验证 —— 编译通过；`check_invariants` / `check_contract` / `check_switches` /
  `check_dead_symbols` / `hygiene imports` 全过；200 条单测与 `verify_apk` 通过；
  真机待验（设备离线，包已备）。

### 修复全选在宿主 8.7.0 上的坐标错位（2026-10-27）

- 修复 显示缺勾 —— 策略页「全选 / 反选」；宿主 8.7.0 的 `AIStkStgDetailAct.checkCodes`
  字段仍在但**恒为空**（真机实测：手动点一行、全选 3 只后 `checkCodes.size` 都是 0，
  底部计数正常），选中态只在框架的 checked states 里。8.6.0 时代为了让 `checkCodes`
  读到，checked states 写在**全量位置**；8.7.0 的框架 `setupChild` 与宿主 `getView`
  都按**适配器位置**读表，筛选下两套坐标错位，屏幕上一个勾都没有（用户第三次报）。
  现在合成点击与手动点行完全一致：传适配器位置、不绕过筛选回映射；`tableRowStates` /
  探针 / 显示刷新 / `SnapSelection` 统一读适配器位置；`readHostModel` 把空表当不可用
  （否则会与底部计数分叉，把整屏勾抹掉）。
- 验证 —— 真机（魅族 20 / Android 16 / 宿主 8.7.0）：未筛选全选 3/3、反选 0/3；
  筛选下全选 1/1、反选 0/1，按钮文案与计数同步，截屏确认勾可见。

### 修复编译（2026-10-27）

- 修复 `ModulePreferences.kt` 的 dirty 键合并编不过 —— `SharedPreferences.all` 的值类型是
  `Any?`，`putValue` 要 `Any`；上一批（`cc97cee`）当时本机缺 SDK 未编译，所以没暴露。
  补一条判空（`SharedPreferences` 的值不会是 null）后才编得过。

### 全仓审查修复（2026-10-26）

- 修复 断连期间的配置改动在重连后被静默丢弃 —— 原来只补「远端没有的键」，
  正常使用后几乎所有功能键都已存在于远端；断连期间改开关、恢复备份，重连后
  会被远端旧值覆盖且无提示。现在 LOCAL 后端写入会记入本地 dirty 集合，
  重连时这些键以本地为准（含删除：本地已删则远端也删）
- 修复 热重载清理跑在新实例上 —— `onHotReloaded` 的回调在新代码实例上执行，
  那里的 `featureManager` / `configSource` 都是 null，`uninstallAll()` / `close()`
  是空操作，旧实例注入的视图修改与监听器滞留。清理移到 `onHotReloading`（旧实例）
- 修复 截图并添加的选中判定 —— 筛选生效时 checked states 是混合坐标（手动点行写
  适配器位置、全选写全量位置），单读一种会漏读/读错；改为优先按宿主
  `AIStkStgDetailAct.checkCodes` 判定，读不到再退回原路径
- 修复 分组复制的当前页定位 —— `getChildAt(getCurrentItem())` 隐含「子视图顺序==页序」，
  分组增删/重排后会拿错页；增加 left 位置校验，不满足走兜底
- 修复 金额排序 —— `"1.5亿元"` / `"1.5万元"` 先剥单位再判断，不再解析失败排到队尾
- 修复 冷启动日志等级 —— 最近一次生效的等级缓存到本地，框架连接前「关闭」档也能拦住
- 修复 弹窗过期动作 —— 新弹窗开启时清掉上一个弹窗排队的 `afterDismiss`
- 修复 半装钩子 —— `HookBag` 增加 `mark()/rollbackTo()`，install 失败时卸载本次已挂的钩子
- 修复 盯盘页刷新 —— WebView 的 context 被主题包装时沿 `ContextWrapper` 上溯找 Activity
- 修复 东财价格合理性 —— 区间放宽到 0.4~2.5，新股/无涨跌停时段的合法快照不再被整份丢弃
- 修复 筛选菜单高度记账 —— 按容器记 WeakHashMap，多个菜单实例不再互相覆盖
- 修复 导出/预览文案 —— `Rule.metaLabels`（分组/时间/数量/单位）写入时按当前语言生成，
  随规则 JSON 带给目标进程；「等 N 项」「全部/自选分组」改走资源，老规则回落中文默认
- 验证 —— 本机缺 Android SDK，**未做 Kotlin 编译**；已做括号/字符串配平检查与
  `values` / `values-en` XML 校验，装机前建议先构建一次 release

## [3.5.0] — 2026-10-23

> 本版为功能版本（3.4.0 → 3.5.0）：自选页新增复制规则与图片 / PDF 导出。

### 新增

- 增加 自选分组复制 —— 自选页；右上角搜索图标左边的「编辑」（铅笔）按钮换成复制图标，
  点一下把**当前显示分组**里的全部股票按「名称 代码」一行一只复制到剪贴板
  （例 `金山办公 688111`）。数据读当前页 `InterceptListView` 适配器
  （`stkName` + `m_stkCode` / `codeAndMarket`），不依赖 `ZXWorkflow` 那个没有名称的
  `StockData`；同一「代码.市场」去重、空分组只提示不覆盖剪贴板。
  原图 / 原监听 / 原 tint / 原 scaleType / 原 contentDescription 全部挂在 ImageView 的
  keyed tag 上，关开关还原铅笔与「自选管理」入口，热重载后新实例也认得出。
  新增配置键 `zx_group_copy`（默认关）、功能分区「自选」。
  真机：全部 / 自选各 206 只、持仓股空分组、关开关还原、重开并返回后恢复；
  `assembleRelease` + `verify_apk` + 五套静态检查通过。详见
  `docs/FEATURE-ZX-COPY.md`。
- 验证 —— `:app:compileReleaseKotlin` / `:app:testReleaseUnitTest` ✓（规则编解码 /
  字段格式化 / 五种输出格式 / 容错，共 200 条全过）；`check_switches` 21 个目录行 /
  21 个功能键 / 30 个快照字段一致；`check_contract` 304 条；`check_invariants` 8 条；
  `check_dead_symbols` ✓；`check-secrets` ✓。

- 增加 自选分组复制的**规则设置与导出** —— 在自选页复制按钮上扩展：
  - **规则**：多条命名规则、一条默认；字段自选与排序（名称/代码/最新价/涨跌/涨幅/
    涨速/振幅/换手率/量比/流通市值/总市值/成交额/市盈率/市净率/行业/今开昨收高低/
    3·5·20·60 日涨幅/年初至今等 35 项）；纯文本 / Markdown / CSV / JSON / 自定义模板；
    列分隔符选择器（空格/制表符/逗号/竖线/无）、排序、空值策略、分组/时间/数量。
  - **导出**：图片三预设（简洁列表/表格/卡片，深浅色、红涨绿跌、每 30 行分页多图）、
    PDF 默认 A4 竖版表格（可选横版/单页长图，页码/页眉页脚/斑马纹），落 MediaStore
    相册/下载并拉起系统分享；Android 8/9 退到 App 目录并提示路径。
  - **交互**：短按按默认规则的默认动作执行；长按弹动作菜单（复制/按其它规则复制/
    分享文本/导出图片/导出 PDF），菜单开关 `zx_copy_menu`（默认开）。
  - **设置 UI**：功能卡展开两个二级入口 —— **复制设置**（规则列表 + 编辑页，与
    「方案设置」同构）与 **复制按钮设置**（只放长按菜单开关）；列分隔符改选择器
    （去掉格式与表头之间的空白）；排序与空值、页脚两块上移；页脚字段去掉上方小标签、说明挪到字段下方；移除编辑页底部
    的文本预览；所有行尾 `⋮` / `↓` / `›` 统一垂直居中。
  - 新增配置键 `zx_copy_rules`（JSON，参数组）与 `zx_copy_menu`（布尔，参数组）；
    `core/zxcopy/` 7 个共享文件 + `feature/zxcopy/` 7 个宿主文件 + 4 个 UI 页。
  - 文档：[`docs/FEATURE-ZX-COPY-RULES.md`](docs/FEATURE-ZX-COPY-RULES.md)。
  - 真机：两个二级入口、规则列表、编辑页格式/字段/分隔符/页脚、图片导出
    （含流通市值列，7 张进相册）、PDF 导出（`Download/GSAuxiliary`，6 页）、
    长按菜单（含边框）均已验证；菜单开关关态、`zdf` 等百分比的原始量纲待复验。

### 多选全选的对钩与宿主模型（2026-10-23）

- 修复「策略详情页多选全选」—— 全选后个别行的对钩不显示，再点一下计数反而 +1。
  根因三层：① 宿主行根是 `CheckedFrameLayout`（`Checkable`），原显示刷新只写
  `#ct_item.isChecked` / 行根 `activated`，下一次布局按行根状态重写；② 补点轮只读
  `performItemClick` 自己写过的 checked states，看不见宿主模型
  （`AIStkStgDetailAct.checkCodes`）漏行 / 重复；③ 16ms 一行快过宿主
  `notifyDataSetChanged → 布局 → 重新绑定`。
  现在：状态判据优先读宿主 `checkCodes`（行代码按 `m_stkCode` / `m_codeAndMarket`
  候选提取，任何一行读不到就整趟退回 checked states）；显示刷新连行根 `Checkable`
  一起写；合成点击前把行视图也预置成「点击前」；逐行间隔 16 → 40ms、
  轮间静置 48 → 120ms。模型里有重复代码只记 WARN（打码），不直接改宿主 List；
  首轮「计数 0 但模型非空」直接放弃本次操作（两份数据分叉时反向点击比不点更糟）；
  行代码字段按条目类缓存（失败也缓存），避免宿主字段变更时每轮重扫继承链。
  真机：100e / 27 只全选后计数 27、屏上可见 `#ct_item` 全部 `checked=true`；
  补 `CAM_FIELDS` 与复核加固后宿主登录态失效，**第二轮未复验**。
  详见 `docs/FEATURE-SELECT-ALL.md` §2.3.2 与 §4（历史回归台账）、`docs/REVIEW-2026-10.md` §6.5。
- 修复 `tools/ci/check_contract.py` —— 宿主字段名（`*_FIELD` 的驼峰值，如
  `checkCodes` / `m_kxChartInfo`）之前不会进契约清单；现在纳入提取，
  清单 179 → 184 条。
- 验证 —— `:app:testDebugUnitTest` / `:app:testReleaseUnitTest` 各 171 条全过
  （新增 10 条模型判据单测）、`:app:assembleRelease` ✓；七套静态检查 exit 0。

### 页面记账与备份边界（2026-10-23）

- 修复 `StgSnapAddFeature` —— 策略页销毁时无条件释放等详情页的 `pendingItems`。
  该字段强引用宿主 `StockInfo` 列表，而原判断只在 `pendingStrategy` 指向被销毁页时
  才清；详情页没起来（`launch` 返回 true 但页面一直没 resume）时会挂到页面销毁。
  接力只可能从策略页发起，页面没了这批数据就没有归属，一律释放
- 修复 `ConfigBackup.importJson` —— `Double` 分支静默 `toInt()`：外部编辑过的备份
  把颜色写成 `1.0E7` 会变成 1，且没有任何日志。现在截断时记一条 WARN
- 验证 —— `./gradlew :app:compileDebugKotlin --offline` ✓、
  `:app:testDebugUnitTest --offline` ✓（156 条）、五套静态检查全 exit 0
  （不变量 8 条 / 开关 20 键 / 契约 178 条 / 死代码 / 免责声明三份同步）；
  `check-secrets.py` ✓（290 个文件）


### 调整

- 调整「截图并添加」底栏宽度 —— 用户反馈两颗按钮占得太宽，左侧「已选 N 只股票」
  被挤成两行。注入按钮不再照抄宿主「确认添加」的 394px 固定宽，改成
  `wrap_content` + 左右各 12dp；宿主确认按钮同步收窄到「文字宽 + 左右各 12dp」，
  原宽记在它自己的 keyed tag 上，离开多选态 / 关开关 / 热重载时还原。
  真机实测：`截图并添加` 323px、`确认添加` 273px（原 361 + 394），
  左侧可用区 325 → 484px，「已选 0 只股票」单行。
- 调整 Release 说明 —— 加粗总结的下一行固定是一行反馈入口（绝对地址
  `https://github.com/MVennn/GSAuxiliary/issues/new/choose`），然后才是 `## 本版内容`；
  `tools/publish.py` 发布前自动补缺、并把模块仓库的 Issue 地址换回主仓库，
  新增 `--notes-only` 只更新两个仓库的说明；`docs/RELEASE.md`、`docs/release-notes/README.md`
  与 3.4.0 母本同步。

### 修复

- 修复 `tools/ci/check_invariants.py` 规则 3 —— 不再把同一行里「别的用途」的类名
  （如 `StgFilterBridge.isFor(a)`）误判成类名判据，只认字符串字面量与 `X::class`；
  既有的 `StgSelectAllFeature` proguard-keep 误报清零，8 条不变量规则全过。
- 修复 `StgSnapAddFeature.kt` —— 删除未使用的 `android.text.TextUtils` import。

### 清理

- 对齐 文档规范（基准仓自查）—— **只动文档，不改代码、不改用户可见行为**：
  - `docs/UI.md` §1 的三个子小节按编号重排（`1.0.2` 原本排在 `1.0.0` / `1.0.1` 前面）；
    标题文字逐字未改，`UI-HISTORY` 里指向 `§1.0.0` / `§1.0.2` 的锚点仍然有效。
  - `docs/UI.md` **812 → 800 行**，回到 `docs/DOC-RULES.md` §6 的体量预算内 ——
    §6/§7/§8/§9/§10 的正文早已移到 `LIQUID-GLASS` / `UI-MATERIAL` / `UI-HISTORY`，
    本篇只留转指段，压成一两行；链接与 §9 的「最容易再犯的五条」逐字保留。
    `UI-MATERIAL`（803 行）经判断**不拆**：它是现状结论不是踩坑史，拆了会断
    §1.3 / §6 的小节编号连续性。
  - `docs/DOC-RULES.md` 补 `### 文件命名：全大写 + 连字符` —— 7 个兄弟仓都照本仓
    这条做，但基准仓自己没写；补上后源头才有正本（含两个例外：release-notes 用
    版本号不带 `v`、`DISCLAIMER.en.md` 的 `.en` 中缀是既有事实）。
  - `docs/README.md` 索引补 `tools/README.md` / `tools/probe/README.md` /
    `tools/contract/dump/README.md` 三行 —— `TOOLS-DOC-RULES` 称 `tools/README.md`
    是「唯一入口文档」，但它在索引里查不到，违反本仓自己的孤儿零容忍。
  - 验证：`tools/ci/check_links.py` —— 54 篇 Markdown、249 条相对链接，
    **0 断链 / 0 失效锚点 / 0 索引漏项 / 0 孤儿**。
- 调整 `.gitignore` —— 忽略 `/.codegraph/`（本地索引）与 `/.zcode/`（本机插件配置）。
- 清理 仓库磁盘与文档计数 —— 收尾大扫除（`docs/MAINTENANCE.md`）。**不改代码、不改用户可见行为**：
  - `.work/apk/` 只留当前版本 `GSAuxiliary_50-3.4.0.apk`，删掉 8 个旧 / 重复 APK
    （6 个历史构建包，以及 3.3.1 与 3.4.0 的重复副本各一份）；
  - `.work/probe/` 删 13 个无引用的截图 / dump，保留 `docs/FEATURE-SNAP-ADD.md` 引用的
    4 张样张（`feature_01/02/05`、`feature_button`）；
  - 清掉 `tools/__pycache__`、`tools/probe/{build,out}`、根 `build/`
    （均为 `.gitignore` 内的可再生产物）。
  - 体积：仓库 **195M → 180M**，`.work/` **22M → 6.4M**；`app/build/`（140M，当前版本产物）、
    `.codegraph/`、`.work/backup|notes|lsposed-repo|legal-archive|png-baseline`、
    `log.mark`、`wifi_serial` 按 `docs/MAINTENANCE.md` 口径保留。
- 对齐 文档计数 —— `ARCHITECTURE` 功能挂载表 9→11（新增「截图并添加」「行情筛选」两行，
  并把悬在表外的两行移回表内，界面精简 7→6）；`FEATURE_KEYS` 19→20（补 `STG_SNAP_ADD`）、
  快照字段 26→27 / `ALL_KEYS` 32→33；`EXTENDING` 调试通道 19→20 个功能键；
  `BUILD` 单测 125→156；`DOC-RULES` 功能专项 10→11 篇。
- 验证：`hygiene` / 链接 / 免责 / 发版说明 / 开关 / 契约 / 死代码七项 exit 0；
  `check_invariants` 仍报既有的 `StgFilterBridge` proguard-keep 误报（exit 1，与历史记录一致）；
  `testReleaseUnitTest` **156 条全过**。

### 坐标映射与就绪退避（2026-10-24）

- 修复 `StgDirectQuoteFeature` —— 引用比对没命中时的兜底路径拿「原始列表下标」去索引
  「转换后的列表」；`toIntentStockInfo` 失败的元素会被跳过，两个列表不等长，筛选生效且
  有转换失败时会打开另一只股票。现在在转换的同一轮里记「代码.市场 → converted 下标」，
  兜底只查这份映射；新增 `DirectQuoteIndex` 纯函数与 5 条单测
- 修复 `SnapReadiness` —— `kxResolveFailed` 一旦置位就是进程级永久熔断，第一次进详情页
  太早（K 线控件还没加载）会让整个进程退化成「标题 + 静置」，K 线就绪门禁形同虚设。
  改成 30 秒退避重试：窗口内不重试，窗口外允许再试一次，仍失败继续退避
- 验证 —— `compileDebugKotlin` ✓、`testDebugUnitTest` ✓（含新增 5 条）、
  五套静态检查 ✓、`check_links` ✓；**真机未验证**（坐标与退避两条都需要真机复验）

## [3.4.0] — 2026-10-22

> 本版为功能版本（3.3.1 → 3.4.0）：策略详情多选态新增「截图并添加」。

### 新增

- 增加 截图并添加 按钮 —— 策略页；多选态底部「确认添加」左侧注入同风格按钮。
  点击后按勾选顺序读取选中股票，**一次打开个股详情页**并用 `vp_stocks` 逐页切换，
  对每一页做真实页面截屏（`PixelCopy`），存到
  `Pictures/GSAuxiliary/<时间戳>/01_名称_代码.png`；截完自动触发宿主的
  「确认添加」→「选择分组」，由 `ChooseGroupAct` 让用户选组。
  **就绪门禁**：当前页标题必须含目标代码，且可见 `KXChartGroupView` 的
  `m_kxChartInfo.m_kxChartItems` 非空；数据没加载完的那一页**不截图**（超时只记失败），
  全部未就绪时 0 张且不弹分组页。支持筛选映射、跳过重复代码、完成/取消/切后台清理。
  真机已验证（2026-10-22，MEIZU 20 / Android 16 / 宿主 8.6.0）：2 只、5 只连拍成功；
  断网后 2 只均判「K 线数据未就绪」，0 张且未弹分组页；
  MediaStore 写入与相册查询通过。详见 [FEATURE-SNAP-ADD](docs/FEATURE-SNAP-ADD.md)。

---

## [3.3.1] — 2026-10-22

> 本版为补丁版本（3.3.0 → 3.3.1）：只有修复，没有新功能。

### 修复

- 修复 策略全选（显示缺勾 / 概率漏选）—— 策略页；用户报「全选确实生效了（计数与确认页都对），
  但中间有些股票不显示勾；而且点全选也有概率有一些勾不到」。查出两个来源：
  ① **显示**：`AbsListView.performItemClick` 每次都会调 `updateOnScreenCheckedViews()`，
  把**行根视图**的 `activated` 按 `mCheckStates[适配器位置]` 重写；筛选生效时全选的
  checked states 用的是**全量位置**（宿主模型读这份表），两套坐标错位 → 每点一行都会把
  一部分可见行刷回「没勾」。宿主若用 `duplicateParentState` / `state_activated` 画勾，
  只设 `#ct_item.isChecked` 修不回来（10-21 的显示刷新只做了这一半）。现在按
  「行 → 全量下标 → 表」取真实状态，`activated` 与 `isChecked` 一起刷；筛选生效时
  每点一行刷一次，收尾再刷一次，并在下一帧 pre-draw（布局之后）补一次 —— 否则宿主的
  布局会按适配器位置把 `activated` 盖回去。分不清归属的「歧义行」不画，交给宿主渲染。
  ② **漏选**：单轮点完就收工，任何一次「没走到」的点击（筛选结果在运行中变化、
  `getView` 造不出探针、宿主事后把表改回去）都会留下「没勾到」的行。现在一轮点完隔 48ms
  重读 checked states，只补点仍与目标不同的行，最多 4 轮**点击**（重开轮不消耗预算，
  之后还会再核对一次）；运行中筛选映射变了不再中止，直接重开一轮；适配器实例换了才中止
  （可能是别的页面）。补点轮以 checked states 为准（宿主计数可能滞后，拿它判会把整单
  选中的行再点一遍）；没有筛选时若表与宿主计数分叉（宿主模型漏行），退回探针按模型补。
  ⚠️ 补点救不了「宿主监听器静默忽略」：框架在调监听器之前就写了表，从外部观察不到。
  单测新增 5 条（`StgSelectAllPlanTest` 的补点轮判据）。**真机已验证**
  （2026-10-22 16:20–16:30，MEIZU 20 / Android 16 / 宿主 8.6.0）：筛选下 21/28
  全选/反选、未筛选 28 只全选、连做 3 轮、手动组合均无漏勾；退出重进多选态按钮
  仍只有 1 个、关开关即时消失。剩余边界用例（开关重开后不重启宿主恢复按钮、
  极端稀疏筛选下「手动勾 → 全选」、宿主监听器静默忽略点击）见
  `docs/FEATURE-SELECT-ALL.md` §5。

- 修复 策略全选（重复点）—— 策略页；做过一次全选之后，下一次在同一个策略详情页点全选
  会有部分行**选不中**（真机复现）。根因是「这一行要不要点」的判据读的是**屏上那颗勾选框**，
  而合成点击后宿主不会重画部分勾选框（「计数与确认页都对、屏幕上部分没勾」那个已知局限）——
  已经勾上的行看起来没勾，下一轮又对它点了一次，而行点击是**取反**的，正好把它点掉。
  现在改成按「宿主计数 → checked states → 逐行探针」的优先级读每一行的真实状态，
  **只点状态与目标不同的行**；点击前还会用 `setItemChecked` 把这一格摆成「点击前」的值，
  避免取反撞上上一轮的残值。顺带修掉一处同源问题：传给宿主监听器的 item id 在全量下标
  小于子集行数时会取成别的股票。
  另外，全选 / 反选跑完后会把屏上可见的勾选框刷成最终状态（2026-10-21 真机已验证），
  并加了防重入（上一轮没跑完时再点会被忽略）。
  单测新增 13 条（`StgSelectAllPlanTest`）。

- 修复 筛选与其他功能的联动 —— 策略页（与上一条同批排查，2026-10-21，**真机已验证**）：
  - 「自选高亮」在筛选生效时 `onResume` 重绘被**静默跳过**：它只拆了
    `HeaderViewListAdapter`，没拆「筛选股票」装的过滤代理，`isTargetAdapter` 拿到的是
    代理类名；同时 `seenAdapters` 记的是代理，对代理发 `notifyDataSetChanged` 不会转发。
    现在先拆代理再判定，并按 `keptIndices` 把可见行的**子集下标**换回全量下标；
    拆不开 / 读不到下标表就跳过该行并记日志（宁可少染，不能染错）。
  - 筛选结果通道 `StgFilterBridge` 是进程级单例，快照现在**绑定到算出它的那个全量列表
    与列表上的过滤代理**（`publish` 带上两者，`keepOnly` 只认同一个实例或内容逐项
    `===` 的副本，`fullIndexAt` / `fullIndices` 按 owner + 行数校验）。宿主构造
    EngineIntent 时会把列表复制一份（真机 2026-10-21：只比实例会把正常路径也拒掉），
    所以按内容认；换页 / 列表重建 / 内容对不上时仍按「没筛」处理，长度对不上就放弃
    全选（不再逐项 `?: it` 混用两套坐标）。「算出了结果但代理不在列表上」这一支也补了
    去重日志。
  - 筛选生效期间过滤代理**不再声明 stable id**：代理改变了 position 的语义，而
    `AbsListView` 的 id 表会在下次布局用 `getItemId(position)` 反查重建；两套坐标下
    必然把勾选挪到别的行（或删掉并减计数）。checked states / 计数照常工作。
  - **多选态手动点行不再搬 checked states**（真机抓出）：框架按**适配器位置**
    （header + 子集下标）取反写 `mCheckStates`，屏幕上的 `CheckedTextView` 与
    `mCheckedItemCount` 读的就是这一格；宿主需要的是 `header + 全量下标`。
    之前把状态搬到全量位置，真机上表现为**点第 3 行勾中第 4 行**。现在只改转发给宿主
    监听器的 position，checked states 保持框架写下的适配器位置不动；转发时带
    `runWithRemapBypassed`，宿主用 `getItemAtPosition(全量下标)` 取值不会二次映射。
    全选的预置 / 回滚同样放进放行标记。
  - 顺带：筛选结果与上一轮相同时，早退条件补上**下标表**比较（宿主重排/前插后保留项
    没变但下标变了，原先会跳过 `proxy.update(rows)`，屏幕显示错股票）；页面销毁导致
    `postDelayed` 不执行时复位全选的 `running`；列表脱离窗口时中止。
  单测 `StgFilterBridgeTest` 扩到 12 条（新增归属 / 行数 / 列表内容 / 顺序 / 空表）。

- 修复 内存回收 —— 各功能在宿主进程里的页面级记账原先只在关开关 / 热重载时清，
  离开页面后 `WeakHashMap` 的弱键又被 value→key 环钉住（listener 闭包捕获 `decorView`、
  `AdapterState.proxy` 持有 key 适配器、底栏 `Injected` 持有 box、行点击 wrapper 捕获
  ListView……）→ 反复进出策略详情页 / 个股页会持续累积整页视图、适配器和股票列表，
  越用越卡。现在统一挂 `Activity.onDestroy`，按页面身份释放：
  PageSync 的布局回调 / 首帧屏障、导航条取色状态、底栏入口注入记账、
  筛选的适配器状态 / 过滤代理 / 行点击包装 / 空态与列表高度记账、
  全选注入按钮与计数监听，
  并清掉进程级筛选快照中属于该页的那一份。布局回调同时改为**弱持 decorView**
  （listener 本身仍由 ViewTreeObserver 与记账表强持有，注入时机与判据不变）。
  销毁路径上**只清账、不还原宿主视图**；还原仍然只属于关开关 / 热重载。
  **真机未验证**（用户 2026-10-22 明确本批不做真机测试）。

---

## [3.3.0] — 2026-10-20

第三轮代码审查的修复批次 + 注入与导航条取色两批性能优化 + **筛选合并批**（两处筛选面板共用一套条件、
行情页新增「涨跌与自选」筛选项）+ **第四轮并行审查批**（5 条真缺陷修复 + 一批零语义变化的性能优化
+ 首批单元测试与静态不变量扫描 + 文档对账）+ **顶栏改版接管**（副标题只撑高度不显示）
+ **隐藏 指数概览**与**自选股名称加粗**（两个新功能）。⚠️ 本段含**功能更新**（功能页多了
「增加 涨跌与自选 筛选项」「隐藏 指数概览」「自选股名称加粗」三个开关），按 `docs/VERSIONING.md` §2
下一次发版走**次版本**（3.2.0 → 3.3.0），不是补丁版本。

### 新增

- 新增 自选股名称加粗 —— 显示；策略详情页里属于自选的股票名**再加粗一道**，
  颜色之外再加一层强调。与「自选股高亮」是**两个独立开关**（可以只加粗不要颜色，
  也可以只变色不要加粗）—— 两者由同一个功能实现，所以功能目录里是两个开关行、
  而实现只登记一次。功能页入口：显示 → 「自选股名称加粗」。
- 新增 隐藏 指数概览 —— 行情市场；行情 tab（市场 → A股）最上面那一行是**指数概览**
  （上证 / 深证 / 北证50 …），占 229px。关掉它，下面的「市场概览」直接顶上，一屏能多看一屏。
  实现走「界面精简」那套骨架（认出现成视图 → 收起）：从 `#rv_index` 往上爬到
  `#rv_markets_hs` 的**行1** 再收起它（高度归零 + `GONE`）——
  收的是行1 而不是内层容器，因为版块的内边距在子项上，且 `RecyclerView` 的
  `LayoutManager` 不判 `visibility`，只设 `GONE` 照样占地方。功能页入口：行情市场 → 「隐藏 指数概览」。
- 新增 行情筛选 —— 行情市场；「沪深京A」筛选面板里追加「涨跌与自选」三行（涨家股票 / 跌家股票 / 自选股票），勾选后排行榜里不匹配的行**收起**（高度归零 + GONE，不是藏行留白），关掉开关一键还原；三行与策略详情页那颗面板**共用同一份状态与文案**。功能页入口：行情市场 → 「增加 涨跌与自选 筛选项」。

### 修复

- 修复 策略全选 + 筛选叠加 —— 策略页；筛选生效时「全选」明明勾着屏幕上的 A/B/C，
  「确认添加」收到的却是**全量前 N 只**（50e 策略实测：界面是 301330 / 300815 / 002956，
  传出去的是 688787 / 688768 / 600178）。第一次可能刚好加进去，第二次这些股票已在自选里，
  宿主就提示「已在该组合」。根因是两套坐标混用：`AbsListView.performItemClick` 在调到筛选的
  回映射 wrapper **之前**就用「子集下标」写过 checked states，而宿主的多选模型读的正是这份表。
  现在合成点击直接传全量下标并让回映射放行，手动点行由 wrapper 把 checked states 改写成全量下标；
  「全选 / 反选」文案也改成观察底部「已选 N」，不再和筛选抢同一条行点击链。
- 修复 行情筛选撤除 —— 行情市场；筛选面板**正开着**时关掉「增加 涨跌与自选 筛选项」，
  撤除注入块后「拆壳」会抛 `IllegalStateException: The specified child already has a parent`
  —— 行容器还没从壳里摘出来就直接塞回宿主容器，异常之后壳已被移除、行容器成了孤儿，
  面板当场塌陷（宿主那几行只剩半行，取消/确定叠在内容上）。现在先把行容器从壳里摘出来
  再放回原位，并补了一条静态不变量防止复发。真机（8.6.0）复验：面板开着关开关，
  宿主六行完整、按钮回到面板底部。
- 修复 方案 JSON 静默改口径 —— 智能盯盘；取值项的**聚合口径**不认识时被**静默回落成「取最大」**
  —— 用户存的「取平均」被无声改成「取最大」，算出来的价不一样，而症状只有「价格好像有点怪」。
  现在改成丢弃整个槽并记日志（宁可少一个槽，也不给一个错的价）；
  同时补上格式**版本号**的闸门（`encode` 一直写 `"v"`、解析侧从来不读，
  「格式变了」这件事此前没有任何提示）。
- 修复 日志隐私 —— 智能盯盘；「我的盯盘」列表的 item 字段原值原先会**整条打进 INFO 日志**，
  而那些字段里就带着 6 位股票代码（默认日志等级就是 INFO）→ 用户的关注列表随导出日志整份外流，
  与 3.2.0「个股代码已脱敏」的承诺矛盾。现在字符串值按形状打码（6 位纯数字 / 「数字.数字」）、
  股票名等非代码形状原样，整条降 DEBUG（它是定位字段名用的诊断日志，不该进用户的导出件）；
  同类的「代码格式不认识（$cam）」那条 WARN 也补上打码。
- 修复 行情筛选开关 —— 行情市场；「增加 涨跌与自选 筛选项」往**宿主自己的**筛选面板里注入了
  三行 + 把宿主「确定」按钮的监听包了一层，而这两样**只做不撤**（代码注释写着「幂等与撤销都靠它」，
  可全仓没有任何一处按那个 tag 撤销）→ 关掉开关后三行还在、「确定」仍在往**策略详情页共用**的
  筛选状态里写 → 关掉了 A 功能、B 功能的行为被改了。现在关开关立刻撤掉注入块并把宿主「确定」的
  监听还原（正开着的面板也一起撤）。
- 修复 备份恢复 —— 设置页；备份 / 恢复 / 导出日志的忙标记与结果原先用 `rememberSaveable` 声明在
  设置页里，切板块时 Compose 给它拍了一次快照，而任务跑在不会被取消的作用域里 —— 任务跑完写回的是
  已被移出组合的旧状态，切回来还原旧快照 → **「备份」「恢复」两行永久置灰**、「已备份到 xxx」的
  结果永远不显示（导出日志要等 root 授权，窗口 20 秒，极易命中）。现在状态由外层持有，
  切板块不丢；转屏后归零是对的（那时任务本来就被取消了）。
- 修复 取数校验 —— 智能盯盘；宿主行情通道**不拒绝非正价**（腾讯与东财都拒），而引擎的全部
  写入前区间校验（`0.01 < 价 < 昨收×1.5`）都包在「昨收 > 0」里 —— 宿主构造器刚跑完、行情还没回填时
  两个价都是 0，那道闸门**整段消失**，「跌到 0.00」这种无效策略能被写进盯盘。现在宿主通道与两个
  兄弟源同口径，非正价一律降级。
- 修复 配置变更丢失 —— 各功能；配置指纹是**线性加权和**，而加法里两组不同的布尔组合能凑成同一个和
  （如 `2137+2221 == 2011+2347`）→ 撞上时「配置变了没」的判断会判定「没变」，**这次变更被静默丢弃**
  （改了开关功能不变，日志里一行都没有）。单键切换永远安全，风险在多键同时写入（重置模块 / 恢复备份）。
  现在布尔项占低位逐个异或，22 个布尔项之间不再有任何碰撞。
- 修复 全选残留 —— 策略页；「增加 全选 按钮」给宿主「取消」按钮挂的 TextWatcher 与包裹宿主
  ListView 行点击的 wrapper **从不摘除** → 关掉开关后宿主行点击永久多一层转发、「取消」按钮永久挂着
  一个 watcher（闭包持有旧实例，钉住不能回收）；热重载后新实例还会**再包一层**，N 次热重载 = N 层转发链。
  现在两者都能摘，并把宿主原本的监听放回去。
- 修复 筛选首帧 —— 策略详情「筛选股票」；筛选生效时进页面不再先闪几帧未筛选的列表。宿主把**已填好数据**的适配器直接 `setAdapter` 挂上来这条路原先没人接管（只有 `notifyDataSetChanged` 的前置钩子），列表先按全量布局一帧、等 `getView` 的兜底补筛（延后一帧）才变筛过的；现在补挂 `ListView.setAdapter` 的后置钩子，装完过滤代理再让这一帧过去，顺带把「当前在看的页面 / 列表」提前认下来（`setAdapter` 通常早于 `onResume`，早先那些通知一律够不着）。
- 修复 行情筛选排版 —— 行情市场；新增的三行左缩进与宿主行不一致（同时把宿主的五行整体推右了 42px）。根因：把宿主的行容器包进外层容器时，`LinearLayout` 把它的 `layout_marginStart` 一起抄成了自己的 —— 同一份缩进被用了两次；现在收编时清零那份副本的横向外边距，分组头的缩进按「`#tv3` 缩进 − 行容器缩进」的**差额**算，两块面板共用这条公式。

- 修复 首页横幅 —— 首页隐藏横幅；切到行情 / 自选 / 交易 / 账户时不再把「这页没有横幅」当成认不出（原先每轮会话在日志里留 3 条警告 + 3 份视图树快照），首页该藏的还是照藏。
- 修复 界面生效时机 —— 各界面精简功能与底栏入口；布局回调的限速闸不再把这一趟丢掉，改成汇总成一趟、延后补跑（窗口从 1.5 秒收到 200ms），页面变化不再要等到下一次与本功能无关的布局才生效。
- 修复 详情页入口 —— 个股详情页；左右滑动翻页时「智能盯盘」入口立刻注入，不再要停留一会儿才出现；图标采到过之后随注入同批套上，不再「文字先出来、图标过一会儿才补」。
- 修复 底栏隐藏 —— 「隐藏 理财 入口」；重排三招都不灵时不再把那一格还原成可见（那会变成「藏 → 试 → 撤回 → 再藏」的反复闪），保留隐藏、接受右侧留一条空档。
- 修复 跳过保存确认 —— 智能盯盘；只开这一项时功能不再整个不装（原先必须同时开「一键配置」或「空数据保存」才有反应）。
- 修复 开关拖动 —— 各设置页开关行；拖动距离按屏幕密度换算，高密度屏不再一碰就翻面，滑块跟着手指走。
- 修复 底栏重排 —— 底栏隐藏「理财」；重排不再被限速闸卡在中间态，最右一格不再被推出屏幕。
- 修复 日志隐私 —— 一键配置取数；失败日志里的个股代码同样打码（30****.1），与界面侧一致。
- 修复 翻屏丢页面 —— 设置页；转屏 / 分屏后停在原来那一页与板块，滚动位置保留。
- 修复 导出被取消 —— 备份 / 恢复 / 导出日志；切到其它板块后任务继续跑完并给出结果。
- 修复 底栏恢复 —— 个股详情页；「更多」塞回失败时不再越界。
- 修复 盯盘自检 —— 注入脚本复用「保存」按钮的查找结果，页面在后台时不做扫描（原先每 1.5 秒整文档遍历一次）。
- 修复 横屏侧栏 —— 设置页与二级页按系统侧边导航栏让位；横屏三键导航下右侧箭头、开关不再被压住。
- 修复 弹窗标题 —— 超长标题最多三行并省略，不再把副标题挤到不确定的位置。
- 修复 筛选生效时机 —— 策略详情「筛选股票」；点「确定」当场生效，不再要退出重进才生效。根因是模块自己也开 R8，过滤代理的类名被混淆（`f2.m`），「类名里含 FilteredAdapter」这条判据认不出自己刚装上去的代理；现在同实例按**身份**直判（列表 → 代理的弱引用记账），类名只作热重载跨实例兜底、并由 proguard 保住。顺带：筛完点行不再点错股票（行点击回映射此前同样装不上）。
- 修复 筛选诊断 —— 策略详情「筛选股票」；`applyFilter` 的每个静默早退都记一条带原因的日志（`本轮筛选没生效 —— …`，同一原因只记一次），用户导出的日志里能直接看出为什么没生效。
- 修复 日志隐私 —— 一键配置取数；方案行与接口回显校验的日志里个股代码同样打码（`30****`），与其余取数日志口径一致。
- 修复 桥权限 —— 智能盯盘价格页的 `toast` 桥方法补 URL 守卫与限频（500ms / 单条 60 字符），与 `saved` / `manage` / `diag` 同款。
- 修复 导航条取色横跳 —— 渐变 / 圆角页面；像素校准值与结构推导值来回打架，导航条颜色每 250ms 被拉回盲区值；现在校准值记 `verified`，结构值与它差大不再覆盖，真实变色不受影响。
- 修复 导航条取色 —— 圆角与垂直渐变背景；原先只读渲染图左上角一个像素（圆角处读到透明、渐变只取到顶部色），改成 16×16 画板沿中轴三点平均。
- 修复 导航条还原 —— 关开关后迟到的 `PixelCopy` 回调会把窗口重新上色；现在回调落地前校验记账，不属于当前窗口的即丢弃。
- 修复 免责全文 —— 关于页免责声明；免责全文有**四份副本**（中文 md / 中文资源 / 英文 md / 英文资源），
  `docs/MAINTENANCE.md` 写着「改任何一条都必须一起改、没有例外」，但那条规矩之前只靠人记 —— 真的漂了：
  **英文那份整段少了第八~第十一条**（使用者声明、投诉响应、违约终止、适用法律），还留着一句
  「contains no networking components」—— 而模块 3.x 明明有 HTTP 取数；中文那份的引号退回成直引号、
  末句少一段加粗（网页版 2026-10-17 加的）。现在四份对齐：英文从中文规范源补齐翻译，
  并新增 `tools/ci/check_disclaimer_sync.py` 把这件事变成会红的检查（逐字比对 + 中英结构对齐）。
  真机（MEIZU 20 / Android 16 / 宿主 8.6.0）复验：中英文各看一遍全文 ——
  中文是弯引号 + 末句「开发者所在地有管辖权的人民法院」加粗，英文十一条款齐全
  （第八~十一条原来整段没有）、末句 "People's Court with jurisdiction over the
  Developer's location" 加粗；同批装的包在宿主里 16/16 功能全装上、45 个钩子，无回归。

### 调整

- 调整 筛选面板 —— 策略详情「筛选股票」；面板从三项扩到八项两组（涨跌与自选 / 股票类型），后五项与行情页漏斗里的同名同义，「重置」回到出厂（方向全不勾 + 类型全勾）。
- 调整 筛选状态 —— 两块筛选面板共用一份落盘与进程级缓存（`gsaux_stg_filter` 八个键：方向三项沿用旧键名，类型五项缺省即 true），在哪块面板改、另一处立刻是同款条件；模型 / 面板装配收进 `feature/filter/`，策略页与行情页不再各写一套。
- 调整 配置日志 —— 各设置项；改开关只记键名与指纹，不再把整份方案 JSON 写进日志。
- 调整 英文界面 —— 备份 / 恢复失败提示不再夹中文异常串。
- 调整 效果预览 —— 高亮颜色设置；两行示例换成占位名（示例股票甲 / 乙），不再使用真实个股。
- 调整 概览状态卡 —— 卡面直接用关于页的流动光场；主标题放大到 34sp 并加粗，版本行加粗、API 行收小，标题与版本靠得更近；背景流光与右侧图标按状态上色（绿 / 红 / 灰），图标落在右下角、右边与底部各被卡边裁掉（文字更宽时继续让位），已激活时是亮绿对勾，前景文字为深色白 / 浅色黑。
- 修复 概览状态卡 —— 概览页；框架刚启动的那几秒不再把「读不到作用域」当未激活（会一直挂着感叹号），现在短轮询直到读到已激活；对勾与感叹号也不会再停在上一颗图形。
- 修复 概览状态卡配色 —— 浅色主题下卡面偏灰绿；按 LSPosed 浅色卡实测色值把浅色调色板压低一档，回到淡薄荷。
- 修复 概览状态卡图标 —— 图标再上移一档，对勾不再被卡片底边切掉（光圆仍保留右下角的出血）；已激活的图标改成亮绿，浅色下不再发黑。
- 修复 概览状态卡浅色底 —— 换成亮绿基色重新派生调色板，卡面回到与 LSPosed 浅色卡一致的淡薄荷。
- 调整 概览状态卡浅色底 —— 淡薄荷和灰底明度相同、卡片融进背景；浅色调色板重定为「浓度 0.17~0.63 + 档距 0.44」：整体绿度回落一档、四档拉开宽档距，渐变重新可见（左上淡薄荷 → 右下饱和绿，深色不变）。
- 调整 取值项弹窗指示条 —— 右侧滚动条改成弹性跟手：拖动略微落后，甩到顶 / 底会过冲拉长再弹回。
- 调整 取值项删除键 —— 一键配置编辑页；✕ 与左右箭头同一套度量（1.4dp 描边 / 47° / 10×10.7 画布），显隐带撑开与淡出动画，不再硬出现挤位。
- 修复 取值项行高 —— 一键配置编辑页；✕ 显隐时行高不再跳一下（删除键改成常驻同高的格子、只动宽度），只剩一项的槽也不会突然变矮。
- 调整 文档 —— 界面篇拆成 UI.md（页面）与 UI-MATERIAL.md（弹层 / 材质 / 组件），UI.md 回到 800 行内。
- 调整 文档 —— 发版说明规则补「内部改动也算修复、按对象拆条」；RELEASE §3.1 记推送节奏与账号风控。
- 调整 仓库 —— 3.2.0 说明补齐 14 条漏项（内部整理按对象拆开，不再打包成「代码整理」）。
- 调整 文档 —— 扩展篇补一条硬要求：目录里一行不等于一个功能，子开关要自己处理 `isEnabled`。
- 调整 构建 —— CI 去掉 push 触发（只在 PR / 手动跑）；`publish.py` 版本解析对齐 CI 的整行锚定口径。
- 调整 头像 —— 关于页作者头像换图；仍是本地资源（`drawable-nodpi/about_developer_avatar.jpg`，
  240×240，不联网不外传），只是把那张黑白线稿换成现在的油画。
  真机（MEIZU 20 / Android 16）复验：关于页作者卡上的圆形头像已是新图，
  居中裁切里猫脸位置正好，外面那道白边照旧。
- 调整 仓库 —— 一次大扫除（按 `docs/MAINTENANCE.md` 的四层流程）：仓库体积 **483M → 70M** ——
  删掉宿主解包缓存 237M、旧日志与散落截图 27M、旧 APK 10.5M、构建产物 130M，
  清掉已并入 `main` 的第二个 worktree（1.6G）与冗余 bundle，`git gc` 后 .git 12M → 3.8M；
  代码侧扫描 **0 候选**（冗余资源 0 / 未引用顶层声明 0 / 没调用的 private 成员 0 / 未用 import 0）——
  上一轮扫过后确实没剩什么。分支与备份按「已并入 main 且在 bundle 里」才删，
  `fix3-full-backup` 有一个提交没进 main，保留。
- 调整 仓库 —— `tools/README.md` 补齐 **7 个 ci 脚本缺失的条目**
  （`check_invariants` / `check_switches` / `check_contract` / `check_dead_symbols` /
  `check_release_notes` / `check_disclaimer_sync` / `mutants`）——
  `docs/TOOLS-DOC-RULES.md` §1 写着「没有条目的脚本视为未交付」，这七条一直在漏。

### 优化

- 优化 回归防护 —— 全局；这一轮装了**三层自动化**把「优化引入的回归」从靠人记变成靠机器拦：
  ① **125 条单元测试**（纯逻辑那一半：配置指纹、筛选语义、算价、打码、限速决策、方案 JSON 编解码…）；
  ② **五套静态检查**（`tools/ci/check_invariants.py` 8 条不变量、
  `check_switches.py` 功能开关全链路、`check_contract.py` 宿主契约 164 条、
  `check_dead_symbols.py` 死代码、`check_disclaimer_sync.py` 免责副本同步），
  全接进 CI；
  ③ **变异测试**（`tools/ci/mutants.py`）—— 把每个判据**故意改坏一次**，确认对应的测试**真的会红**。
  动机见 `docs/REVIEW-2026-10.md`：这个项目**每一轮审查都引入了新 bug**，
  而五轮独立复核里**十条 P0/P1 有八条是我自己前一轮修出来的** ——
  「自查」抓不到自己推理链里的漏洞。

- 优化 盯盘列表 —— 智能盯盘；每行都在沿继承链重扫方法与字段（miss 要构造带栈回溯的异常，一条 3~4 级的链
  ≈ 每行 6~8 个异常对象），而且在判「是不是目标列表」之前就把整条参数表物化了一次 ——
  而这个钩子落在所有列表共用的基类上，**非目标列表的每一行也白付**。现在按类缓存解析结果
  （失败也缓存），并改成先判目标再取参。
- 优化 行情筛选 —— 行情市场；筛选面板那一块原先**每个布局回调（即每帧）**都全量重算排行榜行
  （每行 2 次整棵子树查找 + 1 次反射调进宿主 + 2~3 个字符串分配），而同目录另外三个行情功能都有
  幂等快通道、只有它没有。现在按行缓存两个控件的引用（**只缓存视图、不缓存文本** —— 文本随行情变），
  整趟只算一次日志说明，方向不筛时直接返回。
- 优化 筛选重算 —— 策略详情「筛选股票」；全量重算时每项要查 3 次字段表、切 2 次「代码.市场」、
  做 5 次线性查找找类型下标。现在字段每项取一次、字符串只切一次、下标预先算好（**纯重构，判定一字未变**）。
- 优化 安装包体积 —— 只打包中英文资源，去掉依赖库自带的几十种语言。
- 优化 首帧 —— 关于页 NOTICE 读盘移到 IO、设置页任务图标改缓存 + 后台解码、功能页目录分组只算一次。
- 优化 设置页动画 —— 底栏淡入淡出只在跨过阈值时重组一次（原先那 220ms 里每帧读两次动画值）。
- 优化 日志噪音 —— 取数失败的用户可见文案只留结果，根数与候选通道降为 DEBUG。
- 优化 布局回调 —— 行情市场门禁（滚动横幅 / 板块 / 概览三个功能）；三个候选锚点合成**一趟**遍历，并缓存命中的锚点 —— 不在行情页时原先每回调要走 9 次整棵视图树（3 功能 × 3 候选），首页滚动时每帧都在付。
- 优化 布局回调 —— 个股详情页底栏；资源 id 改走进程级缓存（这些名字本来就在进页面时预热过），不再每趟按名字扫十几次资源表。
- 优化 布局回调 —— 首页横幅；先判底栏「首页」选中态再走全树（切走 Tab 后每趟白走一趟千级节点），并缓存那一格。
- 优化 布局回调 —— 每页调度状态；12 张弱表合并成一个状态对象，每帧少两次加锁与表操作，时间戳不再装箱。
- 优化 资源 id —— 命中表按包分表，查表不再每次拼 `"包名/资源名"` 字符串、不再跨包抢同一把锁。
- 优化 列表滚动 —— 策略详情筛选；反射解析结果按类（`getItem` / `data` / 条目字段）与按实例（代码.市场）缓存，原先每行都要沿继承链找一遍方法、每次刷新对全量重扫一遍。
- 优化 列表滚动 —— `getView` 钩子；先判「是不是目标适配器」再取参数，非目标列表不再白物化一次参数表（参数只取第 0 个）。
- 优化 列表滚动 —— 过滤代理的下标换算去掉每行一次装箱。
- 优化 热路径日志 —— 等级判断前置（`GLog.isDebug` / `isInfo`），限速窗口内的每趟布局回调、每次界面改动不再白拼字符串与资源名反查。
- 优化 导航条取色 —— 逐层逐子项量位置复用同一个测量缓冲，不再每层每子项各分配一个 `Rect`。
- 优化 导航条取色 —— 校准预算从「总共 3 次（成功也算）」改成只数连续失败、成功即清零：长驻页面不再约 4 秒后像素校准永久失明，恒失败的窗口照样 3 次熔断。
- 优化 导航条取色 —— `PixelCopy` 瞬时无数据（首帧未渲染完 / 重建 / 转屏）不再计失败、不再白吃 2 秒冷却，改为 300ms 主动重试（上限 10 次、成功清零）；详情页首帧上色从约 2.5–4 秒压到约 1 秒。
- 优化 导航条首帧 —— 加进程级「上次取色」缓存（带深浅标记）：二次进详情页首帧同步上色，不再有约 2.5 秒纯黑窗口；深浅切换后标记不符自动弃用。
- 优化 导航条取色 —— 主题底色一个窗口只解析一次（原先每 250ms 重跑一遍渲染）；取不到的各失败分支补 DEBUG 日志，结构档空手可查根因。
- 优化 取数 —— 出厂方案 JSON 只解析一次（原先每次 decode 都先解析一份做兜底）；行情数据对象构造钩子对同一实例不再重复分配弱引用。
- 优化 自选判定 —— 门面解析对同一个 classLoader 幂等，运行中开关补装不再击穿已解析好的反射缓存。

---

## [3.2.0] — 2026-10-18

本版以界面为主：关于页首屏按 HyperIsland（MIT）重做，「液态玻璃」从顶栏 /
底栏扩成三档体系，桌面图标与仓库 logo 换新；功能页移除搜索，回到纯分类列表。
另含两轮代码审查的中低危清零与一批性能修复。有功能更新（关于页重做、
液态玻璃扩展、开关即时生效），按 `docs/VERSIONING.md` 走次版本
3.1.0 → 3.2.0，`versionCode` 46 → 47。

### 调整 顶栏 —— 一级页各板块

顶栏**只显示居中的标题**，原先那行副标题（「环境概览 / 功能菜单 / …」）不再显示，
但**它撑起的高度保留** —— 否则所有板块的顶部留白都会跳一下。

做法：把原来的 `SmallTopAppBar` 当**高度尺**（`titleColor` / `subtitleColor` 全透明 +
`clearAndSetSemantics {}` 清掉语义，只让它参与测量），真标题叠在它上方（扣掉状态栏 inset 后）居中。
玻璃形态与纯色形态走同一套逻辑，只差 `barColor`（玻璃传透明，纯色传 `surface`）。

> 「透明 + 清语义」是「只当高度尺」的完整做法 —— 光把文字设透明的话，
> 读屏仍会把它念出来，同一行标题会被念两遍。

### 调整 关于页 玻璃底板 —— 关于页

玻璃底板显式关掉投影：库的默认投影（24dp 模糊 / 黑 10%）会被外层 88dp 的离屏层裁在方框内，
只在四个圆角死角露出来，看着像一圈半透明黑。
另外给不带 `shape` 的兜底背景补上圆角 —— API < 31 上 mark 会变成一颗没有圆角的实心方块。

### 调整 图标 —— 桌面图标、仓库 logo 与关于页 mark

logo 换成一笔向右上的弧线加顶端实心箭镞，替换掉原来的涨跌折线。启动器前景层与单色层、
五档位图回退、仓库 `logo.png` / `icon.svg`、GitHub social preview、关于页的 mark 全部
换成同一套坐标（108 网格，弧线外接圆收到 34.2 以避开圆形桌面遮罩）；配色不变。
social preview 的图标改为直接取图标位图的像素，改 logo 只需动 `tools/gen_launcher_icons.py` 一处。

### 调整 关于页 —— 设置 → 关于

首屏按 HyperIsland（MIT）重做：切到本页时顶栏向上滑出，露出铺满状态栏的流动渐变光场；
应用图标换成实心圆角方块挖出上升弧线与箭镞（负空间、浅色渐变），与名称同一色系；
名称下补一行版本号（口号只作 LSPosed 模块简介，不进关于页）。作者卡改用 GitHub 头像并加白色描边，
开源鸣谢补入 Jetpack Compose / Kotlin / HyperIsland 三项，NOTICE 附 MIT 许可全文。

### 调整 贴底弹窗 布局 —— 确认与首次启动同意弹窗

对齐 Miuix 对话框的布局规格（弹窗仍为自绘宿主，不调用 Miuix 组件）：
圆角改为设备屏幕圆角减外边距、下限 32dp 的超椭圆（squircle 连续曲率）；
内容间距改为 24dp 内边距加标题摘要后 12dp 的节奏；宽度上限 420dp
（平板 / 分屏下居中）；非玻璃底色改用页面底色、压暗交给遮罩。

### 调整 开关 动画 —— 各设置页的开关行

自绘开关替换 Miuix 自带开关（外观与交互不变，只换动画手感）：滑块落位由
贴死改为带一次过冲回坐，按压放大与回弹更软，颜色过渡走苹果 easeInOut。
几何、拖动翻转、震动反馈与 Miuix 保持一致。


### 调整 液态玻璃 底栏 —— 设置页开启液态玻璃后的悬浮底栏

玻璃材质与交互全面对齐 Kyant0/AndroidLiquidGlass 演示包的 LiquidBottomTabs：
面板模糊与折射按官方配方（blur 8dp + lens 24dp），新增隐藏染色层与滑块色差折射，
滑块按下时面板微涨、折射加深、高光 / 投影随进度浮现；拖动物理换成阻尼弹簧
（跟手 + 甩动形变），新增跟随按压位置的动态光斑。简约版（玻璃光效关闭）行为不变。

### 调整 功能页 搜索 —— 功能

去掉功能列表顶部的搜索框，页面回到纯「分类 + 开关卡片」，列表从第一个分组标题开始：
不再有输入框、关键词过滤与「没有匹配的功能」空态。原先只喂搜索匹配的
`titleRes` / `summaryRes` 两个元数据字段，连同它们对应的 32 条中英文案一并删除。

### 修复 真机验证收尾 —— G2 运行中补装实测、低危三项与日志计数口径

真机（8.6.0）验证通过：热重载与强停重开两路径装载正常、M4 冷却日志实跑、
G2「运行中补装」实测通过（关 `stock_bar_entry` 重启宿主 → adb 打开 → 钩子当场补装，
无需再重启宿主）。文档口径修正：安装计数按功能类算（14），「功能」页 16 张卡片中
「跳过保存确认」「空数据保存」两个开关由一键配置一并实现。
低危三项：`install` 先绑配置回调再 `open()`，消除注册后到赋值之间的丢推送窗口；
挂桥时顺手清 `trackedWebViews` 死引用；筛选菜单容器归一化前存档 `lp.height`，
还原时按原值放回。

### 调整 法律与仓库 —— 许可纠错、免责补条、reference 移出公开仓库

- NOTICE 事实纠错（libxposed 许可证 GPL-3.0 → Apache-2.0，法律文件不允许错），
  并随 APK 分发（`assets/NOTICE.txt`）；关于页新增「第三方组件声明」二级页渲染全文
- 免责声明补第四条（目标应用升级风险自评）、第八条（年满十八周岁 / 禁止用途清单）、
  第十条（违约与授权终止）、第十一条（适用法律与争议解决）；MarkdownText 加粗渲染
  SemiBold → Bold——「免责条款均已加粗提示」依赖真实视觉强度
- docs/FINDINGS-LOGIN-KICK.md 与 docs/reference/（宿主 Activity 清单、Router 契约表等）
  整体移出公开仓库，本地归档；README / docs 索引 / 各 FEATURE 文档引用同步改口径；
  REVERSE-ENGINEERING 与 reference/README 头部补定位声明
- HttpTransport 的 UA 注释去掉「伪装 / 规避风控」措辞，改为与免责声明一致的中性表述
  （行为不变）

### 优化 第二轮审查性能项 —— 冷却、降频、条件挂载与缓存粒度

症状：策略页高频布局回调每次全树遍历；滚动热路径每行对整份方案 JSON 做 O(n) 哈希、
每行沿继承链全量反射扫描。改法：PageSyncFeature 有实际动作后 1.5 秒冷却（空闲轮
不冷却，入页与重试不过闸）；一级页非玻璃模式不再常驻全屏 layerBackdrop 录制；
AiStareJs 自检周期 500ms → 1500ms、回调先廉价判断再全扫；`ConfigSnapshot.fingerprint`
改构造期缓存；WatchlistFeature 反射 accessor 按类缓存（WeakHashMap，失败也缓存）；
QuoteSession 日 K 会话内 memo 防同会话重复取数。

### 新增 运行中打开开关即时生效（审查高-2）

症状：启动时未启用的功能被永久跳过，运行中打开开关必须重启宿主才生效。
改法：FeatureManager 记录已装功能表，配置变化分发前对「没装过 && 本轮已启用」的
功能就地补装钩子；安装失败从已装表移除，下次配置变化还有机会重试。
README 安装步骤同步改口径（打开开关后无需重启金太阳）。

### 修复 热重载残留、JS 桥越权与滚动热路径（第二轮审查）

症状：热重载后关开关不还原（导航条颜色、隐藏的视图、底栏按钮残留）；
策略详情 Activity 泄漏；旧实例留在 ListView 上的 FilteredAdapter 拆不掉；
页面内第三方脚本可经 `gsaux` 桥驱使原生收栈 / 拉起设置页；INFO 及以上日志
带完整「6位代码.市场号」。
改法：`uninstallAll` 卸钩前先给旧实例分发「全关」快照，走各功能现成的关闭还原
路径，主线程 FIFO 保证旧清理先于新注入；StgStockFilter 跨实例代理识别 +
trackedActivity 改 WeakReference；StockDetailBar 按 keyed tag 扫描孤儿容器自愈；
桥 `saved()` / `manage()` 补价格页 URL 守卫，diag 截断 200 字符 + 限频；
个股代码日志全量脱敏（`300045.1` → `30****.1`）或降 DEBUG。

### 修复 取数校验绕过与全选 / 筛选三处行为缺陷

- HostQuoteSource：代码字段读不到时视为无法校验，降级不用缓存——原实现对
  `cam == null` 放行，宿主改版时会把上一只股票的价格当当前页写入
- StgSelectAll：计数读不到（-1）改为逐行探测，不再把「已全选」点成「全部取消」；
  行点击 wrapper 改「比对 - 重包」，宿主重设监听后不再转发到旧监听器
- FilteredAdapter：`update` 与 `notifyDataSetChanged` 之间越界的 `getView` / `getItem`
  回退原始下标，不再把宿主打崩

### 修复 审查收尾 —— 中危 3 条与低危 10 条全部清零

中危：StockDetailBar detach 按「更多」的原始下标放回（原实现事后才查恒 -1，
把 moreText 追加到盒尾）；一键配置 client 未覆写 `onPageFinished` 时不再误标已挂，
下次遇到还有机会重试；ConfigBackup.exportJson 快照取一次循环用（逐键全表重建
28 次 → 1 次）。低危：保存观察器撤除补 `disarmSkip()`；`ModulePreferences.init`
加 `@Synchronized` 消除并发读到 null 的窗口；LogExporter 的 su 超时先温和
`destroy` 再 `destroyForcibly`；删四处死代码常量与悬空注释等，全部清零。

### 修复 重构与整理 —— 行为零变更（Release 说明里按对象拆条）

超文件拆分两轮：`AppDialog.kt` → AppDialogSpec / AppDialogHost / AppDialogWidgets，
`SettingsActivity.kt` → `Routing.kt` / `Screens.kt`；`StgStockFilterFeature` 拆出
`StgFilterPanelBuild.kt`，`StockDetailBarFeature` 拆出 `StockDetailBarMeasure.kt`；
行情数据模型独立 `core/QuoteModels.kt`；quote 子包字段候选收敛进包内消除向上依赖；
视图树工具上提 util 消除包级循环。文档侧：新增 docs/CODE-RULES.md（编码纪律正本）、
DOC-RULES.md（文档规则）、MAINTENANCE.md（大扫除流程）与 UI-HISTORY.md；
免责声明落成十一条全文（DISCLAIMER.md 单一正本）；tools 公共库抽取与 README 重排；
其余纯文档修正（链接绝对地址、体积口径、失效预案补全等）与 chore（Issue 模板
风险确认、模块简介措辞）从略。

---

## [3.1.0] — 2026-10-17

本版把 3.0.0 之后的改动一次发完 —— `versionCode` 46 此前只在 `main` 上试装，
从未发过 Release，所以对外是 3.0.0 直接到 3.1.0。内容以智能盯盘为主：价格页
「一键配置」，加上盯盘数据卡片拓展、保存后免确认、取值项「最近前高 / 最近前低」、
设置页日志导出。有功能更新（新分区 + 多个新功能与新设置项），按
`docs/VERSIONING.md` 走次版本 3.0.0 → 3.1.0，`versionCode` 45 → 46。

### 增加配置 按钮（智能盯盘 → 价格页一键配置）

智能盯盘的价格页，底部「保存」右边多一个同款**配置**按钮（底色取个股详情页
「买」的 `#FF3A3B`），点一下就按用户搭好的方案把「最新涨到 / 最新跌到」填好，
宿主自己的校验接管（保存键由灰变可点）。方案在模块设置页维护：
功能页新分区「智能盯盘」→ 增加 配置 按钮 → 方案设置。

- **方案自由组合**：涨到 / 跌到各自是「取值项」的有序列表（18 种：实时五价、
  涨停跌停、持仓成本、N 日高低与收盘、MA、±p%、固定价），多值时取最大 /
  取最小 / 取平均；可建多套方案、设默认、排序，默认方案点一下直接套用，
  多方案时从底部升起选择层（含「管理方案…」直达模块设置页）
- **计算在原生侧**（`QuickConfigEngine`）：全程 `BigDecimal`、四舍五入到分、
  涨停幅度按代码前缀与 ST 判定、复权口径 = 不复权；写入前做区间校验
  （`0.01 < 价 < 昨收×1.5` 且涨到 > 跌到），越界整体放弃
- **取数四级降级**：① 宿主自己的行情（`StockInfo` 反射，代码对不上不用）
  → ② 腾讯公开行情（实时 + 320 根日 K，不复权口径，日 K 缓存 5 分钟）
  → ③ 东财公开行情（快照 + 日 K，与腾讯互为备份）
  → ④ 页面上的「最新价:xx」正则兜底；**按通道能力声明降级**（宿主只给快照、
  页面只给最新价），不会锁死一个给不了日 K 的通道；
  任何一项取不到 → 整体放弃并轻提示「取数失败」，绝不写半截值
- **方向校验**（纯展示）：涨到填得比最新价低（或跌到更高）时输入框描边变红
  并提示「涨到应高于最新价」；套用后不自动点「保存」——落库是宿主的动作

| # | 验证项 | 期望 | 结果 |
|---|---|---|---|
| 1 | 进价格页底部三等分 | 重置 / 配置 / 保存 各 360px，配置底色 #FF3A3B | 待真机 |
| 2 | 单方案点配置 | 两框按 30 日高低填入，保存变可用 | 待真机 |
| 3 | 多方案点配置 | 底部升起方案层 + 管理方案… | 待真机 |
| 4 | 「管理方案…」 | 拉起模块 App 直达一键配置页 | 待真机 |
| 5 | 改周期 30 → 60 再套用 | 值按 60 日算 | 待真机 |
| 6 | 断网点配置 | 轻提示取数失败，输入框原值不变 | 待真机 |
| 7 | 关开关 | 按钮与自绘层消失，页面与未装模块一致 | 待真机 |
| 8 | 反复进出价格页 5 次 | 按钮每次都在 | 待真机 |
| 9 | logcat -b crash | com.guosen.android 计数 0 | 待真机 |

> 实现细节与真机契约见 [FEATURE-AISTARE-QUICK-CONFIG](docs/FEATURE-AISTARE-QUICK-CONFIG.md)
> （§10 七项待确认已于本版开发前用探针 v33~v35 全部收口）。

### 说明

- 设置页（模块 App）的二级页自此支持弹层（锚定菜单 + 贴底确认）——
  「一键配置」的方案菜单与删除确认需要，之前二级页没有弹窗需求
- 方案数据存 remote preferences（`aistare_quick_config` 键，JSON），
  备份 / 恢复 / 重置自动带上：重置 = 恢复出厂方案「30 日高低」，
  不会清空方案数据；开关另用 `aistare_quick_enabled` 键
- 持仓成本价（cost）取值项本版按「无数据 → 该项失败 → 整体放弃」处理，
  等有登录环境补侦察后再接宿主持仓数据（见方案文档 §10-5）

### 界面文案：功能名统一成书面术语

按用户口径把卡片上的功能名逐条收敛（纯文案，不动逻辑）：

| 原 | 现 |
|---|---|
| 我的盯盘卡片跳转股票详情页 | 盯盘数据卡片拓展（副标题：点击数据卡片跳转股票详情页） |
| 优化保存按钮 | 优化确定逻辑 |
| 无需确定保存 | 无需确定保存盯盘（二级入口「返回位置」→「保存后返回位置设置」） |
| 染色设置 | 高亮颜色设置（二级页标题同改） |
| 板块只留三项 | 板块显示单行 |
| 市场概览压矮 | 市场概览高度优化 |
| 隐藏理财项 | 隐藏 理财 入口 |
| 隐藏新股申购提醒 | 隐藏 新股申购 弹窗 |
| 手势导航条同色 | 追加副标题「安卓底部小白条吸色取色」 |

规则写进 `docs/NAMING.md`：规则三从「增加 + 内容 + 控件类型」扩成「增加 / 隐藏 + 内容 +
控件类型」，口语直译（压矮 / 染色 / 只留三项）不再拿来当名字。

副标题同一轮收敛（都属「复述标题 / 多余符号」）：

- 「增加 配置 按钮」删掉后半句「为盯盘增加一键配置功能」，只留位置；「方案设置」入口的
  副标题「为 价格 配置 增加自定义方案」整条删除（入口名已说清）。
- 三处副标题去掉「」：「策略详情多选栏取消按钮左边」「详情页底栏自选与更多之间」
  「首页快捷入口下方那条」。
- 「隐藏横幅」→「隐藏 横幅」、「隐藏滚动横幅与快捷入口」→「隐藏 滚动横幅与快捷入口」
  （动词后统一半角空格）。
- 「在数据为空时依旧可以保存」→「涨到跌到都空着也能保存」；
  「改为轻提示并自动返回」→「保存后轻提示自动返回」；「策略详情点击股票直接跳转详情页」
  →「策略详情点击股票跳转详情页」。
- 滑动设置页：「左右滑动切换股票」→「切换股票」（分组标题「左右滑动」已说）；
  「在多配置下弹出选择方案弹窗」→「多套方案时弹出选择方案弹窗」。
- 设置页数据管理：「备份模块配置 / 恢复模块」→「备份配置 / 恢复配置」（「重置模块」不动，
  它真作用于整个模块）；重置确认弹窗正文「重置模块配置后所有数据将会删除！」→
  「重置后模块内的全部配置将被删除！」（原句把「重置模块配置后」连读成一个词）。

### 盯盘数据卡片拓展（我的盯盘：卡片跳转股票详情页）

「智能盯盘」分区新增开关（**默认关**）：盯盘列表里的卡片（股票名 + 提醒描述 +
右下角编辑 / 删除）原本没有任何通往个股详情页的入口，打开后**点卡片空白处直接进
该股的个股详情页**。界面不加任何元素 —— 卡片只是从不可点变成可点；右下角
「编辑 / 删除」是可点击子视图、先消费点击，行为原样；上方股票名行也不碰。

代码与市场号优先取自宿主数据 `MyStareItem.codeAndMarket`（`688592.2` / `000001.1`）；
拿不到才从 6 位代码前缀猜市场，且只认沪 / 深两种 —— 北交所等市场号没实测过，
**宁可不跳也不跳错**。
只接管「我的盯盘」页签的列表，「今日提醒」不受影响。

### 取值项：最近前高 / 最近前低

「添加取值项」里新增两项（区间分组，无参数）：

- **最近前高** = 离今天最近的那个「顶」，且还没被今天突破。三个条件缺一不可：
  ① 创新高（高点 ≥ 前一天）；② 之后回落（高点 ≥ 后一天）；③ 高于今日最高。前低三项反向。
- 口径演进（四版，留档别再改回去）：① 全历史极值 —— 茅台给 2627.88，永远不触发；
  ② 左右各 5 根确认的波段峰 —— 左侧一卡，中芯 9-30 的 118.18 被 9-22 的 125.61 顶掉；
  ③ 「高于其后所有高点」—— 中芯给 105.81，可它比前一天的 107.44 还低，只是下跌途中的
  反弹，不是顶（用户原话）；④ 现在的「最近局部顶」。实测：中芯 **118.18**（09-30）、
  茅台 **1338.86**（09-04）、平安银行 **11.89**（10-09）。
- 今天就是历史最高（上方一个顶都没有）时**判失败**，绝不退回历史极值编一个低于现价的数。
- **最新那一根 K 线不参与候选**：它是「今日最高」的基准，还没被后一根确认，不算已经形成的顶。
  所以中芯国际给 118.18（09-30）而不是 10-16 盘中的 105.00，平安银行给 11.89（10-09）
  而不是 10-16 盘中的 11.63 —— 若哪天要「把当日最高也算一个前高」，改这一个循环起点即可，
  但那会让「涨到」等于今天的最高价，失去意义。
- 为此日 K 改成**按需请求根数**：这两项要 2000 根（腾讯上限，约 8 年），普通项仍 320；
  不足 2000 根不再判失败（次新股有多少算多少，够不够由各项口径自己判）。
- 含这两项的方案把价格上限放宽到 `昨收 × 5`（深度回撤之前的前高可能离现价很远，1.5 倍会误杀）。
- **界面名称与口径归位**（收口时发现）：中途改「历史极值」时文案跟着改成了「历史前高/前低」，
  回退代码时漏改回来了 —— 中文文案现在与英文（Nearest high/low）、目录注释、方案文档一致，
  都是「最近前高 / 最近前低」。

### 智能盯盘：保存后免确认 + 配置按钮二级设置

两个开关，都在「智能盯盘」分区，**默认值都是「保持宿主原样」**：

- **「配置并保存」只注入价格页**（用户 2026-10-17 反馈：涨跌幅 / 换手率页也有这个按钮）：
  盯盘策略下各页签是**不同路径**（`/setStrategy/1` 价格、`/2` 涨跌幅、`/12` 换手率…），
  原来只匹配 `/earlywarning/setStrategy` 前缀，等于把所有页签都注入了。
  现在判据收紧到「带页签号 `/1` 且后面是结束 / `?` / `#` / `/`」（避免 `/12` 被 `/1` 误命中），
  注入与 `apply` 的 URL 守卫都换成 `isPricePage()`。
- **保存后立即返回 + 原生提示**（用户 2026-10-17 第二轮反馈）：点保存成功那一刻页面**当场收掉**，
  提示改用 **安卓原生 Toast**（原来是页面里自绘的 HTML 轻提示，页面一关就没了，只能等 1.2 秒）。
  「取数失败」也一并改成原生 Toast。
- **没从个股详情页进来时，保存后自己拉起一个**（用户 2026-10-17 反馈「有时候返回会回到主页」）：
  「返回个股详情页」原来只是「把叠在上面的智能盯盘页面全收掉」——从详情页底栏进来的，
  收完自然是详情页；但从首页「智能盯盘」→ 创建 → 价格 进来的，栈里根本没有详情页，
  收完就掉到主页。现在先看栈里有没有 `StockFragAct`，没有就按行情侧契约
  （`action=quotes.stockDetail` + `adapter_key.stockInfo`，单只 `IntentStockInfo(code, market)`）
  自己拉起该股详情页，再收旧页面；栈里已有时不重复拉起。
- **返回不再一跳一跳**：原来逐层 `finish`（每层等 450ms），用户能看见「先回智能盯盘、再回详情页」；
  现在把这一族页面**一次性**全收掉，只看到最终落点。
- **两颗箭头改成同一颗 chevron**（用户连续四轮反馈：不对齐 → 厚度不一样 → 右箭头太高）：
  根因是**臂长差 1.6 倍** —— Miuix 原路径（10×16 视口）的 › 臂长 9.65dp，而 ⌄ 只有 5.87dp，
  摆在同一页就是「右箭头比下箭头大一圈」；而缩放下箭头的路径又会连笔画一起缩（0.69dp）。
  现在两个都用 `strokedIconOf` 自绘同一颗 chevron（斜率 47°、描边 1.4dp、臂长 5.9dp），
  只差方向：› 墨迹 5.7×10.1dp、⌄ 墨迹 9.5×5.8dp，墨迹面积 59 vs 55dp²、中心同列
  （实测 cx 都是 986.5，⋮ 与 › 的 cy 都是 485.5）。
- **无需确定保存盯盘**（新功能开关，默认关）：打开后，价格页保存成功不再弹「保存成功！」
  那种要手点的确认弹窗 —— 弹窗会被 JS 藏掉，换成一条「保存成功」轻提示，1.2 秒后
  自动收页面。点「配置并保存」和点宿主自己的「保存」都算。
  - 配套二级页「保存后返回位置设置」：**保存后返回个股详情页**，默认开。
    关掉 = 只回上一页（策略列表）；打开 = 把叠在上面的智能盯盘系列页面逐个收掉，
    直到个股详情页。开关关着时这一页不影响任何行为。
- **配置按钮设置**（「增加 配置 按钮」下的第二个二级入口，与「方案设置」并列）：
  **在多配置下弹出选择方案弹窗**，默认开。关掉后多套方案也不再弹选择层，
  直接用默认方案（`defaultId`）—— 少一步点击。

实测（魅族 20 / 金太阳 8.6.0）：免确认路径 `fill → save → skip: saved → 收页面`；
`返回个股详情页` 开 = 收掉整个智能盯盘栈、关 = 停在策略列表；选择层关掉后
`schemes=2 pick=false` 直接套默认方案。

### 智能盯盘：取数稳定性（修「经常取不到数据」）

点「配置并保存」经常弹「取数失败」。问题不在接口本身（今天实测腾讯/东财都正常，
2000 根日 K 也就 0.2 秒），而在取数层自己的三处逻辑：

- **通道锁定把不同能力的通道当成一回事（主因）**：旧实现「第一个给出数据的通道全程锁定」。
  从个股详情页进价格页时宿主 `StockInfo` 缓存命中，快照把通道锁在 **host**，
  而 host 按设计给不了日 K（日 K 入口未确认）—— **默认方案「30 日高低」100% 失败**，
  从「我的盯盘」列表进则一切正常，这就是「有时行有时不行」的来源。
  现在通道按能力声明 `supportsSnapshot` / `supportsKline`，取快照优先挑「两样都能给」的，
  同通道优先但**失败继续降级**。
- **日 K 缓存等于没有**：`PublicQuoteSource` 每次点击都 new 一个，5 分钟缓存命中率恒为 0，
  连点两下就是两次 100 多 KB 的请求。现在取数源是持久实例（`QuoteFetcher` 持有）。
- **HTTP 少了一层皮**：新增 `HttpTransport` —— 判状态码（4xx/5xx 分得清、原因进日志）、
  可恢复错误重试一次、连接/读超时分离（快照 4+5 秒、日 K 4+8 秒）、响应体封顶 4 MB、
  显式 `disconnect()`。腾讯快照接口是 **GBK**，旧代码按 UTF-8 解，名称一直是乱码
  （数字没事，但 ST 判定失效 → 涨停价会算错 5%/10%）。
- **按需取数**：方案里没有实时项就不打快照接口；`historyHigh/Low` 例外 ——
  它们要用现价判断波段点在现价上方还是下方（旧实现没算这一条，取到的是「最近的一个
  波段点」而不是「现价上方最近的前高」）。
- **新增东财作为第二家公开行情**（`EastmoneyQuoteSource`）：腾讯是唯一外部依赖，
  它限流/抽风时至少还有一家能给日 K。带 `fltt=2`（价格直接是元）、`fqt=0`（不复权）、
  代码回显校验与价位合理性校验。
- **停牌/集合竞价前不再整份判死**：`latest = 0.00` 时快照仍返回（latest 给 null），
  只依赖昨收的取值项（涨停价、昨收 ±p%）照常可用；日 K 里的 `"-"` 脏行直接跳过，
  不会一根坏数据连带把 250 根的历史项全判死。
- **点击有响应兜底**：抓页面文本的 `evaluateJavascript` 回调不保证回来，
  现在 1.5 秒没回来就按「无页面文本」继续取数，不再表现为「点了没反应」。
- **失败日志能定位**：失败时一行写清 `快照=… 日K=… 涨到槽=… 跌到槽=…`，
  一眼区分「没取到数」和「取到了但被区间校验挡住」。

### 取值项口径对拍：涨跌停与 ±p% 修正（332 项全绿）

把仓库里的 `QuickConfigEngine.kt` 原文件放到 JVM 上，喂 10 只真实股票（主板/创业板/
科创板/北交所/ST/指数，各 2000 根日 K）逐项对拍，共 332 项。修掉两处**算错值**：

- **ST 涨跌停全套错**（旧表：主板 ST 5%、创业板/科创板 ST 12%）：
  沪深主板风险警示股票涨跌幅 **2026-07-06 起已由 5% 调整为 10%**（与主板普通股一致，
  交易所正式公告）；12% 从来不是涨跌幅——那是「ST 连续三日偏离 ±12%」的**异常波动**
  监控指标，当年抄串了；创业板/科创板 ST 一直是 20%。实测 *ST起步 603557 昨收 2.99 →
  涨停 3.29（10%，旧表算 3.14）；*ST开元 300338 昨收 2.68 → 涨停 3.22（20%，旧表 3.00）。
  **修法分两层**：① 涨跌停价**优先取行情接口的官方字段**（腾讯 47/48、东财 f51/f52，
  快照新增 `limitUp/limitDown/noPriceLimit`，接口返回 -1 的新股/退市整理/停牌判失败
  而不是编名义价）；② 兜底表（DOM 通道才用）重写为只按板块前缀（主板 10%、创/科 20%、
  北交所 30%，补上 920 新代码段与 689 CDR），ST 不再单列。
- **`最新价 −p%` 少一分钱**：`BigDecimal(Double)` 直接装 0.95 的 double
  （0.9499999…），11.50 × 0.95 = 10.9249… → HALF_UP 进成 10.92（应为 10.93）；
  `最新价 +p%` 因为 1.05 恰好向上偏没露馅。改 `BigDecimal.valueOf`（走最短十进制
  表示，"0.95" 即精确 0.95）——方案文档「绝不用 Double 乘」的红线说的就是这个。
- 对拍确认无恙的：今日最高/最低（快照与日 K 最后一根同口径）、N 日极值/均线
  （7 个周期全对）、最近前高/前低（波段判定与独立实现一致，茅台 1338.86/1228.10，
  且站对现价两侧）、剔今日、固定价、整体套用与 1.5 倍上限拦截。
- 顺带：`QuoteSession.dailyKline` 对「只回个位数 K 线」的通道（北交所在腾讯只有 1 根）
  不再当成功，换下一家，全都不足时交出最长的一份。

### 方案设置：周期选择器、✕、删除过渡与弹窗滚动条

- **周期选择器改成「30 日 ▾」胶囊**：原来是主色纯文字 + 一颗孤零零的细箭头直接摆在行尾，
  跟一行说明没区别，「点哪儿能弹目录」全靠猜。现在包成胶囊（主色 10% 淡底 + 圆角 +
  主色文字与箭头），形态上就是下拉选择；**取值与交互一个没动** —— 仍 7 个周期、
  仍由整行点击弹同一个锚定菜单。
- **✕ 重画并归位**：24dp 填充 `Close`（笔画约 2dp）→ **16dp 描边叉**（叉身 10.4dp、
  1.4dp 圆头），与 1.25dp 的细箭头同一量级；中心从「40dp 盒子正中」挪到**距行右缘
  10dp**，与 20dp 宽、齐右缘的箭头共用一条中线（真机实测中心 972.0 vs 972.5）。
  顺带补 `align(CenterVertically)` —— `endActions` 的 Row 默认是 Top 对齐。
- **删除方案的过渡不再闪黑**：删掉之后三级页还要滑走 300ms，而那一刻方案已经是 null，
  原来会先把内容清空（深色主题下就是一片纯黑）再滑出去。现在留一份**最后非空的快照**
  继续渲染，滑走的是一张完整页面；退出期间禁止再写配置（`alive` 判据）。
  录屏逐帧核对：弹窗遮罩淡出 → 页面带内容右滑 → 列表页在下面，无空白帧。
- **弹窗指示条**：改成**常驻**（原来只在 `isScrollInProgress` 时淡入，用户根本不知道
  还能滚）；颜色由 70% 压到 **18%**（Miuix 亮色下 `onSurfaceVariantSummary` 近乎纯黑，
  真机取色：卡片 245 → 条子 200）；上下留白 8 → **16dp**，不再压在 28dp 圆角的弧线上。
- **方案列表行的 ⋮ 与箭头没在一条中线上**：`endActions` 的 Row 默认 **Top** 对齐 ——
  ⋮ 在自己的 `IconButton`（40dp 高）里居中，而 12.5dp 高的箭头贴在顶边，实测中心差
  12.5dp（⋮ 511.5 / › 477.0）。整簇收进一个 `align(CenterVertically)` 的 Row 后
  511.5 / 511.0，与行文本同一条中线。单子节点的行不受影响（行高就等于那颗箭头）。
- **删除中间的方案会「跳一下」**：删掉第 2 个方案时，第 3 行的节点按**位置**顶进了
  第 2 行那个正在收起的 `AnimatedVisibility` 里 —— 它那半程过渡被反着播了一遍，看着
  就是「收起来之后下面又跳出来一下」；取值项列表同一个根因（同一个 `forEach` 没有
  行级 `key`）。现在两处都按行标识拆开（方案按 id、取值项按行标识），并且改成
  **动画收完才写配置**（`MutableTransitionState.currentState` 翻到目标值那一刻，
  带 500ms 上限兜底），不再靠「睡 220ms 再删」跟动画帧对齐。
- **弹窗过长**：指示条原来用 `fillMaxHeight()`，**参与测量**把卡片顶到 45% 高度上限 ——
  7 个周期的菜单只有 329dp 内容却被撑成 390dp、底部白一大截。改用 `matchParentSize()`
  后卡片贴合内容（实测 390 → 328dp）。

### 全 App 箭头统一 + 主题过渡遮罩残留

- **箭头统一**（用户反馈「深浅不跟亮暗色、比旁边那颗小、还对不齐」）：真因是 Miuix
  `ArrowPreference` 自带的那颗箭头走 `Image(colorFilter = ColorFilter.tint(...))` ——
  **画笔记账层**的染色，和早前那批图标一样在本机不生效，于是库里所有箭头**永远是黑的**
  （不跟亮暗色走），而自绘的箭头是正常主题色 → 两套摆在一起就不像一家。
  现在 App 内**所有箭头都自绘**（`Widgets.ArrowRightIcon` / `DownArrowIcon`，同一根
  Miuix `ArrowRight` 路径的两种朝向，都走图层染色）：
  - 14 处 `ArrowPreference` 全部换成 `BasicComponent + ArrowRightIcon(...)`；
  - 朝下的那颗从 Material 粗箭头换成 Miuix 细笔画（16×10 视口转 90°），声明尺寸
    放大到 20×12.5dp ——「V」比「>」显小，尺寸放大才和右箭头一样有份量；
  - 右缘与库里的箭头对齐（右端落在同一列），禁用态用 `disabledOnSecondaryVariant`。
- **主题过渡遮罩残留在屏幕上**（真机抓到）：切完主题整个界面被压暗到重启才恢复。
  根因是那层「旧配色遮罩」靠一条可取消的 `Animatable.animateTo` 淡出，
  过渡途中效果被重启（连续切主题 / 重组取消）就停在半透明处。现在用
  `try/finally + NonCancellable` 兜一次收尾，遮罩绝不会留在屏幕上。

### 日志：分组按新形态装回，只留「等级」与「导出」

3.1.0 的「日志」分组（等级 + 模块内查看页）先被整体删过一次，随后按新形态装回 ——
**模块里不再看日志**，分组只剩两行：

- **日志等级**：锚定单选（关闭 / 错误 / 信息 / 调试），行副标题就是当前值。模块 App
  当场生效，目标进程等框架推来配置后跟着改（不用重启金太阳）；选「关闭」时顺带清掉
  落盘历史 —— 沿用 2.17.3 的语义，等级只拦新日志，不给清旧的看起来就像开关没生效。
- **导出日志**：SAF 存一份纯文本，抬头是模块版本 / 设备 / 当前等级，正文两节 ——
  「模块 App 进程」读本机 `filesDir/logs/gsauxiliary.log`（512 KB 滚动、留一份 `.1`），
  「目标进程」读 LSPosed `/data/adb/lspd/log`（**先直读、取不到再 `su -c`**，20 秒超时、
  首次弹一次授权），每进程最多 3000 行。目标进程那段没取到也照样出文件，原因写在该节
  抬头，提示语分「已导出」/「已导出（目标进程日志未取到）」两种。
- 已删的旧物没有回来：`ui/LogViewer.kt`、`Route.LogViewer`、`GLog` 的内存环形缓冲。
  看内容靠导出文件或 adb。

### 一键配置：又一轮 14 项细节（弹窗、箭头、动画、默认值）

- **判断类**：槽里只剩一个取值项时**整颗 ✕ 不画**；「设为默认」在只剩一套方案时置灰
  不可点；方案 ⋮ 菜单里「点了也没变化」的项（已是默认 / 已在首尾 / 只剩一套）统一置灰
  不可点（`ChoiceDialogSpec.disabledIndices`）。
- **弹窗**：锚定菜单最大高度 60% → **45%**；选项列表右侧加**滚动时才出现**的指示条
  （自己画：miuix 0.9.3 没有给 `verticalScroll` 容器用的滚动条）。
- **动画**：取值项增 / 删各补一段过渡（展开-收缩 + 淡入淡出），二级页方案的删除也补上。
  关键坑：`AnimatedVisibility(visible = false)` **首次挂载**时不会播退出动画 ——
  按状态分三条分支写就等于「删除时节点新建、动画不跑」，必须**常驻一个节点、只翻
  `visible`**（见 QuickConfigScreen 的注释）。
- **箭头语义**：会呼出弹窗的行（主题设置 / 语言 / 日志等级 / 聚合方式 / 周期 / 提醒时效）
  由朝右箭头改**朝下**（`DownArrowIcon`）—— 朝右是「进入下一级」的意思，会误导；
  备份 / 恢复 / 重置 / 导出这些动作行保持朝右。取值项行的 ✕ 因此也回到了
  **贴着行尾**那一列（原来被组件自带的箭头挤到左边，和上一行的 ✕ 对不齐）。
- **默认值可关**：编辑页「设为默认」开关支持关掉，关掉后默认位置交回**上一个默认方案**
  （进程内记着；它没了就退回列表里第一个别的方案），任何路径都保证有一套默认。
- **数字输入框**加常驻描边（框里底色与卡片同色，不加边看不出能点能输）。
- **文案**：取值项名里的 `+p%` / `−p%` 改成大写 `+P%` / `−P%`；「增加 配置 按钮」的
  副标题改为「盯盘价格页保存按钮右侧，为盯盘增加一键配置功能」；二级页标题
  「一键配置」→ **「方案设置」**（与入口同名）。
- **删除闪退的真凶找到了**：3.1.0 的上移/下移写入缺陷会让**同一个 id 在列表里出现两次**，
  再删其中一条时 `filter { it.id != id }` 得到空表、`rest.first()` 抛
  NoSuchElementException。修法三处：解析层**丢弃重复 id**（老配置自愈）、删除前
  `rest.isEmpty()` 早退、外部用 `firstOrNull`。
- **打开速度 / 入场动画**：`shownSub` / `shownEdit` 改到**组合期**就位（原来放在
  `LaunchedEffect` 里会晚一帧，进入时先空一帧）；退场判据从「进度 > 0」改成
  「该层还在不在」—— 入场刚起步时按返回，原来会直接销毁那一层，看着就是
  「按返回时入场动画凭空消失」。另外：二级页的缩放层只在真的需要缩时才挂（少一张
  全屏离屏图层）、二级页内容只在弹窗打开时才录 backdrop（平时不再每帧多录一张全屏）。

### 一键配置：二级 / 三级页重排与十三项修复

### 排版与文案

- **二级页**：方案行换 Miuix `ArrowPreference`（预览进副标题、行尾自带箭头），
  行尾 ⋮ 换真 `IconButton`（触控目标不再是两颗字符）；「新建方案」换主色 +
  加号图标行；**底部的「取值项说明」整组与那句口径脚注一起删掉** —— 18 个取值项
  按分组平铺比方案列表还长，而那些名字在编辑页「添加取值项」的弹层里本来就有。
- **三级页**：名称 / 聚合 / 周期项 / 提醒时效 / 删除方案统一走 Miuix 组件，
  当前值进副标题；取值项删除换 `IconButton`，添加取值项换主色加号行。
  「提醒时效」补上自己的分组标题（原来一张裸卡夹在「最新跌到」卡后面，
  看着像跌到槽的一部分）。
- **功能页**：「方案设置」入口补副标题「为 价格 配置 增加自定义方案」。

### 方案命名

- 出厂方案名 `30日高低` → **`默认方案`**（老配置里的名字不会自动改，
  需要「重置模块」恢复出厂方案或手动改名）。
- 新建方案依次命名 **`新建方案1` / `新建方案2`**（原来新建的都叫「反弹 ±5%」）。
  序号取第一个没被占用的正整数，删掉中间某个再加会补进空出来的号。

### 修掉的缺陷

- **三级页的可预测返回动画看着像回一级页**：二级、三级原来共用一条滑动进度，
  手势把整层二级页往右推、底下露出首页。现在两层各一条进度，三级页是二级页
  盒子里的兄弟节点，手势只推最上面那层。
- **锚定菜单错位**：点第一行的 ⋮ 菜单从最后一行弹出、点「聚合」菜单贴在
  「添加取值项」上 —— 锚点从共享变量改为每个触发控件自己 `remember` 一份。
- **上移 / 下移把方案弄丢**：原来是
  `list[index-1] = data.schemes[index].also { list[index] = it }`，`also` 收到的是
  同一个对象，两个位置都成了「第二个方案」，第一个被覆盖。改成
  `list.add(index ± 1, list.removeAt(index))`。
- **点击输入框后点外部不失焦**：二级页没有一级页那份「点空白处清焦点」的兜底，
  现在补上（方案名称 / 数值输入的键盘都会随手收起）。
- **⋮ 菜单与「主题 / 语言」弹窗材质不一致**：二级页的弹窗宿主原来写死纯色卡片，
  现在跟随「液态玻璃」总开关（二级页也把自己的内容录进 backdrop 图层）。
- **取值项弹窗高到接近满屏**：锚定菜单加最大高度（屏幕 60%），超出部分由
  选项列表自己滚动。
- **删掉最后一个取值项会让三级页变空**：空槽写进 JSON 会被解析层当成坏数据
  丢弃（连带整条方案），表现为「删一下就崩」。现在一个槽至少保留一个取值项，
  只剩一项时行尾的 ✕ 置灰。
- **删除方案后停在空白的三级页**：删完直接退回方案列表（原来要自己按返回）。
- **新建方案没有出现动画**：新方案那一行从 0 高度展开 + 淡入。
- **默认徽标偏上**：它所在的 `endActions` 行默认是顶对齐，补
  `align(CenterVertically)`。
- **弹窗里的配置写入改成「关闭之后再落」**：菜单 / 确认弹窗的 `onClick` 里原来是
  `dismiss()` 紧跟着写配置，`commit()` 同步回调订阅方、当场重组，而弹窗的收起动画
  还在跑 —— 正是 `ModulePreferences.editDeferred` 注释里记的那条崩溃根因（用户报的
  「⋮ → 删除方案闪退」）。现在 `DialogController.dismiss { 动作 }` 把动作排到
  `finishDismiss()` 之后再执行。
- **图标染色失效（一堆图标是黑的）**：`Icon(imageVector, tint = ...)` /
  `Image(colorFilter = ColorFilter.tint(...))` 这条**画笔记账层**的染色在本机
  不生效（魅族 20 / Android 16，debug 与 release 都复现，改 `Color.Red` 也是黑的），
  图标一律画成 `AppIcons` 里的占位黑。新增 `Widgets.TintedIcon`，改走 miuix
  `Icon(painter, tint = ColorProducer, ...)` 那条 **GraphicsLayer 染色**路径。
  受影响并已修：方案行的 ⋮、取值项行的 ✕、两处「添加 / 新建」的加号，
  以及**概览状态卡那个「绿对勾」**——它自 3.x 起一直画成一块黑水印。

### 使用前须知（首次启动）弹窗

- **点「免责声明」没跳全文，反而把勾选上了**：点击判定挂在整行上，落点却直接
  喂给了文字自己的命中测试（`getOffsetForPosition`）—— 中间隔着「行内边距 4dp +
  复选框 20dp + 间距 10dp」这一段，整段文字等于被凭空右移约两个字宽，点在链接
  中间 / 右侧时算出的字符 offset 已经越过链接区间，被判成「点的是空白」。
  现在行与文字各记一份窗口矩形，点击时先把落点换算回文字自己的坐标系再判定，
  点「免责声明」正常跳到免责声明二级页。
- **副标题收短到三行**：收在「感谢理解与支持」—— 勾选框与按钮就在正下方，不必再用
  文字复述「点击『同意』后 即可使用」；另补回「请勿用于任何商业用途」（少了它第三行
  只剩半句，真机实测），现在三行约 21 / 20 / 12 字位。
- **按钮文案「同意」→「确定」**（英文 `Agree` → `Confirm`）。

### README

- 简介重写：直接说清「不修改金太阳的数据，也不修改服务端数据」，删掉 root / LSPosed
  前置说明与「首次启用才需要第 4 步」「升级后框架自动热重载」两句；安装第 1 步去掉
  开头的「到」。
- 反馈里的日志指引改为「设置 → 日志 → 导出日志」优先（一键出两个进程的日志，直接发
  文件），并分列模块 App 进程（logcat）与目标进程（LSPosed `/data/adb/lspd/log`）的
  两种抓法。

### 收尾大扫除（维护流程成文）

- 新增 `docs/MAINTENANCE.md`：一次大扫除做哪四层（磁盘垃圾 / 死代码 / 文档一致性 /
  配置约定）、每层的判据与命令、误报表、**红线**（签名、发布链路、逆向结论、`assets/`
  源图不动），以及收尾清单与汇报口径。以后一句话「做一次大扫除」即可按文档执行。
- 新增 `tools/hygiene.py`：未引用资源 / 无人引用的顶层声明 / 未调用的 private 成员 /
  未使用的 import / 磁盘垃圾五条只读扫描，**只报候选、不删东西**。
- 顺手清掉的死代码：`AppIcons.iconOf`（图标统一到 `Widgets` 之后没人调用的 40 行
  builder）、`HostQuoteSource.stockInfoClass`（构造函数里加载一次、从不读，随之去掉
  那个只给它用的 `classLoader` 参数）、5 条未使用的 import。
- 磁盘：仓库 458M → 110M，`.work/` 268M → 1.7M（宿主 H5 缓存与解包产物、历史截图、
  9 个旧 APK 一并清掉；`.work/lsposed-repo`、`log.mark`、`wifi_serial` 保留）。
- `tools/README.md` 里「`.work/` 可以随时整体删」改成与红线一致的说法。

## [2.18.0] — 2026-10-16

两件事：设置页移除「热重载目标进程」；备份 / 日志导出文件的前缀统一更名。
有功能增删（设置页少了「框架操作」分组），按 `docs/VERSIONING.md` 走次版本
+0.1.0（2.17.3 的补丁位归零），`versionCode` 严格 +1。

### 设置页移除「热重载目标进程」

「框架操作」分组里只有这一个按钮，整个分组随之消失：

- 它只是个**手动触发**入口，日常用不上 —— 模块 APK 升级时框架会**自动**热重载
  目标进程（`module.prop` 的 `autoHotReload=true` + `GszxModule.onHotReloaded`
  重装钩子），这条能力链原样保留；
- 顺带把 libxposed service 的类型（`HotReloadResult` / `HookedTarget` /
  `XposedService`）从界面层请了出去 —— 此前 SettingsTab 为了这一个按钮拖了
  一串框架类型进来；
- 十一条不再使用的文案（按钮标题 / 摘要 / 八种结果反馈 / 分组标题）从
  `strings.xml`（中 / 英）删除。

### 导出文件前缀更名 `gszx-` → `gsauxiliary-`

备份与日志导出的默认文件名前缀由项目代号 `gszx-` 改为应用名 `gsauxiliary-`，
一眼能认出文件是谁家的：

- 备份：`gsauxiliary-backup-20261016-215939.json`
- 日志：`gsauxiliary-log-20261016-224812.txt`（「复制」的剪贴板标签同步更名）

备份 JSON **内部**的格式标识（`ConfigBackup.FORMAT = "gszx-config"`）**不改**
—— 改了会让旧备份文件的格式校验失败，恢复功能就断了。

## [2.17.3] — 2026-10-16

修复「日志输出等级」开关不生效的问题。无功能更新（纯缺陷修复），按 `docs/VERSIONING.md`
走补丁版本 +0.0.1。

### 日志等级开关真的关得住日志了

**症状**：设置页把「日志输出等级」切到「关闭」，「查看日志」里的日志照记不误；
切回「调试」等档位，行为也没见变化 —— 开关开了关了都不影响记录。

**根因**（两处叠加，都属于模块 App 进程）：

1. **启动期的日志抢在等级应用之前落缓冲。** `GszxApp.onCreate` 里
   `applyLogLevel()` 排在 `ModulePreferences.init()` 之后，而后者经
   `FrameworkBridge.addListener` 的「立即回调一次当前状态」同步触发了
   「配置后端 = LOCAL（框架未连接…）」这条警告 —— 此刻 `GLog.level` 还是默认
   INFO，这条日志**无论用户把等级设成什么都必然记录**。表现就是：哪怕选了
   「关闭」，每次打开模块 App 都会新增一条日志。
2. **历史日志让人误判。** 等级只拦新日志，缓冲里已有的记录全数保留；切到
   「关闭」再打开「查看日志」，仍是满屏旧日志，看起来就像开关没生效。

**改法**：

- `FrameworkBridge.addListener` 的「回调当前状态」从同步调用改为 **post 到主线程**
  —— 订阅方（`GszxApp`）在 `onCreate` 里的收尾初始化（应用日志等级）先跑完，
  回调里的日志才会发出，从此被等级正确过滤；
- `GszxApp.onCreate` 顺序调整：`applyLogLevel()` 提到 `FrameworkBridge.init()`
  之前，等级应用先于一切会产生日志的初始化；
- 设置页把等级选成「关闭」时**顺带清空日志缓冲** ——「关闭 = 不再记录」的直观
  语义就是从现在起是空的（缓冲本来只存内存、进程被杀即失，不金贵）。

目标进程侧无需改动：`GszxModule.install()` 读 `snapshot.logLevel`、配置推送时
`onChanged` 更新等级，这条链本来就是通的。

**验证**：设置「关闭」→ 杀掉模块 App 重开 → 「查看日志」应为空且不再新增；
选回「信息」后新日志恢复记录。

## [2.17.2] — 2026-10-16

无功能更新（纯界面修正 + 规范文档），按 `docs/VERSIONING.md` 走补丁版本 +0.0.1。**本版本只入库、未构建发版。**

### 二级菜单副标题清干净

2.17.1 清的是功能**卡片**上的副标题，二级菜单里还剩了漏网之鱼。「滑动设置」页的
开关挂着**两行**说明 —— 开关自己的动态说明（开：「在个股详情页左右滑动，切换策略
内的其它股票」/ 关：「只显示当前这一只，不能左右滑动」，都是标题「左右滑动切换股票」
的展开写法）+ 卡片底的补充说明（「与行情、自选列表点进去的效果一致」，讲的是实现
效果，属于 NAMING 规则里「不写机制与后果」那一类）。现在**全部删掉**：页面上只剩
分组标题「左右滑动」+ 开关「左右滑动切换股票」，一行是一行。

「染色设置」页跟进：开关的钩子目标行（`AIStkStgDetailAct · tv_item_stk_name`）删掉
—— 类名 / 控件 ID 是开发者才看得懂的东西；页首与页面标题逐字重复的「染色设置」
分组标题一并删掉。高亮颜色卡里随选中色变化的说明行（「琥珀黄：与原版行情页黄名
完全一致」这类）、效果预览卡底的口径说明（「只改名字颜色，涨跌幅不变」）也删了
—— 用户反馈没啥用：颜色名已经写在色块下面，预览的色差本身就摆在眼前。
`preset_color_descriptions` 数组随之清空。

一级页面「滑动设置」入口的副标题（「左右滑动换股」）一并删掉 —— 入口名已经说清
进去做什么，按 `docs/NAMING.md` §3 的规矩不写。

### 关于页去掉开发者向字段

关于页是面向用户的页面，上面却摆着「技术细节」一整组（Hook 入口 / 挂钩点 /
判定依据 / 名称控件 ID / 配置通道），外加「作用范围 com.guosen.android」「目标
框架 LSPosed · 现代 Xposed API 102」—— 用户看不懂，也不会用到。全部请出界面：

- **删**：技术细节整组、作用范围、目标框架、模块名称（与顶栏标题重复）、
  模块版本（概览页已有，同一个信息不在两页各摆一遍）；
- **留**：开发者、GitHub / 项目仓库、开源鸣谢、免责声明；
- 技术档案不丢：`docs/ARCHITECTURE.md`、`docs/HOOK-NOTES.md`、
  `docs/REVERSE-ENGINEERING.md` 里有比界面更全的版本。

`docs/NAMING.md` §3 补一条对应的尺子：开发者向的字段（类名 / 控件 ID / API 版本）
不进任何用户可见界面。

### 概览页状态卡装饰图标收敛

2.17.1 把图标放大到 260dp、内缩 60dp，弧线盖满整条卡片右缘，看着像一条乱入的
曲线，认不出是个对勾。2.17.2 改为**完整显示**：132dp、右侧垂直居中、距右缘 16dp
—— 对 148dp 的卡高上下各留 8dp，对齐 LSPosed 那张「已激活 + 大对勾」卡的原始
版式。图标改画在文字下层（先声明），窄屏 / 大字号下文字延长线碰到图标也只是
0.30 透明度的水印垫底，不会盖字。卡片高度仍是固定的 148dp 不受影响 —— 图标
依旧在 `matchParentSize` 容器里，不参与测量。

### 版本命名规范成文

新增 `docs/VERSIONING.md`：有功能更新 → 次版本 +0.1.0（补丁归零）；没有 → 补丁
版本 +0.0.1；`versionCode` 只做严格 +1 的递增计数。判断口诀：功能页里找得到
新东西 → +0.1.0，找不到 → +0.0.1。`CHANGELOG.md` 头部与 `docs/RELEASE.md`
的发版前检查同步指向该文档。

## [2.17.1] — 2026-10-16

四件事：发版不再附带 debug 包；策略筛选页的筛选文案 / 计数 / 空态；功能卡片里多余的副标题清掉；概览页顶部状态卡两态扩成三态（已激活 / 未激活 / 未连接），配色加深、装饰图标放大到占满卡右缘。

### 发版不再附带 debug 包

**症状**：有用户直接下载 `*-debug.apk` 当日常版本使用。debug 包保留完整日志、且签名
与 release 不同源，长期外流不合适。

**根因**：`tools/publish.py` 每次发版都会构建并上传 release 与 debug 两个包，LSPosed
「更新」页同时列出两者，用户容易点错。

**改法**：
- `tools/publish.py` 只构建 `assembleRelease`，只打包、上传 release 包；
- `.github/workflows/release.yml` 去掉 debug 构建与 debug 红线校验，dist 不再收 debug；
- `docs/RELEASE.md` / `tools/README.md` / 根 `README.md` 同步去掉「发 debug」相关说明。

### 策略详情页筛选股票

**① 筛选条件改名**：`涨幅 / 跌幅 / 自选` → `涨家股票 / 跌家股票 / 自选股票`。
三个开关的语义（互斥类别）没动，只改面板文案与日志。

**② 左上角计数跟着筛选走**：宿主那颗 `#tv_stg_res_num` 只写**全量**（「策略个股15只」），
筛完也不会变 —— 屏幕上只剩 3 行、计数却还写着 15 只，看着就是没筛。
`applyFilter` 每轮把它改写成 `策略个股 保留数/总数`；取消筛选时按宿主格式
（`策略个股N只`）还原，还原前先用正则 `^策略个股 \d+/\d+$` 认「这行是我们写过的」，
宿主自己写的文案一个字都不动。

只在真的改写过时延后一帧（`lv.post`）再拽一次 —— 宿主可能晚于我们写同一颗控件；
数据没到（`full` 空）时什么都不做，免得「策略个股 0/0」闪一下。

**③ 筛到 0 只时用宿主自己的无股票页面**：把 `res/layout/empty_ai_stk.xml`
（一个带图标的 `TextView`，文案「未选出符合条件的股票」）摆到**股票行**那块。

- 这个布局是**从 `base.apk` 里 `aapt2` 扫出来的**：DEX 与自定义资源加密，但
  `resources.arsc` / `res/*.xml` 是明文。注意文案是**布局里内联的**，不在资源表里，
  按资源表搜「未选出」搜不到，只有 `aapt2 dump xmltree` 看得见。
- **不能把整个 `#lvStks` 收起来**（`AdapterView.setEmptyView` 的做法）：策略名称 /
  涨家数 / 标签 / 「策略个股N只 · 勾选加入自选股」**全在列表的 header 里**，
  收掉列表等于把整页的头都抹了 —— 第一版就踩了这个，真机截图一眼看出来。
  改成只压高度：`height` → `WRAP_CONTENT`、`weight` → 0（压成只剩 header），
  空态视图 `0dp + weight=1` 接管让出来的那块；列表的 `visibility` 一概不碰。
- 同时收掉两件配件：**列标题行** `#ll_top`（普通 View，翻 `visibility`）与
  **「说明及风险提示」**（ListView 的 footer，`GONE` 不塌陷，只能 `removeFooterView` 摘下来）。
- 两个真机踩出来的坑：
  1. **列标题行会被宿主显示回来** —— 宿主刷新列表时自己把 `#ll_top` 重设回 `VISIBLE`。
     第一版用「收过了就不再收」的标志位，收一次之后就再没管过。改成按当前 `visibility`
     判断、每轮 `applyFilter` 都重新对齐（幂等）。
  2. **风险提示会闪一帧** —— ListView **只把已经布局过的固定视图挂成子 View**，
     进空态那一刻列表还铺着几十行、footer 在屏外，`getChildAt` 找不到；等它被布局出来
     再摘就晚了。改成**反射 `ListView.mFooterViewInfos`**（`FixedViewInfo.view` 是 public 字段），
     不依赖布局，能在压列表**之前**摘掉；顺序也改成「先摘配件、再压列表」。

> ⚠️ `removeFooterView` 内部会回调 `onChanged()` → 重入 `applyFilter`，
> 所以状态必须**在调用之前**登记，否则重入那一轮会对着同一块再摘一次。

### 功能卡片副标题

`FeatureSpec.switchSummaryRes` 改成**可空**（默认 `null`，卡片上那一行直接不存在）。
副标题的标准是**说清功能塞到了哪**（真机反馈：光看「增加 智能盯盘 入口」不知道入口加在哪），
所以 5 个功能配了位置副标题 —— `直达标准行情`（策略详情点击股票直接跳转详情页）、
`增加 全选 按钮`（策略详情多选栏「取消」按钮左边）、`增加 筛选股票 菜单项`（策略详情
右上角三点菜单里）、`增加 智能盯盘 入口`（详情页底栏「自选」与「更多」之间）、
`隐藏横幅`（首页「快捷入口」下方那条）；其余 7 个删掉或保留 null：分区名 + 标题
已经把话说全的（`隐藏新股申购提醒`、`隐藏理财项`），讲宿主内部怎么腾地方的
（`买卖按钮自动让位`）、讲布局后果的（`其余入口自动均分铺满整行`）一律不写。
文案一句话说完、能不用逗号就不用。

`docs/NAMING.md` §1 从「三条硬规则」扩成**四条**，规则四定稿为
**「副标题说清「塞到了哪」，其余能省就省」**（位置优先 / 不写机制与后果 /
一行说完少用逗号 / 不写「A 自动 B」句式）。

### 概览页状态卡三态

原来只有「已激活 / 未激活」两态，判断条件就一条 `FrameworkBridge.service() != null` ——
「没装 LSPosed」和「装了但模块没启用 / 没勾作用域」全落进「未激活」，看不出区别。

现在分三态（`FrameworkState`）：

| 状态 | 条件 | 颜色 |
|---|---|---|
| 已激活 | 拿到框架服务，且 `scope` 非空、版本 / API 可读 | 绿 `0xFF0E8A52` |
| 未激活 | 拿到框架服务，但 `scope` 为空 / 信息读不出来 | `colorScheme.error`（红） |
| 未连接 | `FrameworkBridge.service()` 为 null | `colorScheme.onBackgroundVariant`（灰） |

**「连上了」不等于「生效了」**：`XposedService.getScope()` 返回空列表，说明框架认得这个
模块、但没把它派到任何应用上 —— 这才是需要用户去 LSPosed 里勾作用域的情况，红色正好
对应。`getScope()` 本身不调 `requireApi`（`javap -c` 确认），任何 API 版本都能调；
真读不到就用 `runCatching` 兜成红态。

灰态标题用新增的 `overview_status_disconnected`（未连接），版本行仍是原来的
`overview_status_no_framework`（未连接到 LSPosed 框架）—— 标题给状态，副行给原因。

### 配色与版式

- **绿加深**：`0xFF1AAE6A` → `0xFF0E8A52`。原来的中绿在浅色卡面上偏亮，标题读起来
  发飘。卡面底色是同一颜色 `alpha = 0.14`，加深之后几乎看不出变化。
- **装饰图标加深**：`alpha` 0.16 → 0.30。0.16 放大之后基本糊在卡面上，看不出弧线。
- **版本号与 API 行同色**：版本行原走 `onBackgroundVariant`，和下一行的
  `onSurfaceVariantSummary` 灰度不一致，看着像两个层级。现在统一用后者。
- **图标再放大并往左上拉**：`StatusCardIconSize` 170dp → 260dp，
  `StatusCardIconInset` 26dp → 60dp（内缩越多，图标中心越往卡片左上靠）。
  卡内露出部分由 111dp 见方增到 190dp 见方，竖向盖满整条卡片右缘。卡片高度仍是
  固定的 148dp —— 图标在 `matchParentSize` 容器里，不参与测量。

### 验证结果

| 项 | 结果 |
|---|---|
| `assembleRelease` | ✅ 通过 |
| `assembleDebug` | ✅ 通过（只是不再进 Release） |
| `python tools/publish.py --dry-run` | ✅ 只列 `GSAuxiliary_<vc>-<vn>.apk` |
| 筛选面板三行文案 | ✅ 真机 dump：涨家股票 / 跌家股票 / 自选股票 |
| 左上角计数 | ✅ 真机：`策略个股 20/100`；切回不筛 → `策略个股100只` |
| 空态 | ✅ 真机：吉祥物 + 「未选出符合条件的股票」，落在 `[0,830][1080,2189]`，头部一行未动 |
| 空态退出后列表复原 | ✅ 真机：`lvStks` 由 `0,124-1080,1012` 回到 `0,124-1080,2073`，20 行正常 |
| 空态时列标题 / 风险提示 | ✅ 真机 uiautomator：两个节点**全部消失**；切回后 `名称` 回到 `[42,830][397,880]`、风险提示挂回列表 |
| 空态不闪 | ✅ 真机：反射 `mFooterViewInfos` 在压列表前摘掉，肉眼全程看不到 |
| 状态卡三态判定与观感 | ✅ 真机（魅族 20 / Android 16 / LSPosed 2.2.1）逐态实测；图标首轮 200dp/44dp 偏小，二轮调到 260dp/60dp（露出 190dp，占满整条卡右缘）后定稿 |

> 布局扫描方法与 ListView 固定视图的两条结论记在
> [`docs/FEATURE-STG-FILTER.md`](docs/FEATURE-STG-FILTER.md) §5。

---

## [2.17.0] — 2026-10-16

新增一个功能：**隐藏新股申购提醒** —— 登录进入主界面时，不再弹出「今日新股申购提醒」。

### 新增

#### 隐藏新股申购提醒

每次登录后，宿主都会在主界面上弹一层「今日新股申购提醒」。它是个宽版浮层、铺满整个屏幕，
**看着像页面，其实是 `com.guosen.commonui.dialog.IpoAlertDialog`**（继承 `CustomAlertDialog → Dialog`）。
本功能把它拦下，登录后直接进主界面。

**拦在哪**（两道，都不改宿主任何判断逻辑）：

| 位置 | 作用 |
|---|---|
| `MainAct#showSgbDialog()` | 宿主里「申购 / 新股」**专用**的展示方法 —— 拦下它，弹窗连构造都不会发生 |
| `android.app.Dialog#show` | 按类名判 `IpoAlertDialog`，兜住宿主换类名 / 换包路径的情况 |

为什么挂 `Dialog#show` 而不是挂 `IpoAlertDialog` 自己的 `show`：前者是所有弹窗的**唯一汇聚点**，
一次覆盖「子类有没有覆写 `show`」的差别。本项目只能拿到 `declaredMethods`，子类未必覆写它，
挂子类会随宿主改版**静默失效**。

为什么拦 `show` 而不是构造入口 `PopAlert#createIpoAlertDialog`：后者只是「构造」，
让它返回 `null` 会把 NPE 甩回宿主手里；让 `show` 不执行则干净 —— 对象建了、没显示，
宿主的后续流程一切照旧。

同层的 `MainAct#showMsgDialog()` **不能碰** —— 那是通用弹窗分发，别的提醒也走它。

### 验证结果

| 项 | 结果 |
|---|---|
| `assembleDebug` | ✅ 通过 |
| 真机登录一次（魅族 20 · 金太阳 8.6.0） | ✅ 日志出现「已拦下宿主展示方法 showSgbDialog」，且全程无 `IpoAlertDialog` 的弹窗记录；截图确认直接进主界面 |

> 链路、钩子选型理由与真机校准手册见 [`docs/FEATURE-IPO-DIALOG.md`](docs/FEATURE-IPO-DIALOG.md)。

---

## [2.16.2] — 2026-10-16

修掉「开了筛选之后，从个股详情返回策略详情页，偶尔整列股票刷不出来」。

### 修复

**症状**：筛选生效时点进某只股票，返回策略详情页有概率看到整页空白 —— 一行股票都不显示。
不是必现，返回几次才撞上一次。

**根因**：页面回调（`onResume` / 面板点确定 / 配置变化）原先会遍历 `states` 里的**全部**适配器
去对齐筛选。而 `states` 是按适配器**实例**存的弱表 —— 页面重建或宿主换过适配器之后，
里面会同时留着**旧实例**。照着旧实例装过滤代理，等于把当前 ListView 的数据源换成
一份过期内容；返回详情页时旧实例的数据多半已经被清空，于是整列空掉。
`WeakHashMap` 的遍历顺序不定，所以只在某些时候才撞上。

**改法**（四处不变量一起收紧）：

1. 新增 `liveAdapter()` —— 只认**当前 ListView 真正在用**的那个适配器（是我们的代理就拆包），
   `onResume` / 面板确定 / 配置变化三个入口全部改成只对齐它；
2. `applyFilter` 里加同步保险：传进来的适配器不是当前在用的那个就直接返回，
   旧实例残留的 `notifyDataSetChanged` / `getView` 回调再也动不了列表；
3. `findListView` 的缓存除 `isAttachedToWindow` 外，再校验 `rootView` 就是当前 Activity 的
   `decorView` —— 免得拿到页面重建之前那个已经不在屏幕上的列表；
4. `onResume` 之后再延 600ms 复查一次（`RESUME_RECHECK_MS`）：从个股页返回时宿主通常还在
   重新拉数据，那次对齐什么都装不上；如果数据到位时没走 `notifyDataSetChanged`，
   代理就永远装不回去、列表一直空着 —— 复查一次就补上了，装好了则幂等早退。

### 验证结果

代码层面定位：问题出在「三个入口遍历了哪些适配器」与「代理认的是哪个适配器」这两处不变量。

| 项 | 结果 |
|---|---|
| `assembleDebug` / `assembleRelease` | ✅ 通过 |
| `verify_apk.py --reject-debug-cert`（两个包） | ✅ 全部 `[OK]` |
| 真机回归（筛选 → 点进个股 → 返回详情页，反复若干次） | ✅ 用户实机确认：列表与筛选结果都正常，未再出现整列空白 |

> **偶发场景本身没法稳定复现**（原先就是"返回几次才撞上一次"），所以这版靠的是把上面
> 四处不变量收紧，而不是"修好了某个确定的复现步骤"。若之后仍偶发，先看模块日志里
> 有没有「暂时没装行点击回映射」那一行，再确认代理是否装在了过期适配器上。

---

## [2.16.1] — 2026-10-16

修掉「策略详情筛选股票」的两处问题：筛完之后有一批股票点不动，以及筛完点进个股详情
左右滑动还会滑出本该被筛掉的股票。

### 修复

#### 一、筛选后有一部分行点不动

**症状**：开启筛选后，列表里有一部分股票点了没反应。筛得越狠越明显 ——
保留三十多只时看着正常，只保留几只时几乎整列都点不动，且点不动的数量随策略股票数变化。

**根因**：上一版是把 `AIStkAdapter.data` 直接替换成筛选后的子集。但宿主
`AIStkStgDetailAct.onItemClick` 是**拿 adapter 的 `getCount()` 做范围校验、
却用宿主自己那份全量列表取值**的。我们做「子集下标 → 全量下标」回映射之后，
凡是「全量下标 ≥ 筛选后行数」的行都会被宿主的范围检查挡掉 —— 不崩、不报错，就是没反应。

真机日志坐实：筛选只剩 1 只时点第一行，我们转发 `position=2`，宿主回调**进来了、
也没抛异常、就是什么都没发生** —— `2-1=1` 恰好卡在 `getCount()=1` 的边界上。

**改法**：不再动宿主的数据。给 ListView 套一层过滤代理（`FilteredAdapter`），
由它对外报子集的行数、内部用全量下标转调原适配器。宿主持有的那个 adapter
一个字节都不改，它的 `getCount()` 仍是全量，校验与取值照旧；行点击那层继续做下标回映射。

#### 二、筛选与「直达标准行情 + 左右滑动」没联动

**症状**：筛选后从结果里点进个股详情，左右滑动还能滑出被筛掉的股票
（实测筛「自选」时能一路滑到一只不在自选里的跌股）。

**根因**：「筛选股票」与「直达标准行情」是两个独立功能，后者构造翻页列表时读的是
宿主塞进 `adapter_key.stockList` 的**全量**，不知道筛选结果。

**改法**：新增 `StgFilterBridge` 作为两者之间的只读通道 —— 筛选侧每次算完结果发布一份，
直达侧在改写跳转 Intent 之前按它把翻页列表收敛成子集、重算被点那只的下标；
筛选关掉或条件清空时通道清空，回到全量。

### 验证结果

真机：魅族 20 / Android 16 (SDK 36) / LSPosed 2.2.1 / 金太阳 8.6.0 (vc271)，
策略 `100e`（35 只）。

| # | 场景 | 结果 |
|---|---|---|
| 1 | 筛「自选」（保留 30+ 只），点第 2 行「华建集团」 | 打开「华建集团 600629」，与所点行一致 |
| 2 | 筛「跌幅」（保留 3 只），点第 1 行后左滑 4 次 | 思特威-W → 益丰药房 → 华北制药，之后停住不越界 |
| 3 | 不筛选时点击 | 行为无变化 |
| 4 | 筛选结果为 0 只 | 列表为空、无异常，点击不误跳 |

> 第 2 条同时验证了两处改动：`position` 映射正确（点第 1 行落点是第 1 行），
> 翻页列表被收敛到 3 只（日志 `翻页列表按筛选结果收敛 35 → 3`）。

---

## [2.16.0] — 2026-10-16

新增「**手势导航条同色**」：屏幕底部那条小白条不再是一条纯黑 / 纯白，
而是填充与紧邻界面一致的颜色，深色与浅色模式下都融进整体视觉。

### 新增

`feature/navbar/`：`NavBarBlendFeature.kt`（调度）/ `NavBarTint.kt`（取色与上色）/
`NavBarTargets.kt`（调参常量）。方案与验证清单见 `docs/FEATURE-NAV-BAR.md`。

#### 根因：那一块是**宿主的窗口自己画的**

宿主 targetSdk 30、全程非沉浸（Android 15 的「targetSdk 35+ 强制沉浸」也轮不到它），
所以屏幕被切成「状态栏 / 宿主内容 / 导航条」三块，底部那条不属于内容区，
由 `DecorView` 按 `window.navigationBarColor` 自己填。宿主没设这个值，
于是落回主题 `android:windowBackground` —— **深色模式纯黑、浅色模式纯白**。
不是「API 受限」，是宿主压根没做适配，模块侧可以从外部补上。

#### 三件事缺一不可（只改颜色不够）

1. **`window.navigationBarColor` = 取到的颜色** —— 那一块是 `DecorView` 按它填的；
2. **关掉 `navigationBarContrastEnforced`**（API 29+）—— 系统为保证横杠看得见会在
   透明导航条上叠一层半透明遮罩，「观感生硬」的一半来自这里
   （模块自己的设置界面在 2.5.0 踩过同一个坑，见 `docs/UI-HISTORY.md` §11.1）；
3. **按填进去的颜色设 `appearanceLightNavigationBars`** —— 关掉遮罩后横杠画深色还是
   浅色全由它决定，不设就会出现「白横杠压在白底上」。判据是**填进去的颜色**的亮度，
   不是系统深色开关（App 内强制深色的组合下这两者会不一致）。

**三键导航例外**：那一条上有真按键，关掉强制对比度可能让按键看不清，
所以检测到非手势导航时**只改颜色、保留强制对比度**
（模式取系统资源 `android:integer/config_navBarInteractionMode`，2 = 手势）。

#### 取色带画在哪（命门）

```
├──────────────┤ ← decor.height − navBarHeight ← 取色带下沿
│  ██ 3dp 高 ██ │ ← 取的就是这一行的真实颜色
├──────────────┤
│  小白条        │ ← 换成上面取到的颜色
```

`decorView` 是**整窗高度**（导航条那一块也是它的孩子），取色必须先减掉
`navBarHeight`，否则取到的是**自己上一次填进去的颜色**，自我循环、永远不变。

#### 取色三档

| 档 | 手段 | 特点 |
|---|---|---|
| ① 结构合成 | 沿「取色带覆盖链」从 `decor` 逐层下钻，每层背景色按 alpha 合成 | **同步**、零分配、首帧就能给结果 |
| ② 像素校准 | `PixelCopy` 拷内容最后一行真实像素取平均 | **异步**、是屏幕真值，能救渐变 / 图片 / 圆角 |
| ③ 兜底 | 主题 `windowBackground` 当合成底色 | 前两档都拿不到时至少不是黑 / 白硬块 |

- ① 的下钻规则：每层只挑「覆盖取色带、且宽度 ≥ 父容器 55%」的子视图 ——
  底栏一行六格并列，往深钻会取到某一格自己的选中态底色，代表「周边界面」的是**整行**；
- 单个 `Drawable` 取色：`ColorDrawable` 直接取，其余**渲染成 1×1 位图**读那一像素，
  这样 `GradientDrawable` / `ShapeDrawable` / `LayerDrawable` / `StateListDrawable` /
  九宫格都能拿到值，**不用反射各版本里名字还不一样的私有字段**；
- ② 两道闸：节流 2000ms + 每窗口最多 3 次（`PixelCopy` 在部分机型 / 无 backing
  surface 的窗口上恒失败，绝不无限重试）；与当前颜色通道差 ≤ 24 就不落地。

#### 时机

`Activity.onResume`（挂回调 + 预热，此刻 decor 还没 attach，量不出尺寸）→
`OnGlobalLayoutListener`（**真正的落地点**，发生在这一帧画出来之前，所以首帧就是最终颜色；
限速时**只延后不丢弃**）→ `Activity.onConfigurationChanged`（深浅色切换 / 转屏时宿主
不一定重建页面，主动作废缓存重算）。每个 `Activity` 有自己的窗口，所以每个页面各来一遍。

#### 开关归类

进「**显示**」分区（关掉它操作路径不变、钩子是渲染、换个页面照样成立），
出厂默认**关**，无二级菜单。

### 资源 / 版本

- 新增字符串（中英各一份）：`feature_nav_bar_title` / `feature_nav_bar_summary` /
  `feature_nav_bar_switch` / `feature_nav_bar_switch_summary`
- `ConfigKeys.NAV_BAR_BLEND`（`nav_bar_blend`，默认 `false`），已进
  `ALL_KEYS` / `FEATURE_KEYS` / `DEFAULTS`；`ConfigSnapshot` 新增 `navBarBlend`
  字段与指纹乘数 `2671`；`ConfigSource.read()` 补一行
- 版本 2.15.1/vc36 → **2.16.0/vc37**

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- release APK **1 567 896 B**；debug APK 11 121 369 B
- `aapt2 dump badging`：`versionCode='37' versionName='2.16.0'`，label `GSAuxiliary`
- `aapt2 dump strings`：`手势导航条同色` 与 `Match gesture bar color` 两种语言都在
- release dex 里 `feature/navbar/NavBarBlendFeature` 在（`-keep * implements Feature`
  命中），`NavBarTint` / `NavBarTargets` 被 R8 改名内联 —— 关键代码确认还在：
  `PixelCopy` 相关引用 7 处、`OnPixelCopyFinishedListener` 2 处、
  `setNavigationBarContrastEnforced` 3 处、`config_navBarInteractionMode` 1 处
- `dexdump` 红线：`Lio/github/libxposed/api` 定义类 **0** 个（`api` 仍为 `compileOnly`）

### 仍未做

- **真机验证**（当前环境没有 `adb`）：深浅两色 × App 内强制组合四种情况、
  切 Tab / 切页面、冷启动首帧、三键导航、关开关立刻还原 —— 均只过了编译。
  完整清单见 `docs/FEATURE-NAV-BAR.md` §4。
- 不做「真沉浸」（`setDecorFitsSystemWindows(false)`）：会把底栏推到横杠下面、
  与宿主自己的 inset 处理打架、影响键盘与弹层，收益与风险不成比例。
  代价是那条区域仍是**一块纯色**，上方是渐变 / 图片 / 圆角时交界处可能有色差。

---

## [2.15.1] — 2026-10-16

两处修复，都由真机（魅族 20 / Android 16 / 金太阳 8.6.0 vc271）实测定位：
**界面精简在启动图之后会闪一下再跳**、**底栏「智能盯盘」左右翻几次之后会消失**。
两个根因都出在「改视图的时机与自愈」上，所以这一版把调度抽成了公共骨架
`feature/PageSyncFeature.kt`（界面精简五个功能与底栏入口共用）。

### 修复

#### 1. 界面精简：启动时「先原样、再跳一下」

`feature/PageSyncFeature.kt`（新增）/ `feature/uiclean/*`（改）

从启动图进入主界面时，底栏 / 首页 / 行情市场那五个开关会出现「组件先以未精简的样子
闪一下、再跳成精简后的样子」。两个根因，都出在**注入时机**上：

1. 只有 `Activity.onResume` 一条腿。而 `ActivityThread.handleResumeActivity` 是
   **先调 `onResume`、再 `wm.addView(decor)`** —— 此刻整棵树还没 attach，
   `isShown()` 全是 false、高度全是 0，**什么都认不出来**。于是只能退回
   「150ms 分帧重试」，改动落地的时机被推到了首屏画完之后。
2. 布局回调那条链按 300ms 节流，而节流是**直接丢弃**那次回调 ——
   「内容刚挂上来、页面真的要变了」的那一次布局回调经常正好被丢掉，
   要等下一次布局才补上。

改法（详见 [界面精简方案 §2](docs/FEATURE-UI-CLEAN.md#2-公共骨架featureuiclean)）：

- **调度抽成公共骨架 `PageSyncFeature`**（切 Tab / 翻页 / 宿主重建视图都不会走
  `onResume`，所以「什么时候改」必须由布局回调驱动，见第 2 条）；
- **加首帧屏障**：在 `decorView` 上挂 `OnPreDrawListener`，用改动计数判断
  「自上一帧以来界面被动过没有」；动过就 `return false` 把这一帧取消、等布局稳定后
  一次画出来 —— **改动过程中的中间态一帧都不会出现在屏幕上**
  （`DockCleanFeature.fillRow` 那套四招状态机也不再是肉眼可见的连续跳动）。
  拦帧预算分两档：启动窗口内（启动图还盖着）12 帧 / 1500ms，窗口外 2 帧 / 120ms，
  到顶立刻放行并静默 800ms —— **宁可漏一次中间态，也不卡帧**。
- **布局回调改成「只延迟、不丢弃」**：超速时 `postDelayed` 补一次扫描，晚到但一定到。
- **去掉 150ms 分帧重试**：改动由布局回调（发生在**这一帧画出来之前**）驱动，
  加上首帧屏障，落地时机就是「第一帧画出来之前」—— 而启动图（以及 Android 12+ 的
  系统启动窗口）正是等第一帧画完才退场的，所以从启动图过渡过去看到的就是最终状态。
- **资源 id 预热**：每个页面 resume 时先把本功能用到的 id 名解析掉
  （第一个页面通常就是启动图，那一两秒主线程正好闲着），首帧不再背
  `Resources.getIdentifier` 的开销；id 缓存的「命中」改进程级共享、
  「未命中」只记在当前 `Context` 上（启动早期资源没装配完时不会把 miss 永久钉死）。

#### 2. 底栏「智能盯盘」：左右翻几次之后入口就没了

`feature/stockbar/StockDetailBarFeature.kt`（改）

真机 dump 发现**详情页的分页器每页各带一份底栏**（同一个资源 id、
一次 3 页就有 3 份 `#stk_detial_bottom_bar`）。而旧实现：

- 注入用 `decorView.findViewById(barId)` → **永远只注入 DFS 里的第一份**，
  当前显示的是哪一页都一样 → **一翻页就换到另一份，入口自然「没了」**；
- 「找更多 / 找盒子」也用全树 `findViewById` → 拿第一页的「更多」去同步第二页的底栏，
  在「这个盒子不属于这条底栏」处直接失败，**补上重同步也修不好**；
- 只在 `Activity.onResume` 重同步（翻页不走 `onResume`）；
- 记账判据是「我记过这个盒子」而不是「按钮还在不在盒子里」—— 宿主清掉子视图后
  会永远误判成「已经注入过」，于是掉了就再也补不回来。

改法（详见 [底栏入口方案 §2.4](docs/FEATURE-STOCK-BAR.md#24-注入时机布局回调驱动--幂等自愈2151-起)）：

- 改用同一套骨架：**布局回调驱动**，宿主每次重建都必定先布局，于是必定被同步到；
- **找齐所有底栏逐个同步**，新页懒创建时（必然伴随布局）下一次同步补上；
- 「找更多 / 找盒子」一律**限定在那一条底栏范围内**；
- 判据换成**现场**（`liveRecord`）：我们的按钮现在还在不在盒子里。不成立就清掉过期记账
  与自己的容器、重新注入；成立则 `reassert`（盒子宽度被改回去就重新加宽、图标被重置就补回来）；
- 两条硬红线：盒子不能取 `more.parent`（注入后那是我们自己的容器，会导致**一层层套容器** ——
  实测套了 5 层把底栏撑爆），以及「更多」祖先里已有我们的容器时**绝不**再注入。

真机验证：进入详情页后左滑 5 次 + 右滑 3 次，每一次底栏里都查得到「智能盯盘」。

行为兼容：开关、配置键、界面效果一律不变，只是「什么时候生效」变成了
「用户看到之前就已经生效」、以及「被宿主换页/重建之后会自动补回来」。

---

## [2.15.0] — 2026-10-15

两件事：**文案与命名规范统一**（纯文案，功能一个没变），以及新功能 **界面精简**
—— 把主界面上用不到的东西去掉、把太高的东西压矮。

> **对老用户透明**：包名、配置键、存储值、开关状态一律不变，直接覆盖安装即可。

### 变更

#### 一、文案与命名规范统一

开关本身就是「启用」—— 拨动开关这个动作已经表达了「打开」，功能名里再写一遍「启用」是冗余；
整个模块就是「增强」，分区名再挂「增强」是同义反复。本版把所有用户可见文案按这套逻辑重写，
并固化成 [`docs/NAMING.md`](docs/NAMING.md)（以后新增功能一律照它起名）。

##### 1. 功能名：去掉「启用 / 增强」

`values/strings.xml` + `values-en/strings.xml`

| 改前 | 改后 |
|---|---|
| 启用自选股高亮 | 自选股高亮 |
| 启用直达标准行情 | 直达标准行情 |

> 卡片上**用户唯一可见**的是 `switchTitleRes`（`ui/FeatureTab.kt` 的 `FeatureEntry`
> 只渲染它）；`titleRes` / `summaryRes` 只喂搜索 —— 两处都按同一套规则改。

##### 2. 分区名：去掉「增强」

| 改前 | 改后 |
|---|---|
| 策略页增强 | 策略页 |
| 股票详情页增强 | 股票详情页 |
| 显示增强 | 显示 |

分区名只是展示文案（`R.string.category_*`），改名字不影响任何逻辑。

##### 3. 新增类功能：改用「增加 + 内容 + 控件类型」

在原有界面上**新加**一个原本不存在的元素时，名称写清「这是新加的」；
**增强**类（本来就有、只是被改了）仍写名词本身。

| id | 改前 | 改后 | 类型 |
|---|---|---|---|
| `stg_select_all` | 启用「全选」按钮 | 增加 全选 按钮 | 新增 |
| `stg_stock_filter` | 启用「筛选股票」 | 增加 筛选股票 菜单项 | 新增 |
| `stock_bar_entry` | 启用底栏「智能盯盘」入口 | 增加 智能盯盘 入口 | 新增 |

##### 4. 去除多余符号

用户可见文案里的 `「」` 全部去掉，界面元素名直接书写（三段式用半角空格分隔）：

| 改前 | 改后 |
|---|---|
| 底栏「智能盯盘」入口 | 底栏智能盯盘入口 |
| 在策略详情的多选栏里显示「全选」按钮 | 在策略详情的多选栏里显示全选按钮 |

> 这条只管**用户看得见的文案**；`docs/` 与代码注释里的 `「」` 保留 ——
> 那里靠引号区分「界面上的名字」与叙述文字。

##### 5. 新增：`docs/NAMING.md`（文案与命名规范）

- 三条硬规则：名称不写「启用 / 增强」、不用引号、新增元素写
  「增加 + 内容 + 控件类型」。
- 判型方法：**关掉开关看目标 App 少了什么** —— 原来就有的东西变了 = 增强（写名词）；
  原来没有的东西没了 = 新增（写「增加 XX XX」）。
- 附现有功能的对照表与反例速查（本版已补到 **10 个功能、6 个分区**）。
- 从 `docs/EXTENDING.md` 第 4 步、`ui/FeatureCatalog.kt` 顶部注释、
  `docs/UI.md` 功能页一节三处链入，新增功能时不会漏。

##### 6. 同步更新

- `ui/FeatureCatalog.kt`：顶部「分区归属标准」的分区名、`FeatureSpec` 的字段注释
  （点明 `switchTitleRes` 是唯一可见名、`titleRes` 只喂搜索）。
- `docs/UI.md`：功能卡片 mockup 与功能表按新名字重写；功能表补全到 **10 条**
  （原表漏了 `stg_stock_filter` 与 `stock_bar_entry`，本版再补五个精简功能）。
- `docs/EXTENDING.md`、`docs/FEATURE-SELECT-ALL.md`、`docs/FEATURE-STOCK-BAR.md`：
  同步分区名与分区表。
- `docs/release-notes/2.14.0.md` 与更早的 CHANGELOG 段落是**历史记录**，不改。

#### 二、界面精简：五个新开关

五个开关**出厂全部关闭**；新增三个分区「底栏 / 首页 / 行情市场」，排在「股票详情页」之后、
「显示」之前（分区顺序按「具体页面 → 通用外观」排）。

##### 1. 新增：底栏隐藏理财项

`feature/dock/DockCleanFeature.kt` + `DockCleanTargets.kt`（新增）

- 主界面底栏不再显示理财那一格，其余入口**自动均分铺满整行**。
- **只藏不删**：底栏通常和 `ViewPager` 索引绑死，删掉中间的 Tab 会让索引错位
  （点「交易」进「理财」页）。所以那一格只是 `GONE`，宿主自己的索引一个都没动。
- **按文案找那一格**，不按下标 —— 不同账号 / 版本底栏项数不一样。

##### 2. 新增：首页隐藏横幅

`feature/home/HomeBannerFeature.kt` + `HomeBannerTargets.kt`（新增）

- 先认「快捷入口网格」，再取它下方那条横幅藏掉。用网格当**锚点**是关键：
  首页上「像横幅的块」不止一个（顶部搜索条、行情卡片都能被宽高判据命中），
  靠位置关系把它钉死。

##### 3. 新增：行情市场 —— 三个开关

`feature/market/MarketBannerFeature.kt`、`MarketSectorCompactFeature.kt`、
`MarketOverviewCompactFeature.kt` + `MarketTargets.kt`（新增）

- **隐藏滚动横幅与快捷入口**：滚动横幅用「跑马灯」特征认
  （`ellipsize = MARQUEE` + 文案够长），比猜资源 id 可靠；
  快捷入口要求落在横幅**下方**，免得抓到概览图上面那一排。
- **板块只留三项**：三种版式三种压法 —— 六格平铺藏后三项、两行 × 三列藏第二行、
  可滚动列表改成限高；容器是固定高的会一并改成 `wrap_content`，不留半截空白。
- **市场概览压矮**：概览区压到 0.6 倍，柱状图**只压固定高度的那些**
  —— 自适应高度的柱状图跟着容器一起矮，再压一次会双重压缩、图直接被压扁。

##### 4. 新增：`feature/uiclean/` 界面精简公共骨架

`UiClean.kt` / `ViewPatcher.kt` / `UiCleanFeature.kt`（新增）

- **`UiClean`**：认视图的工具箱 —— 视图树遍历、按文案找、按结构判
  （「一格入口」= 图标 + 文字）、资源 id 候选解析与缓存；
  认不出来时能把**整棵视图树打成文本**（含真实资源 id 名与屏幕坐标）。
- **`ViewPatcher`**：隐藏 / 改高 / 按比例压缩 / 均分铺满，**改之前先记账**
  （弱引用键，不泄漏 Activity），关开关时一键还原。
- **`UiCleanFeature`**：页面门禁 + `Activity.onResume` +
  **`ViewTreeObserver.OnGlobalLayoutListener`** 驱动 + 分帧重试。
  为什么不能只挂 `onResume`：主壳是 Fragment 容器，**用户在底栏切 Tab 时不会走
  `onResume`**，切过去那一页永远是原样；全局布局回调能覆盖切 Tab / 异步加载。
  布局回调每帧都可能触发，所以每个功能都有 O(1) 的幂等快速通道。

##### 5. 新增：不用 adb 的真机校准入口

认不出目标控件时，模块会打**一条**警告 + 一份当前页面的视图树快照：

```
W GSZXEnhance  dock_clean：在 com.guosen.app.goldsun.ui.MainAct 上重试 10 次仍没认出目标控件…
I GSZXEnhance  dock_clean：… 视图树快照（照着往 *Targets.kt 的候选数组里加 id）
LinearLayout #ll_main_tab [0,2100][1080,2205]
  TextView #tv_tab_home "首页" [10,2184][206,2205]
```

打开功能 → 进一次页面 → 看模块 App「设置 → 查看日志」，把真实 id 名加进对应
`*Targets.kt` 的候选数组即可。完整手册见 `docs/FEATURE-UI-CLEAN.md` §4。

##### 6. 功能菜单新增三个分区

「底栏」「首页」「行情市场」，排在「股票详情页」之后、「显示」之前。
分区判据与「显示」的分界写进了 `ui/FeatureCatalog.kt` 顶部注释与 `docs/EXTENDING.md`：
**显示 = 通用的观感；底栏 / 首页 / 行情市场 = 只属于那一页的结构调整**。

### 注意

- **命名改动不影响任何东西**：配置键、存储值、功能行为一律不变，老用户的开关状态不受影响。
- 五个新开关**出厂全部关闭**，在模块 App →「功能」页里按需打开。
- 开关从「关」改成「开」后，需要**重启一次金太阳**才生效；
  从「开」改成「关」是**立刻还原**的（含被改过的布局）。
- 本版**没有**破坏性变更：包名、配置项全部不变，直接覆盖安装即可。

---

## [2.14.0] — 2026-10-15

新功能：**个股详情页底栏「智能盯盘」快捷入口** —— 底栏「自选」与「更多」之间多一颗按钮，
一点直达智能盯盘；买 / 卖的宽度自动让位。底栏是自适应的，指数 / 板块那套（「买指数基金」）
同样生效。

### 变更

#### 1. 新增：底栏「智能盯盘」入口

`feature/stockbar/StockDetailBarFeature.kt` + `StockDetailBarTargets.kt`（新增）

- 「智能盯盘」原本埋在底栏「更多」的 `PopupWindow` 面板里（个股页第 2 项、指数页第 1 项），
  点两下才到。本功能把它提到一级位置。
- **布局怎么让位**：底栏那一行是 `ConstraintLayout`（id 却叫 `ll_bottom_stk_normal`），
  买 / 卖 是**带权重的链成员**。做法是**把「更多」那个盒子加宽**
  —— 它是链上的固定宽成员，加宽后买卖按权重自动各让一半；新按钮并排塞进盒子里。
  实测 1080 宽屏：买 321→246、卖 320→245、`fl_more` 96→246。
- **点击怎么走**：不拼 Intent（`url` 里的 `userCode` 是账号维度的），而是
  「触发『更多』→ 在 `PopupWindow` 显示钩子里认领并**把面板设成透明** →
  下一帧按**文字**找到「智能盯盘」项 → `grid.performItemClick(...)`」，
  与用户手点那一项完全同一条路径，且全程看不到面板闪出。
- **自适应**：两套形态的按钮在同一个 `ConstraintLayout` 里靠 visibility 互斥，
  锚点取「当前可见的那个『更多』」，个股 / 指数走同一段代码。
- 图标从面板那一项自带的 `drawableTop` 采集（进程级一次），按「更多」图标的尺寸缩放。
- 关开关 → 把「更多」搬回原位、盒子宽度还原，**立即恢复原版，无需重启目标 App**。

#### 2. 踩过的坑（已写进文档，改代码前先读）

`docs/FEATURE-STOCK-BAR.md` §8

- `ConstraintLayout` 里**不带约束的子视图不参与链的测量** ——
  「插个按钮买卖就自动让位」是错的，实测新按钮被丢在容器左上角、买卖一个像素不让。
- 「克隆约束 + 改接前后邻居」的路子**极脆**：实测一处没接上整条链就散架
  （买卖被压成 0 宽、新按钮和「更多」叠在一起）。
- 面板项**没有可点击祖先**（宿主用的是 `GridView` 的 `OnItemClickListener`），
  必须走 `performItemClick`。
- `setCompoundDrawables` **不设 bounds**，图标画不出来；且面板里的图标比底栏大，
  不缩放会把底栏文字顶掉。
- `StockFragAct` 继承 `EngineAct`，引擎片段**异步挂载**：`onResume` 时底栏还不存在，
  且 `activity.findViewById` 拿不到它 —— 要用 `decorView` + 有限重试。

#### 3. 开发期工具

- `app/DebugConfigProvider.kt`：加 `stock_bar_entry` 列，脚本化开关功能。

#### 4. 修复：点「智能盯盘」会先闪一下黑

- **根因**：宿主弹「更多」面板时会把 Activity 窗口调暗（`LayoutParams.alpha` 1.0 → 0.6），
  而调暗发生在 `popup.show()` **返回之后** —— 弹层本身我们早就设成全透明了，
  但**窗口被调暗的那 2~3 帧照样画出来**，肉眼就是「点下去先黑一下」。
  实测 50fps 录屏：整屏亮度 46.8 → **34.7**（−26%）持续 **7 帧 ≈ 56ms**，再弹回 46.7。
- **修法**：挂 `WindowManagerGlobal.updateViewLayout`（`Window.setAttributes` 与
  `WindowManager.updateViewLayout` 的唯一漏斗），在「我们主动开面板」的那一轮里
  把 `alpha` / `dimAmount` 夹回弹之前的快照值 —— **不让调暗落地**，
  而不是等它画完再还原（事后还原治不了：两条还原点读到的都已经是 1.0）。
- 只在那一轮（约 50ms）生效；用户手点「更多」时一个字节都不碰，原版变暗行为不变。
- 修复后同条件复测：底栏页亮度恒定 46.8，点下去直接进转场，**无任何突变黑帧**。

#### 5. 变更：功能菜单新增「股票详情页增强」分区

- 「底栏『智能盯盘』入口」原本挂在**策略页增强**下 —— 它改的是**个股 / 指数详情页**的
  交互，和策略页没有关系，放错了。
- 新增分区 `category_stock_detail`（`R.string.category_stock_detail`，中英各一条），
  该功能移过去。分区顺序：策略页增强 → 股票详情页增强 → 显示增强
  （「具体页面 → 通用外观」）。
- 同步更新 `ui/FeatureCatalog.kt` 顶部的「分区归属标准」与
  `docs/EXTENDING.md` 第 4 步的「分区怎么选」两处表格。
- **`ConfigKeys` / 配置键 / 存储值全部不变**，只是界面上的分组位置变了，
  老用户的开关状态不受影响。

#### 6. 修复：非详情页也会白跑 6 秒注入重试并打误导性警告

- `Activity.onResume` 是进程级的，H5（`AIStareWebView`）、资讯（`NewsDetailAct`）、
  首页等**每个**页面都会走到注入逻辑：白跑 60 次 × 100ms 的重试，最后打一条
  「重试 60 次仍没等到可注入的底栏，本页放弃」—— 噪音，而且会把真正「详情页注入失败」
  的信号淹没。
- 改为**先按页面类名门禁**（`StockDetailBarTargets.isWatchActivity`，与
  `StgSelectAllFeature` / `StgStockFilterFeature` 同一套写法）：不是
  `com.guosen.quotation.ui.StockFragAct` 就直接跳过，一次重试都不跑。
- 代价：App 若改了这个类名，注入会**静默失效**（不再打日志）。
  已写进 `docs/FEATURE-STOCK-BAR.md` §2.4 与 §5 风险表。

---

## [2.13.0] — 2026-10-15

新功能：**策略详情页「筛选股票」** —— 右上角三点菜单里多一项，点开一个**完全复用目标 App
自带筛选组件 UI** 的面板，用「涨幅 / 跌幅 / 自选」三个开关把不想看的股票行筛掉，
筛选状态存在本地、重启仍在。

### 包名变更（重要）

- **`gsauxiliary.m.venn` → `io.github.SansKritO4.GSAuxiliary`**。
  原因：LSPosed 模块仓库已升级为自动审批模式 —— 新模块的包名须能证明域名控制权，
  否则必须使用 `io.github.{GitHub 用户名}.{模块名}` 前缀（其校验为
  `pkg.toLowerCase().startsWith("io.github." + username.toLowerCase() + ".")`）。
  反向域名的旧包名会被直接判为 invalid。
- **影响面**：改名后是一个**全新的应用**。LSPosed 会把它当作新模块，需重新勾选作用域；
  模块本地配置（免责声明同意状态、桌面图标开关等）会重置。
  2.13.0 之前**未发布过任何 Release**，因此除作者本机外没有存量用户。
- 同步改动：`namespace` / `applicationId`、全部 Kotlin 的 `package` 与 `import`、
  源码目录结构（`java/io/github/SansKritO4/GSAuxiliary/`）、
  `META-INF/xposed/java_init.list` 的入口类、`proguard-rules.pro` 的 keep 规则、
  `DebugConfigProvider` 的 authority（`<包名>.config`）、
  `tools/` 脚本的 `MODULE_PKG`，以及 README / docs 里的全部引用。
- `tools/glog.sh --module` 的过滤串随之由 `gsauxiliary` 改为 **`GSAuxiliary`** ——
  该过滤是**大小写敏感的裸子串匹配**，旧串在新包名里匹配不到。
- CHANGELOG 中 2.12.1 及更早的历史条目**保留旧包名不改**（它们描述的是当时的事实）。

### 变更

- **新增功能 `stg_stock_filter`「策略筛选股票」**（`feature/stgfilter/` 四个新文件 +
  `core/ConfigKeys.kt` / `core/ConfigSnapshot.kt` / `core/ConfigSource.kt` /
  `ui/FeatureCatalog.kt` / `feature/FeatureManager.kt` / `app/DebugConfigProvider.kt` + 中英 strings）。
  总开关登记进 `ConfigKeys.FEATURE_KEYS`，出厂默认 **false**（遵守 2.11.2 的硬约定）。

- **① 三点菜单注入 —— 挂 `PopupWindow` 展示方法，且必须在 `proceed()` 之前改内容**
  （`feature/stgfilter/StgStockFilterFeature.kt`）。
  - 实测：右上角「⋮」弹的是 App 自己 `new` 的 `PopupWindow`，内容就是
    `res/layout/pop_ai_stg.xml` —— 一个垂直 `LinearLayout`，里面**只有两项**：
    `#tv_edit_name`(修改名称) / `#tv_del_stg`(删除策略)，两项都是 `height=0dp + weight=1`。
  - 判定「是不是这个菜单」不看类名（`PopupWindow` 是系统类、App 里到处都在弹），
    只看**内容视图里找不找得到 `#tv_del_stg`**。
  - 新项「筛选股票」与它的分隔线都从**原菜单里的兄弟 View 克隆**（背景、字色、字号、
    字体、内边距、gravity、LayoutParams 逐项复制），插在「修改名称」**下方**。
  - 三个坑（都已修，且都是真机踩出来的）：
    1. **时机**：必须在 `show*` 执行**之前**改内容 —— 一旦 `show` 过了，`PopupWindow`
       已按两项量过尺寸，后加的第三项会被裁掉；
    2. **容器高度**：`inflate(layout, null)` 出来的根 View **没有 `LayoutParams`**
       （`parent` 传 null），改不到高度，得改**每个 TextView 子项**（去 weight、给固定高度
       = `98dp / 2`），再把容器高度设成 `WRAP_CONTENT`；
    3. **窗口高度**：`PopupWindow` 本身是**用固定尺寸 new 出来的**（实测窗口高度恒为 98dp），
       容器改好了也没用 —— 必须同时把 `pop.height` 设成 `WRAP_CONTENT`，
       让窗口按新内容重新量一次（撤销时还原原始 `height`）。

- **② 筛选面板：不是照着截图重画，而是真的 inflate App 自己的布局**
  （`feature/stgfilter/StgFilterPanel.kt`）。
  - 外壳 = `res/layout/dialog_marketfliter.xml`（行情页「沪深京A」左侧漏斗点出来的那个，
    原包把 filter 拼成了 **fliter**，照抄不改）；每一行 = `res/layout/item_market_filter.xml`。
    于是圆角背景、标题字号、副标题灰底块、分隔线、45dp 行高、圆形勾选框、底部两颗按钮
    全部与行情页那颗漏斗**同源**，App 换肤 / 深色模式也跟着走。
  - 改动只有三处：文案（标题「筛选股票」/ 副标题「勾选后对应的条件才会生效」/ 分组头
    「筛选条件」）、`#tv_cancel` 文案 `取消` → **`重置`**（`#tv_ok` 的 `确定` 一字不动）、
    行容器。
  - 行容器原本是 `RecyclerView #rv_markets`，它的 LayoutManager 与 adapter 由 App 代码在
    运行时设 —— 我们只 inflate 布局拿不到那段代码，所以把它**原地换成一个垂直
    `LinearLayout`**：**沿用同一个 `LayoutParams` 实例**，`ConstraintLayout` 的约束一条不丢，
    也省掉了模块编译期对 androidx.recyclerview / constraintlayout 的依赖
    （这两个库都不在模块的 classpath 里）。
  - 分组折叠箭头（`tv3` 右侧那颗无 id 的 ImageView）**隐藏**：原版分组可折叠，
    我们这里只有固定三行，留个点了没反应的箭头是骗人。
  - 面板背景兜底：`?attr/shape_half_top_round_solid_12` 在个别主题下解析不到时，
    自己用 `theme.resolveAttribute` 补一次。
  - 交互：点**整行**即切换该项勾选（与行情页漏斗一致）；「重置」清空全部条件并**立即生效**
    且**不关面板**（关掉就出现「重置完还想再选却得重开」的别扭）；「确定」落盘 + 生效 + 关闭。

- **③ 行过滤：换掉适配器 `data` 字段的内容（真正移除，不是藏起来）**
  （`feature/stgfilter/StgStockFilterFeature.kt`）。
  - ⚠️ **初版走过一条弯路（已废弃，记录在此以免重蹈）**：在 `BaseQuickAdapter.getView`
    返回后把不匹配的行 `visibility = GONE` + 压成 1px。两个问题都实测过：
    ① `ListView.layoutChildren` 直接对子 View 调 `setupChild → child.measure()`
    （不走 `ViewGroup.measureChildren` 那套「跳过 GONE」逻辑），单设 `GONE` 的行
    **照样占 138px** → 界面一整块空白；② 压到 1px 只是治标，
    **宿主一刷新列表就露馅** —— 已布局的行不会重新量，空白与漏筛一起冒出来，**滚动时尤其明显**。
  - 现在改为**直接替换 `BaseQuickAdapter.data` 字段的内容**（实测字段名就叫 `data`，
    且 `getItem(int)` 就是从它取），再走宿主自己的 `notifyDataSetChanged()`：
    ListView 眼里列表本来就"只有这些行"，**不存在占位空间**，滚动 / 翻页都是原生行为。
  - **时序**：挂 `android.widget.BaseAdapter.notifyDataSetChanged` 的**前置**钩子
    （该方法声明在框架类上，`BaseQuickAdapter` 没覆写）—— 宿主每次说"数据变了"，
    我们**先把 `data` 换成筛过的**再放行，于是布局的第一帧就是筛过的结果，不会先闪一下全量。
  - **幂等**：我们自己装进去的那个 `ArrayList` 记在 `AdapterState.filtered`，靠 `===` 区分
    「宿主给的全量」与「我们装的子集」，避免反复包装；`getView` 后置钩子里还有一次
    **延后一帧的兜底补筛**，防宿主只 `setAdapter` 不发通知。
  - ⚠️ **换数据会连带改掉行点击的 `position` 语义**：ListView 的 position 变成**子集下标**，
    而宿主是拿它去索引**自己那份全量列表**（实测：筛到只剩 6 只时点第一行「思特威-W」，
    打开的是全量第一只「新华文轩 601811」）。所以给 ListView 的 `OnItemClickListener`
    包了一层**下标回映射**：按 `AdapterState.keptIndices` 把子集下标还原成全量下标再转发给
    宿主原监听器（`AdapterView.mOnItemClickListener` 是隐藏 API，反射取；
    换算时要让掉 `headerViewsCount`）。
  - 涨跌幅取值：**优先读数据项字段**（实测 `zdf`，`BigDecimal`；`PERCENT_FIELDS` 列候选名），
    读不到再退回行内 `#tv_item_stk_percent` 的文案（`+9.99%` / `-1.45%` / `--`）。
    行内文案只是**绑定时的一次快照**（换数据之后被筛掉的行压根不在列表里，挂 `TextWatcher`
    也放不回来），所以命中兜底的行要等下一次重新 bind 才会修正。
  - 「自选」判定复用与「自选高亮」完全相同的国信门面方法
    `ZXWorkflow.isBelongByStock(code, market)`。
  - **组合规则（互斥类别，按需求 2.0 调整）**：先把每只股票归到**唯一**一个类别，
    再看该类别的开关有没有勾 —— 未勾选的类别，其股票一律不显示：

    ```
    类别(股票) = 自选（在自选股里，最高优先） > 涨幅（zdf > 0）
               > 跌幅（zdf < 0） > 平盘（其余）
    显示(股票) = 没有任何开关勾选 ? true : 类别(股票) ∈ 已勾选的类别
    ```

    - 只勾「涨幅」→ 涨的显示、跌的不显示、**自选里即使涨着也不显示**（自选是另一个类别）；
    - 只勾「自选」→ 只有自选里的；
    - 勾「涨幅 + 自选」→ 涨的（非自选）+ 自选里的；
    - 三个都不勾 → 不筛（全显示）。
    - ⚠️ 平盘股（`zdf == 0` 或读不到）**不属于任何类别**，所以只要开了筛选就看不到它 ——
      这是"未勾选的类别不显示"的直接推论（面板上没有"平盘"这个开关）。

- **④ 筛选状态持久化 → 存目标 App 自己的 `SharedPreferences`**
  （`feature/stgfilter/StgFilterStore.kt`，文件名 `gsaux_stg_filter`）。
  - 为什么**不进模块配置**：筛选面板跑在**目标进程**里，状态必须由目标进程落盘，
    而 libxposed 的 remote preferences 在目标进程里是**只读**的（见 `docs/HOOK-NOTES.md` §7），
    根本写不进去。所以只能写目标 App 的数据目录。副作用是「清除目标 App 数据 / 卸载重装」
    会一并清掉它 —— 属于目标 App 侧状态，因此**不进** `ConfigKeys.ALL_KEYS / DEFAULTS`
    （与 `DISCLAIMER_ACCEPTED` 的处理口径一致）。

- **⑤ 探针升到 v27**（`tools/probe/`）：在 v26 的 `hookHttp()`
  （`okhttp3.OkHttpClient.newCall` + `ResponseBody.string()`）之外，新增**裸 Socket** 与
  **Conscrypt TLS 明文流**两层钩子 —— 动态给 `getInputStream/getOutputStream` 返回的实现类
  挂 `read/write(byte[],int,int)`（沿继承链只挂最具体那一层，避免重复），
  抓包用「时间窗 + 只抓 HTTP 方法开头 / gzip·JSON 响应 + 总量上限」控制日志量。
  **结论（重要）**：金太阳的接口层**不走 OkHttp** —— OkHttp 钩子整段会话 **0 命中**；
  挂到 `ConscryptEngineSocket$SSLOutputStream` 上才抓到明文 `POST … HTTP/1.1`
  （裸 `java.net.SocketOutputStream` 上是 TLS 密文 `17 03 03 …`），
  即**自研 HTTP 客户端 + Conscrypt TLS**。这套钩子与业务无关，换任何 App 都能用。

### 验证结果

真机：魅族 20 / Android 16 (SDK 36) / LSPosed 2.2.1 / 国信金太阳 8.6.0 (vc271)。

- **构建**：`:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**；
  badging 2.13.0 / vc33。
- **任务 ①（菜单项）**：三点菜单 `uiautomator dump` 由 2 项变 3 项，**等高**：
  `修改名称 [815,225][1076,352]` / `筛选股票 [815,355][1076,482]` / `删除策略 [815,485][1076,612]`。
  中途记录：只注入不改高度时每项被压到 77px；只改容器不改窗口时第三项**被整个裁掉**
  —— 两处都已在上面「三个坑」里修掉。
- **任务 ②（面板 UI）**：点「筛选股票」→ 弹出面板，dump 到的结构（标题 / 副标题 / 分组头 /
  三行 + `CheckBox` / 「重置」「确定」两键）与行情页「沪深京A」漏斗**逐项同形**：
  行 `[39,1854][1080,1971]`（45dp）、按钮 `[0,2205][540,2335]` + `[540,2205][1080,2335]`。
- **任务 ③（筛选生效 / 真正移除行）**：取两个策略实测 —— 32 只的（涨 6 / 跌 12 / 自选 14 /
  平盘 0）、9 只的（涨 0 / 跌 0 / 自选 9 / 平盘 0，该策略标的全在自选里）。
  模块日志逐条记录 `筛选股票：全量 N → 保留 M（涨 … / 跌 … / 自选 … / 平盘 …）`：
  - 只勾「涨幅」→ 32 只那组**保留 6**（6 只非自选的涨股）；9 只那组**保留 0**
    —— 正是本次要的效果：**自选股即使涨着，只勾「涨幅」时也不显示**。
  - 只勾「跌幅」→ 保留 12；只勾「自选」→ 保留 14；9 只那组只勾「自选」→ 保留 9。
  - 三个都不勾 → **不筛，全显示**。
  - **滚动到列表末尾不再出现空白**（换数据后 ListView 只认子集，没有占位行 ——
    这正是初版「隐藏行」方案最刺眼的病灶）。
  - 点「重置」→ 三个勾选全清并**立即恢复全量**；关掉总开关 → 立即恢复全量（`onConfigChanged`）。
  - ⚠️ **点击一致性（下标回映射）本轮未复验**：修之前实测「筛到只剩 6 只时点第一行
    「思特威-W」会打开全量第一只「新华文轩 601811」」，现已加 `keptIndices` 回映射，
    但改完之后没有再逐一点过 —— 见下方「待复验」。
- **任务 ④（持久化）**：存储层 `StgFilterStore` 与上一版**完全同源、本次未改动**，
  沿用已验收的「强杀重启后条件仍在」；本轮未重新做一次强杀复验。
- **任务 ⑤（100 只上限的来源）**：抓到策略详情接口的**完整请求体**，
  确认客户端**没有传任何条数 / 分页参数** → **服务端限制**，因此不做「解除 + 模块化」。
  详见下方「遗留问题」。
- ⚠️ 验证期间检测到**另一个会话在并发操作同一台设备**（`.work/` 下出现了非本会话产生的
  `adev.sh` / `adlib.sh` / `u1.xml` / `stk1.xml`，日志里也有连续的 `AIStkStgDetailAct ↔
  StockFragAct` 往返），UI 状态可能被对方改变；本次所有结论都在确认前台页面后取得。

### 待复验 / 已知脆弱点（本次「换数据」改造带来）

把「隐藏行」换成**接管 `adapter.data`** 之后，侵入性比"只改视图"深，风险面也变了。
下面几条**本轮没有逐条复验**，下次上真机时优先看（详见
[`docs/FEATURE-STG-FILTER.md`](docs/FEATURE-STG-FILTER.md) §10）：

| 项 | 说明 |
|---|---|
| **点击下标回映射** | 逻辑已加（`keptIndices`：子集下标 → 全量下标），但改完后**没有逐一点过**。若点开的股票与列表不符，先看这条 |
| **「全选」与筛选叠加** | 「全选」走 `ListView.performItemClick` → 同一个被包裹的监听器 → 记录的是**全量下标**，理论上自洽；但「筛选 + 全选 + 加入自选」这个组合没实机跑过 |
| **宿主改用 `adapter.getItem(position)` 取股** | 回映射是按「宿主自己持有全量列表」这一**实测事实**做的修补；哪天宿主改成从 adapter 取，回映射会**反向错位**（那时应当拆掉映射） |
| **宿主原地改 `adapter.data` 那个对象** | `applyFilter` 里靠 `===` 只能覆盖"宿主换成新列表"这一种；若宿主把 `data` 当自己那份做 `clear()+addAll()` 原地增删，语义会打架。目前未观察到 |
| **涨跌幅兜底** | 数据项 `zdf` 读不到时退回 `getView` 时抓的行内文案**快照**；行情原地刷新后要等下一次重新 bind 才修正 |
| **平盘股** | `zdf == 0` / 读不到 → 归「平盘」，**不属于任何类别**，所以只要开了筛选就不显示它。若期望"三个全勾时平盘也显示"，需要再加一条规则 |

### 遗留问题：`策略详情页 100 只上限` 是客户端还是服务端

**结论：服务端限制。客户端**根本没有**传条数 / 分页参数 —— 所以它不可能"自己只取 100"。**

判定过程（探针 v27 抓到了 `SSLOutputStream` 上的明文 HTTP，见下）：

1. 策略详情页拉个股列表走的是 **HTTPS POST**
   （挂在 `com.android.org.conscrypt.ConscryptEngineSocket$SSLOutputStream` 上抓到明文；
   裸 `java.net.SocketOutputStream` 上抓到的是 TLS 密文 `17 03 03 …`）：

   ```
   POST /gsnews/strategy/queryStrategyQuoteDetail/1.0 HTTP/1.1
   Host: goldsundg.guosen.com.cn
   Content-Type: application/x-www-form-urlencoded; charset=UTF-8
   Accept-Encoding: gzip
   Content-Length: 382

   stId=1569199154113024000&pkg=<包渠道>&reqtime=<ts>&packtm=<ts>&sysVer=8.6.0
   &softName=goldsun_android&netAddr=NA&rNetAddr=&device_model=MEIZU 20&deviceVers=16|36|0
   &operorg=&userCode=<账号>&hwID=NA&conn_style=2.0.03.0.0&session=<会话>&openapi_sign=<签名>
   ```

   **唯一的业务参数就是 `stId`（策略 id）**；其余全是客户端元信息与鉴权。
   **没有** `count` / `limit` / `pageSize` / `pageNo` / `num` 之类的任何条数参数。
   （上面示例里的 `userCode` / `session` / `openapi_sign` 已脱敏，**不要**把真实值写进仓库。）

2. 同一结论在三次独立抓包中一致（16:56:48 / 16:59:52 两次进页面 + 早前一次），
   `Content-Length` 都是 **382**，参数集合完全一致。

3. 旁证（前几轮拿到）：策略列表 → 详情的 `Intent` 里只有
   `adapter_key.stage = Strategy{id, name, tags=[labelId…]}`，**不含股票列表、不含数量**；
   `AIStkStgDetailAct` 的实例字段里也没有任何 100 / count / pageSize 常量。

**推论**：客户端每次都是「把整张列表要回来、全部渲染」，
所以「最多 100 只」只可能由**服务端**（或该接口的服务端分页策略）决定。
客户端侧改代码拿不到第 101 只数据，因此**不做「解除上限」**，也不把它做成功能模块。

> 若哪天服务端放开上限，客户端无需任何改动即可显示更多 —— 这条链路本来就是"给多少显示多少"。

### 附带产出：探针 v27 的两级网络钩子

`tools/probe/` 现在能同时抓 **OkHttp**（`okhttp3.OkHttpClient.newCall` /
`ResponseBody.string()`，实测对金太阳**全程 0 命中** —— 它不用 OkHttp）与
**裸 Socket + Conscrypt TLS 明文流**（动态给 `getInputStream/getOutputStream` 返回的
实现类挂 `read/write(byte[],int,int)`，沿继承链只挂最具体那一层，避免重复）。
抓包用「时间窗 + 只抓 HTTP 方法开头 / gzip·JSON 响应 + 总量上限」控制日志量。
这套钩子与业务无关，**换任何 App 都能用**。

---

## [2.12.1] — 2026-10-15

策略详情页三项增强（直达行情二次点击崩溃修复 / 加入自选黄名返回实时刷新 / 多选栏「全选 · 反选」按钮），
外加「热重载」点击反馈闭环。

### 变更

#### 1. 修复：策略详情页「直达标准行情」二次点击闪退

`feature/strategyquote/StgDirectQuoteFeature.kt`

- 症状：首次点股票正常直达个股详情页；**返回后第二次**点任意股票，闪退回「我的策略」列表页。
- 根因（真机 `logcat -b crash` 坐实）：`adapter_key.stockList` 与宿主 `AIStkStgDetailAct` 的列表适配器
  （`AIStkAdapter`）**是同一个 `ArrayList` 实例**。原实现对这个列表做**原地** `clear() + addAll()`，
  首次点击就把适配器的数据换成了 `IntentStockInfo`；第二次点击时宿主按 `StockInfo` 强转 →
  `ClassCastException: IntentStockInfo cannot be cast to StockInfo`
  （`AIStkStgDetailAct.onItemClick:196`）→ 页面崩溃。
  **「首次正常、第二次必崩」的不对称现象，正是别名污染的特征指纹** —— 若 Intent 契约本身写错，
  第一次就该失败。
- 改法：构造**全新的 `ArrayList`** + 写进 **Bundle 副本**（`Bundle(bundle)`），**绝不改写宿主持有的集合**。
  ⚠️ **只做「复制 Bundle」是不够的**：`Bundle(bundle)` 是**浅拷贝**，内部 map 是新的但每个 value
  仍指向同一个对象 —— 必须**同时**新建列表才真正隔离。存储方式 `putParcelableArrayList` 优先 /
  `putSerializable` 兜底；「关闭左右滑动」分支改走行情侧单只契约（`adapter_key.stockInfo`），
  并清掉副本里残留的 `stockList`。
- **索引落点**改为**转换过程中按对象引用记录**：原实现拿 `codeAndMarket` 字符串去 `converted` 里
  `indexOfFirst`，而 `IntentStockInfo` 并没有 `codeAndMarket` 字段（会退化成 `mStkCode` + `m_stkMarket`
  拼接）；格式不一致时返回 `-1` → 下标被兜底成 `0` → **点第 5 只却打开第 1 只**。
  这类 bug **不崩、不报错**，只静默进错股票，比崩溃更难发现。

#### 2. 修复：加入自选后返回策略详情页，黄名不实时刷新

`feature/watchlist/WatchlistFeature.kt` + `WatchlistTargets.kt`

- 症状：在策略详情页点进个股详情页并加入自选，**返回后名称不变黄**；只有退出策略详情页再重进才变黄。
- 根因：着色只发生在 `BaseQuickAdapter.getView` 的后置钩子里；返回时行视图已存在、`getView`
  不再被调用。而 `hookActivityResume → observeConfig(allowRefresh = true)` 在**配置指纹未变化**时
  直接 `return`，于是根本不触发重绘。
- 改法：`onResume` 时对策略详情页**无条件强制重绘可见行**（遍历 `#lvStks` 的可见子 View，
  重新判定 + `setTextColor`），正确处理 ListView 的 header 位置偏移与 `HeaderViewListAdapter` 拆包；
  不调用 `notifyDataSetChanged`，避免 computing-layout 崩溃。「移除自选还原原色」「关闭开关还原原色」
  由同一条逻辑覆盖。

#### 3. 新增：策略详情页多选栏「全选 / 反选」按钮

`feature/strategyselect/*` + 配置链 + `ui/FeatureCatalog.kt` + 中英 strings，
详见 [`docs/FEATURE-SELECT-ALL.md`](docs/FEATURE-SELECT-ALL.md)。

- 实现方式：**LSPosed 运行时视图注入** —— 在「取消」按钮（`#tv_stg_add_zxg`）**左侧**插入一颗
  **从「取消」克隆**的同款按钮（背景含状态、字色、字号、字体、字距、内边距、对齐、行数、
  最小尺寸、LayoutParams 逐项复制）。
- 触发：给 `#tv_stg_add_zxg` 挂 `TextWatcher`，观察其文案在「勾选加入自选股 ↔ 取消」之间切换 ——
  **不**全局 Hook 超热路径 `TextView.setText`（行情页实时报价会频繁调用）。
- 动作：逐行调用 `ListView.performItemClick(...)`，走宿主自己的行点击监听器 —— 与用户手动点行
  **完全同一条**代码路径，宿主选中模型与底部「已选 N」自然同步，无需知道内部字段。
  - **必须覆盖屏外行**：`index` 从 `0` 走到 `total-1`，屏外行用 `Adapter.getView(pos, null, lv)`
    现造探针 View；**不能**只看 `ListView.childCount`（那只是可见行数）。
  - **必须分帧**：每行之间 `postDelayed(16ms)` —— 宿主每次切换后会刷新列表，同帧复用旧子 View 会失效
    （真机实测踩到过：「反选」只清掉第一行）。
  - 「是否已全选」以宿主维护的底部计数 `#tv_bottom_zxg_num` 为准（含屏外行）；计数明确（0 / 全部）时
    跳过逐行探状态，省掉屏外行的 `getView` 开销。`#ct_item` 解析失败时**保守放弃**并记日志 ——
    拿不到勾选态会把「全选」点成「反选」。
- **文案随状态切换**：未全选显示「**全选**」（点击勾选全部），已全选显示「**反选**」（点击取消全部选中）。
  重算时机：进入多选态、每次行点击（包裹宿主 `OnItemClickListener`）、按钮点击后。
- **与「取消」的间距**：**只加在注入按钮自己的 `rightMargin`（16dp）上，不改「取消」任何属性** ——
  保证「与取消样式一致」这条验收仍成立（间距是两按钮之间的距离，不是按钮内边距）。
- 防抖细节：`minWidth` 用 `paint.measureText` 取「全选 / 反选」较宽者（**不是**取 `src.width` ——
  文案切换途中会拿到旧文案宽度，把按钮撑过头、挤走「取消」）；注入按钮用 `View.generateViewId()`
  拿**独立 id**，避免与「取消」同 id 造成 `findViewById` 歧义与幂等判断失效。
- 新增配置键 `stg_select_all`（**功能总开关，出厂默认关**，登记进 `ConfigKeys.FEATURE_KEYS`）。

#### 4. 其他

- **「热重载目标进程」点击后必定给出结果提示**（`ui/SettingsTab.kt` + 中英 strings）。
  - 症状：目标进程在后台（或一切正常）时点「热重载目标进程」，屏幕上毫无动静，
    无法判断是否重载成功、是否需要重试。
  - 根因：`requestHotReload()` 返回 `String?`，设计上**只有**「没在跑目标进程」这一种情况返回文案，
    成功 / 失败一律 `null` —— 调用方 `?.let { Toast }` 直接跳过。
  - 改法：改为返回**非空** `String`，调用方无条件弹 Toast；文案覆盖 `HotReloadResult.Status` 的全部
    五种终态，另加一档本地「8 秒无回调」超时，以及「服务掉线」与原有的「无目标进程」。新增 6 条字符串
    （中英同步）。回调结果改由 `AtomicReference` 承接，`latch.await()` 的返回值不再被丢弃。
  - `docs/UI.md` 设置页表格、`docs/TROUBLESHOOTING.md` §8 热重载排查表同步为「看 Toast 定位问题」。
- `app/DebugConfigProvider.kt` 增加 `stg_direct_quote` / `stg_quote_swipe` / `stg_select_all` 三列，
  供开发期脚本化开关功能（原先只能开关 `enabled` 等四项）。
- 文档：新增 [`docs/FEATURE-SELECT-ALL.md`](docs/FEATURE-SELECT-ALL.md)；
  [`docs/FEATURE-DIRECT-QUOTE.md`](docs/FEATURE-DIRECT-QUOTE.md) 补 §8（崩溃根因、修法、验证）；
  `README.md` 文件树补 `feature/strategyselect/`。
- `app/build.gradle.kts`：`versionCode 30 → 32`、`versionName 2.11.2 → 2.12.1`。
  中间的 `2.12.0` **未单独发布**，其改动全部并入本次。

### 验证结果

真机：魅族 20 / Android 16 (SDK 36) / LSPosed 2.2.1 / 国信金太阳 8.6.0 (vc271)，模块 **2.12.1 (vc32)**。
被测策略 `100e`，**32 只股票**；列表区 `[0,820][1080,2205]` + 行高 138px ⇒ **一屏约 10 行，22 行在屏外**
（这是检验「是否只选了可见行」的现成样本）。

- **构建与红线**：`:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**；
  badging **2.12.1 / vc32**（debug / release 一致）；release dex 中 `Lio/github/libxposed/api`
  定义类 **0**；release manifest 无任何 `xposed*` meta-data；`ui/`、`app/`、`core/` 未 import
  `libxposed.api`，`ui/FeatureCatalog` 未引用 `FeatureManager`。四条红线均未触碰。
- **崩溃修复**：连续点击 **6/6 次**均直达 `StockFragAct`；点第 1/2/3/4/5/6 行，页面分别显示
  新华文轩 601811 / 澳弘电子 605058 / 航天南湖 688552 / 思特威-W 688213 / 华鑫股份 600621 /
  大智慧 601519 —— **与所点行一一对应，无下标偏移**；每次返回都停留在策略详情页；
  `logcat -b crash` 中 `ClassCastException` / `FATAL` 计数 **0**。
- **左右滑动**：开（`stg_quote_swipe=1`）→ 航天南湖 → 左滑 → 思特威-W → 左滑 → 华鑫股份 →
  右滑 → 思特威-W，**顺序与策略列表一致**；关（`=0`）→ 左滑两次仍停在同一只（count=1，不可滑）。
- **黄名实时刷新**（`tools/verify.py` 按像素采样名称主色）：
  - 不在自选的「思特威-W 688213」在个股页「+自选」→ 返回策略详情页（**未退出重进**）：
    `#202030` → **`#F88000`**；
  - 再「删除自选」→ 返回：**还原 `#202030`**。（测试后该股已移出自选，未留痕。）
- **全选 / 反选**：
  - 注入按钮 `[771,664][885,732]` 与「取消」`[927,664][1041,732]` **同为 114×68**，位于其**左侧**，
    间距 **42px ≈ 16dp**；像素采样：两按钮主色均 `#E8E8F8`、文字色均 `#285098`，**样式一致**成立。
  - 点「全选」→ 底部计数 **「已选 32 只股票」= 全部行数**；按钮文案 → **「反选」**；
    滚到列表**最底部**，可见的 13 个 `#ct_item` **全部 `checked=true`** ⇒ **屏外行确实被选中**。
  - 点「反选」→ 计数 → **0**、可见勾选框全部 `checked=false`、文案回「全选」。
  - 反复进出多选态 ×2：退出后按钮数 **0**、重新进入后 **1**（无重复注入）。
  - 关掉 `stg_select_all` → 按钮**即时消失**；重新打开并重进多选态 → 恢复 1 个。
- **未单独回归**：「热重载」那条需在「金太阳在后台」与「金太阳未运行」两种状态下各点一次，
  确认分别弹「已热重载」与「没有正在运行的目标程序」—— 本次未执行。
- **备注**：验证期间目标 App 登录态曾一度失效（跳 `com.guosen.loginmodule.ui.LoginNewAct`），
  等待后自愈；全程**未做任何登录 / 身份认证操作**（遵守项目红线）。
  另记一条已知限制：`FeatureManager` 的配置变化只走 `onConfigChanged`、**不补装钩子**，而功能出厂默认全关 ——
  **在设置里新开开关后必须 force-stop + 重启目标 App** 才会生效（关掉的方向即时生效）。

---

## [2.11.2] — 2026-10-15

功能菜单里的功能开关改为**默认全部关闭**；删掉二级菜单里与总开关重复的「直达」开关。

### 变更

- **二级菜单里与一级总开关重复的「直达」开关已删除**（`ui/StrategyQuoteDetail.kt`）。
  - 症状：总开关 `STG_DIRECT_QUOTE` 在**两层页面各画了一遍** —— 一级页面的
    「启用直达标准行情」和二级菜单「直达设置」里的「直达标准行情」是同一个配置键。
    用户在二级菜单里关掉它，一级页面的「XX设置」入口会**当场收起**，
    人被从二级菜单里"弹"回一级，看着像页面崩了；两级状态还得处处同步，漏刷一处就上下对不上。
  - 改法：删掉二级菜单里的那一项与它所在的「直达」分组。
    该入口本来就只在总开关打开后才展开，所以能进来时「直达」必然是开的 ——
    那个开关在这里关不掉任何有用的东西。删掉后开关只出现在它该在的那一层。
  - 「左右滑动」的 `enabled = direct` 保护**保留**：正常路径下它恒为 `true`，
    留着是兜住非常规路径（进程重建后路由被恢复、而配置已被重置）——
    那时「不直达就没有个股详情页可谈滑动」，置灰比可点更诚实。
  - 文案随之调整（中英同步）：二级页标题 / 入口名 `直达设置` → **`滑动设置`**，
    入口说明 `是否直达、是否支持左右滑动` → `是否支持左右滑动换股`；
    删除已无引用的 `section_stg_direct`、`item_stg_direct_quote` 及其 `_on/_off` 共 4 条。
- **功能开关的出厂默认由「开」改为「关」**（`core/ConfigKeys.kt`）。
  - 症状：装完模块第一次打开设置，功能菜单里两个功能（自选股高亮、策略详情直达行情）
    都是**默认开启**的 —— 用户还没看过、没勾选，模块就已经在改目标 App 的行为了。
  - 改法：`DEFAULT_ENABLED: true → false`、`DEFAULT_STG_DIRECT_QUOTE: true → false`。
    两个开关是全项目默认值的**唯一来源**，`ConfigSource`（目标进程读取）、
    `ConfigSnapshot.DEFAULT`、`ui/FeatureCatalog` 的 `defaultEnabled`、
    `DebugConfigProvider` 全部经它取值，改一处即全局生效。
  - **功能二级菜单里的参数保持默认开启**，不受影响：`SCOPE_STRATEGY`（染色作用域）、
    `STG_QUOTE_SWIPE`（左右滑动换股）、`COLOR`（高亮色）默认值照旧。
    二级入口只在总开关打开后才出现，进去时子项本就该是「已经配好」的状态。
- **「重置模块」的写值语义不变**（`app/ModulePreferences.kt`）。功能开关键仍然
  **显式写 `false`**，而不是改写回 `ConfigKeys.DEFAULTS`：现在两者结果一样，
  但显式 `false` 表达的是「重置 = 关掉」这个语义，不跟着默认值联动 ——
  哪天某个功能又要默认开启，重置逻辑不必跟着改。
- 注释与文档同步：`ConfigKeys` 的默认值注释、`docs/UI.md` §5.5.1、
  `docs/EXTENDING.md` 第 4 步新增「`defaultEnabled` 一律填 `false`」硬约定、
  `docs/FEATURE-DIRECT-QUOTE.md` 改动清单、`README.md` 功能特性表。
- `app/build.gradle.kts`：`versionCode 29 → 30`、`versionName 2.11.1 → 2.11.2`

> 注：已有用户**已经开着的开关不会被翻掉** —— 默认值只在键不存在时生效，
> 已经写进 remote preferences 的值原样保留。本改动只影响新装 / 重置后的初始状态。

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- 清除应用数据后首启：功能菜单两个开关均为**关**，不展开二级入口；
  打开任一开关 → 二级入口出现
- 「策略直达标准行情」二级菜单只剩「左右滑动」一项，页标题为「滑动设置」；
  已在两级开关之间反复切换，不再出现「二级里关掉 → 被弹回一级」
- `aapt2 dump resources`：`section_stg_direct` / `item_stg_direct_quote*` 均 **0** 处残留

---

## [2.11.1] — 2026-10-15

日志二级页底部遮挡修复、玻璃光效关闭时改用纯色材质。

### 变更

- **运行日志二级页：底部内容被手势导航条遮挡**（`ui/LogViewer.kt`）。
  - 症状：页面已沉浸（导航条区域透出页面底色），但最下面的「页脚说明」卡片压在
    手势条下面被遮住 —— 沉浸做对了，**内容却没有让位**。
  - 原因：上一版只给日志 `LazyColumn` 加了 `bottom = navInset` 的 `contentPadding`，
    而页脚说明与操作条在**列表之外**，压根没被让位到。
  - 改法：把让位提到外层 `Column` 上（`padding(bottom = LocalNavBarInset.current)`），
    整列抬到导航条之上；`LazyColumn` 的 `contentPadding` 恢复成普通的 10dp。
    背景仍铺满整屏（沉浸不变），但**内容全部落在导航条之上**。
- **「玻璃光效」关闭时，材质改为不透明纯色**（`ui/Glass.kt` 的 `glassSurfaceTint`）。
  - 症状：光效关掉（无模糊兜底）时面色仍是 0.70 半透明，底下滚过去的文字与图标
    直接透上来，顶栏/底栏/弹窗上的字看不清。
  - 改法：`effect = false` 时直接返回**不透明**的纯黑 / 纯白；`GlassAlphaMinimal`
    常量随之删除。既然不做模糊，就不该再当「玻璃」，老实做纯色栏。
  - 影响面：顶栏（`Glass.kt`）、悬浮底栏（`Dock.kt`）、弹窗卡片（`AppDialog.kt`）
    三处共用该函数，一处改完全都生效。
- `app/build.gradle.kts`：`versionCode 28 → 29`、`versionName 2.11.0 → 2.11.1`

> 注：关于页「技术细节 → 目标适配器」条目已在 [2.11.0] 删除，无需重复处理。

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- 真机：日志二级页页脚说明卡片完全在导航条之上；关闭「玻璃光效」后顶栏/底栏为纯色不透明
- `aapt2 dump strings`：`目标适配器` / `Target adapter` 均为 **0** 处残留

---

## [2.11.0] — 2026-10-15

首次启动同意弹窗、免责声明 Markdown 化重排、关于页精简。

### 变更

- **新增「首次启动同意免责声明」硬门槛**（`AgreementDialogSpec`）：
  - 未同意前弹窗**关不掉** —— 点空白不关、按返回只吞键不退出（`DialogSpec.dismissible = false`）；
  - 说明文字里的 **「《免责声明》」是可点击链接**，点了跳免责声明二级页看全文；
    回到首页时弹窗自动重新出现（判据是「未同意 **且** 在首页」，不用额外的"暂不显示"标志位）；
  - 底部**自绘勾选框**（Miuix 0.9.x 的 basic 包里没有 Checkbox）+ 文案
    「我已仔细阅读并同意免责声明的全部内容」，**未勾选时「同意」按钮置灰不可点**
    （`DialogButton(enabled = false)`，主色降到 38% 透明度）；
  - 样式沿用「重置」弹窗那套（同一个 `DialogHost` / `DialogCard` / 贴底弹窗布局），
    只多出链接与勾选行；
  - 同意状态存 `ConfigKeys.DISCLAIMER_ACCEPTED`：**不进 `ConfigSnapshot`**
    （目标进程不关心），**不在** `FEATURE_KEYS` / `FEATURE_PARAM_KEYS`（「重置模块」不会
    逼用户重新同意），但在 `DEFAULTS` 里（恢复出厂设置会重新要求同意）。
- **免责声明改为 Markdown 样式重排**：
  - 新增 `ui/MarkdownText.kt`（**自写子集渲染器，不引第三方库**）：支持
    `#` / `##` / `###` 标题层级、`---` 分隔线、`- ` 列表、`> ` 引用、
    行内 `**粗体**` / `*斜体*` / `` `代码` ``；标题层级用「字号 + 字重 + 颜色」
    三重区分（H1 20sp Bold、H2 16sp SemiBold **主色** + 主色竖条、H3 15sp Medium），
    正文 14sp / 行高 22sp。
  - `R.string.disclaimer_full`（中英）改写成 Markdown 结构：7 个二级标题分节、
    关键条款加粗、例外情形斜体、结尾「继续使用即视为接受」用引用块。
  - ⚠️ 文案必须是**单行 + `\n` 转义**形态 —— Android 会把字符串里的真实换行
    折叠成空格，一折叠空行就没了，Markdown 的分段与标题全部失效。
    （英文还得转义撇号 `\'`，否则 aapt2 直接编译失败。）
- **关于页「技术细节」删除「目标适配器」条目**，并清掉随之无用的
  `tech_adapter` / `tech_value_adapter` 字符串（中英）。
- `app/build.gradle.kts`：`versionCode 27 → 28`、`versionName 2.10.1 → 2.11.0`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- 真机：清掉 `disclaimer_accepted` 后启动 → 同意弹窗出现；未勾选时「同意」不可点；
  勾选后可点；点「《免责声明》」跳二级页；同意后重启不再弹
- `aapt2 dump badging`：versionCode `28` versionName `2.11.0`

---

## [2.10.1] — 2026-10-15

功能分区拆分、搜索框提示词留空、二级页手势导航条沉浸。

### 变更

- **功能分区拆成两个**（原「股票增强」拆掉）：
  - **策略页增强** `category_strategy` —— 改变**策略页交互行为**的增强。
    当前归属：策略详情直达标准行情。
  - **显示增强** `category_display` —— 只改**看到的样子**（颜色 / 字号 / 布局 / 动效）的增强。
    当前归属：自选股高亮。
  - 判据写进 `ui/FeatureCatalog.kt` 顶部注释（三问法 + 边界与例外），
    并在 `docs/EXTENDING.md` 第 4 步补了「分区怎么选（必读）」表，
    后续新增功能照表归类即可。`FEATURE_CATALOG` 顺序调整：策略页分区在前。
  - 资源：删 `category_stock`，新增 `category_strategy` / `category_display`（中英）。
- **功能搜索框提示词留空**：`search_hint` 中英文置空。
  提示词不再占用输入框视觉空间，用途由左侧放大镜图标表达。
- **二级页手势导航条（小白条）沉浸**（`SettingsActivity.SubScreen` + `ui/SystemBars.kt`）：
  - 根因：`SubScreen` 的内容区同时让开了 Scaffold 的**底部** inset
    （`padding.calculateBottomPadding()`），于是最后那 ~64px 永远是空的，
    系统手势条区域被填成一条纯色带 —— 即「不沉浸」。实测截图采样确认：
    y=2340~2399 整条都是页面底色 `#F7F7F7`，没有任何内容穿过。
  - 改法：内容区**只让开顶部**，底部 `0.dp`，一直铺到屏幕物理最底边；
    同时在 `ui/SystemBars.kt` 新增 `LocalNavBarInset` 并下发手势条高度，
    由各二级页在滚动内容末尾补 `24.dp + LocalNavBarInset.current` 的让位空白
    （与一级页用 `LocalDockInset` 给悬浮底栏让位同一套路，避免最后一项压在导航条上）。
  - 覆盖全部四个二级页：免责声明、染色设置、直达设置、日志。
- `app/build.gradle.kts`：`versionCode 26 → 27`、`versionName 2.10.0 → 2.10.1`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `27` versionName `2.10.1`
- 真机截图逐行采样：免责声明二级页底部导航条区域不再出现纯色带
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）

---

## [2.10.0] — 2026-10-15

新功能：**策略详情页直达「标准行情」+ 左右滑动切换股票**。

### 背景

「智能选股 → 我的策略 → 策略详情」里点一只股票，原来会先进一个**中间页**
（`AIStkDetailFragAct`，个股介绍），得再点右上角「标准行情」才到个股详情页，
而且进去后**不能左右滑动**换股；而「行情 / 自选」列表点股票是一步到位、可以滑的。

### 实测结论（真机探针，金太阳 8.6.0 / vc271）

三条路径的 Intent 契约对比（详见 [docs/FEATURE-DIRECT-QUOTE.md](docs/FEATURE-DIRECT-QUOTE.md)）：

| 来源 | action | extras | node_level | 结果 |
|---|---|---|---|---|
| 自选列表 | `quotes.stockDetail` | `adapter_key.stockList` ×33 + `stockIndex=2` | 2 | `StockFragAct`，pager **count=33** ✅ |
| 策略详情 | `router_ai_stk_detail` | `adapter_key{stockItem, stockList×7}` | 5 | `AIStkDetailFragAct`（中间页） |
| 中间页「标准行情」 | `quotes.stockDetail` | `adapter_key.stockInfo` ×1 | 6 | `StockFragAct`，pager **count=1** ❌ |

**「能不能滑动」就是 `adapter_key.stockList` 有没有传整张列表 + 顶层 `stockIndex` 的区别。**
同一个 `LockViewPager #vp_stocks` / `StockFragAdapter`，count 从 33 变成 1。

### 变更

- 新增功能 **`stg_direct_quote`「策略详情直达标准行情」**：
  - `feature/strategyquote/StgDirectQuoteTargets.kt`（新增）—— 实测得到的类名 / action / extra key 候选常量；
  - `feature/strategyquote/StgDirectQuoteFeature.kt`（新增）—— 挂 `EngineAct#startEngineAct*`，
    **放行之前**把 `EngineIntent` 的 action 从 `router_ai_stk_detail` 改写成 `quotes.stockDetail`，
    并把 `adapter_key.stockList` 里的 `StockInfo` 换成 `IntentStockInfo`（复用 App 自带的
    `IntentStockInfo(StockInfo)` 构造器）、补上顶层 `stockIndex`；
  - `feature/FeatureManager.kt` —— 登记新功能。
- 配置：`core/ConfigKeys.kt` 加 `STG_DIRECT_QUOTE`（功能开关）与 `STG_QUOTE_SWIPE`（子选项，
  归 `FEATURE_PARAM_KEYS`）；`ConfigSnapshot` / `ConfigSource` 同步。
- 界面：`ui/FeatureCatalog.kt` 加条目；新增 `ui/StrategyQuoteDetail.kt` 二级菜单
  （两个开关，副标题按状态取 `_on` / `_off` 串）；`SettingsActivity` 的
  二级页分发从「写死打开染色设置」改为**按功能 id 路由**。
- 新增开发工具（`tools/`）：`dev.sh`（无线调试保活 / 自动发现端口）、`adbw.sh`
  （带自动重连的 adb 包装）、`ui.sh` + `uidump.py`（控件树 dump / 按文字点击）、
  `glog.sh` + `glog_tail.py`（按游标读 LSPosed 模块日志增量）。
- `tools/probe` 升到 **v25**：新增「跳转链与 Intent 契约」侦察（捕获 startActivity 的
  全部 extras、Dialog/PopupWindow 形态、页面内 ViewPager/RecyclerView 结构、
  可点击控件的监听器类名、任意类的构造器与字段）。

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- 真机：目标进程日志确认 `策略直达标准行情：已挂 2 个引擎跳转点` / `功能安装完成：2/2，共 4 个钩子`
- **用户真机实测：点股票直达个股详情页，左右滑动可切换股票** ✅

### 已知边界

- `node_level` 未改动（保持策略侧的 5）。若后续发现返回栈行为异常，再对齐行情侧的 2。
- `stockList` 的替换采用「原地清空重填」，以保留 Bundle 原有的存储方式
  （Parcelable / Serializable 都兼容），避免猜错类型读不到。

---

## [2.9.9] — 2026-10-15

「玻璃光效」开关的副标题跟随开关状态变化。

### 变更

- **副标题按状态取不同文案**（`ui/SettingsTab.kt` + 中英 `strings.xml`）：
  开 → **「完整的玻璃光效」**（`item_glass_effect_summary_on`）、
  关 → **「简约版本」**（`item_glass_effect_summary_off`）。
  原来是静态说明 `item_glass_effect_summary` =「完整的玻璃光效和简约版本」——
  两种形态都写在一句话里，读不出当前处在哪一档；现在与「液态玻璃」
  （仅关掉时给 `liquid_glass_off`）、「可预测返回」、「桌面图标」同一套写法：
  **副标题用来描述「当前状态」的，按状态取不同字符串**。
- 英文：`Full glass lighting` / `Minimal variant`。
- 资源：删除 `item_glass_effect_summary`，新增 `item_glass_effect_summary_on` / `_off`
  （沿用项目既有 `_on` / `_off` 后缀约定，不改 key 命名风格）。
- `app/build.gradle.kts`：`versionCode 24 → 25`、`versionName 2.9.8 → 2.9.9`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（1m 5s）
- release APK **1 445 080 B**；debug APK **10 891 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `25` versionName `2.9.9`
- `aapt2 dump strings`：中英四条新文案均已进包，旧静态文案 0 残留
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）

### 仍未做

- **真机验证**：切换开关时副标题是否即时刷新（`rememberBoolPref` 驱动的重组）
  需在设备上确认。

---

## [2.9.8] — 2026-10-15

重置弹窗副标题改为强提示文案。

### 变更

- **`dialog_reset_message` 换成短促的强提示**：
  - 中文：`将关闭全部功能（含默认开启的），并把功能参数恢复为默认值。界面设置不受影响，也不会退出本页。`
    → **`重置模块配置后所有数据将会删除！`**
  - 英文：长句 → **`All data will be deleted after the module configuration is reset!`**
- `app/build.gradle.kts`：`versionCode 23 → 24`、`versionName 2.9.7 → 2.9.8`

> ⚠️ **文案与实际行为不符，已向用户说明**：`ModulePreferences.resetAllFeaturesDeferred()`
> 只做 `writeFeatureDefaults()` —— 关掉功能开关 + 把**功能参数**写回默认值，
> **不删除任何文件 / 配置**；模块级设置（主题 / 语言 / 桌面图标 / 玻璃）完全不受影响，
> 「模块」页的备份文件也不会被碰。文案里的「所有数据将会删除」属于夸大警示，
> 并且与 `README`「不修改、不上传任何数据」的口径、以及重置完成后的 Toast
> `已关闭全部功能并恢复默认参数` 互相矛盾。用户坚持要这版文案，故保留，
> 若后续要改回准确表述，改这两处字符串即可。

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `24` versionName `2.9.8`
- `aapt2 dump strings`：新中文 / 英文文案已进包
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）

### 仍未做

- **真机验证**：新文案在弹窗内的排版（15sp、居中、短句单行）需设备确认。

---

## [2.9.7] — 2026-10-15

重置弹窗两个按钮微调尺寸（各加高 2dp、收窄 2dp）。

### 变更

- **确认按钮尺寸**（`ui/AppDialog.kt`）：
  - `DialogButton` 纵向内边距 `11dp → 12dp` —— 按钮**加高 2dp**（上下各 1dp）；
  - 按钮行间距 `12dp → 16dp` —— 两颗 `weight(1f)` 等宽按钮**各收窄 2dp**，
    总宽不变、外缘不动，只是中间让出 4dp。
  - 为什么调间距而不是改按钮本身：`weight(1f)` 的宽度是「行宽 − 间距」算出来的，
    想让**单颗**按钮变窄只能调间距（或整行两侧留白），没法直接给它定宽。
- `app/build.gradle.kts`：`versionCode 22 → 23`、`versionName 2.9.6 → 2.9.7`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（1m 1s）
- release APK **1 444 848 B**；debug APK **10 891 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `23` versionName `2.9.7`
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）

### 仍未做

- **真机验证**：按钮手感与弹窗字号观感需在设备上确认。

---

## [2.9.6] — 2026-10-15

重置弹窗字号折中定稿（18sp / 15sp）—— 2.9.5 的 20sp 被反馈「太大」。

### 变更

- **重置弹窗主 / 副标题下探到折中档**（`ui/AppDialog.kt`）：
  - 主标题 `title3`（20sp）→ **`title4`（18sp）** + Medium；
  - 副标题 `body1`（16sp）→ **15sp**（Miuix 文字样式表没有 15 这一档：
    body2 = 14、body1 = 16，按用户要求取二者中间，故直接写 `15.sp`）。
  - 三轮定稿：主 **17 → 20 → 18**、副 **14 → 16 → 15**。17sp（= 卡片标题 `headline1`）
    放在整宽弹窗里居中看就是「比外面的字小一号」，而对齐顶栏标题的 20sp 又过大 ——
    18sp（`title4`）是中间那一档的稳定解；正文同理落在 15sp。
- `app/build.gradle.kts`：`versionCode 21 → 22`、`versionName 2.9.5 → 2.9.6`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（57s）
- release APK **1 444 848 B**；debug APK **10 891 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `22` versionName `2.9.6`
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）
- debug dex 符号确认：`getTitle4` 1 处（新主标题样式）；`getTitle3` / `getBody1`
  已归零（上一版引用被替换）

### 仍未做

- **真机验证**：18sp / 15sp 的观感需在设备上确认。

---

## [2.9.5] — 2026-10-15

重置弹窗字号再加大一号（2.9.4 之后用户反馈主 / 副标题观感仍比外面的字小一号）。

### 变更

- **重置弹窗主 / 副标题整体上调一档**（`ui/AppDialog.kt`）：
  - 主标题 `headline1`（17sp）→ **`title3`（20sp）** + Medium —— 与 **Miuix
    `SmallTopAppBar` 的标题同号**（`TopAppBarKt` 里标题用 `textStyles.title3` +
    `FontWeight.Medium`），也就是页面上最显眼的那行「外面的字」。
    2.9.4 按「与主页卡片标题一致」取 17sp（headline1），但 17sp 恰好比 20sp 低一档 ——
    弹窗标题在整宽卡片上居中、旁边就是 20sp 的顶栏标题，观感自然「小一号」。
  - 副标题 `body2`（14sp）→ **`body1`（16sp）**，与主标题保持 20 : 16 的层级差，
    仍是 Normal 字重；正文变长后贴底卡片随之变高，仍在安全范围内。
  - 两处继续引用 `MiuixTheme.textStyles`（不手写 sp），随主题字体自动保持一致。
- `app/build.gradle.kts`：`versionCode 20 → 21`、`versionName 2.9.4 → 2.9.5`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（58s）
- release APK **1 444 848 B**；debug APK **10 891 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `21` versionName `2.9.5`
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）
- debug dex 符号确认：`getTitle3` / `getBody1` 各 1 处（重置弹窗标题 / 正文），
  `getHeadline1` 在 ui dex 中已归零（旧的 17sp 引用被替换）

### 仍未做

- **真机验证**：环境无 `adb`。20sp / 16sp 的观感（是否与顶栏标题齐平、卡片是否过高）
  需在设备上确认；若仍偏小，下一档是 `title2`（24sp）。

---

## [2.9.4] — 2026-10-15

四项界面修复（Dock 放大镜倍率收敛 / 主题设置弹窗渐隐渐出 / 弹窗按压高亮裁剪 / 重置弹窗字号与搜索框配色）。

### 变更

- **Dock 放大镜倍率下调、观感更柔和**：`KnobScale` `0.34 → **0.22**`（等比）。
  放大后高度 `54dp × 1.22 ≈ 66dp`，只比 64dp 的胶囊探出一线（2.9.3 的 72dp 明显撑出）；
  折射 `lens(26dp, 48dp)` → **`lens(20dp, 36dp)`**（强度仍随捏住进度成长）。
  「被拿起来」的观感保留，但不再猛。
- **主题设置弹窗补「渐隐渐出」，与缩放动画独立运行**：`DialogHost` 新增**第二个
  `Animatable`（`fade`）**专管 alpha —— 入场 0 → 1、出场 1 → 0（`DialogFadeMillis = 180`）；
  缩放仍由 `progress` 驱动（`DialogMillis = 220`）。两条进度**互不读写**、各自跑在自己的
  协程里：入场是两个 `LaunchedEffect`，出场是两条 `launch` 并发、`join()` 齐了才
  `finishDismiss()` —— 调整任一条的时长 / 曲线都不会牵动另一条。
  贴底确认弹窗（重置）不渐隐（`fade` 恒 1），行为与 2.9.3 完全一致。
- **弹窗内按压高亮裁进卡片圆角**：Miuix 的 `MiuixIndicationInstance.draw` 按压时给
  **整个节点 `drawRect` 一层色**，`ChoiceRow` 是满宽行 → 高亮为矩形，首 / 末行会越过
  28dp 圆角、糊出弹窗之外。`DialogCard` 的内容层加 **`.clip(shape)`**，把高亮
  （及全部子节点绘制）限制在弹窗范围内；**只裁内容层、不裁外层** ——
  外层还画着 `drawBackdrop` 的外投影，裁了会连投影一起切掉。
- **重置弹窗主 / 副标题字体对齐主页**：主标题改用主题文字样式
  **`headline1`（17sp）+ Medium**（= 主页卡片标题的字号与字重；原先手写
  17sp + SemiBold，字号虽同、字重重一档，看起来像「更大一号」）；
  副标题改用 **`body2`（14sp）**（= 主页卡片摘要）。两处不再手写 sp，
  直接引用 `MiuixTheme.textStyles` —— 随主题字体自动保持一致。
- **搜索框配色对齐卡片、对比度增强**：背景由 `TextField` 默认的
  `secondaryContainer`（深色 #434343 / 浅色 #F0F0F0）显式换成 **`surfaceContainer`**
  （Card 默认色：深色 #242424 / 浅色 #FFFFFF）—— 与卡片同色；
  前置图标 `onSurfaceVariantSummary` → **`onSurfaceSecondary`**、
  占位文字 `onSecondaryContainer` → **`onSurfaceSecondary`**（浅色 80% 黑 / 深色 80% 白），
  比已输入正文弱一档、但明显比原来的灰更清晰。
- `app/build.gradle.kts`：`versionCode 19 → 20`、`versionName 2.9.3 → 2.9.4`

### 资源 / 版本

- 新增常量：`DialogFadeMillis = 180`（弹窗渐隐渐出时长，独立于 `DialogMillis = 220`）
- 修改常量：`KnobScale` 0.34 → **0.22f**；滑块放大镜 `lens` 26/48dp → **20/36dp**
- 新增 `DialogHost` 状态：`fade: Animatable`（`isMenu` 时从 0 起，否则恒 1）
- 删除：无
- 版本 2.9.3/vc19 → **2.9.4/vc20**；`applicationId` 仍为 `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（1m 1s）
- release APK **1 444 848 B**；debug APK **10 891 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `20` versionName `2.9.4`
  （`targetSdkVersion 36` / `compileSdkVersion 37`）
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release）
- debug dex 符号确认：`DialogFadeMillis` / `KnobScale` / `fadeValue` 均已落地；
  `AppDialogKt$DialogHost$3$1$fadeDone$1` 与 `$scaleDone$1`（两条并发出场协程）、
  捕获的 `$fade: Animatable`、`getOnSurfaceSecondary`（搜索框配色）、
  `ClipKt.clip` 调用点均在 dex 中可见

### 仍未做

- **真机验证**：当前环境没有 `adb`。四项改动只过编译 + 静态校验，需在设备上再走一遍：
  放大镜倍率手感（1.22×）、主题弹窗渐隐渐出与缩放是否互不干扰、按压高亮在圆角处是否收住、
  重置弹窗字号与搜索框底色 / 对比度。

---

## [2.9.3] — 2026-10-15

六项界面打磨（搜索框落位 / 弹窗缩回动画与压黑 / 重置弹窗配色与比例 / Dock 滑块放大镜 / 概览状态卡高度与图标）。

### 变更

- **搜索框从顶栏移到功能列表顶部，并去掉动画**：
  `FeatureTab` 新增 `searchState: TextFieldState` 参数（取代旧的 `query: String`），
  搜索框作为功能列表的**第一个元素** `FeatureSearchField(searchState)`（纯 `TextField` +
  `cardPadding()`，无 `AnimatedVisibility`）；`SettingsActivity` 删除顶栏里的
  `FeatureSearchField` 函数及其竖向动画 imports，`HomeScaffold` 仍 `rememberTextFieldState()`
  提升状态，关键词切走再切回不丢。顶栏四个板块完全一致、不再随「是否在功能页」变高。

- **主题设置弹窗补全缩回动画 + 遮罩加深**：
  `DialogController.dismiss()` 由「选择类立即置空、贴底才置 `closing`」改为**两种形态都只置
  `closing`**，`LaunchedEffect(controller.closing)` 播完出场动画再 `finishDismiss()`
  （`closing` 期间 `spec` 保留，不会渲染空壳）。遮罩 `ScrimAlpha` **0.32 → 0.48**
  （主题设置与重置模块共用同一遮罩，一次加深两处同步生效）。

- **重置弹窗标题与正文统一颜色**：`ConfirmDialogSpec` 正文由 `onSurfaceContainerVariant`
  改 `onSurfaceContainer`，与标题同色——正文只是标题的说明，不是两级信息，两个近似灰反而
  让人去找层级差。

- **重置弹窗拉高、去扁长**：纵向内边距 `22.dp → 32.dp`、说明与按钮间距 `20.dp → 28.dp`
  （`DialogCard` 的 `sheet` 分支）。

- **Dock 拖拽滑块放大镜修复（最核心）**：
  - 新增 `val dockBackdrop = rememberLayerBackdrop { drawContent() }`，把「玻璃胶囊 + 图标行」
    单独录进图层；外层 `Box(Modifier.layerBackdrop(dockBackdrop))` 包住内容层，
    滑块 `Box` 移到内容层**之上**、只采样 `dockBackdrop` —— 修掉「放大镜穿透底栏、透出下方内容」。
  - 滑块 `KnobScaleX = 0.06f` / `KnobScaleY = 0.26f` 非等比常量删除，改为
    **`KnobScale = 0.34f` 等比**（`scaleX = scaleY = 1f + KnobScale * magnify`），
    高度 `DockHeight - KnobInset*2`（= 54dp）× 1.34 ≈ **72dp > 64dp 胶囊**，宽高同步增大。
  - `GlassDockItem` 删掉 `magnify` 参数与图标缩放 / 文字 `alpha = 1f - magnify` 淡出逻辑
    —— 滑块经过标题时标题与图标原样保留。
  - 滑块 `magnify > 0.01f` 时 `drawBackdrop(backdrop = dockBackdrop, effects = {
    vibrancy(); lens(26.dp.toPx()*magnify, 48.dp.toPx()*magnify) }, highlight = Highlight.Default,
    shadow = Shadow(16.dp, 0.30f), innerShadow = InnerShadow.Default,
    onDrawSurface = { drawRect(primary.copy(alpha = 0.14f + 0.10f*magnify)) })`
    —— 苹果液态玻璃（Liquid Glass）滑块质感。

- **概览状态卡高度回退 + 图标再向左上移**：
  `Modifier.size(170.dp)` 的图标原先是 Box 直接子节点，`Modifier.offset` 不改正测量，
  卡片高度被图标顶到 170dp（`heightIn(min = 148.dp)` 从未真正生效）。改把图标移进
  `Box(Modifier.matchParentSize())`（不参与父级测量），卡片高度**固定 148dp**；
  `StatusCardIconInset` `16.dp → 26.dp`，图标再向左上挪 10dp（露出约 111dp 见方 ≈ 65%）。

### 资源 / 版本

- 新增常量：`KnobScale = 0.34f`（取代 `KnobScaleX`/`KnobScaleY`/`IconMagnify`）、
  `KnobInset = 5.dp`、`KnobSideInset = 4.dp`
- 修改常量：`ScrimAlpha` 0.32 → **0.48f**、`StatusCardIconInset` 16 → **26.dp**
- 删除：`FeatureSearchField` 的 `AnimatedVisibility` 竖向动画、`GlassDockItem.magnify` 参数、
  状态卡装饰图标的「参与测量」式摆放
- 版本 2.9.2/vc18 → **2.9.3/vc19**；`applicationId` 仍为 `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（完整构建 1m 4s）
- release APK **1 444 848 B**；debug APK **11 108 549 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `19` versionName `2.9.3`
  （`targetSdkVersion 36` / `compileSdkVersion 37`）
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release 与 debug 均为 0）
- debug dex 符号确认：`dockBackdrop` / `KnobScale` / `StatusCardIconInset` /
  `ScrimAlpha` / `closing` 均已落地；`FeatureTab` 形参已为 `searchState`

### 仍未做

- **真机验证**：当前环境没有 `adb`，本轮六项改动（搜索框落位、弹窗缩回与压黑、重置弹窗
  配色与比例、Dock 滑块放大镜、状态卡高度与图标）只过了编译 + 静态校验，需在设备上再走一遍。

---

## [2.9.2] — 2026-10-15

弹层体系整体翻新（两种形态 / 渐变压黑遮罩 / 统一主题色确认键）、搜索框动画改为竖向、
概览状态卡字号与图标微调。

### 变更

- **搜索框进 / 出动画改为竖向**：`FeatureSearchField` 由「横向滑入 + 方向跟板块切换走」
  改为 `expandVertically(expandFrom = Alignment.Top)` +
  `shrinkVertically(shrinkTowards = Alignment.Top)` + `-it/4` 同向位移 ——
  「从上往下出现、从下往上消失」。与板块的左右平移**完全解耦**，消除从功能页切走时
  动画从左上 / 右上飞过来的割裂感；`MainScreen` 里的 `tabForward` 参数随之删除。
- **弹窗标题移除**：主题 / 语言 / 日志等级三个选择类弹窗不再画标题，
  `DialogSpec` 接口的 `title` 字段整体删除（`ChoiceDialogSpec` 只剩
  `items / selectedIndex / onSelect / anchor`）。
- **弹窗入场动画改为右上角原点缩放**：`TransformOrigin(1f, 0f)` + `AppearScale = 0.80f`，
  视觉上是「从右上往右下方向展开」；同时**全部改用 `tween`，去掉所有 `spring` / 回弹过冲**。
- **遮罩渐变压黑**：所有弹窗（含此前不画遮罩的锚定菜单）统一加
  `Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = ScrimAlpha * progress)))`，
  `progress` 由 0 → 1，遮罩由透明渐变到 0.32，不再「啪」地一下变暗。
- **重置模块确认弹窗改为贴底形态**：从屏幕下方往上弹出、`translationY = (1 - progress) × height`、
  关闭时向下滑走；宽度 `= width - 2 × 12dp`，与主页卡片左右边缘完全对齐；
  底部再抬过导航条（`WindowInsets.navigationBars.getBottom(density)`）。
- **确认按钮统一用 Miuix 主题色**：强调按钮底色 `MiuixTheme.colorScheme.primary` +
  文字 `onPrimary`（原为 `primary.copy(alpha = 0.16f)` 的浅色底，偏灰）。
- **概览状态卡字号上调 + 图标放大并向左上微调**：

  | 项 | 2.9.1 | 2.9.2 |
  |---|---|---|
  | 标题 / 版本 / API 字号 | 20 / 14 / 13 sp | **22 / 16 / 15 sp** |
  | 图标尺寸 | 150dp | **170dp** |
  | 图标透明度 | 0.18f | **0.16f** |
  | 图标偏移 | `75.dp, 75.dp` | `170/2 - 16, 170/2 - 16` |

  偏移改由 `StatusCardIconSize / 2f - StatusCardIconInset` 推导，各推半个身位后再
  回缩 `StatusCardIconInset = 16.dp`，露出约 **101dp 见方（≈60%）** ——
  不再是「四分之一不可见」的生硬切割。

### 资源 / 版本

- 新增常量：`StatusCardIconSize` 150 → **170.dp**、新增 `StatusCardIconInset = 16.dp`
- 删除常量 / 参数：`DialogSpec.title`、`ChoiceDialogSpec.title`、`MainScreen.tabForward`
- 版本 2.9.1/vc17 → **2.9.2/vc18**；`applicationId` 仍为 `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**（55s）
- release APK **1 444 848 B**；debug APK **11 108 477 B**
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `18` versionName `2.9.2`
  （`targetSdkVersion 36` / `compileSdkVersion 37`）
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**（release 与 debug 均为 0）
- debug dex 符号确认：`StatusCardIconInset` / `StatusCardIconSize` / `AppearScale` /
  `finishDismiss` / `getClosing` 均已落地；三处 `ChoiceDialogSpec(...)` 调用已无 `title` 参数

### 仍未做

- **真机验证**：当前环境没有 `adb`，本轮改动（弹层两种形态、入场 / 退出动画、
  贴底确认弹窗、状态卡字号与图标）只过了编译 + 静态校验，需要在设备上再走一遍。

---

## [2.9.1] — 2026-10-15

概览页副标题与状态卡版式调整、功能搜索框补上切换动画、启动器图标收紧留白。

### 变更

- **概览副标题 →「环境概览」**：`subtitle_module` 由「模块 · 环境」改为「环境概览」
  （英文 `Module · Environment` → `Environment`）。
- **状态卡纵向拉长**：`heightIn(min = 148.dp)`（原内容高度约 97dp，+50%），
  三行文字改在 `Box` 里 `align(CenterStart)` 垂直居中，留白更从容。
- **状态卡图标放大并移到右下角，只露左上四分之一**：
  - 尺寸 `52.dp → 150.dp`，`tint` 从实色降到 `accent.copy(alpha = 0.18f)`；
  - `align(BottomEnd)` + `offset(x = 75.dp, y = 75.dp)` 各推**半个身位**，
    图标中心正好落在卡片右下角，卡内只剩左上四分之一；
  - `insideMargin` 由 `16/14dp` 改为 **`0.dp`**，内边距改由文字列自己加 ——
    否则图标会被内边距提前裁一刀，露出来的就不止四分之一。
  - **不需要自己包 `clip`**：Miuix `Card` 的 `BasicCard` 内部走 `squircleSurface`，
    其中调用了 `ClipKt.clip(modifier, shape)`（`javap -c` 逆 `miuix-squircle`
    的 `SquircleBackgroundKt` 确认），溢出部分自动被切掉。
- **功能搜索框补上「左右切换」消失动画**：`FeatureSearchField` 由
  `if (!visible) return`（一帧直接消失）改为 `AnimatedVisibility` ——
  横向 `slideInHorizontally` / `slideOutHorizontally` 方向**跟板块切换方向一致**
  （往右切从右进、向左出），叠 `fadeIn/fadeOut` 与 `expandVertically/shrinkVertically`
  （少了竖向动画，退出那一帧顶栏高度会突然塌一下）。
  方向由 `MainScreen` 在 `onSelectTab` 里**切换的那一刻**锁定并作为
  `tabForward` 传给 `HomeScaffold`。
- **启动器图标：箭头缩小 + 四周留白**：整条折线绕 (54,54) 等比缩到 **0.82**，
  箭头臂长 `13 → 9.5`，描边 `7 → 6.5`。

  | | 2.6.0 | 2.9.1 |
  |---|---|---|
  | 外接框宽 | 63（占安全区 87.5%） | **52.5（72.9%）** |
  | 左右留白 | 4.5 | **9.75** |
  | 上下留白 | 12.5 | **16.25** |

  外接框中心仍精确落在 (54,54)。同步更新 `ic_launcher_foreground.xml`、
  `ic_launcher_monochrome.xml` 与 `tools/gen_launcher_icons.py` 的
  `POLYLINE` / `ARROW` / `STROKE` / 渐变轴，并重跑脚本重新生成五档位图。

### 资源 / 版本

- 改写字符串：`subtitle_module`（`环境概览` / `Environment`）
- 新增常量：`StatusCardMinHeight = 148.dp`、`StatusCardIconSize = 150.dp`
- 重生成资源：`mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.png`
- 版本 2.9.0/vc16 → **2.9.1/vc17**；`applicationId` 仍为 `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- release APK **1 444 848 B**；debug APK 10 891 549 B
- `aapt2 dump badging`：`gsauxiliary.m.venn` versionCode `17` versionName `2.9.1`
- `aapt2 dump strings`：`环境概览` / `Environment` 均在
- `aapt2 dump xmltree`（debug APK）：前景层与单色层
  `pathData = "M31,70.5 L44,55.5 L55.5,62 L77,37.5 M67.5,37.5 L77,37.5 L77,47"`、
  `strokeWidth = 6.5`，与源码一致
- debug APK 内 10 张 launcher 位图尺寸与脚本输出**逐项一致**
  （1099 / 1673 / 2179 / 3114 / 3985，round 1383 / 2113 / 2775 / 4072 / 5365 字节）
- `dexdump` 红线复检：`Lio/github/libxposed/api` **定义类 0 个**
  （debug dex 里 33 处均为 `compileOnly` 引用，非定义；release 里也是 0）；
  `Lcom/wb/gszx` 残留 **0** 处；release 里被 keep 的类仍正好 7 个
- debug dex 确认新代码落地：`ModuleTabKt.StatusCardMinHeight` /
  `StatusCardIconSize`、`FeatureSearchField`（已带 `AnimatedVisibility`）
- 顺带修掉 `docs/UI.md` 里 §3.1 正文 + §3.2 被重复粘贴一份的结构错误，
  并把 §1.3.3 挪回 §1.3.4 / §1.3.5 之前（子节顺序恢复）

### 仍未做

- **真机验证**：当前环境没有 `adb`，本轮改动（状态卡版式、搜索框动画、
  新启动器图标）只过了编译 + 静态校验，需要在设备上再走一遍。

---

## [2.9.0] — 2026-10-15

「深色模式」更名为「主题设置」并彻底消除切换闪屏、弹窗改为相对触发控件定位且
一次性呈现内容、Dock 手势合并为单一状态机并新增拖动放大镜、玻璃进一步提升通透度、
热重载提示精简为一句、免责声明改写为公文体。

### 修复

- **主题切换闪屏（深→浅「先变白再闪黑最后变白」，浅→深同样）**：2.8.0 的
  「旧配色盖一层再淡出」思路对，但实现有三处独立缺陷，逐帧露馅：

  | 根因 | 症状 | 修法 |
  |---|---|---|
  | `MiuixTheme(colors = if (dark) …)` 直接用**目标值** | 当帧就换成新配色，遮罩还没铺 | 引入 `shownDark`（渲染值）与 `dark`（目标值）**分离** |
  | 遮罩在 `LaunchedEffect` 里才 `snapTo(1f)` | 遮罩晚一帧出现，中间露出新配色的白 / 黑 | `snapTo` 提到切色之前，**先铺满再切** |
  | `if (veil != null) Box(...)` **条件挂载** | 节点插入那一帧还没画出来 → 闪黑 / 闪白 | 遮罩**常驻**，用 `alpha` 控制；`withFrameNanos { }` 再等一帧 |

  现在 `AppTheme` 里 `shownDark` / `veilColor` / `veilAlpha` 三件套 + `withFrameNanos`
  到位，切换过程只剩一次平滑淡出（`ThemeFadeMillis = 320`）。
- **弹窗出现前 / 关闭时先渲染一个「空白弹窗」**：两处独立根因 ——
  ① 入场做了透明度渐显，前几帧只有淡淡轮廓、像先弹了个空框；
  ② `dismiss()` 先把 `spec` 置空再跑退出动画，于是渲染出一个没有标题和选项的空卡片。
  修法：**入场只缩放不渐显**（`AppearScale = 0.94f`，`tween(180)`），
  **`dismiss()` 立即置空、取消退出动画** —— 内容一次性完整呈现、关闭直接消失。
- **Dock 点击与拖动冲突、点击偶发闪烁**：父级 `detectHorizontalDragGestures` +
  子级 `combinedClickable` 是**两条手势链**，手指轻抖越过 `touchSlop` 时父级抢先
  拖动并 `consume()`，子级点击被取消 → 「既没切成板块、滑块又抖一下」。
  2.9.0 把**点击 / 拖动 / 长按合并进单个 `awaitEachGesture`**，用同一份状态机判定，
  三者互斥（拖动 > 长按 > 点击），从根上消除冲突。
- **英文 `msg_no_running_target` 仍带多余后缀**：`No running target process — open
  GoldSun once first` → `No running target program`，与中文一致。

### 变更

- **「深色模式」→「主题设置」**：`item_theme` 中英同步（`主题设置` / `Theme`）——
  它管的是「跟随系统 / 亮色 / 暗色」三选一，叫「深色模式」名不副实。
  弹窗标题取自同一资源，自动跟随。
- **弹窗改为相对触发控件定位**：新增 `DialogSpec`（`sealed interface`，
  带 `anchor: Rect?`），`ChoiceDialogSpec` / `ConfirmDialogSpec` 为其子类型；
  `SettingsTab` 三处 `ArrowPreference` 用 `onGloballyPositioned { boundsInWindow() }`
  采集锚点。`DialogHost` 改用 **`SubcomposeLayout`** 先量卡片尺寸再算坐标，**一次成型**：

  - **优先显示在控件右下方**（右对齐控件右边缘，`x = anchor.right - cardW`）；
  - **下方空间不足则翻到右上方**（`y = anchor.top - gap - cardH`）；
  - `coerceIn` 夹住左右、`coerceAtLeast` 兜住上边，保证不出屏；
  - **锚定时不画遮罩**，缩放原点取贴控件那一角（右上 `TransformOrigin(1f, 0f)`）；
  - `DialogHost` 从 `HomeScaffold` 内容层**上移到 `MainScreen` 最外层 `Box`** ——
    锚点是窗口坐标，宿主必须与窗口原点对齐。
- **Dock 拖动视觉：放大蓝色高光 + 放大镜**：新增 `magnify`（`animateFloatAsState`，
  0→1，`tween(180)`）统一驱动三处 —— 滑块 `graphicsLayer` 纵向拉伸（`scaleY = 1+0.26·m`）、
  高光在 `magnify > 0.01f` 时改用 `drawBackdrop` + `lens(18dp, 34dp)` 做折射放大镜
  （`onDrawSurface` 面色随 `magnify` 加深）、当前板块图标同步放大（`1+0.30·m`）、
  文字淡出（`alpha = 1-m`）。松手 `magnify` 回 0 全部还原。
  `GlassDockItem` **不再挂 `clickable` / `combinedClickable`**，手势全部收归底栏。
- **玻璃进一步通透**：`GlassAlphaFull` `0.52 → 0.30`、`GlassAlphaMinimal` `0.84 → 0.70`。
  完整版有 `blur()` 兜底，0.30 仍可读；简约版无模糊，0.70 是「通透 ↔ 可读」的平衡点。
- **热重载提示精简为一句**：`msg_no_running_target` 中文
  「没有正在运行的目标程序」、英文 `No running target program`，删除后续内容。
- **免责声明改写为公文体（红头文件风格）**：`disclaimer_full` 中英双版重写为
  「本软件（下称"本模块"）系开发者基于 Android 逆向工程与 Hook 技术学习目的
  自行编写的开源软件……为明确各方权利义务、防范法律风险，现就本模块的使用及
  相关事宜作如下声明」，正文分「一、关于使用行为的认定 / 二、关于责任的完全免除 /
  三、关于担保与维护 / 四、关于合规义务 / 五、关于关联关系与商标 /
  六、关于个人信息 / 七、关于条款效力」，**去掉全部【】符号**，结尾
  「使用者继续使用本模块的，即视为已接受修订后的声明」。

### 资源 / 版本

- 改写字符串：`item_theme`（`主题设置` / `Theme`）、
  `msg_no_running_target`（`没有正在运行的目标程序` / `No running target program`）、
  `disclaimer_full`（中英各一份，公文体，无【】）
- 新增代码符号：`DialogSpec`（sealed interface）、`AppearScale` / `MagnifyMillis` /
  `KnobScaleY` / `KnobScaleX` / `IconMagnify` 等常量
- 版本 2.8.0/vc15 → **2.9.0/vc16**；`applicationId` 仍为 `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
  （R8 的 30 条 `kotlin metadata` 警告为既有现象，不影响产物）
- release APK **1 446 664 B**；debug APK 11 119 530 B
- `aapt2 dump badging`：`package: name='gsauxiliary.m.venn' versionCode='16'
  versionName='2.9.0'`，label `GSAuxiliary`
- `aapt2 dump strings`：`主题设置` / `没有正在运行的目标程序` 均在；
  `disclaimer_full` 公文体首句与 `I. DETERMINATION` / `VII. VALIDITY OF TERMS`
  原样保留，引号与撇号未被 aapt2 吃掉；全包 `【` 计数 **0**
- `dexdump` 红线：`Lio/github/libxposed/api` 定义类 **0** 个（`api` 仍为 `compileOnly`）；
  `Lcom/wb/gszx` 残留 **0** 处；release 里被 keep 的类仍正好 7 个
- debug dex 确认新代码落地：`AppDialogKt` / `DialogController` / `DialogSpec` /
  `ChoiceDialogSpec` / `ConfirmDialogSpec`；`awaitEachGesture` / `magnify` /
  `IconMagnify` / `KnobScaleY` / `GlassAlphaFull` / `GlassAlphaMinimal` /
  `shownDark` / `veilColor` / `veilAlpha` / `withFrameNanos`

### 仍未做

- **真机验证**：当前环境没有 `adb`（`adb: command not found`），
  本轮所有交互修复（主题过渡、弹窗锚定与无空白帧、Dock 手势与放大镜、玻璃通透度）
  只过了编译 + 静态校验，需要在设备上再走一遍。

---

## [2.8.0] — 2026-10-14

页面底色回归修复、顶栏去边框并把功能搜索挂上去、三个下拉彻底换成自绘弹窗、
概览页瘦身、包名迁移到 `gsauxiliary.m.venn`、免责声明重写。

### 修复

- **「页面里的大框全消失了」（2.7.0 的回归）**：2.7.0 修预测手势灰边时，把
  `Scaffold.containerColor` 与第 0 层底色层都改成了 `MiuixTheme.colorScheme.background`。
  实测（`javap` 逆 `ColorsKt.darkColorScheme$default` / `lightColorScheme$default` 的
  53 个默认常量）Miuix 里 **`background` 与 `Card` 的默认色 `surfaceContainer` 完全同色**：

  | | background | surface | surfaceContainer（Card 默认） |
  |---|---|---|---|
  | 深色 | #242424 | **#000000** | #242424 |
  | 浅色 | #FFFFFF | **#F7F7F7** | #FFFFFF |

  于是卡片与页面糊成一片，整页看不出分组。现在页面底色统一用 **`surface`**
  （`MainScreen` / `HomeScaffold` / `SubScreen` / 第 0 层底色层 / `rememberLayerBackdrop`
  的底衬），并在 `MainScreen` 写了色值对照注释防止再踩。
- **后台（最近任务）图标仍是旧图标**：`ActivityManager.TaskDescription` 的图标由系统
  在 Activity 首次创建时缓存，改 `mipmap` 不会刷新。`onCreate` 里新增
  `syncTaskDescription()`，每次都用 `packageManager.getApplicationIcon(packageName)`
  取当前图标重建 `TaskDescription`。
- **英文免责声明编译不过**：`&quot;` / `&#39;` 实体在 AGP 合并资源时被解码成裸 `"` / `'`
  写进 `merged.dir`，而 aapt2 要求撇号必须转义 —— 报
  `Invalid unicode escape sequence in string`（行号指向文件末尾，极具误导性）。
  改为 `\"` / `\'` 后合并文件原样透传，aapt2 再反转义，引号与撇号都能正确保留。

### 变更

- **顶栏去掉所有边框**：不再画底部发丝线、不再叠 `Highlight` 描边，
  就是单纯一块玻璃（模糊 + 增艳 + 半透明面色）。玻璃与内容的分界交给面色本身的对比度。
- **功能搜索移入顶栏**：`GlassTopBar` 新增 `extra: @Composable ColumnScope.() -> Unit`
  插槽，搜索框挂在 `SmallTopAppBar` 下方、被同一块玻璃盖住，**滚动时不再跟着列表滑走**。
  状态提升到 `HomeScaffold`（`rememberTextFieldState()`），`FeatureTab(query, …)`
  只负责过滤，删掉它自己那份 `TextField`。纯色模式下同样挂在顶栏（`Column` 包一层）。
- **三个下拉 → 自绘弹窗（Miuix 风格 + 液态玻璃）**：新增 `ui/AppDialog.kt`。
  深色模式 / 语言 / 日志输出等级改 `ArrowPreference`（右侧直接显示当前值），
  点击弹 `ChoiceDialogSpec`；重置改 `ConfirmDialogSpec`。
  弹窗由 `DialogController` 驱动，通过 `LocalDialogController` 下发，
  `DialogHost` 挂在 `HomeScaffold` 内容层的**最后一个**子节点（压住底栏），
  支持点遮罩关闭与返回键关闭。**玻璃开关直接操控弹窗材质**：
  开 → `drawBackdrop`（模糊 + 增艳 + `glassSurfaceTint` 面色 + 外投影）；
  关 → `surfaceContainerHigh` 纯色。彻底绕开 Miuix `MiuixPopupHost` 的
  「在自己 `onClick` 里同步开始收起动画」这条崩溃路径。
- **「Dock 设置」→「材质设置」**：分组名改为 `section_dock` = 「材质设置」/ "Material"，
  分组内仍是「液态玻璃」+「玻璃光效」两个开关。
- **热重载提示简化**：`requestHotReload` 改为返回 `String?`（`null` = 不提示）。
  只有「**没有正在运行的目标进程**」这一种情况才弹提示（`msg_no_running_target`），
  成功 / 失败一律只写 `GLog`。删掉 `msg_hot_reload_target` / `msg_hot_reload_failed`。
- **控件子标题精简**：所有控件（含二级菜单）的子标题压到单行。
  例如「可预测返回」的子标题由「二级页返回时跟随手势实时预览（安卓 13+）」
  → 「返回跟手预览（安卓 13+）」/「普通返回动画」；
  「运行日志」→「查看模块运行日志」；「备份」→「导出为 JSON 文件」；
  「重置」→「关闭全部功能并恢复默认参数」；「液态玻璃」「桌面图标」在主标题已足够
  清晰时**直接删掉开启态子标题**（只在关闭 / 隐藏时给一条说明）。
  顶栏副标题「概览 · 模块与环境」→「模块 · 环境」。
- **概览页瘦身（一屏看完）**：删掉「框架」分组（连接 / 版本 / API / 作用域，顶部状态卡
  已有）、「配置通道」一行（排障信息，属日志）、「模块名称」一行（就是标题栏）。
  现在只有：状态卡 + 「模块」（版本 / 构建时间）+「运行环境」（安卓 / 设备 / Miuix）。
- **包名 `com.wb.gszx` → `gsauxiliary.m.venn`**：源码目录整体迁移到
  `app/src/main/java/gsauxiliary/m/venn/`，同步改写 `namespace` / `applicationId`、
  `AndroidManifest.xml` 的 provider authority、`META-INF/xposed/java_init.list`、
  `proguard-rules.pro` 的 7 条 keep、`LauncherIcon.ALIAS_CLASS`、
  `tools/env.sh` 的 `MODULE_PKG` 默认值，以及 README / docs 里的路径与类名。
  **类名（`GszxModule` / `GszxApp` …）与底层配置键、日志文件名前缀 `gszx-`
  一律不动** —— 老用户配置不丢、备份文件仍可恢复。
- **免责声明重写**：`disclaimer_title` 改为「使用即代表同意，请 24 小时内删除」，
  `disclaimer_body` 改为「继续使用即视为同意，作者不承担任何责任」。
  `disclaimer_full` 不再用「一、二、三」分条，改成 7 段方括号小标题的紧凑表述：
  【使用即同意】【完全免责】【无担保、不维护】【责任与合规由您自负】
  【无关联与商标】【隐私】【条款可分割】。免责范围覆盖设备损坏、系统异常、
  数据丢失、账号封禁、应用异常、交易 / 投资损失、利润损失与服务中断，
  以及直接 / 间接 / 附带 / 特殊 / 惩罚性 / 后果性损失；
  并写明「未授权任何人以作者名义作出承诺」「条款无效时作最有利于作者的限缩解释」。

### 资源 / 版本

- 新增字符串：`msg_no_running_target`（中英各一份）；弹窗文案复用既有
  `action_confirm` / `action_cancel` / `dialog_reset_title` / `dialog_reset_message`
- 改写字符串：`section_dock` → 「材质设置」/ "Material"；
  `disclaimer_title` / `disclaimer_body` / `disclaimer_full`（中英各一份）；
  一批 `*_summary` 子标题精简
- 删除字符串（中英各一份，共 22 条）：
  `common_not_connected` / `common_copy` / `common_enabled` / `common_disabled` /
  `section_overview_framework` / `status_framework` / `status_channel` /
  `info_lsposed_version` / `info_framework_api` / `info_scope` /
  `msg_framework_not_connected` / `msg_no_callback` /
  `msg_hot_reload_target` / `msg_hot_reload_failed` /
  `item_desktop_icon_summary_on` / `liquid_glass_on` /
  `theme_system` / `theme_light` / `theme_dark` /
  `lang_system` / `lang_zh` / `lang_en`
  （后 6 条是被 `theme_labels` / `language_labels` 两个 string-array 取代的重复项）
- `colors.xml`：`window_background` `#FFF2F3F5` → `#FFF7F7F7`、
  `window_background_dark` `#FF1A1A1A` → `#FF000000`，与 Miuix 的 `surface` 对齐
- 版本 2.7.0/vc14 → **2.8.0/vc15**；`applicationId` = `gsauxiliary.m.venn`

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- release APK **1 445 444 B**；debug APK 11 104 334 B
- `aapt2 dump badging`：`package: name='gsauxiliary.m.venn' versionCode='15' versionName='2.8.0'`，
  label `GSAuxiliary`
- `aapt2 dump xmltree`：三个 authority 全部随包名迁移
  （`gsauxiliary.m.venn.config` / `.androidx-startup` / `.XposedService`）
- APK 内 `META-INF/xposed/java_init.list` = `gsauxiliary.m.venn.GszxModule`，
  `scope.list` = `com.guosen.android`
- `dexdump` 红线：`Lio/github/libxposed/api` 定义类 **0** 个（`api` 仍为 `compileOnly`）；
  `Lcom/wb/gszx` 残留 **0** 处
- release dex 里被 keep 的类正好 7 个：`GszxModule` / `app.GszxApp` /
  `app.DebugConfigProvider` / `ui.SettingsActivity` / `core.ConfigKeys` /
  `core.ConfigSnapshot` / `feature.watchlist.WatchlistFeature`（= proguard 规则覆盖范围）
- debug dex 确认新代码落地：`AppDialogKt` 203 / `DialogController` 140 /
  `DialogHost` 36 / `ChoiceDialogSpec` 32 / `ConfirmDialogSpec` 32 /
  `FeatureSearchField` 3 / `GlassTopBar` 15 / `DockScrollState` 29 / `syncTaskDescription` 5
- `aapt2 dump resources`：新键（`msg_no_running_target` 等）在，旧键
  （`section_overview_framework` / `status_framework` / `status_channel` /
  `common_not_connected` / `msg_hot_reload_target` / `liquid_glass_on` …）全部消失
- `aapt2 dump strings`：`disclaimer_full` 的 `"as is"` 与 `author's name` 原样保留
  （引号 / 撇号未被 aapt2 吃掉）

### 仍未做

- **真机验证**：当前环境没有 `adb`（`adb: command not found`），
  本轮所有交互修复（搜索框跟随、弹窗材质、下滑收起、后台图标）只过了
  编译 + 静态校验，需要在设备上再走一遍。

---

## [2.7.0] — 2026-10-14

悬浮 Dock 的吸附 / 交互修复、顶栏与底栏统一为「液态玻璃」材质、设置页 Dock 分组重构、
预测手势灰边与下拉闪退彻底修复。

### 修复

- **Dock 滑块拖到位却被拉回原位**：旧实现把「切换」全部压在 `onDragEnd`，且把
  `dragging` 也当成吸附动画的 `LaunchedEffect` key —— 松手那一刻 `dragging` 由
  `true` 翻 `false`，吸附动画立刻用**尚未更新的 `current`** 重跑，滑块被拉回原处；
  又因 `pointerInput` 的 key 只有 `(itemCount, itemWidthPx)`，手势回调捕获的
  `current` / `onSelect` 是**过期闭包**，判断时灵时不灵。现在改为：
  - 拖动**跨过中线即 `onSelect`**（实时切换），`onDragEnd` 只负责把滑块吸附对齐；
    即使手势被上层取消（`onDragEnd` 不触发）也一定切得过去
  - 用 `rememberUpdatedState` 取最新的 `current` / `onSelect`
  - 吸附动画只在 `current` 变化时触发（**刻意不把 `dragging` 当 key**），
    并用一个可取消的 `Job` 保证换目标时先取消上一段动画
- **移除 Dock 触摸变白动画**：`MiuixTheme` 通过 `LocalIndication` 提供
  `MiuixIndication(colorScheme.onBackground)`，按压时叠一层**背景色反色**浮层
  （深色模式下就是白色）。`GlassDockItem` 的 `combinedClickable` 显式传
  `indication = null`；选中态本身已有滑块 + 主色图标两重反馈。
- **预测手势返回一级菜单时四周出现灰边**：两层修 —— ① 在 `MainScreen` 最底层
  增加一个**不参与任何手势动画**的底色层（铺 `MiuixTheme.colorScheme.background`，
  深浅模式自动切换）；② `Scaffold` 显式传 `containerColor = background` ——
  Miuix `Scaffold` 的默认容器色是 `colorScheme.surface`（≠ `background`），
  两者色差正是那圈灰边的另一个来源。二级页 `SubScreen` 的 `Scaffold` 同步处理。
- **深色模式 / 语言 / 日志输出等级点击闪退（彻底修复）**：两条独立根因叠加 ——
  ① Miuix 弹层（`OverlayDropdownPreference` / `OverlayDialog`）在自己的 `onClick`
  里**同步开始收起动画**，此时 `commit()` 经 `OnSharedPreferenceChangeListener`
  同步回调改写 Compose 状态 → 弹层入参被换掉 → 动画与重组打架崩溃；
  ② `LocaleHelper.wrap()` 返回非 `ContextWrapper` 的 `ContextImpl`（2.5.0 已修）。
  2.5.0 回归 Miuix 官方弹层时把 ① 的延迟写入（`editDeferred`）一起删掉了，
  只留下 ②，所以「仍会闪退」。本轮恢复并强化 `editDeferred`
  （延迟 360ms 盖过收起动画 + `AtomicReference` 只保留最后一次），
  下拉与重置确认全部改走它；`notifyChanged()` 也一律 post 到主线程。
  另新增 `resetAllFeaturesDeferred()`。

### 变更

- **顶栏改用液态玻璃**：顶部板块名称栏由纯色块改为液态玻璃（`GlassTopBar`：
  `drawBackdrop` + 半透明面色 + 底部发丝线，叠一层 `color = Color.Transparent`
  的 `SmallTopAppBar`）。**面色有颜色倾向** —— 深色模式是**黑玻璃**（纯黑 + alpha）、
  浅色模式是**白玻璃**（纯白 + alpha），由 `glassSurfaceTint()` 统一给出，
  顶栏与底栏共用同一套规则。液态玻璃**关闭时回退纯色**（Miuix 默认 `SmallTopAppBar`）。
- **「Dock 变换」→「液态玻璃」总开关**：`ConfigKeys.DOCK_LIQUID` / `DOCK_EFFECT`
  重命名为 `LIQUID_GLASS` / `GLASS_EFFECT`（底层字符串键 `dock_liquid` / `dock_effect`
  保持不变，老用户配置不丢）。开关一次决定**两处表面**（顶栏材质 + 底栏形态），
  不再是只描述底栏的「Dock 变换」。
- **设置页新增「Dock 设置」分组**：原「界面」分组只留桌面图标；「液态玻璃」开关
  与其下方的「玻璃光效」开关单独成组（原「光效」改名「玻璃光效」）。
  介绍文案简化为「完整的玻璃光效和简约版本」。
- **新增「下滑自动隐藏悬浮底栏」**：向下滑（看后面的内容）整条收起、向上滑放出。
  判定按**连续同向**滚动量累计（方向一变就清零），累计超过阈值才翻转 ——
  避免手指抖动时反复闪。连接器只观测、**不消费**增量（返回 `Offset.Zero`），
  滚动本身不受影响；切板块 / 关玻璃时重置。收起动画 = `animateFloatAsState`
  驱动的 `translationY`，与开关玻璃的 `alpha` 相乘。
- **关于页「项目仓库」可跳转**：由只读 `BasicComponent` 改为可点击 `ArrowPreference`，
  地址 `https://github.com/MVennn/GSAuxiliary`（新增资源 `about_value_repo_url`）。

### 资源 / 版本

- 新增字符串：`section_dock` / `item_liquid_glass` / `liquid_glass_on|off` /
  `item_glass_effect` / `item_glass_effect_summary`（中：「完整的玻璃光效和简约版本」）/
  `about_value_repo_url`（中英各一份）
- 删除字符串：`item_dock_liquid` / `dock_liquid_on|off` / `dock_switch_summary` /
  `item_dock_effect` / `item_dock_effect_summary_on|off` / `about_value_repo`
- 版本 2.6.0/vc13 → **2.7.0/vc14**

### 验证结果

- `:app:assembleDebug` + `:app:assembleRelease` → **BUILD SUCCESSFUL**
- release APK **1 484 416 B**；debug APK 10 865 713 B
- `aapt2 dump badging`：`versionCode='14' versionName='2.7.0'`，label `GSAuxiliary`
- `aapt2 dump resources`：新键齐全（`about_value_repo_url` / `item_glass_effect` /
  `item_glass_effect_summary` / `item_liquid_glass` / `liquid_glass_off|on` /
  `section_dock`），旧键（`item_dock_liquid` / `item_dock_effect` /
  `dock_switch_summary` / `about_value_repo`）已消失
- APK 内 `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐全；
  `dexdump` 确认 `Lio/github/libxposed/api` 定义类 **0** 个（红线仍守住）
- debug dex 内确认新代码落地：`editDeferred` 7 / `resetAllFeaturesDeferred` 3 /
  `DockScrollState` 9 / `dockScrollConnection` 6 / `GlassTopBar` 14 /
  `LiquidGlassDock` 88 / `glassSurfaceTint` 1 / `rememberUpdatedState` 8

### 仍未做

- **真机验证**（`adb devices` 为空）：滑块吸附手感、下滑收起的阈值与动画、
  顶栏玻璃观感与深浅两色、预测手势灰边是否消失、三个下拉是否彻底不闪退 ——
  均只过了编译 + 静态校验。

---

## [2.6.0] — 2026-10-14

更名 **GSAuxiliary**、换新图标、概览页重构、日志页增强，并修掉「底栏消失」这个回归。

### 变更

- **模块更名为 `GSAuxiliary`**：应用名、LSPosed 列表里的名称、设置页内所有
  「金太阳增强」字样统一替换；`settings.gradle.kts` 的 `rootProject.name` 同步改名。
  LSPosed 模块列表下的简介改为 **`Make GoldenSun Great Again！`**
  （取自 `android:description`，不是 legacy meta-data）。
- **新图标（简约苹果风格）**：圆角方形 + 深炭灰竖向渐变底 + 一条金色上升折线 + 右上箭头。
  自适应图标的背景层从纯色 `@color/ic_launcher_background` 改为渐变 drawable
  `@drawable/ic_launcher_background`（`<background>` 只吃 drawable，做不出渐变）；
  前景 / 单色层几何同步重画；`mipmap-*dpi` 的 PNG 回退由
  `tools/gen_launcher_icons.py` 用**距离场描边**重新生成（圆头笔帽与圆角拐点由距离场天然产生）。
  该颜色资源已删除。
- **「模块」Tab 更名为「概览」**：底栏文案、页面副标题（`模块 · 框架 · 环境`）同步更新。
- **关于页新增 GitHub 行**：开发者改为 `M.Venn`，项目仓库占位为 `GSAuxiliary`，
  并新增可点击跳转的 `https://github.com/MVennn`。

### 新增

- **概览页顶部状态卡**：仿 LSPosed 模块页那张「已激活 + 大对勾」的卡片。
  查过 `miuix-ui` / `miuix-core` / `miuix-preference` 0.9.3 的完整类清单 ——
  Miuix **没有**这类「状态卡 / Hero 卡」复合组件（LSPosed 那张也是它自己拼的），
  所以按 Miuix 视觉规范自绘：`Card`（自定义配色）+ 左侧三行文字 + 右侧一枚 52dp 图标。
  已激活 = 绿色 + 圆对勾；未激活 = 红色 + 圆感叹号。
- **概览页分类重排为三组**，按「信息归属」而不是「类型」划分：

  | 分组 | 内容 |
  |---|---|
  | 模块 | 名称、版本、构建时间、配置通道 |
  | 框架 | 连接状态、框架版本、API 版本、作用域 |
  | 运行环境 | 安卓版本、设备型号、Miuix 版本 |

  之前「模块版本 / 安卓版本 / LSPosed 版本 / 设备型号」混在一个「系统信息」里，
  看不出哪一行是「我自己」、哪一行是「环境」。
- **日志页新增「保存」按钮**：走 SAF（`ActivityResultContracts.CreateDocument`），
  可以存到任意位置，不需要任何存储权限；默认文件名 `gszx-log-yyyyMMdd-HHmmss.txt`。
  文件写入在 `Dispatchers.IO`，Toast 回主线程。
- **日志页操作条改为四等分自适应占满**：刷新 / 复制 / 保存 / 清空，
  每个 `TextButton` 挂 `Modifier.weight(1f)`，不再写死宽度、不再全部挤在左边。

### 修复

- **悬浮底栏「消失」**：`Modifier.align(Alignment.BottomCenter)` 原本写在
  `AnimatedContent` 的 content lambda 里。`AnimatedContentScope` 只继承
  `AnimatedVisibilityScope`、**不是** `BoxScope`，所以 `align` 解析到的是外层 `Box` 的
  parent data，却挂在 `AnimatedContent` 内部 Layout 的子节点上 ——
  那份 parent data 没人读，底栏被丢到内容区左上角、被顶栏盖住。
  现在把对齐与 insets 挪到外层 `Box` 的**直接子节点**上，并用
  `animateFloatAsState` + `graphicsLayer { alpha }` 做过渡（顺带避开
  `AnimatedContent` 默认 `clip = true` 会切掉长按气泡的问题）。
- **位图与矢量的描边渐变方向不一致**：矢量 `ic_launcher_foreground.xml` 用的是
  从折线起点 `(26,74)` 指向终点 `(82,34)` 的**斜向**渐变，而
  `tools/gen_launcher_icons.py` 一开始写成了竖向渐变。改成「把像素投影到渐变轴」
  求 `t`（超出端点夹住，等价于 SVG 的 `spreadMethod=pad`），两边现在完全一致。
- **`tools/verify_icons.py` 不支持 `A` 圆弧命令**：状态卡的两个图标原用 `a` 画圆，
  会让校验脚本直接报「暂不支持的命令」。改用四段三次贝塞尔近似
  （控制点偏移 = 半径 × 0.5522847），并把 `CheckCircle` / `ErrorCircle` 加进
  `EXPECTED_SUBPATHS`（期望子路径数 2 / 3）。
- **XML 注释里的 `-----` 分隔线导致资源编译失败**：`mergeResources` 报
  `ParseError: 注释中不允许出现字符串 "--"`。已改掉。
- **`info_app_version` 只从中文资源删除**，英文资源残留造成翻译缺失，已补齐；
  中英字符串现各 166 条、完全一一对应。

### 验证结果

- `:app:assembleDebug :app:assembleRelease` 均 **BUILD SUCCESSFUL**。
- Release APK **1 484 916 字节**（2.5.0：1 458 288）。
- dex 类总数 **3 088**（2.5.0：3 085）；`Lio/github/libxposed/api` 类 **0 个**。
- manifest 里 legacy `xposedminversion` / `xposeddescription` / `xposedmodule` meta-data **0 条**。
- `META-INF/xposed/{module.prop,java_init.list,scope.list}` 完整，
  `minApiVersion` / `targetApiVersion` = 102，作用域 `com.guosen.android`。
- keep 列表逐项命中：`GszxModule` / `GszxApp` / `SettingsActivity` /
  `DebugConfigProvider` / `ConfigKeys` / `ConfigSnapshot` / `WatchlistFeature` 各 1 个。
- `aapt2 dump badging`：`versionCode='13' versionName='2.6.0'`、
  `application-label='GSAuxiliary'`、`targetSdkVersion:'36'`。
- `aapt2 dump resources`：`string/xposed_description` 两种语言均为
  `Make GoldenSun Great Again！`；`drawable/ic_launcher_{background,foreground,monochrome}`
  均存在；`color/ic_launcher_background` 已消失；
  `mipmap/ic_launcher{,_round}` 各有 mdpi / hdpi / xhdpi / xxhdpi / xxxhdpi PNG + anydpi XML。
- `python tools/verify_icons.py`：9 个图标全部通过结构检查。

---

## [2.5.0] — 2026-10-14

一轮界面缺陷集中修复：两处闪退、系统栏沉浸、Dock 交互与动画、弹层回归 Miuix 官方组件。

### 修复

- **切换语言后点「设置」闪退**：`LocaleHelper.wrap()` 直接把
  `Context.createConfigurationContext()` 的返回值交给了 Activity —— 那是
  `ContextImpl`，继承自 `Context` 而**不是** `ContextWrapper`，`baseContext` 链是断的。
  androidx 找宿主时沿 `ContextWrapper` 链上溯，循环直接不成立，随后的
  `checkcast ContextWrapper` 抛 `ClassCastException`。只有设置页用了
  `rememberLauncherForActivityResult`（备份 / 恢复），所以只有它炸。
  现在返回一个保留了 `baseContext` 链的 `ContextWrapper`，只替换 `resources` / `assets`。
- **点「热重载」闪退**：原实现在一个裸 `Thread` 里直接 `Toast.makeText(...).show()`，
  后台线程没有 `Looper` → `RuntimeException`。改为挂起函数
  （`withContext(Dispatchers.IO)` 做 Binder 调用并等回调），回到 `scope.launch`
  的主线程再弹提示，成功 / 失败都有提示。
- **安卓系统「小白条」是纯色填充**：`enableEdgeToEdge()` 的默认
  `SystemBarStyle.auto(...)` 其 `nightMode` 是 `MODE_NIGHT_AUTO`，androidx 的
  `EdgeToEdgeApi29.setUp` 遇到这个值会执行
  `window.navigationBarContrastEnforced = true`，系统随即在透明的导航栏上叠一层
  半透明遮罩。已在主题层与代码层双重关掉（详见 `docs/UI-HISTORY.md` §11 与 `docs/FEATURE-NAV-BAR.md` §3 方案表第 2 步）。
- **切换深色 / 浅色是硬切，没有过渡**：Miuix 的 `Colors` 有 53 个字段且 setter 是
  `internal`，外部无法逐字段插值。改为「旧配色整屏盖一层 → 320ms 淡出」。
- **Dock 形态切换是生硬跳变**：两种底栏之间加 `AnimatedContent` 交叉淡变；
  四个板块切换也从硬切改为「淡入 + 1/8 屏宽横移」。
- **「Dock 变换」开关展开 / 收起下方选项时没有动画**：包进 `AnimatedVisibility`，
  动画与功能页的二级入口完全一致（`expandVertically(220) + fadeIn(180)`）。
- **简约版语义不对**：原来「关光效」是把白边一起去掉。现在改为
  **去掉模糊与投影，保留白边**，底色从 0.55 提到 0.92 兜底可读性。
- **液态底栏的滑块按住拖不动**：新增横向拖拽手势，滑块跟手移动、松手吸附到最近板块
  （没跨中线就原地回弹），拖动时气泡跟随。
- **「重置模块」的弹窗不符合 Miuix 规范**：改回官方 `OverlayDialog`。

### 变更

- **弹层回归 Miuix 官方组件**：三个下拉（深色模式 / 语言 / 日志等级）改回
  `OverlayDropdownPreference`，重置确认改用 `OverlayDialog`。
  2.3.1 引入的 `ui/AppOverlay.kt` 自绘覆盖层**整体删除**（含 `AppOverlayController` /
  `AppOverlayHost` / `AppOverlayRequest`），`MainScreen` 从三层布局回到两层，
  `ModulePreferences.editDeferred` 的历史说明也一并更新。
- **液态悬浮底栏移进 `Scaffold` 的 content 内部**：Miuix 弹层由 `Scaffold` 内部的
  `MiuixPopupHost` 渲染，位置在内容之上、`Scaffold` 的兄弟节点之下；
  挂在 `Scaffold` 外面的浮层会盖住下拉弹层与重置对话框。
- **免责声明加二级页**：关于页的免责声明卡片改为可点击入口，二级页
  （`Route.Disclaimer` → `DisclaimerContent()`）显示完整文本
  （风险自担 / 隐私 / 合规 / 无担保 / 其他五节）。
- **去掉「开源鸣谢」上方的「本模块站在这些开源项目的肩膀上」一句**，
  同时移除对应的 `oss_hint` 字符串资源（中英双语）。
- **系统栏沉浸**：新增 `ui/SystemBars.kt`。主题新增 `values-night/themes.xml`，
  `windowBackground` 抽成 `@color/window_background` / `@color/window_background_dark`；
  新增 `android:windowLightNavigationBar` 与
  `android:enforce{Status,Navigation}BarContrast=false`；
  `SyncSystemBars` 按**实际生效**的深浅色（可能被用户强制）设系统栏图标明暗，
  并把窗口底色换成 Miuix 的真实背景色。液态底栏时内容吃满底部 inset，
  一直铺到屏幕物理边缘。
- 版本 2.4.0 → 2.5.0（versionCode 11 → 12）。

### 验证结果

- release APK 1 458 288 字节（2.4.0 为 1 405 940，+52 KB 来自新增文案与夜间主题）。
- dex 内类总数 3 085（2.4.0 为 2 987）。
- 关键入口类全部保留：`GszxModule` / `GszxApp` / `SettingsActivity` /
  `DebugConfigProvider` / `ConfigKeys` / `ConfigSnapshot` 各 1 个。
- 红线通过：`Lio/github/libxposed/api` 相关类 **0 个**（仍为 compileOnly）；
  清单内 legacy `xposed*` meta-data **0 处**；
  `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐全
  （`minApiVersion` / `targetApiVersion` = 102，scope = `com.guosen.android`）。
- 资源校验：`style/Theme.GSZX` 在 `resources.arsc` 里有默认与 `(night)` 两个变体，
  `windowLightNavigationBar` / `enforceStatusBarContrast` / `enforceNavigationBarContrast`
  均已写入。
- **未做真机验证**（当时无设备连接）：两处闪退修复、系统栏沉浸、Dock 拖拽与各处动画
  都只过了编译与静态校验。

---

## [2.4.0] — 2026-10-14

**体积优化：APK 从 11.45 MB 降到 1.34 MB（-88%），dex 类数从 26 553 降到 2 987。**

### 修复

- **安装占用异常偏大（实测 73.67 MB）**：定位到唯一主因 ——
  `androidx.compose.material:material-icons-extended:1.7.5` 把 Material 全量图标
  （五种风格）都编进了 dex，实测 **11 400 个类**、占当时类总数的 43%，
  而界面实际只用到 7 个。`res/`、`assets/`、`lib/` 加起来不到 300 KB，
  并非「打包了奇怪的东西」。

### 变更

- **图标改为自绘**：新增 `ui/AppIcons.kt`，用 Material 官方 24×24 网格的 path 数据
  构建 `ImageVector`（返回箭头 / 对勾 / 放大镜 / 齿轮 / 信息 / 九宫格 / 拼图块），
  移除 `material-icons-extended` 依赖，零第三方图标库。
- **release 构建开启 R8**：`isMinifyEnabled = true` + `isShrinkResources = true`，
  同时裁剪代码与资源。`app/proguard-rules.pro` 补齐入口 keep 规则
  （`GszxModule`、`GszxApp`、`SettingsActivity`、`DebugConfigProvider`、
  `ConfigKeys`、`ConfigSnapshot`、`Feature` 实现类、libxposed 服务通道）。
- 「关于」页的开源鸣谢中，Material Icons 的说明改为「界面图标的矢量路径数据
  （自绘 ImageVector，不引入图标库）」—— path 数据仍来自 Google，鸣谢保留。
- 版本 2.3.1 → 2.4.0（versionCode 10 → 11）。

### 验证结果

- 新 APK 1 405 940 字节；`classes.dex` 2 600 416 字节（原 30 969 336）。
- dex 内类总数 2 987（原 26 553）。
- 关键入口类全部保留：`GszxModule` / `GszxApp` / `SettingsActivity` /
  `DebugConfigProvider` / `ConfigKeys` 各 1 个。
- 红线通过：`Lio/github/libxposed/api` 相关类 **0 个**（仍为 compileOnly）。
- `META-INF/xposed/{java_init.list,module.prop,scope.list}` 齐全；
  清单内无 `xposedminversion` 等 legacy 元数据。

---

## [2.3.1] — 2026-10-14

**10 项跟进修复：底栏真正悬浮 / 路由与动画重写 / 下拉与确认弹窗自绘 / 热重载改小弹窗。**

### 修复

- **液态底栏没有悬浮、下方一片黑色占位**：两个原因叠加 ——
  ① 内容被整体上推，底栏背后是空白，玻璃没有可采样的对象；
  ② 根容器没有铺主题背景，透出窗口底色（深色下即黑色）。
  现在根容器铺 `MiuixTheme.colorScheme.background`，内容**一直延伸到屏幕底部**，
  由各 Tab 在**滚动内容末尾**补 `LocalDockInset`（= `DockHeight + DockMargin`）的空白，
  列表能滚到底栏之下；底栏本体再补一层**外投影**（`Shadow`），真正「浮」起来。
- **下拉控件（深色模式 / 语言 / 日志输出等级）点击闪退、不出选择框**：
  弃用 Miuix 的 `OverlayDropdownPreference`（依赖 `Scaffold` 内部弹层宿主，
  在本分层布局下表现不稳定），改为自绘覆盖层（见下）。
- **点「重置模块」不关功能、无二次确认、还会退出页面**：根因是
  「功能开关的出厂默认是**开**」，重置写回默认值等于没关掉。新增
  `ModulePreferences.resetAllFeatures()`：功能开关一律写 `false`，功能参数恢复默认；
  二次确认与结果提示改走自绘覆盖层 + 系统小弹窗，**不退出设置页**。
- **可预测返回时二级页下方看不到一级菜单**：原实现用 `AnimatedContent` 整体替换内容，
  返回手势时下方没有底衬。重写为**三层结构**（一级常驻底衬 / 二级滑入 / 覆盖层）。
- **一二级切换动画进行中闪白**：`AnimatedContent` + `SizeTransform(clip = false)`
  在切换瞬间会露出窗口底色。改为 `Animatable` 驱动的位移 + 每层各自铺背景，不再闪白。
- **四个主板块切换没有动画**：`HomeScaffold` 的内容区包一层 `AnimatedContent`，
  按 Tab 顺序做淡入 + 轻微横移。
- **功能页搜索栏图标贴边**：左侧补 12dp 留白。
- **热重载的结果展示**：删掉「没有正在运行的目标进程」的行内提示与「最近一次操作」控件，
  结果一律改用系统小弹窗（Toast）提示。

### 新增

- `ui/AppOverlay.kt`：模块自绘的覆盖层系统（`AppOverlayController` + `AppOverlayHost`），
  提供「单选列表」与「二次确认」两种请求，挂在 `MainScreen` 根容器最上层（`zIndex`），
  层级、动画、点击完全可控，不依赖任何第三方弹层宿主。
- **液态底栏滑动指示**：选中项下方一枚随切换滑动的胶囊，画在玻璃**之上**、图标之下。

### 变更

- **可预测返回默认开启**（`DEFAULT_PREDICTIVE_BACK = true`）。
  液态底栏（`DEFAULT_DOCK_LIQUID`）本就走的是默认开。
- **备份文件名**改为「英文 + 日期 + 时分秒」：`gszx-backup-yyyyMMdd-HHmmss.json`。
- 液态底栏的玻璃本体、滑动指示、图标行拆成三个同级节点，避免指示被半透明面色盖住。
- 版本 2.3.0 → 2.3.1（versionCode 9 → 10）。

---

## [2.3.0] — 2026-10-14

**21 项修复与优化：Dock 占位 / 设置入口可见性 / 弹层闪退 / 布局留白 / 深色模式 / 可预测返回 / 页面重写。**

### 修复

- **液态 Dock 下方仍被旧 Dock 占位**：`Scaffold` 的底部 inset 与各 Tab 自己加的
  `navigationBarsPadding()` 被算了两遍，底部空出一整片死区。现在 inset 只由 `Scaffold`
  负责，悬浮胶囊的占位只在 `HomeScaffold` 里加一次（`DockHeight + DockMargin`）。
- **隐藏桌面图标后 LSPosed 里的设置入口也没了**：给 `SettingsActivity` 本体补上
  `MAIN + de.robv.android.xposed.category.MODULE_SETTINGS` 的 intent-filter。
  LSPosed 优先按这个 category 找入口，而本体始终 enabled，所以关图标不影响入口。
- **点「语言」闪退**：原先在 Miuix 下拉弹层的回调里同步写配置并调 `Activity.recreate()`，
  弹层在收起动画中途被销毁。现在语言改由 `AppTheme` 在 Compose 层重新
  `provides LocalContext`，**不再 `recreate()`**，且写入统一延迟到弹层收起之后。
- **点「日志输出等级」闪退**：同上，改用 `ModulePreferences.editDeferred { }`。
- **点「重置模块」闪退且会退出设置页**：改为延迟执行，且只关功能开关 +
  恢复功能参数（`ModulePreferences.resetFeatures()`），不动界面设置、不退出页面。
- **备份 / 恢复卡顿**：跨进程读 remote preferences + 写文件的整段 IO 挪到
  `Dispatchers.IO`，期间入口置灰并显示进度文案。
- 二级页按系统返回键会直接退出设置页：`BackHandler` / `PredictiveBackHandler`
  拦截为「回到一级菜单」。
- 效果预览里「未加自选」写死深色，深色模式下变成黑底黑字：改用主题色 `onBackground`。

### 新增

- **深色模式**（跟随系统 / 亮色 / 暗色），样式与「语言」一致。
- **可预测返回开关**（Android 13+）：manifest 开 `enableOnBackInvokedCallback`，
  开启时二级页用 `PredictiveBackHandler` 跟手缩放。
- **液态底栏光效**：`Highlight`（顶部高光）+ `InnerShadow`（内阴影），
  在「Dock 变换」开启液态时**内嵌**出现在其下方，可单独关闭。
- **液态底栏长按气泡**：长按 Tab 在其正上方弹出名称气泡，约 1.4s 自动消失。
- **一级 ↔ 二级切换动画**：`AnimatedContent` 左右滑动 + 淡入淡出。
- **模块页显示 Miuix 版本**（`BuildConfig.MIUIX_VERSION`，由 `miuixVersion` 注入）。
- **关于页「开源鸣谢」**：Miuix / LSPosed / AndroidLiquidGlass / Material Icons
  逐条可点击跳转。

### 变更

- **「关于」页删除使用指南**；「模块」页移除「染色功能 / 当前高亮色 / 作用域」三行，
  该页收敛为**只读展示**。
- **「热重载目标进程」从模块页迁到设置页**的「框架操作」分组。
- **去掉「开启后在此展开具体设置」提示语**：展开 / 收起本身已有明确视觉反馈。
- **重写高亮颜色控件**：大圆色块 + 名称 + 选中主色环与对勾，一个控件同时承担
  「看颜色」和「选颜色」，删掉原先重复的 `RadioButtonPreference` 列表。
- **日志页按 Miuix 风格重写**：`TabRow` 级别筛选 + `Card` 等宽日志列表（级别上色）
  + 底部操作条。
- **统一卡片左右留白** `Modifier.cardPadding()`（12dp），与 Miuix `SmallTitle` 的
  28dp 内边距对齐；搜索框同步到同一条基准线，图标与文字之间补了间距。
- 「Dock 变换」的副标题去掉「· 点击切换」。
- 版本 2.2.0 → 2.3.0（versionCode 8 → 9）。

---

## [2.2.0] — 2026-10-14

**设置页职责收敛 + 功能二级菜单 + 液态玻璃悬浮底栏 + 图标补齐。**

### 新增

- **液态玻璃悬浮底栏**：设置页可在「Miuix 默认底栏」与「液态玻璃悬浮底栏」之间切换。
  基于 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 的
  `backdrop` 1.0.6 —— 把 Tab 内容录进图层，底栏采样该图层做
  `vibrancy() + blur() + lens()`，得到真实的玻璃折射。
  模糊需 API 31+、折射需 API 33+，低版本自动退化为半透明胶囊。
- **功能二级菜单**：功能 Tab 里每个功能是「开关」；**打开开关后**，开关下方展开
  「染色设置」入口，点击进入二级菜单（染色设置 / 高亮颜色 / 效果预览）。
  这是所有可调节功能的统一交互：一级页面只放开关，具体设置一律收进二级菜单。
- **设置页新增模块级项**：桌面图标开关、Dock 变换开关、语言、备份模块配置、
  恢复模块、重置模块、日志输出等级、查看日志。
- **语言**：跟随系统 / 简体中文 / English。字符串全部走资源，
  在 `attachBaseContext` 里按选择包装 Context（`values/` = 中文，`values-en/` = 英文）。
- **备份 / 恢复**：导出为自描述 JSON（带 format / 版本 / 时间 / 默认值），
  恢复时只认白名单键。走 SAF（`CreateDocument` / `OpenDocument`），不需要存储权限。
- **查看日志**：`GLog` 增加 500 行内存环形缓冲，设置页可查看 / 复制 / 清空本进程日志。
- **构建时间**：`BuildConfig.BUILD_TIME`，模块页展示。
- **图标补齐**：补 `mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher.png` 与
  `ic_launcher_round.png`（`tools/gen_launcher_icons.py` 生成），
  新增 `ic_launcher_round` 自适应图标与 Android 13+ 主题图标用的 `monochrome` 层。

### 变更

- **设置页只负责本模块范围内的设置项**。原先混在设置页里的「染色设置 / 高亮颜色 /
  效果预览」全部移入功能 Tab 的二级菜单，设置页不再出现具体功能开关。
- 界面文案全部迁到资源（`values/strings.xml` + `values-en/strings.xml`），
  预设色名 / 说明、日志等级名、语言名改用 `string-array`，`ConfigKeys` 里
  不再硬编码中文展示文本。
- `ui/SettingsActivity.kt` 从单文件拆分为：`SettingsActivity`（Activity + 路由 + Dock 装配）、
  `PrefState`、`FeatureCatalog`、`Widgets`、`Dock`、`ModuleTab`、`FeatureTab`、
  `SettingsTab`、`AboutTab`、`WatchlistDetail`、`LogViewer`。
- 桌面图标改挂在 `activity-alias`（`.ui.LauncherAlias`）上：
  切图标只禁用 alias，Activity 本体始终 enabled，不会被锁死在进不去设置页的状态。
- 模块 App 进程现在也会应用「日志输出等级」（此前只有目标进程读了这项配置）。
- 依赖：新增 `io.github.kyant0:backdrop:1.0.6`。
  **不能升到 2.x** —— 2.0.1 依赖 Compose 1.12，而 Compose 1.12 要求 AGP ≥ 9.1，
  与本项目锁定的 AGP 8.10.1 冲突（同 Miuix 0.9.4+ 的坑，详见 [docs/BUILD.md](docs/BUILD.md)）。

### 修复

- 图标缺失：此前 `mipmap-*dpi` 下没有位图图标，桌面回落到系统默认图标。
- `app/build.gradle.kts` 里 `java.text.SimpleDateFormat` 会被解析成 Gradle 的
  `JavaPluginExtension`（`Unresolved reference: text`），改用顶部 import 规避。

---

## [2.1.0] — 2026-10-14

**清理与文档重写：移除历史遗留代码，重建文档体系。**

### 删除

- 设置界面中未实现的占位项：「界面设置」（dock 液态玻璃 / 桌面图标）、「语言」
- 设置界面的搜索框与「规划中」功能占位（当前功能规模不需要）
- `core/ConfigKeys.kt` 中对应的孤儿键：`DOCK_LIQUID` / `DESKTOP_ICON` / `LANGUAGE`
  及其默认值常量
- `feature/Feature.kt` 的 `description` 字段（无处消费）
- `FeatureEnv` 的 `packageName` 参数（无消费者）
- `app/FrameworkBridge.kt` 的 `remotePreferences(group)`、`ModulePreferences.getString()`
- `core/GLog.kt` 的 `mirrorToLogcat` 开关（日志出口已由 `Sink` 决定，该开关是死配置）

### 修复

- `FeatureManager.uninstallAll()` 此前**从未被调用**。现在
  `onHotReloaded` 会先清掉本模块自己的钩子，再处理框架交还的 `oldHookHandles`，
  避免热重载后旧钩子残留

### 变更

- `app/proguard-rules.pro` 重写：原先的规则引用的还是旧包路径下已删除的类，
  现已按当前类结构调整
- 文档体系重建：`docs/EXTENDING.md`（扩展与演进）、`docs/UI.md`（设置界面）
  取代旧文档；其余文档统一为「描述当前状态」，不再保留迁移期叙事
- `tools/probe/` 说明同步更新

---

## [2.0.0] — 2026-10-14

**架构基线：LSPosed 现代 libxposed API 102。**

当前所有代码都建立在这个架构之上，后续版本不再回溯更早的实现方式。

### 模块注册

- 入口由 `META-INF/xposed/java_init.list` 声明，元数据放在
  `src/main/resources/META-INF/xposed/`：
  - `module.prop` — `minApiVersion` / `targetApiVersion` / `staticScope` /
    `exceptionMode` / `autoHotReload`
  - `java_init.list` — 入口类 `com.wb.gszx.GszxModule`
  - `scope.list` — 作用域 `com.guosen.android`
- AndroidManifest **不含任何 `xposed*` meta-data**。
  只要出现 `xposedminversion`，LSPosed 就会把模块判定为 legacy 并去找
  `assets/xposed_init`，导致**模块静默不加载**。这条约束写在
  [扩展指南 · 架构红线](docs/EXTENDING.md) 里，改动前务必先读。

### 依赖

```kotlin
compileOnly("io.github.libxposed:api:102.0.0")        // 框架注入，不可打包
compileOnly("io.github.libxposed:annotation:1.0.0")   // 仅编译期
implementation("io.github.libxposed:service:102.0.0") // 模块 App 侧服务通道
```

`api` 必须是 `compileOnly`：一旦打进 APK，LSPosed 会拒绝加载并报
「The Xposed API classes are compiled into the module's APK」。

### 架构

- **入口 `GszxModule.kt` 只做编排**：`onModuleLoaded` / `onPackageReady` /
  `onHotReloading` / `onHotReloaded`，不写业务逻辑
- **`feature/` 功能层**：`Feature` 接口 + `FeatureEnv` + `FeatureManager`。
  新增功能 = 加一个类 + 在 `FeatureManager.features` 登记一行，不必改入口
- **`core/` 框架无关层**：`GLog` / `ConfigKeys` / `ConfigSnapshot` /
  `ConfigSource` / `HookBag` / `TargetApp`，**不得 import `io.github.libxposed.api.*`**
  （模块 App 进程会 `NoClassDefFoundError`）
- **`app/` 模块自身进程**：`GszxApp` / `FrameworkBridge` / `ModulePreferences` /
  `DebugConfigProvider`
- **`ui/` 设置界面**：Miuix Compose，4 个 Tab（模块 / 功能 / 设置 / 关于）

详见 [架构说明](docs/ARCHITECTURE.md)。

### 配置通道

使用框架托管的 **remote preferences**（跨进程、带变更推送）：

- 目标进程侧 `core/ConfigSource.kt` — `getRemotePreferences()` + 变更监听
- 模块 App 侧 `app/ModulePreferences.kt` — REMOTE / LOCAL 双后端 + 一次性迁移
- `app/FrameworkBridge.kt` — 注册 `XposedServiceHelper` 监听，获取 `IXposedService` binder

配置读取在内存中是**不可变快照**，`getView` 热路径零 IO、零轮询。

### 挂钩方式

`hook(Executable).setId(...).intercept(Chain)`；所有 `HookHandle` 统一收进
`HookBag`，支持整体卸载（开关关闭、热重载都靠它）。

### 热重载

`autoHotReload=true`。模块 APK 升级后目标 App 无需重启，设置界面「模块」页
也可手动触发 `XposedService.hotReloadModule`。

---

## 历史版本（传统 Xposed API 时代）

`1.x` 系列基于传统 `IXposedHookLoadPackage` + `assets/xposed_init` 实现，
相关代码已全部移除，此处仅保留版本脉络。

| 版本 | 里程碑 |
|---|---|
| 1.0.0 | 首个可用版本：`AIStkAdapter.getView` 后置染色，`ZXWorkflow.isBelongByStock` 判定自选，Miuix 设置界面 |
| 1.1.0 | 引入 `ContentProvider` 作为配置通道 |
| 1.2.0 | 配置读取增加 `ActivityThread` 反射兜底 |
| 1.3.0 | 配置变更后主动 `notifyDataSetChanged()`；`ConfigProvider.update()` 支持 adb 读写 |
| 1.4.0 | 挂 `Activity.onResume` 即时生效；尝试 `xposedsharedprefs` + chmod 0664 解决跨进程配置 |

> 这段时期的跨进程配置踩坑记录保留在
> [逆向与 Hook · 配置通道](docs/REVERSE-ENGINEERING.md#7-配置通道)（原 HOOK-NOTES 已并入），属于仍然有价值的经验。

