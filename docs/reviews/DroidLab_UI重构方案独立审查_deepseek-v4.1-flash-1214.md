# DroidLab 全量 UI 重构方案独立审查

> 审查人：`deepseek-v4.1-flash-1214`　｜　审查日期：2026-12-30　｜　基线：`26bf211d` + 当前未提交、未跟踪文件  
> 审查性质：产品设计 / 需求审查。未修改业务代码或既有文档，未调用 Stitch，未生成设计稿，未运行 Gradle 或设备测试。本文中的“确认”来自当前工作区静态阅读；“推断”和“待验证”已单独标注。

## 1. 总体结论

**方向认可，方案是高质量的“方案初稿”，但还不能直接进入全量正式 UI 设计。** 建议先完成一轮范围收敛与事实修正，再用低保真任务原型决定信息架构，之后才进入 Stitch 和正式视觉设计。

这批文档的优势很实在：以任务而非 Activity 组织迁移；提出了 54 项现有任务和 3 项新增能力；把动效按 A01–A12 覆盖；明确区分现状与提案；对二楼、口令、阅读浮层设计了可取消、可降级的路径；没有用“AI 摘要”“关注”“私信”等没有依据的能力填页面；Stitch 任务书也避免了真实账号和密钥。它已经不只是“重画皮肤”，而是在认真重组任务。

但初稿尚未成为可验收的契约，主要有五个问题：

1. **若干“已确认可用”的关键链路在源码里并不成立。** 玩口令的“查看用户主页”因 URL 参数拼装错误而失败；本地隐私政策被本应用的 WebView 导航策略拦截；`wana://` 外链被入口页主动丢弃；导航里的网站往往进入阅读器而不是浏览器；阅读器底部“开发者推荐位”在功能迁移表里没有独立去向。这些不是视觉偏好，必须作为 P0 先修正或明确排除。
2. **信息架构并没有真正减负。** 它大体保留现有的首页、广场、可选问答、导航、我的五个底层入口，另保留侧滑探索；同时“我的”和“设置”继续堆叠，问答仍是可选但占底栏的第五项。文档承认了拥挤，却没有完成取舍，也没有比较过替代结构。
3. **设计系统目前是原则，不是可执行基线。** 色板有资产基础，但新方案没有定义间距、组件尺寸、完整字阶与行高、图标/触控/状态规范；`dimens.xml` 只有两个 token，大量圆角和字号写在各自 XML 中。Stitch 在选定首页后才正式形成 DESIGN.md，时间偏晚。
4. **五套动效风格的概念表还不够支撑实现。** “灵动/跃动”“流光/极简”的边界弱；“空间”在无来源时怎么办没有统一规则；没有数值级别、打断/恢复契约、XML 与 Kotlin 的单源映射，也没有解释如何让现有窗口动画、XML 按压、刷新内核、无限循环都受统一策略控制。动效预览中心的范围又比这个基础大得多。
5. **跨平台形态和状态一致性考虑不足。** 目标 SDK 37，Android 16+ 的预测性返回是现实约束，但文档的“返回手势可取消”没有接口、进度和降级方案；全项目只有极少数 RTL 方向判断，图标和窗口动画仍是固定方向；没有平板/折叠屏/横屏断点；`configChanges` 又排除了方向、字体比例、密度的重建，新响应式方案不能假设资源会重新加载。

**是否建议进入正式设计阶段：不建议直接进入全量正式设计。** 建议把当前状态定为“范围与事实校正 → 小范围低保真验证”阶段；P0 修正、信息架构决策、设计令牌与组件基线、动效策略样例四项通过后，再启动正式 Stitch 出图。只做一两个首页低保真方向验证是允许且有价值的，但不应先铺开到 56 个视图。

## 2. 评分表

以下是对**当前方案和当前事实基础**的评分，不是对未来视觉稿的评分。尚未生成的视觉质量、实际帧率、真机可访问性均未验证，不能给“视觉完成度”这类分数。

| 维度 | 分数 | 主要依据与扣分点 |
| --- | ---: | --- |
| 功能完整性 | 71 | 加分：54 项任务覆盖了绝大多数显式界面、权限、弹窗、手势、通知与外部入口，并标注了待实测。扣分：漏掉阅读器底部开发者推荐位；把当前失效的 `wana`、隐私页和用户主页口令写成既有可用链路；文章卡字段、搜索热词失败态、WebView 渲染崩溃等状态不完整。 |
| 信息架构 | 66 | 加分：以四条核心任务检查页面拆并，阅读库直达分区、搜索单页、阅读器/浏览器分工都有合理动机。扣分：仍未给“我的”和“设置”减负；可选问答与五个底层入口的组合没有和其他方案比较；教程、知识体系、网站导航之间的归属仍分裂；探索只靠一个新增按钮补救。 |
| UI/UX 合理性 | 64 | 仅按任务流和交互规则评分：二楼、口令和阅读器有具体路径，常见取消/失败/大字号有检查项。扣分：多页仍只有一行规格；P13 把文章、章节、问答合成一个模式；没有 360–840dp 的布局策略；行侧滑、分页横滑、系统返回的优先级没有拍板；当前主题切换后正文可能不重渲染。 |
| 设计系统 | 49 | 五套皮肤、日夜色板、固定色和对比度复核是扎实资产；但新设计系统没有可执行 token：只有 8/12/16dp 三个 shape、两枚 dimen、五档时长，字阶偏小且无行高；图标、最小触控、状态层级和例外表面尚未定义，Material 3 与 Expressive 的取用也没有结论。 |
| 动效系统 | 52 | 加分：A01–A12 覆盖面广，明确手势跟手、业务结果独立、系统关闭优先；五风格加关闭的方向有产品价值。扣分：风格差异缺乏可量化边界；缺少系统/业务时钟的非风格层；当前 `UiMotion.enabled` 只看 Animator 倍率，窗口、XML 动画、刷新内核和若干无限循环不受控；动效预览的实现成本被低估。 |
| 产品创新性 | 82 | 加分：首页二楼是真正属于这个产品的空间叙事；“一种入口、多种口令界面”把安全确认做成了可辨识的对象；阅读浮球、图片下拉、登录吉祥物各自有动作语义；动效作为与皮肤独立的个人化维度有辨识度。扣分：部分细节仍依赖视觉炫技，缺少防止“每页都变同一种 M3 卡片”的跨场景规则。 |
| 技术可行性 | 59 | 加分：明确保留 Kotlin + XML + ViewBinding + MVVM，大部分提案可本地实现，TTS 队列只列为验证项。扣分：多套风格要改动几十处直接动画；预测性返回、大屏/RTL、通知前台生命周期、主题重渲染没有方案；Stitch 工具契约已落后；现有源码中还有多处会阻断验收的缺陷。 |
| 代码复用性 | 63 | 加分：`ArticleAdapter`、`PagedArticleViewModel`、`PageRequestController`、`MultiStateView`、`UiMotion` 系列、刷新库与 `NestedSwipeLayout` 可复用。扣分：Adapter 直接依赖全局路由/登录；Reader 把主题 HTML 缓存进 ViewModel；外观选择在设置与“我的”重复；没有统一的设置状态源或动效策略层；`ViewPager2` 还依赖私有字段反射。 |
| 可维护性 | 57 | 扣分：色板、字号、圆角、强制色和动画分散；五个皮肤的日夜主题重复覆盖；多个 UiState 重复四态而没有 NO_NETWORK；新增 P25/P26、阅读库共用壳会增加更多状态所有者；文档计数和当前源码已不一致。加分：现有测试面和 Base 模板良好，但缺少截图回归。 |
| Stitch 执行方案 | 54 | 加分：首轮同内容比较、用脱敏样例、先小样例后扩展、明确只画产品界面、对状态和返回负责。扣分：把 V1 工具名当作通用入口，和 2026-12 官方技能对 V2 的说明不一致；56 个视图/七批的容量不现实；DESIGN.md 在方向选定后才形成；没有原生 Android 约束清单和组件级设计资产。 |
| 文档完整性 | 67 | 加分：八份文档互相可追踪，编号与本地 Markdown 链接经检查都能解析，模板、验收项、未验证标记齐。扣分：源码计数落后一项；README/THEMING 有失效叙述；缺设计系统、适配/可访问性、组件状态、验收数值和决策记录；同一事实常在多文档重复维护，已出现口径漂移。 |

**整体成熟度约 62/100**（上述维度的非加权算术平均，仅用于定位，不应当成 KPI）。它足以继续做产品评审与低保真验证，不足以直接开工全量高保真。

## 3. 问题清单

优先级按用户给定口径：P0 阻塞、P1 重要、P2 优化。证据中的“未发现”是当前工作区静态搜索结果；真机行为没有执行。

### 3.1 阻塞性问题（P0）

| 编号 | 优先级 | 所属模块 | 问题描述 | 源码或文档依据 | 实际影响 | 建议方案 | 实现成本 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P0-01 | P0 | 玩口令 / 路由 | 玩口令 K02 的“查看用户主页”主操作在现有实现中会落到无效用户页：`RouterMap.url(Param…)` 在没有 `?` 时也写入 `&`，`user_page&id=…` 没有 query；Activity 回退的 `id` extra 也不存在。 | [RouterMap.java:65–77](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java#L65-L77)；[AppStartupInitializer.kt:47–52](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L47-L52)；[UserPageActivity.kt:154–161](../../app/src/main/java/per/goweii/wanandroid/feature/home/activity/UserPageActivity.kt#L154-L161)；文档 [SCENE_DESIGN.md:57](../droidlab-3/SCENE_DESIGN.md#L57) | “神秘用户名片”的主按钮无法完成；任何走 `RouterMap + Param` 的路径都有同样问题。 | 用 `Uri.Builder`/统一 query 拼接修正，或把参数作为类型化 extra 传递；给“口令→有效用户”的纯函数和 Activity extra 两条路加测试。设计定稿前先把无效主操作改为可见失败，不可继续假验收。 | S |
| P0-02 | P0 | 隐私 / 设置 / 文档 | 首次隐私弹窗、设置和关于页都以 `forceWeb()` 打开 `file:///android_asset/doc/privacy_policy.html`，但普通网页的 `WanNavigationPolicy` 只放行 http/https 和少数外部 scheme，`file` 被 BLOCK，入口只会提示失败。文档却写“协议直达网页”。 | [Constant.kt:7](../../app/src/main/java/per/goweii/wanandroid/app/Constant.kt#L7)；[WanNavigationPolicy.kt:15–31](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanNavigationPolicy.kt#L15-L31)；[PrivacyPolicyDialog.kt:49–54](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PrivacyPolicyDialog.kt#L49-L54)；[SettingActivity.kt:115–117](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L115-L117)；[AboutAppActivity.kt:93–97](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/AboutAppActivity.kt#L93-L97) | 用户无法查看完整隐私声明；首次启动的合规说明可能只剩弹窗摘要。 | 为本地受信任 asset 单独映射到安全的 asset WebView 入口，或重新设计为应用内全文页/可滚动对话框；`file:` 绝不能成为任意网页的来源。对本机三个入口做真实点击验收并补测试。 | S–M |
| P0-03 | P0 | 外部入口 / 路由 | Manifest 声明了 `wana://wanandroid.com` VIEW，但 `RouterActivity.handleOpenUrl()` 对非 http/https 立即 return；HTTP(S) 入口只调用 `UrlOpener`，也不会解析 `/main/web`、`/main/user_page`、`/mine/setting`、`/mine/about_me`。 | [AndroidManifest.xml:65–74](../../app/src/main/AndroidManifest.xml#L65-L74)；[RouterActivity.kt:56–62](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L56-L62)；[RouterMap.java:21–26](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java#L21-L26)；文档 [FEATURE_MAP.md:13](../droidlab-3/FEATURE_MAP.md#L13) | G03 的“外部链接与分享分发”验收不可能通过；深链只会打开主界面或普通网页。 | 把协议解析拆成纯 `ExternalRouteResolver`：先 scheme，再 host/path，再参数；对外部 hyperlink 仅开放 `wana://wanandroid.com` 的明确路径，自测未知路径与恶意参数。暂不支持的入口在迁移表标为“现有失效”，不要画成已实现能力。 | M |
| P0-04 | P0 | 导航 / 跨页面规则 | “网站导航”的站点条目用 `UrlOpener.with(article)`，会自动 `preferReader()` 并作为文章进入 Reader/ReaderRoutePolicy；只有黑名单网站或根首页转 Web。与 IA 的“找工具→导航→网站→网页”、P11 的“网站进 P14”相冲突。 | [KnowledgeNavigationFragment.kt:87–89](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/KnowledgeNavigationFragment.kt#L87-L89)；[UrlOpener.kt:29–36](../../app/src/main/java/per/goweii/wanandroid/core/router/UrlOpener.kt#L29-L36)；文档 [INFORMATION_ARCHITECTURE.md:16](../droidlab-3/INFORMATION_ARCHITECTURE.md#L16)、[PAGE_SPEC.md:28](../droidlab-3/PAGE_SPEC.md#L28) | 工具、文档、互动页会先被当作文章抽取，失败后才回退网页，造成等待和“为什么不是浏览器”的困惑；与“避免先经过正文提取”的目标相反。 | 导航“网站”分区统一走 `forceWeb()`/`PREFER_WEB`，不继承文章卡的阅读优选；如果某些条目确实是有正文的教程，需要由数据源显式标记，而不是根据 URL 猜。 | S–M |
| P0-05 | P0 | 阅读器 / 功能迁移 | 阅读器底部的**开发者推荐位**（标题、图片、站内路由）是独立于 Google 广告的功能：`RecommendLoader.getRecommend().articleFooter` 被渲染并可点击。迁移表 R12 只列了 `BannerAdProvider` 的账号条件广告，全部文档未给它单独去向；P13 也只写“底部广告”。 | [ReaderActivity.kt:626–641](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L626-L641)；[ReaderActivity.kt:643–660](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L643-L660)；[RecommendLoader.kt:29–69](../../app/src/main/java/per/goweii/wanandroid/core/config/RecommendLoader.kt#L29-L69)；文档 [FEATURE_MAP.md:57](../droidlab-3/FEATURE_MAP.md#L57)、[PAGE_SPEC.md:30](../droidlab-3/PAGE_SPEC.md#L30) | 新设计很可能按其“底部广告”规则只在未激活时显示，导致正常的开发者推荐位消失；加载失败、空配置、点击去向也没有设计。 | 在迁移表新增独立条目和 P13 的可折叠“文末推荐”状态；与账号广告分区建模：不同数据源、不同隐藏条件、不同失败处理。无图/无标题/无路由时不占高度。 | S（文档）/ M（实现重整） |

### 3.2 重要问题（P1）

| 编号 | 优先级 | 所属模块 | 问题描述 | 源码或文档依据 | 实际影响 | 建议方案 | 实现成本 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P1-01 | P1 | 朗读 / 通知 | 通知点击用 HTTP URL 启动 `RouterActivity`，默认进 WebActivity，不会回到发起朗读的 Reader；Android 13+ 只 `checkSelfPermission`，不找任何请求入口；队列是进程内单例，无前台服务/MediaSession，也没有点击通知回来源的可识别导航状态。 | [TtsNotification.kt:76–85,118–130](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L76-L130)；[TtsManager.kt:8–22](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt#L8-L22)；[AndroidManifest.xml:33](../../app/src/main/AndroidManifest.xml#L33)；文档 [FEATURE_MAP.md:53](../droidlab-3/FEATURE_MAP.md#L53) | 新装用户得不到通知控制；点通知丢失阅读上下文；进程回收后“移动端播放队列”体验不成立。 | 在用户第一次点“听文章”时说明并申请通知权限，拒绝时提供仍可听/去设置；通知 PendingIntent 传递明确来源与恢复模式（Reader 用 ReaderActivity，Web 用 Web），不靠 URL 猜；把“是否承诺后台连续播放”列为单独技术决策，若不承诺要明写生命周期限制。 | M–L |
| P1-02 | P1 | 阅读器 / 外观 | 换肤/日夜全栈重建时 Activity 的 ViewModel 会保留；`ReaderViewModel.loadArticle()` 在非 Loading 状态提前返回，可能继续显示用旧主题 CSS 渲染的 HTML。当前代码把主题算出的 HTML 存进状态。 | [ReaderActivity.kt:298–306](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L298-L306)；[ReaderViewModel.kt:120–138](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L120-L138)；[ReaderViewModel.kt:228–251](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L228-L251) | **静态路径强推断（未真机验证）**：切换日夜/皮肤后正文仍是旧色，违反 PLAN 的 A12 与“保留当前状态”的验收。 | 将“结构化正文”和“主题渲染结果”分开缓存，渲染层以当前主题重新生成 HTML/CSS；`onThemeChanged` 使输出失效但不重抓正文。补“换肤中/快速切两次/reader 在栈底”的仪器测试。 | M |
| P1-03 | P1 | 底部导航状态 | 问答开关只 `setPages(createPages())`，`TabFragmentPagerAdapter` 没有按稳定 page id 迁移当前项。由四栏切到五栏时，“我的”等页会按旧下标落在别的栏目。文档明确要求“按栏目身份恢复”。 | [MainFragment.kt:126–130,137–189](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/MainFragment.kt#L126-L189)；[TabFragmentPagerAdapter.kt:53–66](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/TabFragmentPagerAdapter.kt#L53-L66)；文档 [INFORMATION_ARCHITECTURE.md:71](../droidlab-3/INFORMATION_ARCHITECTURE.md#L71) | 关闭或开启问答后回到错误一级页，是直接可见的状态错误；`Home` 还把 `R.string.homepage` 资源 id 当 page id，与其他数字 id 不一致。 | 用稳定枚举 id；变更 pages 后按原 id 找新位置，目标不存在则回到首页；测试四个栏目、开关、语言切换几种组合，并验证 ViewPager2 adapter 的 `containsItem` 和恢复。 | S–M |
| P1-04 | P1 | 主题 / 外观入口 | 外观状态不是一个来源：设置页选皮肤会隐式关闭动态取色；“我的”有第二套皮肤弹窗，不处理动态取色，所以动态色开启时点它会重建但颜色不变。服务端皮肤回退也只剩旧缓存，当前配置对象没有 `theme` 写者。 | [SettingActivity.kt:263–296](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L263-L296)；[MineFragment.kt:238–269](../../app/src/main/java/per/goweii/wanandroid/feature/mine/fragment/MineFragment.kt#L238-L269)；[SkinManager.kt:15–64](../../app/src/main/java/per/goweii/wanandroid/core/theme/SkinManager.kt#L15-L64)；[MainActivity.kt:225–239](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L225-L239) | 同一个选择在不同入口结果不同；用户不明白为何“点了没换”；文档保留的“远端默认皮肤”并无可写数据源。 | 新建单源的 AppearanceState/Store，只允许 P25 修改固定皮肤/动态色/模式；删除 Mine 内重复选择逻辑，快捷入口只导航并定位；在界面文案明确“选固定皮肤会退出动态取色，关闭动态色后回到 xxx”；把远端 theme 若已废弃从文档与兼容逻辑中明确移除。 | M |
| P1-05 | P1 | 设计系统基线 | 现有主题没有可交付的间距、行高、组件尺寸、字阶和状态规范：`dimens.xml` 仅两项，`shapes.xml` 仅 8/12/16dp，`type.xml` 到 10sp 且无 lineHeight，大量 corner/textSize 是字面量。新文档没有定义替换值。 | [type.xml:1–59](../../app/src/main/res/values/type.xml#L1-L59)；[shapes.xml:1–20](../../app/src/main/res/values/shapes.xml#L1-L20)；[dimens.xml:1–7](../../app/src/main/res/values/dimens.xml#L1-L7)；文档 [STITCH_PLAN.md:60–65](../droidlab-3/STITCH_PLAN.md#L60-L65) | 设计稿无法判断“统一”，实现也无法复用；每页按审美自由决定间距/圆角，正好会造成新的不一致。 | 在 Stitch 之前交一张“最小设计令牌基线”：4dp 间距阶、触控最小 48dp、文字角色+行高、圆角角色+例外、图标规格、容器/边框/阴影层级、状态与禁用规则；只定义一次，UI 页面引用名称而非数值。 | S–M |
| P1-06 | P1 | 响应式 / 系统变化 | 没有 `layout-sw600dp`/`layout-land`/窗口宽度策略；所有 Activity 的 `configChanges` 包含 orientation/screenSize/fontScale/density，绝大多数没有 `onConfigurationChanged`。文档只测 390×844 与“大字号”。 | [AndroidManifest.xml:81–85](../../app/src/main/AndroidManifest.xml#L81-L85)；[ProjectConfig.kt:3–12](../../build-logic/convention/src/main/kotlin/ProjectConfig.kt#L3-L12)；文档 [STITCH_PLAN.md:9–10](../droidlab-3/STITCH_PLAN.md#L9-L10)、[PAGE_SPEC.md:11](../droidlab-3/PAGE_SPEC.md#L11) | 平板/折叠屏/横屏/分屏只会放大单列；字号或密度改变时 Activity 不重建，固定测量和一次性布局会失真。系统强制重建路径与新 UI 假设可能冲突。 | 先定 360dp/390dp 手机、≥600dp、≥840dp 三档的骨架（底栏→导航栏/列表-详情），定义握持/旋转/多窗口策略；逐页写“重新布局不重建 Activity”的约束，或移除会影响布局的 configChanges 并验证状态恢复。先做 360dp 200% 字号和 600dp 横屏两个样例。 | M–L |
| P1-07 | P1 | RTL / 多语言 | `supportsRtl=true` 且有阿语字符串，但代码只有约三处方向判断；返回/下一步图标没有镜像声明，普通页面窗口动画从 `100%` 固定方向进入。文档只写“检查 RTL”。 | [AndroidManifest.xml:43](../../app/src/main/AndroidManifest.xml#L43)；[page_enter.xml:1–9](../../app/src/main/res/anim/page_enter.xml#L1-L9)；[ic_back.xml:8–10](../../app/src/main/res/drawable/ic_back.xml#L8-L10)；[ic_into.xml:5](../../app/src/main/res/drawable/ic_into.xml#L5)；[SegmentMotion.kt:21–24](../../app/src/main/java/per/goweii/wanandroid/ui/motion/SegmentMotion.kt#L21-L24) | 阿语下箭头会指向错误方向，滑动/翻页、返回转场与文本方向相反，是明显 bug 级体验。 | 设计规范中逐项写镜像规则：方向性图标 `autoMirrored`、手势方向、ViewPager/转场 `layoutDirection`、抽屉左右边；不以颜色/左右作为唯一状态。用阿语真实文案走完首页、阅读、图片浏览、返回和二楼。 | M |
| P1-08 | P1 | 返回 / 页面转场 | 目标 SDK 37；Android 16+ 预测性返回默认启用。当前只有终态 `OnBackPressedCallback.handleOnBackPressed()`，没有 `handleOnBackStarted/Progressed/Cancelled` 或 `OnBackAnimationCallback`；文档 A02 却承诺“返回手势可取消”。 | [ProjectConfig.kt:4–6](../../build-logic/convention/src/main/kotlin/ProjectConfig.kt#L4-L6)；[MainActivity.kt:102–112](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L102-L112)；文档 [PLAN.md:63](../droidlab-3/PLAN.md#L63)；Android 官方 [Android 16 行为变更](https://developer.android.com/about/versions/16/behavior-changes-16?hl=zh-cn)、[Views 预测性返回指南](https://developer.android.com/guide/navigation/custom-back/support-animations-views?hl=zh-cn) | 手势体验可能与自定义窗口/共享元素动画叠加、抖动，或无法实现文档所写的进度跟手；特别是图片下拉、二楼、WebView 历史、阅读目录多级返回。 | 为每类返回路径画“开始—进度—取消—提交”状态机；决定使用进度 API 的原生页面与暂时 `enableOnBackInvokedCallback=false` 的页面，不可一刀切全局。先做首页→阅读、WebView 退历史、二楼、图片预览四个 Android 原型。 | M |
| P1-09 | P1 | 动效系统 / 概念 | 五套风格主要差别是形容词；“灵动”与“跃动”都可回弹，“流光”和“极简”都可淡换，“空间”只在有来源时成立。没有定义哪些属性可变化、幅度/时长区间、何时降级，以及“最简但没关”与“关闭”的界线。 | 文档 [PLAN.md:75–86](../droidlab-3/PLAN.md#L75-L86)、[INTERACTION_DESIGN.md:57–64](../droidlab-3/INTERACTION_DESIGN.md#L57-L64)；源码仅一套 [UiMotion.kt:14–43](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt#L14-L43) | 开发会各凭理解实现，五套最后趋同；强调色渐变可能破坏中间帧对比度；大内容回弹影响阅读。 | 保留五名称但各指定唯一主维度：灵动=路径/形变、流光=颜色/亮度（文字不参与渐变）、跃动=仅小目标弹性、极简=短时长无二级动作、空间=来源/层级；写范围区间而非具体每帧。`关闭`=零自动时刻、终态；`极简`仍可短暂连接。无来源时空间回退到极简，不故障。 | S（规范）/ M（样例） |
| P1-10 | P1 | 动效实现 / 可访问性 | `UiMotion.enabled` 只读 Animator 倍率；窗口/转场倍率、XML 按压、刷新内核、`ShiciProgressDrawable` 1s 无限旋转、Logo 随机循环、口令眨眼、爱心粒子、WebView JS 等各有驱动，部分完全不 gate；持续动画在切换 tab/离屏时也不都停止。 | [UiMotion.kt:25–30](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt#L25-L30)；[ShiciProgressDrawable.kt:27–37](../../app/src/main/java/per/goweii/wanandroid/ui/widget/refresh/ShiciProgressDrawable.kt#L27-L37)；[LogoAnimView.kt:143–159](../../app/src/main/java/per/goweii/wanandroid/ui/widget/LogoAnimView.kt#L143-L159)；[PasswordDialog.kt:149–165](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PasswordDialog.kt#L149-L165)；[press.xml:1–35](../../app/src/main/res/animator/press.xml#L1-L35) | “系统关闭 / 应用关闭”只能覆盖部分交互；无限旋转和延迟循环耗电并影响低端机，也不符合文档自己的“离屏停止”。 | 先做 `MotionPolicy` 而不是第二套动画框架：统一判据（应用关闭、Animator/窗口倍率、系统/无障碍）、生命周期绑定与取消口径；逐一标出 12 类场景的 owner。装饰循环默认只在前台可见时跑；业务时钟不交给该策略；允许刷新进度等必要静态反馈。 | L |
| P1-11 | P1 | 动效 / 业务一致性 | 出现/消失动画与任务完成耦合的风险不仅广告：`ReadLaterBannerDelegate` 的 4 秒自动关闭在 `withEndAction` 里调用完成回调；`AdvertDialog` 倒计时直接用 ValueAnimator 并在 end 关闭。动画取消或被跳过时，状态可能提前完成/不完成。 | [ReadLaterBannerDelegate.kt:41–56,81–90](../../app/src/main/java/per/goweii/wanandroid/feature/main/delegate/ReadLaterBannerDelegate.kt#L41-L90)；[AdvertDialog.kt:154–173](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt#L154-L173)；文档 [RESOURCE_AUDIT.md:32](../droidlab-3/RESOURCE_AUDIT.md#L32)、[PLAN.md:96](../droidlab-3/PLAN.md#L96) | 启动队列、后续弹窗和广告倒计时在系统 Animator 0×、退后台、快速关闭下可能错乱；这是动效审查必须转成代码门禁的点。 | 业务完成必须在超时/用户确认时同步提交，再播放不反向决定结果的退场动画；`dismiss` 也需幂等完成；倒计时用独立时间源（Choreographer 可只画进度）。为广告 0×、慢速、手动关闭、退后台恢复、banner 替换/销毁各写一条验收。 | M |
| P1-12 | P1 | 动效预览 | P26 首版就要在真实风格下演示卡片、导航、收藏、弹窗、开关、二楼和模拟口令，还要取消不写入真实数据。当前没有可注入的预览状态或隔离宿主，需求实际上要求复制多个复杂交互或在现有页面上加 if-preview。 | 文档 [PAGE_SPEC.md:43](../droidlab-3/PAGE_SPEC.md#L43)、[INTERACTION_DESIGN.md:55–66](../droidlab-3/INTERACTION_DESIGN.md#L55-L66)；现流程直接依赖全局登录、仓库与 AppEventBus（如 [ArticleAdapter.kt:150–209](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/ArticleAdapter.kt#L150-L209)） | 容易出现两套会漂移的演示 UI；动效中心本身变成大工程，喧宾夺主。 | 首版只复用 2 个真实组件做样例（文章卡进入+返回、收藏/开关），加 1 个无状态口令示意；用 `PreviewState` 禁写，不调用真实路由。二楼/图片拉拽只在隔离宿主可行时预览；做不到就视频说明或留到后续，不为预览复制复杂页面。 | M–L |
| P1-13 | P1 | 信息架构 | “我的”仍同时放身份、消息、积分、排名、收藏、稍后读、历史、我的分享、换肤、设置、分享应用、开源、作者；设置又包含外观、语言、链接规则、AI、缓存、隐私、关于。文档只拆出 P25，没有把非个人内容从“我的”移走。 | [MineFragment.kt:78–135](../../app/src/main/java/per/goweii/wanandroid/feature/mine/fragment/MineFragment.kt#L78-L135)；[SettingActivity.kt:60–123](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L60-L123)；文档 [PAGE_SPEC.md:34,41](../droidlab-3/PAGE_SPEC.md#L34) | 用户要在“我的”里找设置和关于，设置里又找外观；入口重复、视觉层级难分明，“总览”会变成长清单。 | “我的”只留身份/消息、阅读资产（阅读库、我的分享）、贡献与积分；外观/动效保留一个皮肤色块快捷入口；关于作者/开源/应用分享移入设置或关于中心。P25 与 P24 不要同时承载同一设置的复杂选择器。 | S–M |
| P1-14 | P1 | 手势冲突 | P22/P20 同时规划“分区横滑”和“行侧滑互斥”；P01 外层探索侧滑又与系统边缘返回共存。文档只写“侧滑不能抢占正文或横向翻页”“系统边缘返回优先”，没有手势仲裁规则。 | 文档 [PAGE_SPEC.md:63](../droidlab-3/PAGE_SPEC.md#L63)、[INTERACTION_DESIGN.md:13](../droidlab-3/INTERACTION_DESIGN.md#L13)；现有 [MainActivity.kt:89–111](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L89-L111)、[MessageActivity.kt:103–155](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/MessageActivity.kt#L103-L155) | 用户横滑时可能打开行操作或误回首页；滑动冲突也会让无障碍/键盘操作不可达。 | 明确规则：有逐行侧滑的页签（阅读库、消息、我的分享）禁用横向切页；P22 只用顶部分段/标签，不把横滑作为必须入口。探索保留可见按钮，系统边缘返回优先，不依赖从左缘起手；为二楼的竖向 drag 与滚动/刷新手势单列仲裁表。 | S |
| P1-15 | P1 | 页面规格 / 阅读器 | P13 一个页面同时承担文章正文、教程章节和问答回答，三类内容的数据结构、返回/目录、进度、广告、讨论、代码图片都不同；PAGE_SPEC 只有一行，未指定哪些内容/工具在哪种模式下缺席。 | 文档 [PAGE_SPEC.md:30](../droidlab-3/PAGE_SPEC.md#L30)；源码入口 [BookDetailActivity.kt:207–210](../../app/src/main/java/per/goweii/wanandroid/feature/book/activity/BookDetailActivity.kt#L207-L210)、[QuestionAdapter.kt:115–119](../../app/src/main/java/per/goweii/wanandroid/feature/question/adapter/QuestionAdapter.kt#L115-L119) | 设计稿容易给教程章节画“讨论/广告”，或把问答目录当普通文章目录；开发也会做大量条件分支。 | 共享同一“阅读壳”，明确三种内容变体：文章（进度/讨论原文/相关推荐）、教程章节（教程名/章节号/学习完成）、问答（回答目录/锚点/讨论重试）。各自列必现与不出现清单；不要把它们画成同一布局只换示例文字。 | S（规格）/ M（实现） |
| P1-16 | P1 | Stitch / 官方能力 | 方案把 `generate_screen_from_text`、`generate_variants`、`upload_design_md`、`apply_design_system` 当通用入口；当前官方 Stitch Skills 在主 MCP V2 上要求用 `conversation_send_message` 生成/修改/变体，设计系统走 `file_save`/`canvas_add` 和 `contextPaths`。V1 工具只在服务器确实暴露时使用。 | 文档 [STITCH_PLAN.md:64](../droidlab-3/STITCH_PLAN.md#L64)；官方 [generate-design](https://github.com/google-labs-code/stitch-skills/blob/main/plugins/stitch-design/skills/generate-design/SKILL.md)、[manage-design-system](https://github.com/google-labs-code/stitch-skills/blob/main/plugins/stitch-design/skills/manage-design-system/SKILL.md)（2026-12-30 查看）；[Stitch 官方文档](https://stitch.google.com/docs) | 按文档直接调用会因工具表面不同失败；若升级 V2 未切换，会产生重复生成或以为设计系统已生效。 | 把执行计划写成“先 `project_list`/`canvas_list` 探测 MCP 版本 → V2 用 conversation + contextPaths，V1 才用旧工具”；超时不重试，用会话/画布核对已有结果；不把工具名写死为唯一流程。 | S |
| P1-17 | P1 | Stitch / 设计治理 | 首批三版首页方向后才建立正式 DESIGN.md；此时还没有一套已定的 token/组件清单。随后要覆盖 56 个正式视图，七批中每批还要抽日夜/长文/RTL。这会把一致性验证拖到大量生成之后。 | 文档 [STITCH_PLAN.md:60–79](../droidlab-3/STITCH_PLAN.md#L60-L79)；[PAGE_SPEC.md:5](../droidlab-3/PAGE_SPEC.md#L5) | 生成时间、评审和改稿成本高；后续页面会从不同视觉语境长出；改 token 要重生成很多稿。 | 先有“最小 DESIGN baseline + 20 个左右组件清单 + 状态矩阵”，再进入批量；首页三方向可保留，但只作为选方向，不把三版所有状态都扩展。每批先出 1 个基准页和 1 个高风险页，通过原生约束检查再扩充同批。 | M |
| P1-18 | P1 | 搜索 / 状态 | 热词加载失败被静默吞掉且没有重试；热词区只有标题、空列表时没有任何空状态；文档 P05 只列空词、无结果、翻页失败。 | [SearchViewModel.kt:50–62](../../app/src/main/java/per/goweii/wanandroid/feature/home/viewmodel/SearchViewModel.kt#L50-L62)；文档 [PAGE_SPEC.md:22](../droidlab-3/PAGE_SPEC.md#L22) | 新搜索首屏可能只剩空标题；失败和“本来没有热词”不可区分。 | 热词是独立子状态：loading/有内容/空/失败（局部重试），失败不影响历史；历史为空也单独说明。不要用整页错误替代局部失败。 | S |
| P1-19 | P1 | 登录门禁 / 任务恢复 | 多个操作先关闭入口菜单再检查登录：网页“分享到广场/收藏”在 `bindAction` 中先 dismiss 后 gate；文章作者页、分享等登录后的原动作不会自动恢复。文档却写“成功恢复原任务，写操作由用户再次确认”。 | [WebMenuDialog.kt:82–87](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/WebMenuDialog.kt#L82-L87)；[WebActivity.kt:403–415](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L403-L415)；文档 [INFORMATION_ARCHITECTURE.md:74](../droidlab-3/INFORMATION_ARCHITECTURE.md#L74) | 用户登录回来只剩原页，不知道刚才的收藏/分享是否还要做；会重复点击或产生未确认写操作。 | 增加“待恢复动作”模型：只存导航/意图标识不存敏感数据；登录成功后回到来源并再次显示确认/明确按钮（收藏等写操作不自动提交）；取消或登录失败清空，不跨进程持久保存写意图。 | M |
| P1-20 | P1 | 本地数据 / 账号 | 稍后读、历史等 Room 表以 `link` 为主键，没有 `userId`；登录/登出并不隔离它们。文档说“保留原有本地数据隔离规则”，但当前规则其实是设备级共享。 | [ReadLaterModel.kt:9–13](../../app/src/main/java/per/goweii/wanandroid/data/local/model/ReadLaterModel.kt#L9-L13)；[ReadRecordModel.kt:11–17](../../app/src/main/java/per/goweii/wanandroid/data/local/model/ReadRecordModel.kt#L11-L17)；文档 [INFORMATION_ARCHITECTURE.md:74](../droidlab-3/INFORMATION_ARCHITECTURE.md#L74) | 产品若在 P22 向用户暗示“我的账号的稍后读”，会误导；不同账号同机共享，退出后仍可见。改造还会牵涉迁移。 | 明确取舍：保留“设备本地阅读库”并在 UI 写清，或新增 user namespace 并做 Room 迁移、未登录本地库去留策略。不要在设计稿上写“同步到账号”；若只做本地，在文档中明确这不是账号数据。 | S（决策）/ L（若账号隔离） |
| P1-21 | P1 | 状态模型 | 统一 `PageViewState` 只有 Loading/Content/Empty/Error，没有离线子类；多页用同一条“请检查网络连接后重试”，错误消息和可操作动作无法按 401/404/校验/服务器错误区分。搜索热词、TTS 错误、WebView 渲染崩溃仍是静默或 Toast。 | [PageViewState.kt:6–20](../../app/src/main/java/per/goweii/wanandroid/ui/state/PageViewState.kt#L6-L20)；[PagedArticleViewModel.kt:25–40](../../app/src/main/java/per/goweii/wanandroid/ui/viewmodel/PagedArticleViewModel.kt#L25-L40)；[SearchViewModel.kt:50–62](../../app/src/main/java/per/goweii/wanandroid/feature/home/viewmodel/SearchViewModel.kt#L50-L62) | 新界面会画很多漂亮错误页，却没有可用的 data→state 映射；用户会误以为无内容而不是网络失败。 | 先把“状态原因/可恢复动作/保留旧内容”定义成契约（如 offline-retry、auth-required、validation、server-error、not-found），再让页面引用；局部模块允许子状态。用文档现有 X16 作为共享规则，每页列出适用状态。 | M |
| P1-22 | P1 | 文案 / 玩口令 | 多个核心口令模板有错字与简繁混用，例如“户制泽条消息”“打開”；这些串会出现在链接/用户/激活码提示中。 | [strings.xml:100,103,109,113](../../app/src/main/res/values/strings.xml#L100)；[PasswordDialog.kt:68–80](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PasswordDialog.kt#L68-L80) | 玩口令是品牌场景，核心文案像机器翻译/乱码，直接伤害信任。 | 在正式设计前建立术语与微文案基线，逐项校对六语；这些中文串修掉，六语做一致性审校。 | S |
| P1-23 | P1 | AI 设置 / 安全 | P29 要求“受保护输入、不显示真实密钥”，但现有 Key 保存在普通 SharedPrefs，`InfoEditDialog` 以普通文本展示，设置页还有一个固定 `***` 不反映真实存在；无校验、所有服务商共用一份 Key。 | 文档 [PAGE_SPEC.md:46](../droidlab-3/PAGE_SPEC.md#L46)；[SettingActivity.kt:216–225](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L216-L225)；[InfoEditDialog.kt](../../app/src/main/java/per/goweii/wanandroid/feature/mine/dialog/InfoEditDialog.kt)；[SettingStore.kt](../../app/src/main/java/per/goweii/wanandroid/core/config/SettingStore.kt) | 只把输入框改成密码点号是表面保护；密钥仍可被备份/日志/内存读取，用户也可能误覆盖。 | 设计前明确安全范围：至少用不透明掩码、输入时不回显真实值、清除与已保存分别操作，存储迁移到平台安全存储方案并考虑备份策略；在 P29 明确“开启 AI 与保存 Key 是两件事”，没有 Key 时禁用 AI 选项要有原因。若不做存储改造，就不能宣传“受保护”。 | M |
| P1-24 | P1 | 页面状态 / 生命周期 | 文档的“进程重建、恢复阅读位置、图片/代码预览”写得笼统，但多图 payload/origin/缩略图状态由进程内 store 与内存列表持有，进程回收后只给单图 URL 兜底；`ImagePreviewActivity.onSaveInstanceState` 只存 currentIndex。正文/问答锚点有自己的持久化，不能与多图预览混成同一个“恢复”承诺。 | [ReaderPreviewPayloadStore.kt:30–67](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ReaderPreviewPayloadStore.kt#L30-L67)；[ImagePreviewActivity.kt:148–162](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ImagePreviewActivity.kt#L148-L162)；文档 [PAGE_SPEC.md:11](../droidlab-3/PAGE_SPEC.md#L11) | 新设计若用“恢复必然成功”的文案/按钮，会在后台回收后跳空白/错误。 | 为 P16/P15/P13 分别明确“可恢复/仅重建后/不可恢复时回到降级页”的承诺；进程恢复不等于配置变化。每个页面写最少可保存状态，列表位置、关闭后返回，与敏感内容不写盘。 | M |

### 3.3 优化问题（P2）

| 编号 | 优先级 | 所属模块 | 问题描述 | 源码或文档依据 | 实际影响 | 建议方案 | 实现成本 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P2-01 | P2 | 文档事实 | 计数已落后当前工作区：实际 app 为 436 个 Kotlin/Java（428 kt + 8 java）、四模块合计 508；文档写 435/507。XML 320/326 与实际一致。 | [RESOURCE_AUDIT.md:9,131](../droidlab-3/RESOURCE_AUDIT.md#L131)；当前目录统计 | 说明“含当前工作区”的数值已被后来文件改动打破，降低审计可信度。 | 用生成脚本固定统计口径与时间戳，或只写“本次快照”；改完重跑。 | S |
| P2-02 | P2 | 参考文档 | README 仍是旧项目名 WanAndroid、旧框架清单（RxHttp/Glide/BRVAH 等）和“更换头像、离线缓存、全局滑动返回”等与当前实现不一致的文案；THEMING 与 PLAN 写“未选皮肤时回退服务端 theme”，当前 DTO 已无 theme 写者，只会读到旧缓存。 | [README.md:1–34](../../README.md#L1-L34)；[THEMING.md:7–10](../../app/THEMING.md#L7-L10)；[PLAN.md:52–54](../droidlab-3/PLAN.md#L52-L54)；[HomePageDto.kt:13–20](../../app/src/main/java/per/goweii/wanandroid/data/remote/dto/developer/HomePageDto.kt#L13-L20)；[MainActivity.kt:225–239](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L225-L239) | 新参与者会按错误文档设计/实现。 | README 改为 DroidLab 当前栈与真实能力；THEMING 标明远程 theme 是旧兼容、默认是 LIGHT 不是跟随系统；PLAN 的“保留默认选择逻辑”改成真实行为或先恢复该能力。 | S |
| P2-03 | P2 | 文章卡规格 | H14/P01 没列全当前文章卡的字段/状态：`isFresh`、可选封面和摘要、作者/时间组合、置顶描边、最多两个 chip 的优先级与“标签优先、分类后补”、无作者 id/分类 id 时不可点的规则。 | [ArticleAdapter.kt:102–148,154–201](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/ArticleAdapter.kt#L102-L148)；文档 [FEATURE_MAP.md:40](../droidlab-3/FEATURE_MAP.md#L40) | 新卡片漏字段、把不可点内容做成可点，或让长标题/无摘要布局崩。 | 在 P01/P05/H14 增加“字段存在/命中/缺省”矩阵，保留 Fresh、top、作者无 id 不可点、类别 chip 不可仿入口；不要把这些当装饰。 | S |
| P2-04 | P2 | 导航实现风险 | `ViewPager2.configureStandard()` 通过反射 `mRecyclerView` 和 `mTouchSlop` 放大触控阈值，失败静默；8 个页面用。新导航手势/翻译/滚动更依赖它。 | [ViewPager2Ext.kt:14–38](../../app/src/main/java/per/goweii/wanandroid/core/ext/ViewPager2Ext.kt#L14-L38) | 库升级或 R8 后可能完全失效而没有错误，造成横滑灵敏度不一致。 | 尽量避免私有字段；至少将失败上报与加一条设备测试，在重构迭代开头验证；新组件不继续通过反射加码。 | S |
| P2-05 | P2 | 数据复用 | 同一推荐配置有两条读取路径：启动时 `RecommendLoader.load()`，首页 `HomeRepository.fetchDeveloperBanners()` 又拉 `getRecommends`；前者缓存只用于 Reader 底部，后者供首页，失败/刷新时可能不同步。 | [MainActivity.kt:127–128](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L127-L128)；[ReaderActivity.kt:626–641](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L626-L641)；[HomeRepository.kt:69–103](../../app/src/main/java/per/goweii/wanandroid/data/repository/HomeRepository.kt#L69-L103)；[RecommendLoader.kt:29–69](../../app/src/main/java/per/goweii/wanandroid/core/config/RecommendLoader.kt#L29-L69) | 同一文章在首页/底部可能看到不同配置或重复联网；刷新首页不更新底部。 | 由一个 Repository/Store 管线上游，明确是否允许旧快照、失败回退和刷新事件；P01/P13 的推荐位复用同一状态。 | S–M |
| P2-06 | P2 | 数据语义 / 积分 | “今日获得、连续天数、下一等级”看似签到/等级，但当前是由已加载积分明细客户端推算；无签到/兑换/商城 API。访客由排名进入积分记录页为空且没有登录引导。 | [CoinActivity.kt:109–113,211–225](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/CoinActivity.kt#L109-L113)；文档 [PAGE_SPEC.md:38](../droidlab-3/PAGE_SPEC.md#L38) | UI 可能造出“签到领积分”“连续打卡”暗示；实际只是记录标题推理。 | 保留为只读摘要，明确数据是“按积分明细估算/已加载范围”或不展示；禁止签到/兑换文案。访客记录区给登录或解释其为空，不把空当错误。 | S–M |
| P2-07 | P2 | Web 菜单 | “阅读模式”在菜单里呈开关样式，但 `isChecked` 永远 false，点击后只是跳转；视觉语义与行为不符。 | [WebMenuDialog.kt:43–48](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/WebMenuDialog.kt#L43-L48)；[WebActivity.kt:464–484](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L464-L484) | 用户以为可以保持/关闭阅读模式，点一次发现是导航。 | 设计成明确的“用阅读模式打开”动作行；如未来真的可切换，需要状态源和回退界面，不能沿用假开关。 | S |
| P2-08 | P2 | WebView 状态 | 现有 WebView 有渲染进程消失后自动恢复（最多三次）与全屏 HTML5 视频进入横屏的分支，文档 P14 的“错误与系统状态”没有独立说明；普通网页暗色是算法暗色、非阅读 CSS。 | [WebPageHost.kt:365–399,570–629](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L365-L399)；[WebViewConfig.kt:33–57](../../web-core/src/main/java/com/crayon/web/browser/WebViewConfig.kt#L33-L57)；文档 [PAGE_SPEC.md:31](../droidlab-3/PAGE_SPEC.md#L31) | 设计会误以为网页也能完全跟随五套皮肤，或漏掉全屏视频返回/系统旋转冲突。 | P14 写明：WebView 站点内容不受五套色板控制，只应用系统暗色策略；全屏视频由系统方向接管；渲染器重启是独立错误态且不承诺恢复滚动。出稿不模拟网页正文。 | S |
| P2-09 | P2 | 图片预览状态 | 图片加载失败无重试入口；多图 payload 只在进程内，系统回收后仅单图 URL 可回退；工具栏隐藏/多图页码在重建后不保留。 | [ImagePreviewActivity.kt:437–456,148–162](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ImagePreviewActivity.kt#L437-L456)；[ReaderPreviewPayloadStore.kt:30–67](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ReaderPreviewPayloadStore.kt#L30-L67) | 设计稿中的失败态无按钮；真实后台回收后会丢失多图。 | P16 添加每图加载失败可重试/返回、单图/多图不同的恢复承诺；不要只画加载成功。 | S |
| P2-10 | P2 | 生命周期 / 性能 | 首页横幅自动轮播只在 Activity onPause 停；切底栏/进入发现不触发 onPause，而且 CloseSecondFloor 会重新开启自动轮播，离屏横幅可能继续运行。 | [HomeFragment.kt:175–182,216–225](../../app/src/main/java/per/goweii/wanandroid/feature/home/fragment/HomeFragment.kt#L175-L225)；[HomeBannerHeaderAdapter.kt:138–139](../../app/src/main/java/per/goweii/wanandroid/feature/home/adapter/HomeBannerHeaderAdapter.kt#L138-L139)；[MainActivity.kt:95–99](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L95-L99) | 低端机耗电，返回时重置轮播；与“离屏停止装饰循环”的规范不符。 | 自动轮播生命周期绑定可见性（tab选中+Fragment resumed+非拖动）；页面不可见停计时并保留选中页；只在前台恢复一次。 | S |
| P2-11 | P2 | 外部入口安全 | AndroidManifest 的 HTTPS 图过滤器只有 scheme、无 host/path/autoVerify，文档没有定义 DroidLab 对外链的“所有权”；Android 可能把它当候选处理者，用户会被带进应用内网页而不是浏览器。 | [AndroidManifest.xml:55–64](../../app/src/main/AndroidManifest.xml#L55-L64)；文档 [FEATURE_MAP.md:13](../droidlab-3/FEATURE_MAP.md#L13) | 入口选择器出现不可预期的应用；难以测试、隐私和品牌风险。 | 明确是否要接全 HTTPS；若只要 wanandroid.com，声明 host/App Links（无服务端校验时说明不能自动验证）；否则只用显式分享和受控 scheme，不注册泛 HTTPS filter。 | S |
| P2-12 | P2 | 状态可恢复性 | 现有 Web 降级模式的阅读进度只更新进度环、不持久化；Reader 模板有百分比/问答锚点，两者不一致。文档把“进度恢复、网页回退”并列，却未定义降级后的进度。 | [ReaderScrollProgressDelegate.kt:113–126](../../app/src/main/java/per/goweii/wanandroid/feature/reader/delegate/ReaderScrollProgressDelegate.kt#L113-L126)；文档 [FEATURE_MAP.md:48](../droidlab-3/FEATURE_MAP.md#L48) | 阅读模式提取失败后用户回到原网页，重进回到开头，像是“读书还没完”。 | P13 状态表标明：正文模板可恢复，网页降级不回写模板进度，或为 WebView 单独存 scroll ratio；一种承诺只对应一条数据源，避免伪造百分比。 | S–M |

> P3 的创意探索不放入缺陷清单；第 8 节单列候选、价值与成本。

### 3.4 设计系统专项审查

**现有资产不是没有设计系统，而是有“色板 + 若干控件风格”，还不是一套新方案能使用的语言。** 五套皮肤各具日间/夜间完整 Material 色角色，固定色与主题模式也有明确实现路径，这是非常有价值的底座。问题在于，本次重构的重心从“换颜色”转到“重新组织界面”后，以下东西缺失：

1. **M3 基础足够，M3 Expressive 只能点状使用。** 继续用 Material 3 的语义色、状态层、无障碍和控件基本行为作为底座是对的，文档没有讨论 Expressive 也可以接受为“暂不引入”。若要引入，应只用于高情绪、低频的场景（二楼封面、玩口令的印章/动作、空态插画动作、登录身份表情），不用于长文、表单、设置行、密集列表的每个容器。当前 Material 1.14.0 依赖能提供哪些 Expressive View 能力需单独验证；建议把“是否采用 Expressive”写成一个有样例、有否决条件的决策，而不是风格词。
2. **色彩必须从“好看”变成角色契约。** 保留五套固定皮肤、日间/夜间/跟随系统和动态取色；动态色开启时，界面各处必须明确显示“跟随壁纸”，选择固定皮肤要即时退出并说明，关闭动态色后回到上一次手选皮肤。不要把动态色和固定皮肤的叠加视觉效果同时展示；`?attr/colorPrimary` 等语义角色优先，摄影画布、代码高亮、二维码白底等例外要有独立的固定表面 token，不能散落的十六进制值。新增/重画的色对必须重新跑对比度，不能沿用旧表推断新色安全。
3. **字阶要有行动。** 当前 `type.xml` 的字号从 10sp 到 24sp，HeadlineSmall 反而比 Headline 大，BodyLarge 为 14sp，未定义行高/字重梯度。建议先定一套以阅读为第一优先的最小角色（仅作基线示例，不是视觉定稿）：Display 28–32 / Brand，Headline 24–28，TitleLarge 20，TitleMedium 16，BodyLarge 16（正文行高 ≥1.5），BodyMedium 14，Label 12–13；大字模式用 `sp` 和流式高度，不通过截断来保住一屏。字号表必须同时给出行高、字重、颜色角色和最大行数规则，长文正文用独立、可调字号而不是复用卡片标题。当前 10sp 的标签在 200% 字体缩放时若无容器约束很容易挤爆底栏，这也是 P1。
4. **间距和圆角不能继续靠 XML 手感。** 至少要定 4dp 基准的 4/8/12/16/24/32/48 间距阶，48×48dp 触控目标，24dp 左右屏边距（或按窗口宽度变化）、卡片/弹层/按钮/标签的命名的形状角色，避免每页出现 20/22/24/28dp 各一种圆角。现有文件已有 8/12/16dp 三角色和大量硬编码圆角，说明“统一只能靠约定”不够。推荐先写角色表，再由实现映射到 `dimens`/shape appearance；不为每一页造新 token。
5. **图标、层级、内容密度要成对制定。** 统一 24dp 网格、同一套线性/填充状态、RTL 自动镜像和至少 48dp 触控；用 surface 容器层级、分割线和留白区分层级，不给每篇文章、每个设置项都套独立阴影卡片。固定/动态/皮肤切换后，图片顶部标题、正文文字、底部渐变的对比度都要重新检查；设计系统不能只规定正常状态的 `primary`。
6. **品牌应有不依赖颜色的识别物。** 五套皮肤和壁纸取色会覆盖主色，目前最有辨识度的“书脊/书签/纸张/咖啡便笺”等又只活在某几个场景。建议把“页边/书签”的视觉语法抽成少量可重复的非颜色规则（例如阅读进度、章节分隔、收藏状态、二楼把手共用同一套形制），但不要把所有页面都画成书。品牌图案不应妨碍正文/代码阅读，也不应被动态色抹掉。此项是 P3 创意，不应挤占 P1 的基础 token。
7. **状态与组件目录先于页面稿。** 至少要有：文章行（有/无封面、摘要、作者、fresh、置顶、无有效 id）、分段/标签、主要/次要/文字按钮、输入与错误、下拉刷新/加载更多/无更多、空/错/无网局部失败、确认/选择底部面板、Toast/Snackbar、权限提示、顶部提示、图片/代码查看器、分享与口令局部容器。每个组件写“用于什么、不可用于什么、默认动效属于哪层”；页面才可以复用而不是重新发明。

### 3.5 代码结构与复用性专项审查

**结论：没有理由借 UI 重构迁移 Compose、重做整个 MVVM 或新建一个“万能页面框架”。应复用现有强项，只补新设计真正缺的状态与动效边界。**

- **应优先复用的现成资产。** ViewBinding 基类的生命周期清理、`PagedArticleViewModel`/`PageRequestController` 的取消与分页契约、`ArticleAdapter`、`MultiStateView`、`PageRefreshListBinding`、`NestedSwipeLayout`/`SwipeGroup`、`BottomDrawerLayout` 与 `WebViewFooterLayout`、`ZoomableImageView`、`MotionActionButton`、`ParallaxStackLayout`、刷新内核及测试，均是经过现有页面验证的真实复用。新稿应先画这些组件的变体，不要从无到有重做。
- **`ArticleAdapter` 是共享价值与耦合风险并存。** 它统一四五个列表，但同时直接调用全局 `ArticleCardRouter` 和 `LoginGate`，还固定了 top/fresh/chips 的规则。新卡片布局可继续用它，但仍建议把点击/收藏事件作为回调注入，让页面决定“作者能否点、分类是否禁用、是否展示摘要”；不要把新页面特例继续塞进一个 Adapter 的全局 if。
- **阅读器问题在状态边界，不在 XML 数量。** 当前把带主题的完整 HTML 存进 `ReaderViewModel`，是 P1-02 的根因；应把“解析后的正文/讨论数据”与“按当前主题的输出”分开，并在主题、字号或字体变化时只重生本地 HTML 模板，不重新抓网。阅读器的新工具栏/浮球属于页内壳，不宜新建通用页面框架。此处的主题状态也应成为 P25 的单源输入的消费者。
- **主题必须成为可观察状态，不是每个 Activity 临时读偏好。** 目前设置页和“我的”各自改 `SettingStore` 再全栈 recreate，Reader WebView 又不重新渲染。重构外观时先引入单一 Appearance 状态/仓库与变更事件，再谈换肤过渡；旧的 `RecreateAnimActivity` 截图式重建只可作为过渡动画，不可作为正确性的来源，因为完成回调依赖动画，异常/取消时可能跳过最终动作。
- **动效要加一层策略，不要加一个更大的动画框架。** 保留 `UiMotion` 作为默认读 token 的兼容入口，把“是否允许、读什么、用哪个 token、何时停/取消”拆成可测试的小契约；`SegmentMotion`、`MotionFraction`、`OverlayMotion`、`InputMotion` 等继续按场景持有进度。不要迫使二楼、图片跟手、浮球长按滑选都共用一条 `MotionController`，也不要把业务队列/状态机放入动画对象。
- **阅读库的共用壳应以状态所有者划分，而不是一个巨型 Activity。** 可以共用一个 Activity + 外显顶部分段/三个子视图，但收藏/稍后读/历史各有独立的数据、滚动位置与空错态，三者不可共享一个列表状态。收藏内的文章/链接若需要切换，按现有 `CollectionActivity` 的分段处理，不要叠加第二个可横滑的 pager；因为行本身有侧滑动作。若采用这种结构，需在进程重建时保存“分区身份”，不是保存数字下标。
- **“我的”和设置合并入口时，保留功能不保留重复选择器。** 皮肤选择、语言、AI 密钥、规则管理、缓存和退出各有独立状态。把“外观与动效”做成真正的一个页面后，删除 MineFragment 的重复皮肤弹窗；P24 只留指向 P25 的行。不要把所有这些放进一个超大 ViewModel。
- **当前需要先消除的实现风险。** `ViewPager2Ext` 通过反射私有字段修改触控阈值且静默失败；`MainFragment` 的页面 id 混合资源 id 与数字；Reader/Web 的 ViewModel 直接发资源 id 当 UI event；`ReadLaterBannerDelegate` 的完成由动画回调触发。这些不需要全仓重构，但新交互会踩到，建议在第一批开发前写出小修复与回归测试。
- **不要顺手做的“架构优化”。** 没有证据表明需要迁 Compose、引入 Navigation 3、重写 DI、把全部 Adapter 改成统一多类型 Adapter，或做全局状态机。这些会让本次风险从 UI 扩大到平台迁移。对现有重复 UiState 只在被重画的页面合并，未画到的页面保留。

### 3.6 Stitch 使用方案专项审查

**结论：使用 Stitch 是合理的方向实验工具，但不是“一致性引擎”；应该“先用少量页面定方向和 token，再用原生样例定约束，最后才由 Stitch 补全变体”。MCP 可以用，但不是必须，也不能把当前 V1 工具名写成唯一路径。**

- **工具契约已变化（确认）。** 2026-12-30 查到的官方 `google-labs-code/stitch-skills` 明确区分 MCP V2 和 V1：V2 使用 `project_list` / `project_create` / `canvas_list` / `file_get` / `file_save` / `canvas_add` / `conversation_send_message`，生成、编辑、变体与设计系统更新都通过 conversation + `contextPaths`；V1 才有 `generate_screen_from_text`、`edit_screens`、`generate_variants`、`upload_design_md`、`create_design_system_from_design_md`、`apply_design_system`。应先探测服务端实际工具，写入版本适配步骤；超时不盲目重试，按官方建议查看会话/画布并核验修改是否真的保存。当前 [STITCH_PLAN.md:64](../droidlab-3/STITCH_PLAN.md#L64) 的写法至少是不完整的。来源：[generate-design](https://github.com/google-labs-code/stitch-skills/blob/main/plugins/stitch-design/skills/generate-design/SKILL.md)、[manage-design-system](https://github.com/google-labs-code/stitch-skills/blob/main/plugins/stitch-design/skills/manage-design-system/SKILL.md)、[Stitch 文档入口](https://stitch.google.com/docs)。
- **是否使用 MCP：建议在选定方向后、有正式项目与基准稿的阶段使用。** 它适合批量读取画布节点、保存 DESIGN.md、把同一上下文应用到少量页面、下载 HTML/截图做本地登记；不适合让第一次视觉探索被困在工具可用性或生成超时里。没有 MCP 时手工用 Stitch 网页也能完成方向探索。无论用哪种入口，截图/HTML 都只是输入，Android 真值在原型和实现。
- **DESIGN.md 的时机：不能等到“定完首页后”才第一次想清楚 token。** 官方 manage-design-system 对没有现成屏幕的新项目的建议是先有明确的 DESIGN.md，再创建/应用到屏幕；探索期可以有一个轻量 guardrail（字体类别、触控、组件、避免玻璃/大阴影/网络图片），但不能没有。建议分两阶段：**Page 0 的 Design Guardrail**（半页到一页，约束原则+最小 token）在首页方向前固定；**Design System v1** 在方向确定后补全，再用 `file_save`/`canvas_add` 进入项目，后续全部页面都 `contextPaths: ["DESIGN.md"]`。选定后才补全的只是设计系统的完整度，不是一致性基础。
- **组织与分批。** 用一个主项目（或一个明确命名的探索画布 + 一个正式画布）保存可追溯版本；不要每个页面复制一个项目。当前 7 批 56 个视图可作为覆盖清单，不应按清单平均生成：先做基础组件、P01/P13/P17/P22/P25/P26 这六个高风险版面，再补 P02–P16、P23–P32、X/K。每批先出 2 张（正常+高风险状态），通过原生约束审查后再扩。否则每批都可能有 2–4 次生成，隐藏成本是数十张稿的评审和重做。
- **如何避免同质化与不一致。** 一致的是 token、语义、控件状态、文案语气和返回规则；不等同于每页同一列卡片。为口令、二楼、阅读浮层、分享海报各保留专属画法，并在 Stitch 任务里要求“参考 DESIGN.md 的局部组件，不强制套卡片列表”。每批输出“沿用组件/新建组件/只属于场景的动作”三栏，发现新建组件超过阈值就停下来合并。
- **Android 原生约束必须写进任务书。** 当前只规定 390×844 和“Material 3”，不足以约束 Stitch。至少补充：Android View 的原生底部导航/系统栏/滚动容器，不做 iOS 悬浮 Tab 或网页导航；触控目标 ≥48dp；不用 CSS 玻璃拟态、实时大面积模糊、复杂遮罩作为主结构；文字可换行，不用截断保布局；按钮/开关/菜单要有不可用、按下、选中、焦点和加载状态；网络图片允许失败；动画用分帧意图描述而不要求 Stitch 证明可交互。特别不要把 5 套皮肤×日夜做成 10 套全页稿：一套主日夜全页 + 色彩/组件 token 表 + 关键场景覆盖即可，再由 Android 样例对全部皮肤验证。
- **写清楚证据。** 每张稿记录“视图编号、状态、功能号、是否沿用、原生组件对应、返回/失败、Android 实测”。Stitch 没有点过、没有量过触控、没有跑过帧；未验证状态不能被写成“已验收”。当前文档的交付记录方向是对的，应把它变成必须填写的 gate。

## 4. 功能遗漏清单

“遗漏”指现有接入功能在新版没有明确去向、只有部分概括，或文档把它当成可用能力但源码不支持。“否”用于说明已核查但无需补回的项目。

| 原有功能 | 源码位置 | 当前设计去向 | 是否遗漏 | 建议处理方式 |
| --- | --- | --- | --- | --- |
| 阅读器底部“开发者推荐”图文卡：标题、图片、站内路由，独立于广告加载 | [ReaderActivity.kt:626–641](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L626-L641)；[RecommendLoader.kt:29–69](../../app/src/main/java/per/goweii/wanandroid/core/config/RecommendLoader.kt#L29-L69) | R12/P13 只概括成“底部广告”，且只描述账号激活与 AdMob 加载成功 | **是（P0-05）** | 在迁移表新增独立条目；P13 设计“文末推荐”变体，区分广告；明确空配置、加载失败、无图/无标题/无路由不占位，不因已激活账号被隐藏。 |
| 桌面图标随五套皮肤切换；安装更新时临时切回默认图标再恢复，避免 launcher 自定义组件悬空 | [LauncherIconManager.kt:25–58](../../app/src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt#L25-L58)；[MainActivity.kt:190–197](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L190-L197)；[InstallApkActivity.kt](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/InstallApkActivity.kt) | G02 仅说“旧皮肤启动组件启用状态”，P25 只设计应用内颜色 | **部分** | 把 launcher icon 当系统桌面表面，不在页面中重画；写明图标跟随固定皮肤（不随动态取色）、换肤后延迟生效/重启差异。验收切肤、退出、安装更新后的图标不消失。 |
| 文章卡完整字段和条件：`isFresh`、置顶、封面/摘要存在与否、作者时间、两枚 chip 的优先级、无有效用户/分类 ID 时不可点击 | [ArticleAdapter.kt:102–148,154–201](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/ArticleAdapter.kt#L102-L148) | H14 只列正文、作者、分类、标签、收藏；P01 只列“置顶及文章” | **部分** | 补字段/缺省矩阵，并把它加入 P01/P05/P12/P07/P10/P23 等共用卡片的验收；不要将无 ID 的作者/分类画成可点。 |
| 搜索热词的局部加载失败、空热词（标题仍显示但列表空白，无提示无重试） | [SearchViewModel.kt:50–62](../../app/src/main/java/per/goweii/wanandroid/feature/home/viewmodel/SearchViewModel.kt#L50-L62)；[SearchHistoryFragment.kt:27–79](../../app/src/main/java/per/goweii/wanandroid/feature/home/fragment/SearchHistoryFragment.kt#L27-L79) | P05 仅列空词、无结果、翻页失败 | **是（P1-18）** | 热词/历史分别列 loading、空、失败局部重试；热词失败不阻挡历史输入。 |
| 积分页“今日获得、连续天数、下一等级差值”来自已加载积分明细的客户端推导，并非服务端签到/打卡 | [CoinActivity.kt:109–113,211–225](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/CoinActivity.kt#L109-L113)；[CoinStatsCalculator.kt:65–97](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/CoinStatsCalculator.kt#L65-L97) | P21 说“积分与等级进度”，没有说明其数据来源和统计范围 | **部分（语义风险）** | 可以保留只读摘要，但要标注“按已加载记录估算”或不展示“连续打卡”；不能设计签到、兑换、商城入口。空数据和访客不伪造 0 值。 |
| WebView 全屏 HTML5 视频进入/退出横屏；渲染进程异常后最多三次自动重建、不恢复滚动位置；全屏视频与系统栏/返回耦合 | [WebPageHost.kt:365–399,570–629](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L365-L399)；[WebActivity.kt:325–336](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L325-L336) | P14 只有“加载中、错误、外部打开”，没有渲染进程恢复或全屏视频状态 | **是（P2-08）** | P14 增“系统接管的全屏视频”和“页面渲染器已重启”状态，说明不恢复位置、哪些控件可用；不把 WebView 内站点 UI 当成应用皮肤。 |
| TTS 在 Android 13+ 的通知权限从未被请求；通知点击目标是 Web 而非原 Reader；朗读队列是进程内内存状态 | [TtsNotification.kt:76–85,118–130](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L76-L130)；[TtsManager.kt:8–22](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt#L8-L22) | X08/R08 有“通知权限、点击回来源、队列”的文案，但没有通知权限请求流程和返回 Reader 的实现约束 | **否（文档提到，缺实现与交互设计）** | 按 P1-01 补。设计稿只能画通知内容与替代状态，不能伪造系统授权；点通知的返回目标必须通过来源身份，不走 URL 默认方式。 |
| 初次剪贴板口令提示可被“新文本替换”，只有显式确认/关闭才写已处理哈希；系统取消/外点/返回不写 | [CopiedTextProcessor.kt:65–107](../../app/src/main/java/per/goweii/wanandroid/domain/passcode/CopiedTextProcessor.kt#L65-L107)；[MainActivity.kt:200–217,404–454](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L200-L217) | G05/X02/K01–K07 写“替换、去重、取消只完成一次”，没有说明哪种取消才写已处理 | **部分** | 把“用户显式关闭/确认后去重”和“系统取消/进程杀后无动作”写到 K02–K07 状态表；用更持久的内容版本/哈希比较，不用动画事件完成任务。 |
| 多文章快览 WebDialog（顶部多条、收藏、稍后读、全屏阅读）只在旧源码/测试存在，主源码唯一调用是积分规则单链接模式 | [WebDialogPagerAdapter.kt](../../app/src/main/java/per/goweii/wanandroid/feature/main/adapter/WebDialogPagerAdapter.kt)；[CoinActivity.kt:93–95](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/CoinActivity.kt#L93-L95) | X12 正确地只保留单链接模式；R12 等未把它列为功能 | **否（当前未启用，不应恢复）** | 保留单链接积分规则；把多文章模式标为遗留/仅测试，避免设计出无来源的“长按文章快览”。开发时删除死入口需另开清理任务。 |

**未发现的其他高风险漏项说明：** 微信/支付宝/QQ 外部应用缺失提示、图片识码、TTS 引擎失败、Web 权限等已在功能表或其“验收重点”中被提到，不能算整页遗漏；但它们仍有“提示是否可真实验收”的实现缺口，见 P1/P2 问题。`ShareArticleActivity` 的系统 `ACTION_SEND` 入口、`InstallApkActivity` 的未知来源授权、无障碍系统权限、扫码从相册识别均属于现有入口，设计中不能消失。

## 5. 页面调整建议

下表按**第 6 节推荐的信息架构**给出结论；它与现有稿“保留五项底栏”的取舍不同，详细对比见第 6 节。所有页面都默认继承五套皮肤、日夜、动态取色、六语言、大字号、RTL 与返回规则，不再逐行重复。

| 当前页面 | 建议操作 | 调整后页面 | 调整理由 | 功能保留方式 |
| --- | --- | --- | --- | --- |
| P01 首页 | 保留并重设计 | 首页仍为一级根页，但只承担“读文章、找内容、搜索、扫码” | 当前还承担品牌、全站学习、社区、设置入口，超出首页任务 | 文章流、轮播、置顶、刷新、扫描、搜索、作者/分类/标签/收藏全部保留；新增可见“探索”“教程”；品牌标题不与内容争焦点。 |
| P02 探索侧页 | 保留为首页二级侧页，不升底栏 | `探索热榜`侧页，首页有可点入口 | 热点是内容发现而非第五个常驻任务；保留侧滑上下文但不得成为唯一入口 | 平台切换、平台管理、全量平台选择、当前平台回顶、发现热榜路由全部保留；关闭回原首页。 |
| P03 教程书架 | 保留并升级为学习一级页的默认内容 | `学习 → 教程`；首页“教程”和深拉进入同一内容 | 旧入口隐藏是本方案最大教育成本；仅加一个按钮不足以形成长期结构 | 三种筛选、进度、空/错/无书、关闭/上拉/返回、二楼手势与背景联动保留；“学习”壳不新增数据结构。 |
| P04 教程详情 | 保留 | 教程详情，位于学习页内 | 现有标题折叠、封面、继续阅读、筛选与加载更多都有价值，不需拆成多页 | 版权强制网页、继续阅读、章节筛选、分页、进度保存、从阅读返回都保留；筛选无结果与分页失败分开。 |
| P05 搜索 | 保留为单页状态 | 全局搜索入口，输入、历史/热词、结果三段态 | 单页切换比多次跳转更快；但需补局部失败和无网 | 搜索词、历史长按删除、清空确认、热词、结果分页、换词保留滚动，以及返回先退出编辑态/搜索态全部保留。 |
| P06 扫码 | 保留 | 全屏扫码，进入后有相机权限/相册 | 相机任务天然是瞬态模态，不需要常驻入口 | 手电筒、相册、相机拒绝/永久拒绝/去设置、手电灯光状态随离开停止、有效码路由保留；不用自建系统授权视觉。 |
| P07 广场 | 合并入“社区” | `社区 → 广场`（默认） | 广场与问答同属用户表达/讨论，分开做两个底栏加重导航 | 文章流、分享文章、作者/分类/收藏/刷新/加载更多/回顶全保留；若问答关闭，社区只剩广场一个段，不出现空段。 |
| P08 问答 | 合并入“社区”的可选分段 | `社区 → 问答`（只在 `isShowQA` 为真时出现） | 将可选的相邻内容类型留在社区内部，避免底栏随设置从 4 到 5 项跳动 | 发起提问、问题卡、查看回答、收藏、标签/作者、分页、回顶全部保留；问答关闭时旧 P08 深链需要落到广场并说明/直接切换到社区。 |
| P09 分享文章 | 保留 | 社区内的投稿页；系统分享仍直接进入 | 表单有校验/标题预填/预览，不能用底部弹层简单替代 | 标题/链接、自动取标题、刷新、预览、错误、提交中、成功回源、未登录处理保留；系统 `EXTRA_TEXT` 仅是预填。 |
| P10 用户主页 | 保留 | 作者/榜单/口令的目标页 | 当前信息量适中；`singleTask` 新 Intent 切换用户必须重置旧数据 | 头像、ID/等级、积分/排名、作者卡片、文章列表、主页口令复制、空/错与重新加载保留；无真实资料不虚构。 |
| P11 导航 | 合并并重命名 | `学习`：教程 / 知识体系 / 网站导航的统一入口 | 用户来这里是“学或找工具”，无需再把教程藏在首页空间手势；减少底栏占用 | 网站分组、知识体系树、标签、搜索、两分区位置保留；从旧“导航”路径进入时定位相应分区。 |
| P12 分类文章 | 保留 | 学习 → 知识体系 → 分类文章 | 分类页有独立筛选和列表状态，不必继续藏在一层一层的标签里 | 子分类标签、横滑或显式切换、下拉刷新、加载更多、分类禁用重复跳转、返回保留选择全部保留；横滑是否保留由手势规则决定。 |
| P13 正文阅读 | 拆分规格，共用阅读壳 | 三种明确变体：文章阅读 / 教程章节 / 问答正文 | 三者工具和进度、目录、广告、讨论、返回不同；“一个通用阅读页”会漏状态 | 共享 WebView 正文、字体/主题、代码/图片、收藏/稍后读/听/原文、探索热榜跳页；问答目录/锚点、教程章节完成只在对应变体出现。 |
| P14 网页浏览 | 保留并区分“浏览”语义 | 浏览器页，地址/历史/菜单独立于阅读器 | 站点交互、下载、登录、外部协议不应被正文模板吞噬 | 地址栏、前进后退、刷新、双击收藏、长按图片、网页菜单、首次引导、下载外开、错误、全屏视频、外链 scheme 均保留；站点正文不纳入设计系统。 |
| P15 代码预览 | 保留，作为阅读器上层的专用页 | 全屏代码查看覆盖层 | 等宽长行、换行、字号、复制与正文阅读是不同任务 | 行号、语法高亮、全部/行内复制、字号、换行、长行、复制反馈、返回原阅读位置全部保留；可后续加入行聚焦，但不能替换系统选中/复制。 |
| P16 图片预览 | 保留，作为专用全屏覆盖层 | 单图/多图画布 + 缩略图 + 动作 | 缩放、平移、翻页与下拉关闭是手势复合任务，不适配底部Sheet | 缩放/双击/下拉/回弹、工具栏显隐、翻页/缩略图、保存/分享/识码/链接回退、Web 长按图片入口均保留；失败与进程恢复见 P2-09。 |
| P17 我的 | 重构 | 四个根页之一，只保留“身份与我的阅读资产” | 当前把设置、关于、开源、作者、换肤全放这里，挤掉身份和资产查找 | 头像/资料、消息角标、积分排名、收藏/稍后读/历史、我的分享保留；外观保留一个皮肤状态快捷入口；关于、开源、作者、应用分享移至设置/关于。 |
| P18 登录与注册 | 保留 | 独立认证页，包含快捷登录与系统生物识别 | 身份选择不应埋在“我的”列表中；但系统提示不可自绘 | 登录/注册切换、密码/验证码、游客跳过、错误解释、Keyboard 避让、吉祥物表情、登录成功恢复来源任务全部保留；生物识别仅由系统 UI 负责。 |
| P19 个人资料 | 保留但降级为只读展示 | “我的 → 资料”只读页，不再摆放假保存按钮 | 当前所有修改操作实际只弹“不支持”，头像提示还写“点击更换”与行为相反 | 用户 ID 复制、头像、昵称、邮箱、GitHub 等只读信息保留；移除/禁用未实现的编辑、保存、改密入口并解释获取方式；不能假装可改。 |
| P20 消息 | 保留 | 社区/我的消息中心，未读/已读两段 | 消息是独立待办，不能并进“我的”概览长列表 | 未读数、未读/已读、打开目标、已读侧滑删除、分页、刷新、回顶全部保留；注意服务端取未读会标已读，界面须用真实结果而不是前端猜测。 |
| P21 积分与排名 | 保留 | 积分概览、排行、积分记录同页内两个段 | 规则说明、排名/记录和用户主页跳转有连贯任务，不必拆散 | 等级/进度、排名、前三名、本人排名卡、记录、规则弹层、用户主页跳转保留；访客记录区空态不伪装登录后数据。 |
| P22 阅读库 | 保留共用壳，重新定手势 | 收藏/稍后读/历史各自直达的同一库；收藏内分文章/链接 | 用户三处入口点一次到达，合并壳减少重复页面；但这是多个数据源，不是一张列表 | 打开/复制/外开/删除/清空确认、收藏新增/编辑、链接、收藏登录门槛、游客稍后读/历史、侧滑同组互斥和滚动恢复全部保留。 |
| P23 我的分享 | 保留 | 我的分享：全部/审核中/已审核；分享文章入口 | 投稿记录和审核筛选是独立任务 | 创建分享、收藏、删除、分页、文章打开、筛选、回顶、审核/未通过提示（若数据有）保留；统计卡不能虚报。 |
| P24 设置 | 重组为四个组 | 阅读偏好 / 外观与动效 / 功能与连接 / 关于与数据；设置只做索引 | 当前设置仍是九到十行的杂项长列表；分组后能解释每项影响范围 | QA/置顶/横幅/稍后读提醒、语言、AI/朗读、规则、缓存、隐私、登录退出、关于入口全部保留；不在本页重复整个皮肤/动效选择器。 |
| P25 外观与动效 | 保留并提升为独立设置子页 | 外观：日夜/跟随、五皮肤、动态取色，入口到动效中心 | 三种设置相互独立，需要同时看到语义色样；旧 Mine 弹窗应删除 | 模式、五皮肤、动态取色、旧偏好键、重建后保留位置、换肤快捷入口定位皮肤区全部保留；动态色可用性不满足时隐藏入口。 |
| P26 动效中心 | 新增，但首期缩小 | 独立“动效实验室”：预览五风格+关闭，一次只显示 2–3 组真实组件样例 | 目前范围把整套应用复制成一个演示沙盘；首期应证明风格可切换且不写真实数据 | 预览、取消/应用、持久化、系统关闭说明保留；把二楼、图片长按、口令作为后续可验证样例，先不承诺全部交互都能预览。 |
| P27 语言 | 保留 | 设置 → 语言，单选列表 | 已有六语言与 localeConfig；不要用国旗代替语言，阿语是核心验证 | 跟随系统、手动选择、重启后恢复、当前选择、长文本与 RTL 保留；设计不把“切换语言”当成重启按钮。 |
| P28 链接拦截与规则 | 保留并新增可见管理入口 | 设置 → 链接规则 → 模式与黑白名单 | 当前管理只靠长按，发现性差；模式名“网页拦截”可能误以为广告拦截 | 三模式、白/黑名单的开关/添加/删除、内置默认项、长按/点击到同一管理页、从 Web 菜单进入、保存时机全部保留；设计写清只拦主框架导航。 |
| P29 AI 与朗读设置 | 保留 | 设置 → AI 与朗读：开关、服务商、模型、密钥 | AI 只用于 TTS 摘要，不应暗示通用聊天；密钥保护和不可用状态必须先成立 | 开关、服务商/模型切换、Key 输入取消/确认、本地 TTS 与 AI 处理区别保留；不显示真实 Key、空 Key 错误可说明，确定没有通用聊天/摘要页。 |
| P30 关于应用 | 保留 | 设置 → 关于应用 | 版本检查、内测、隐私、仓库、开源和分享是低频设置内容 | 检查更新、忽略/内测、分享 App、GitHub/官网、隐私、作者、开源全部保留；先修隐私页，并显示检查失败/已最新。 |
| P31 关于作者 | 保留 | 设置 → 关于作者，可从关于应用、我的或口令跳转 | 当前包含作者信息、QQ、群、邮件、赞赏 QR 等真实联系入口，不能只当成装饰 | 口令复制、GitHub/简书/QQ/群/邮件、两个赞赏二维码保存与跳转、缺失字段/外部应用失败提示全部保留；作者入口不编造社交账号。 |
| P32 开源致谢 | 保留 | 设置/关于内列表 | 低维护但法律与致谢需要，独立页可保留 | 项目名、版本、许可、点击打开网页/无链接状态全部保留；用依赖元数据，不手写未知版本。 |
| P33 异常恢复 | 保留 | 独立进程的崩溃页 | 崩溃进程若被主进程 UI 依赖会很危险，必须保持独立 | 异常名、设备/时间、可滚动/可选日志、复制、返回/退出/重启全部保留；不承诺上传、历史或找回。 |

### 共用界面与局部状态

| 当前界面 | 建议操作 | 调整后的形式 | 调整理由与保留要求 |
| --- | --- | --- | --- |
| X01 隐私与启动提示 | 保留并拆分 | 首启隐私全文/隐私提示分别处理；开启广告保留为独立引导 | 当前本地隐私路由已坏（P0-02）；隐私、更新、剪贴板、广告、稍后读的串行任务必须一次只完成一次。 |
| X02 普通链接与玩口令分流 | 保留 | 非聚焦小提示（链接）与按类型的确认容器（口令）分开 | 保留去重、替换、取消不执行；只把 X02 当“分流”，不要用它作成功结果页。 |
| X03 更新下载安装 | 保留 | 版本说明/进度/失败三个状态，按强制/可选分支 | 真实下载进度独立动画，备用地址与存储/安装权限保留；不自行模拟 Android 安装器/“未知来源”页面。 |
| X04 探索平台管理 | 保留 | 底部面板或全屏选择器，2 列平台网格，确认/取消 | 临时选择与已保存集合分离、全选/清空、零选 disabled、取消不写；保留“再选当前平台回顶”。 |
| X05 网页引导与菜单 | 保留并拆开 | 首次引导卡 + 分段动作面板；阅读模式改为动作行 | 菜单中的分享、分享文章、收藏、稍后读、复制口令、刷新、回顶、浏览器、朗读、设置、拦截与长按规则全部保留；`isChecked=false` 的假开关不要再画。 |
| X06 阅读浮球 | 保留 | 轻点展开/长按滑选，关闭返回优先收菜单 | 收藏、稍后读、听、原文、分享、双击收藏、登录、触感全部保留；文字等价入口、取消与失败回滚不可丢。 |
| X07 回答目录与讨论 | 保留 | 目录为阅读器内局部 sheet；讨论锚点内属 Web 模板 | 维持“原回答→目录→正文→来源”的返回顺序、目标消失回退百分比、用户滚动后停止自动定位；它是页面内容的一部分，不单独做成全新页。 |
| X08 TTS 通知 | 保留但先补授权/生命周期 | 小/大通知：播放/暂停，上一项/下一项，点回来源 | 系统通知外观只能有限控制；保留权限拒绝/引擎错误、队列真状态、自动到头结束；不伪造段落进度或逐句定位。 |
| X09 文章海报 | 保留 | 全屏预览/封面选择/保存与系统分享 | 封面只重绘变化区、导出静态完整图、失败回退、存储权限与取消全部保留；二维码静区不压缩。 |
| X10 应用分享卡 | 保留 | “关于应用”的 App 二维码卡 + 我的文本分享 | 无网络/版本获取失败要显示错误或禁用入口，不把二维码卡当成“分享应用”唯一动作；保留系统 chooser。 |
| X11 收藏链接新增/编辑 | 保留 | 新建/编辑各用输入面板，字段级错误 | 新增后切链接区、编辑只改对应行、空/无效 URL 与取消不改原值；避免把删除链接当清历史。 |
| X12 积分规则 | 保留 | 单 URL 的网页阅读面板 | 只有已确认的积分规则单链接模式；多文章 WebDialog 无生产调用，不纳入设计范围。 |
| X13 规则表单 | 保留 | 底部输入面板或小型页，显示所属名单 | 去重、无效域名、取消保留、编辑不改名单；名单组件的开关和 delete 可访问。 |
| X14 通用选择与反馈 | 裁剪并用 | 确认/单选/加载/权限/短提示分成可复用基础组件 | 只有“同语义同布局”才共用；口令、二楼、图库等场景自己定制，不接受统一弹窗模板。 |
| X15 稍后读提醒 | 保留 | 顶部短时提示，独立计时，不占阻塞层 | 4 秒停留是业务计时而非退出动画；点击/超时/替换只执行一次；关闭设置后启动不展示。 |
| X16 刷新与内容状态 | 保留并扩状态词汇 | 刷新头、加载更多、空/错/无网/局部失败共享组件但允许局部变体 | 保留诗词刷新头、到底无更多、侧滑互斥与二楼共享判定；默认 error 文案不能代替真实错误原因。 |

### 玩口令七种呈现

| 当前界面 | 建议操作 | 调整后的形式 | 调整理由与保留要求 |
| --- | --- | --- | --- |
| K01 WebLink | 保留 | 紧凑链接卡，显示域名/目标，主操作“打开”，次操作关闭 | 普通链接与口令链接分流；有效目标才允许跳转，不抓取标题/封面；无效目标给原因。 |
| K02 UserProfile | 保留概念，先修路径 | 神秘用户卡，显示合法 ID，主操作查看主页 | 修复 P0-01 前不把它当可用；无真实用户资料不编。卡面不能替代 ID/确认说明。 |
| K03 QqContact | 保留 | 联系卡显示号码、离开应用、打开 QQ；只有用户确认才尝试 | 当前未装 QQ 会静默，设计要补失败提示；不得显示“已加好友”。 |
| K04 AboutAuthor | 保留 | 带署名的咖啡便笺，主操作查看作者，动画一次蒸汽 | 既有作者路由/口令复制保留；缺省字段退回本地说明。品牌动作可关闭，不阻塞。 |
| K05 RedeemActivationCode | 保留 | 遮蔽内容的兑换券，确认/处理中/成功章/失败原因原位 | 需改造“先关闭再执行”，成功只由发放结果驱动；重复点击一次，券面正文不被默认暴露。 |
| K06 GenerateActivationCode | 保留 | 工具确认面板，显示目标账号、开发者权限、复制结果 | 过期/无权限/目标无效分别说明；生成与复制是两个结果，不能只 toast“成功”。 |
| K07 Unknown | 保留但缩小 | 小兼容提示；关闭或去设置 | 未匹配/多候选保持静默，不弹这个页；文案与“去设置”的实际结果一致。 |

## 6. 推荐信息架构

### 6.1 与现有稿的客观比较

现有稿的主结构是：固定底栏 **首页 / 广场 / [可选问答] / 导航 / 我的**，探索是首页旁的侧页，教程是首页二楼，搜索/扫码在首页顶栏。它最聪明的地方是保留旧路径和状态，迁移风险低；问题是没有真正降低一级导航的认知成本：没有问答时 4 项、有问答时 5 项，临时增加或撤掉一个一级栏目；广场和问答本是相邻内容；教程、体系文章、网址导航又被拆在首页空间手势、一个“导航”根页和文章卡分类里。

我推荐把底栏固定为四项：**首页 / 社区 / 学习 / 我的**。探索不进入底栏；问答作为社区的可选分段；教程、知识体系、网站导航在同一“学习”根页。它更接近用户目标：读什么、看大家、系统学习或找工具、回自己的东西。它不是没有代价：问答多一次点击，学习根页有较多内容，旧路由要按新根页映射。因此应先用第 6.3 的路径测试确认，再冻结。

| 比较点 | 现有稿（首页/广场/[问答]/导航/我的） | 推荐稿（首页/社区/学习/我的） | 结论 |
| --- | --- | --- | --- |
| 底栏稳定性 | 问答开关改变项目数和位置；旧下标迁移已出现 P1-03 | 永远 4 项，问答只在社区内显示 | 推荐稿更稳，适合 360dp/大字号 |
| 找问答 | 开启时一步直达 | 社区一步 + 问答分段一步 | 现有稿对高频问答用户更优，但问答默认关闭；是否接受多一屏内点击需测试 |
| 找教程/知识/工具 | 教程入口必须在首页；教程依赖首页二楼，知识和网站占独立根“导航” | 教程/知识/网站集中在一个学习根；首页仍保留“教程”显式入口和深拉 | 推荐稿更容易理解内容所属，减少首页负担 |
| 首页聚焦 | 首页还要承认教程发现、探索、横幅、置顶等所有入口 | 首页只对阅读和发现负责；学习入口仍是显式链接 | 推荐稿的阅读效率更可控 |
| 迁移成本 | 保留大部分类与页面，新增两个显式按钮即可 | 需要把旧导航选成学习子分区、改变后台设置影响底栏的机制 | 推荐稿成本高一级，但重构本来就是重做 UI，不应只按类复用最小化成本 |
| 实现风险 | 保留两次 root 结构切换和页面 id 混用风险 | 需要共同状态源和旧路径映射，但没有“底栏数量变化” | 推荐稿用稳定结构换一次性迁移工作 |

**可选回退：** 如果用户测试证明社区内问答的额外点击明显破坏核心任务，保留“问答开关时出现独立底栏项”的现有稿也可以接受；前提是先修稳定 page id 迁移，并把二维码/外部链接的问答直达映射清楚。不要因为它已经存在，就跳过比较。

### 6.2 完整页面树

下面的 P 编号沿用 PAGE_SPEC 以便对照，**P11 在本推荐中改为“学习”根页**；P03 是该根页的教程内容，也是从首页通过按钮/深拉抵达的同一目的地。一个编号可由多个 Fragment/自定义 View 实现，不规定 Activity 数。

```text
MainActivity（壳；负责外部路由进入后的目标、全局启动任务与一次性主题恢复）
├─ 首页 P01
│  ├─ 搜索 P05 → 历史/热词 → 结果 P05-result → P13/P14、P10、P12
│  ├─ 扫码 P06 → 有效码 → P13/P14；相册/相机权限提示 X14
│  ├─ 探索侧页 P02 → X04 平台管理
│  ├─ 教程入口（点击或从顶部深拉）→ P11 学习/教程 P03
│  ├─ 可选横幅 P01-banner（官方 + 开发者推荐）+ 置顶 → P13/P14
│  └─ 文章行 → P13；作者→P10；分类/tag→P12；收藏用整行动作
├─ 社区（始终一个根）
│  ├─ 默认广场 P07 → 分享文章 P09；文章/作者/分类/收藏
│  └─ 可选问答 P08（isShowQA=true 才有分段）→ 问题正文 P13-QA / P09
├─ 学习 P11
│  ├─ 教程 P03（默认分段）→ 教程详情 P04 → 章节 P13-Book
│  ├─ 知识体系 → 分类文章 P12 → P13；标签回 P12
│  ├─ 网站导航 → 外链以 P14 打开
│  └─ 本根内搜索 → P05
└─ 我的 P17
   ├─ 登录/注册 P18、游客回退；资料 P19 仅只读
   ├─ 消息 P20（未读/已读；目标 P13/P14）
   ├─ 积分与排名 P21 → P10 / X12 规则
   ├─ 阅读库 P22（收藏/稍后读/历史直达并各自保状态；收藏内分文章/链接）
   ├─ 我的分享 P23 → P09
   ├─ 外观 P25（皮肤快捷入口直达并定位）→ 动效中心 P26
   └─ 设置 P24
      ├─ 外观与动效 P25 / 语言 P27
      ├─ 链接规则 P28 / AI 与朗读 P29
      ├─ 帮助与关于 P30 → P31 / P32
      ├─ 隐私/更新/安装 X01/X03
      └─ 清缓存、退出登录 X14

跨页面对象（无独立根）
├─ P13 正文阅读（文章 / 教程章节 / 问答，三种变体）
│  ├─ X06 阅读浮球 → P15 代码、P16 图片、X08 TTS、X09 海报
│  └─ X07 回答目录/讨论（仅问答文章）
├─ P14 网页浏览 → X05 首次引导与菜单、P13 阅读模式（单向打开）、P16 长按图片
├─ X10 应用分享、X11 收藏链接表单、X13 规则表单
├─ P01–P32 可触发的系统表面：权限、生物识别、文件选择、安装器、分享 chooser、系统通知
└─ P33 崩溃恢复（独立 :error_activity 进程）
```

**层级与返回规则**

1. 一级根只保留四个；根之间切换保留各自滚动位置与已选分段。一级根按系统返回退出，不偷偷回到上一个根造“假返回”。二级页返回来源 tab 的同一位置；来源已回收时回所属根的默认位置，来源无法确定时明确落到对应根的入口而不是错误历史。
2. 问答开关变化不改变根数量：社区内的分段移除，正在问答时回到广场；旧问题链接仍打开文章/问答内容，不强行回落首页。搜索是任务态，返回先收起结果/键盘并回到来源；不是在搜索页里堆一层结果 Activity。
3. 阅读器/网页各自保持同一来源页的返回链：浮球菜单 → 回答目录/预览 → WebView 历史 → 阅读器 → 来源。原文/阅读模式重复点击只在同一逻辑 URL 已处在栈中时返回原页面，避免反复压栈。
4. 大屏（≥600dp）用左侧导航栏/学习两栏，不新增第五根；阅读器宽屏以正文最大行宽居中，列表可不胀满全宽。具体断点在第 3.4 节 token 中锁定。

### 6.3 关键用户流程（验收用）

| 目标 | 推荐路径 | 必须保持的结果 |
| --- | --- | --- |
| 只想读今天的内容 | 首页 → 滚动 → 文章 P13 → 返回 | 不先经过学习/社区；回原滚动位置；已有未读/稍后读/收藏状态同步 |
| 找教程，但不知道旧手势 | 首页 → “教程”按钮 → 学习/教程 P03 → P04 → 章节 P13-Book | 点击与深拉到达同一 P03 状态；不重载两次；返回不是回首页而是先章节→详情→书架 |
| 看热榜 | 首页“探索”按钮 → P02 → 平台切换/刷新 → 返回 | 不把探索放底栏；右/左边缘系统返回不被探索手势抢走；保留平台集合与回顶 |
| 广场发帖/看问答 | 社区 → 广场/问答分段 → P09/P13 | 关闭问答后社区仍可用；问答开启时默认不强迫社区每次选问答；登录只中断写操作一次，不丢原目标 |
| 找工具 | 学习 → 网站导航 → 外链 | 用网页浏览（不是文章抽取）；不能打开时反馈；返回仍定位到网站分组 |
| 重看收藏 | 我的 → 收藏入口 → P22-收藏 → 打开 | 一次到目标列表；取消登录回收藏原分区；收藏文章/链接不混排；删除确认说明分区 |
| 调整阅读体验 | 我的皮肤块/设置 → P25 → P26 预览 → 应用 | 只改动效时不修改日夜/皮肤；取消不写；离开再回保留原值；切换后阅读正文与当前主题一致 |
| 游客阅读稍后读 | 我的 → 稍后读 → 打开 → 切到收藏被提示登录 → 取消 | 稍后读仍可读；不因为取消登录被清空；若登录成功不自动替用户执行收藏，需再确认 |
| 系统分享/口令 | 任何入口 → 识别/分流 → 确认 → 目标或失败 | 重复文本不二次弹；新文本替代旧任务；点击无效目标有原因；取消不执行；通知点击能回原 Reader/Web |

**不采纳的 IA 方向（本轮）：** 把探索升为第五根（会与首页内容发现重叠，而且现成侧页的“从首页滑入”仍要保留一套入口）；把收藏提升为独立根（频率低于阅读/社区，且会让“我的”更难找设置）；把阅读器和浏览器合并（返回历史、页面状态、登录与站点交互不同，合并会让两套任务互相污染）。

## 7. 动效系统建议

### 7.1 当前动效实现与资源的独立盘点

下表不是按文档说法转抄，而是从当前工作区直接核对的代表性事实。它说明“统一 UiMotion 就能切换五风格”不成立，且不能把必要的加载/手势反馈误删。

| 类别 | 当前实现 / 资源 | 是否经过统一动效策略 | 重构含义 |
| --- | --- | --- | --- |
| 窗口、页面与弹层 | [themes_activity.xml](../../app/src/main/res/values/themes_activity.xml) 静态绑定 `Page/Auth/WebOverlay`；12 个 `res/anim`；[OverlayMotion.kt](../../app/src/main/java/per/goweii/wanandroid/ui/motion/OverlayMotion.kt) 的弹层只有部分 gate | 否；窗口动画不受 `UiMotion.enabled` 控制 | 不能只改 `UiMotion`；需要主题层/资源选择或显式退出统一试验。Web 弹层的 helper 只覆盖它自己的入口。 |
| 按压与焦点态 | 多个 layout 的 `stateListAnimator` 指向 [press.xml:1–35](../../app/src/main/res/animator/press.xml#L1-L35)，另有一套代码按压/Reveal | 否，XML 资源无开关分支 | 先将硬编码引用改为可被 theme overlay 替换的语义 animator；否则“关闭动效”仍有按压缩放。 |
| 无限/重复装饰 | [ShiciProgressDrawable.kt:27–37](../../app/src/main/java/per/goweii/wanandroid/ui/widget/refresh/ShiciProgressDrawable.kt#L27-L37) 约 1 秒/圈；[LogoAnimView.kt:143–159](../../app/src/main/java/per/goweii/wanandroid/ui/widget/LogoAnimView.kt#L143-L159) 随机延迟循环；[PasswordDialog.kt:149–165](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PasswordDialog.kt#L149-L165) 4–8.5 秒眨眼 | 否；`AuthMascotMotion`、`MotionActionButton` 有单独 gate，刷新头/Logo/口令没有统一处理 | 刷新“正在转”是真实业务状态的视觉表达，关闭时应留静态图标/文案；Logo、口令眨眼属于装饰，应停并保留静态身份图形。 |
| 一次性属性动画 | [WebContainer.java:166–240](../../app/src/main/java/per/goweii/wanandroid/ui/widget/WebContainer.java#L166-L240) 双击爱心；[SearchHistoryAdapter.kt:94–125](../../app/src/main/java/per/goweii/wanandroid/feature/home/adapter/SearchHistoryAdapter.kt#L94-L125) 删除模式；[HomeSecondFloorDelegate.kt:158–191](../../app/src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeSecondFloorDelegate.kt#L158-L191) 顶栏让位；[ReadLaterBannerDelegate.kt:41–90](../../app/src/main/java/per/goweii/wanandroid/feature/main/delegate/ReadLaterBannerDelegate.kt#L41-L90) 提醒进退；[ToastMaker.kt:84–107](../../app/src/main/java/per/goweii/wanandroid/ui/toast/ToastMaker.kt#L84-L107) | 多数否；WebContainer 的点击爱心不能表示收藏成功 | 要逐点决定“主反馈 vs 业务结果”；爱心只能表达收到操作，成功由真实收藏状态更新。 |
| 滚动/刷新内核 | [RefreshAnimator.kt:68–117](../../refresh-layout-kernel/src/main/kotlin/com/scwang/smart/refresh/layout/internal/RefreshAnimator.kt#L68-L117) 直接启动 ValueAnimator；SmartRefresh 的越界/惯性 postDelayed；[WebViewFooterLayout.kt:194–220](../../app/src/main/java/per/goweii/wanandroid/feature/reader/widget/WebViewFooterLayout.kt#L194-L220) 自管 fling | 否；刷新库完全不认识应用动效样式 | 不能为了关闭装饰而关掉手势物理。需要给用户一个明确的静态加载替代；把“刷新 spinner 的时间驱动”标记为业务状态。 |
| 手势/跟手 | [BottomDrawerLayout.kt](../../app/src/main/java/per/goweii/wanandroid/ui/widget/bottomdrawer/BottomDrawerLayout.kt)、`ZoomableImageView`、`ReaderFloatIconsDelegate`、`NestedSwipeLayout` | 一部分只在 settle 读 `motion.enabled`，拖动本身直接跟手 | 这些必须保留原始进度/阈值；只允许收尾可选，不可把拖动套 ease，不可改阈值。 |
| WebView/JS 内容内部 | `runtime.js` 的滚动进度/恢复、代码复制按钮、讨论目录、`wan-discussion.js` 的定位 | 不属于 `UiMotion`，是内容行为；滚动/高亮与可访问性相关 | 不把它们当全局装饰；页面转场结束后才恢复，正文内容不重播入场，不让动画延迟锚点/进度保存。 |
| 延迟与计时 | `MainActivity` 500ms 剪贴板、`AuthKeyboardController` 150ms IME 复核、`ScanActivity` 300ms 结果、`CodePreviewActivity` 1.4s“已复制”、`ReadLaterBanner` 4s、广告倒计时 | 多数故意不读动效开关 | 区分**业务时钟**（不可因风格关闭）与**装饰延迟**（应可跳过）；业务时钟不能用动画 end 作为唯一完成条件。 |

资源事实：当前可见 `res/anim` 12 个、`res/animator` 3 个、`res/interpolator` 3 个、`motion.xml` 五档常用时长；`UiMotion` 只暴露这些时长/曲线与一个固定弹簧，不是策略、生命周期或 XML 的替代。完整静态清单见 [RESOURCE_AUDIT.md:43–65](../droidlab-3/RESOURCE_AUDIT.md#L43-L65)，但其“候选文件”不是全部调用点，本表补了刷新内核、JS 和计时边界。

### 7.2 对现有 12 类的判断

A01–A12 足以作为**覆盖清单**，比传统只列“页面转场/按钮动画”完整；它包含输入、状态、业务和个人化，方向正确。但它不是互斥分类，也没有切出“不归风格管”的层：A01 启动/路由和 A12 品牌都含 Logo，A04 列表和 A11 业务都含删除，A02 返回和 A10 预览都可能共享元素。建议保留 12 个编号，不增加第 13 类来凑数量，给每次交互加四个标签即可：

- **主归属**：窗口/层级、同层状态、组件反馈、场景专属（只选一个主要动作）。
- **驱动**：自动、手势原始进度、业务时钟、系统。
- **可调层级**：全局 token → 组件 token → 场景编排。风格只影响前两层，场景可自己选路径；业务时钟、手势阈值、返回顺序完全不调。
- **结束/取消责任**：谁在 `onStop`/`onDestroyView`/反向操作时取消，谁提交业务结果。

必须额外显式写出的非风格层（不需要新编号）：**系统控制的动画**（启动窗口、系统权限/生物识别、文件选择器、安装器、分享 chooser、系统键盘、SystemUI 通知以及页面预测性返回的 system surface）和**业务计时**（广告倒计时、稍后读横幅 4 秒、下载、TTS 播放、网络超时、长按判定、搜索防抖、扫码延迟）。这些不该因为选择“跃动”而变长或变短；只允许用静态进度/图标正确表达状态。

### 7.3 四层职责与复用边界

| 层 | 负责 | 典型内容 | 不应做 |
| --- | --- | --- | --- |
| L0 系统/业务契约 | 不可风格化的时间、系统反馈、权限/应用切换 | 通知、键盘、权限、安装器、倒计时、加载网络、播放 | 不用 App 风格覆盖系统动画；不能把业务完成挂到动画 `onEnd` |
| L1 全局外观层 | 全应用一致的基本节奏、曲线、按压缩放、选中态、页面进退、通用弹层 | 300/220ms 层级进退、短按缩放、语义色淡换、系统倍率尊重 | 不规定每个页面的几何路径和独特内容 |
| L2 可复用组件层 | 按钮、标签、分段、列表插入、开关、下拉刷新、状态切换 | `UiMotion` token 的消费者；只接受自己的当前状态与 token | 不用一个“万能 onAppear/onLeave”包装所有 View；不复制 5 套 View |
| L3 场景编排层 | 手势/内容专属完整体验：二楼、图库、浮球、登录吉祥物、口令、海报 | 保留既有复杂手势的原始进度与阈值，仅松手后的收尾借用风格 | 不把场景特有动作放进全局预设；不因换风格改语义 |

**风格数据/实现思路（不需写完整代码）：**

1. 持久化的是一个小枚举与开关：`MotionStyle { FLUID, AURORA, BOUNCE, MINIMAL, SPATIAL }` + `enabled`（默认 FLUID），不要为每个页面×每个组件存 60 个字段。现有用户升级到新增偏好时，默认值要明确为当前基线还是 Fluid；默认不是“用户已选择”。
2. 解析层输出不可变的 `MotionPolicy`/`MotionTokens`：当前风格、是否允许自动动效（应用关闭/系统 Animator 0/系统 transition 0）、可调时长倍率（可选）、弹簧参数、距离/缩放幅度、是否允许颜色流动、是否允许深度/共享元素。**是否可见、是否在前台、是否正在拖动**由页面生命周期单独提供，不能混成一个全局布尔。
3. L1/L2 的控制器只接收 `MotionTokens`；位移、透明度/缩放、颜色渐变分开实现，不能所有风格硬共用一个 `ObjectAnimator`。L3 保留自己的状态机，松手时从“直接拖动进度/速度”选择 Fluid 的软落位、Bounce 的小目标回弹、Minimal 的短到位或 Spatial 的父级衔接，取消则回到当前值。没有来源 rect 时 Spatial 用普通同层进退，不能从屏幕中心凭空放大。
4. `UiMotion.enabled` 的兼容方法可以留下，但新增 `MotionPolicy` 统一处理系统设置：在 API 26+ 用 `ValueAnimator.areAnimatorsEnabled()`，同时读取窗口/过渡倍率或对应的 View 系统可用接口，观察设置变化并在返回前台时刷新。无障碍“移除动画”必须同时让无限循环停下；只读一个全局值不够。此点也适用于刷新库和 `ShiciProgressDrawable`，最好用一个可测试的纯 Kotlin 判据，再把它接入系统读取层。
5. XML 与 Kotlin 的一致性：**一种语义一个 token**。窗口转场由 Activity 主题上的 `windowAnimationStyle`/活动级 overlay 选资源，或由代码按当前 `MotionStyle` 选资源 ID 后调用 Activity 过渡 API；XML 的 `stateListAnimator`/共享按压不要继续直接绑死 `@animator/press`，改为主题属性解析对应的 pressed-state animator。可将 5 个很短的 XML 资源由 token 表生成，避免手写多份曲线；小项目不必引入代码生成器，但必须有一个清单规定“哪些 XML 是手写唯一来源、哪些由 token 映射”。同一动画不能同时在窗口 XML、主题和 Kotlin 各写一份并互相叠加。
6. 取消与生命周期：每个有持续动画的 View/Delegate 负责取消自己，`onDestroyView`/`onStop` 后无引用泄漏；连续点击时从当前帧接续，不重置到起点；列表回收时恢复 `translation/scale/alpha`；结果先于动画写入，取消/关闭动画时直接呈现终态。不要为了统一而把动画取消逻辑全部搬进 singleton。
7. 性能预算：不要将动态模糊、逐帧解码大图、复杂 Path 蒙版放在 60/120fps 的页面转场中；二楼背景可用静态预模糊，不实时渲染；大内容只平移/裁切，小目标才弹性。列表最多一次性入场当前可见少量项，之后数据变更不重播。性能未测前，粒子/逐元素 stagger 只作为可删的 P3 装饰。

### 7.4 五套风格的边界与命名

建议保留用户的五个名称（有产品记忆点），但定义“只用一个主要载体”，而不是每页换效果：

| 风格 | 唯一主要载体 | 允许变化 | 不采纳 |
| --- | --- | --- | --- |
| 灵动 Fluid | 路径和形变 | 小面积共享轴、轻软落位、少量摩擦；普通控件的自然延续 | 不让图书馆/列表大幅回弹；不是“所有东西弹簧” |
| 流光 Aurora | 颜色与亮度 | 选中背景、进度/颜色的平滑过渡、局部边缘光 | 不用文字渐变；中间帧不能降低文字对比；不遮住图像识别 |
| 跃动 Bounce | 仅小目标弹性 | 收藏/打卡/小按钮一次短回弹 | 页面、抽屉、图片、列表不做 amplitude 夸张的弹跳 |
| 极简 Minimal | 时长和省略 | 短淡换、立即选中、少移动，不额外编排 | 不是关闭：仍可解释状态从哪里来，只是短；不改业务时间 |
| 空间 Spatial | 来源/层级关系 | 有来源 rect 的卡片扩展、表面退后、圆角/遮罩层级 | 没有来源不强造放大；不连续多层 z 轴；大动态仅一次 |
| 关闭 Off | 终态 | 选中/焦点/进度/文字/结果立即就位；手势、阈值和直接进度仍跟手 | 不是“把时长设 0 仍跑回调”；不是屏蔽业务反馈 |

如果实际测试显示“灵动/跃动”或“流光/极简”在任何样例都分不出，优先保留设计成本低的四个（如合并跃动入灵动、极简与关闭的区分必须保留）并征得产品同意；**不要为了凑满五套让它们只差几毫秒**。这是产品取舍，不是技术限制。

### 7.5 动效实时预览与验收

- **预览不用复制产品**：写一个只保存临时 style 的 `MotionPreviewState`，复用实际 `ArticleAdapter`/`item_article` 组件（不接真实文章/收藏状态）、实际分段控件与按钮加载态。用户切换即时只改这个 state；点“应用”才写偏好；点取消/返回丢弃。真实账号、书签、剪贴板、兑换接口一律不被调用。
- **预览呈现**：同屏一个播放/重播按钮，一次只演示一个主要动作；五风格+关闭是可选 chips，不并行显示五行动图。二楼和口令只在能隔离复用真实 delegate 时加入；不能时明确写“Android 原型验证后提供”，不要做仿制小玩具。
- **可打断**：预览中途切换风格、快速连续选择、退后台回来不能堆叠动画；同场景再次播先从当前帧收束或直接重置，但不可调成同时两个。
- **真实样例**：在正式页面用 Android 模拟器实测：冷启动，首页→文章→返回，底栏切换，列表插入/删除，开关/收藏，弹层取消，二楼浅拉/越线/回撤，图库下拉/缩放冲突，快速连点、后台恢复。关闭 Animator 与“应用关闭动效”分别测；系统 transition 倍率单独测窗口；不要用 Stitch 静态图证明“可交互”。
- **验收标准建议**：每次交互只可指出一个主反馈；常规操作不被动画延长超过 0 额外必等时长；动画取消后状态与业务结果一致；不因切风格改阈值/触控区/返回；系统/应用关闭时静态状态完整；离屏循环停止；无内存/监听泄漏；无可见掉帧（用设备工具记录，未测前标待测）。

## 8. 创新功能建议

### 8.1 先判断已有创意

- **首页二楼：最值得保留，优先级最高。** 价值不在“炫技”，而在它把刷新动作的上半段和教程书架连接起来；已有阈值/触感/取消、背景失败回退、可见按钮设计是对的。需要注意：可见按钮不是“对所有人都用同样动画”，也不要为了仪式感增加二次确认。它的收益必须由“第一次能找到教程且不会误入”证明，不能只看截图。
- **按口令类型使用不同界面：值得做，但首轮保留风险最高的三种。** UserProfile（暗色名片轮廓）、AboutAuthor（咖啡便笺）、Redeem（遮蔽券）是结构差异，不只是换皮肤；K01 普通链接与已有 CopiedLinkDialog 类似，K03 QQ 联系卡、K06 开发者工具和 K07 未知提示需要更克制的确认面板。当前 K02 主路径是坏的（P0-01），K05 要先改“先关闭再执行”，K03 要补未安装 QQ 的失败。不要给每个类型都加独立弹跳/粒子。
- **阅读浮球与图片下拉：是真正的手势任务，保留。** 浮球已有五入口、滑过目标、取消、双击收藏和文字等价入口，适合做局部个性；图片缩略图、缩放/平移/下拉优先级和回退思路也正确。它们不适合被纳入统一“卡片转场”；只需要统一生命周期与关闭/失败反馈。
- **登录吉祥物、海报封面切换、动效中心：价值中等、边界清楚。** 表情不应抢输入/错误提示；海报只在导出包含完整静态画面；动效中心是品牌体验，但首期范围应缩小（P1-12）。这些比在每一页加一个装饰循环更值得投入。
- **不要把“从查看朗读队列”直接升为功能。** 当前 `TtsManager` 的队列是内存列表、没有可观察状态，且后台进程会丢；先做一次性 spike，确认前台播放/生命周期，再把队列面板列为正式需求。否则只是 UI 上有列表、实际不能可靠控制。

### 8.2 新增候选（均为本地可实现，不依赖虚构服务）

| 功能 | 用户价值 | 交互方式 | 实现依据 | 实现难度 | 风险 | 推荐程度 |
| --- | --- | --- | --- | --- | --- | --- |
| 阅读器“版式”面板：字号、行距、段距、正文宽度（可选 2–3 档） | 长文可在不离开阅读的情况下适配视力、屏幕和场景，比全应用字体缩放更精确 | 在阅读浮球或工具栏加入“Aa”文字按钮，打开底部小面板；拖动/点选实时预览，重置/完成；离开仍保留阅读位置，不代表换肤 | 已有本地 HTML 模板与 CSS 变量（`WebThemeCss.kt` 的 body/code/gutter），`ReaderTypography` 已按系统 fontScale 计算；偏好存本地，无需服务端 | M：先定义有限档位，处理 CJK/代码块/图注；不需要改抓取 | 不能覆盖系统无障碍缩放，不能设得过小；改变样式可能重排、丢失滚动锚点，需用文本锚/百分比校正；不承诺云端同步 | 高；建议纳入 P13 设计，不另立页面 |
| 阅读库顶部“继续阅读”轨道：最近未读完文章与当前进度，一键继续 | 从“我的”找历史再找文章是两次点击；直接回到上次位置更符合重读任务 | P22 顶部一条横向/纵向最近记录；点击 P13 并恢复；长按/更多可移除记录；不自动加入收藏/稍后读 | `ReadRecordModel` 已有 link/title/time/lastTime/percent，Room 本地；`ReadLaterModel` 有时间；教程有进度 | M：需定义“已读完”的阈值、去重与历史为空，读/删操作可能反写记录 | 修改历史会影响主列表；列表很多时要横向滚动，不用自动播放；不要伪造“阅读时长”。可见性必须有限且可关 | 中高；先做 P22 内版本，不占首页第一屏 |
| 文章内查找：当前文档内搜索、匹配数、上一个/下一个 | 长文和教程章节找关键词是高频阅读辅助，现有 Reader 没有文字级查找 | 点放大镜/更多 → 顶部输入条；高亮匹配并自动滚到当前，键盘不全遮挡正文；下一个/上一个，关闭清高亮 | WebView 已有 `window.find`/`scrollToKeywords` 能力用于站点地址参数；本地模板可控，可用 JS 遍历文本节点实现匹配与高亮 | M：中文/跨节点/折叠回答/代码块需测试；高亮不能改原 DOM 或选中复制；DOM 变化要重算 | 大量匹配影响性能，必须有上限和告警；WebView/JS bridge 兼容（不支持时可退回“浏览器查找”说明）；页面内站点内容不纳入 | 中；作为 P13 的后续增量，不阻塞全量改版 |
| 代码预览“行聚焦”：点一行高亮行号和当前行，可复制该行 | 长代码定位不用反复选字；比整段复制更精确 | 点代码行即高亮并滚动保持；再点取消；“复制此行”与“复制全部”分开；横滑不误触 | 已有 `CodePreviewActivity` 行号视图、可选文本、复制、换行、高亮；行号/文本布局现成，不依赖外部服务 | S–M：需处理自动换行后逻辑行 vs 视觉行，不能额外吞掉系统文本选择 | 自定义点击和文本长按可能冲突；无法读取被高亮的选中内容；颜色高亮不可作为唯一状态 | 中；先做 S 级原型，不做代码编辑/执行 |
| 朗读队列局部面板（当前项/下一项/移除） | 多文章加入队列后能看到与调整顺序；现有功能目前对用户是黑盒 | 阅读浮球/通知展开“队列”底部面板，显示标题、当前/待播、移除；点击某条切换；不跨设备 | `TtsManager` 内存队列有 `addSource`/`prev`/`next` 能力，但需新增可观察状态和活动绑定 | M–L：需先决定前台可见性与播放生命周期，最好和前台服务/MediaSession 一起做；仅进程内不宣称持久 | 进程回收、权限撤销、通知点击来源、后台播放失败都会让面板失真；首期不建议投入 | 只做技术验证；不作为首期正式页面或承诺 |

**暂缓/不建议。** 文章划线笔记/长期标注需要新的本地数据模型、选区和同步策略，与本次改版的“设计语言”不同，可以以后单独立项；全局“AI 助手/聊天/摘要页”没有业务 API，现有 AI 只用于 TTS 阅读处理，不应设计成聊天；签到/积分商城/关注/私信/推荐算法没有对应数据源；不要把这些伪装成“本地可算”的体验。多文章 WebDialog 首页长按快览是遗留/未接入，不建议重新做入口。

## 9. 文档修改建议

按“必须改”“可延后”分开。下列修改不改变业务代码；它们是设计/实现依据。

### 9.1 逐文件

| 文件 | 增加 | 修改/删除 |
| --- | --- | --- |
| [PLAN.md](../droidlab-3/PLAN.md) | 增加“当前不是一个已冻结方案”的评审状态、P0/P1 进入正式设计的门禁、版本/日期、哪个文档是 canonical（唯一事实源）。在 12 类旁加系统/业务时钟层说明；动效五风格写各自主载体和不可用范围。 | 删除或改写“当前为初稿”之外容易被读成已验收的完成度表述；“四个常驻入口”改为实际方案。不要同时把现有方案称为最终，又列出替代 IA。 |
| [FEATURE_MAP.md](../droidlab-3/FEATURE_MAP.md) | 新增“阅读器底部开发者推荐位”条目（建议 `R13`）和明确的状态、账号条件、数据来源；新增文章卡字段/缺省、Web 渲染恢复/全屏视频等状态任务；给 G02 写清 launcher icon 的生效时机。给 G03 增加“现状：当前仅 http/https；wana/旧内部路径待修”的状态列。 | 更正 G03/G02 的既有能力叙述；把“所有行待运行核验”保留，但对已经静态证实不成立的路径标红，不要用统一“待核验”掩盖。保留原有 54 项编号，新增独立条目不要重编号旧任务。 |
| [RESOURCE_AUDIT.md](../droidlab-3/RESOURCE_AUDIT.md) | 加入本次审查确认的静态阻断项（P0-01 到 P0-05）及其验证命令/负责人；写清 436/508 与统计时间；保留“历史测试不是本次结果”的声明。 | 把 435/507 改为实际数；把 `isDeveloperBanner`/`RecommendLoader`/Reader footer 等纳入布局/功能映射；不要把静态扫描结论当作真机通过。删除“所有都有当前去向”的隐含结论。 |
| [SCENE_DESIGN.md](../droidlab-3/SCENE_DESIGN.md) | K02 的“确认成功”验收承认当前路径失败，先修 P0-01；K03 增空号码、未安装、跳转失败；K05 明确先显示处理中/成功/失败的原位结果状态与取消条件；K04/K05 的图案/蒸汽应对“应用关闭动效”直接静态。 | 五风格比较表增加主载体和量化边界，不要只写“平滑/柔和/轻弹”；将“保留已有行为”与“新设计建议”分栏，避免把尚未实现的可见教程按钮写成现状。 |
| [INFORMATION_ARCHITECTURE.md](../droidlab-3/INFORMATION_ARCHITECTURE.md) | 采用本文第 6 节四根方案（或明确记录不采用及理由）；补 QA 由底栏项变为社区分段后的旧路径映射、关闭时回退、用户状态；补网络/大屏的根与子关系。 | 删“推荐四个常驻入口”后接五项的歧义；把 P13 的“文章/章节/问答”拆为变体；把“我的/设置直点所有旧功能”减负。页面树应引用 canonical token/组件，不重复整段功能清单。 |
| [PAGE_SPEC.md](../droidlab-3/PAGE_SPEC.md) | 增补：R13 文末开发者推荐；P05 热词局部失败/空；P13 三个变体的必现与不出现项；P14 渲染进程恢复/全屏视频/站点暗色边界；P16 失败重试/进程恢复；P23/31 审核/外链失败；无障碍和 360–840dp/200% 字号验收。 | P13 不能只用一行承载三种内容；P17 按推荐（或现有）方案明确“不出现什么”；P29 的“受保护输入”写成安全要求不是视觉描述；P25 写动态色与固定皮肤的完整状态转换；TTS 行加“请求权限路径/来源返回”。 |
| [INTERACTION_DESIGN.md](../droidlab-3/INTERACTION_DESIGN.md) | 预测性返回的开始/进度/取消/提交；手势仲裁表（P22 行侧滑/分段、探索边缘、二楼竖拉）；登录成功后“待恢复动作”只恢复导航、不自动写；读者字号/版式的位置（若采纳）。 | 把“应用一换风格全部演示”缩成首期范围；把“视觉验证通过”与“设备/无障碍验证”分开；把“真实内容不写入”改成可测试的数据边界，而不只是一句承诺。 |
| [STITCH_PLAN.md](../droidlab-3/STITCH_PLAN.md) | MCP 版本探测与 V1/V2 分支；首轮 guardrail 版 DESIGN.md；组件清单/状态矩阵；原生 Android 约束；每批停止条件和“不新增组件”检查；一个主项目/版本和交付证据。 | 替换把 V1 工具名当通用入口的段；减少平均铺开七批的做法；不要承诺纯静态稿证明手势/系统权限；不要用 AI 生成新业务文案/数据。 |
| [UI_MOTION_GUIDE.md](../UI_MOTION_GUIDE.md) | 标明“现状基线/历史”，链接新 `MotionPolicy` 和新 token 方案；把 `UiMotion.enabled` 的真实覆盖范围写准确（不是全应用）；加业务时钟/系统控制的分类。 | 将已有的历史设备测试结果保留但明确时间/版本/设备；删去或改写暗示已覆盖新五风格的结论；更新 RTL、窗口倍率、无障碍检查项。 |
| [ANDROID_XML_VIEW_ID_NAMING.md](../ANDROID_XML_VIEW_ID_NAMING.md) | 仅补“新设计组件以语义 view id 对应设计状态；方向性图标 autoMirrored”；说明设计 token 不应通过大量改名实现。 | 不需要为本次改版重命名存量 ID；文档本身可用，不必把它当作设计系统的替代。 |
| [THEMING.md](../../app/THEMING.md) | 修正现有机制的“事实表”（默认 LIGHT、动态色/固定皮肤互斥、旧 remote theme 缓存）；新增 AppearanceStore 与新 token 文档链接。 | 删“未手动选择回退服务端下发 theme”的现行能力描述，或明确“该服务端字段当前无 DTO 写入”；不要把旧 design 约定继续称为已实现。 |
| [README.md](../../README.md) | 更新项目名、技术栈、已实现的核心任务和测试入口；链接本轮重构文档与反馈位置。 | 删除旧框架/旧库/“更换头像、离线缓存、全局滑动返回”等与当前源不符的功能宣传；不要把设计提案写成现有功能。 |

### 9.2 应新增的文档（不是再加一堆长文，而是补可执行产物）

1. **`DESIGN_BASELINE.md` / 最终 `DESIGN.md`**：颜色角色、生成规则、日夜/皮肤/动态色状态、字体角色和行高、间距、圆角、图标、层级、触控、内容宽度、组件目录、例外及 fail 条件。必须能在 Stitch 和执行审查时逐条引用。
2. **`ACCESSIBILITY_ADAPTIVE_MATRIX.md`（或并入 PAGE_SPEC 的可勾验表）**：360/390/600/840dp、竖横屏、折叠、fontScale 200%、TalkBack 顺序/焦点、RTL、Color not only、系统关闭动画；写明每项是设计、原型还是 Android 验收。
3. **`COMPONENT_STATE_MATRIX.md`（可并入 DESIGN_BASELINE）**：每个可复用组件的 enabled/disabled/loading/empty/error/focused/selected、RTL/大字体、输入/失败/取消和适用页面。它比给每页复制相同描述更省文档。
4. **`ACCEPTANCE_GATES.md`（或 PLAN 的版本）**：把 P0/P1 的 owner、状态、测试证据、退出门禁写成一个可更新表；新增/删除页面必须映射功能号、状态、Stitch 批次，不允许“页面有、功能无”或“功能有、页面无”。可由简单脚本检查 ID。

### 9.3 编号与一致性处理

- A01–A12、P01–P33、X01–X16、K01–K07 当前全量均能在表/批次中找到，Markdown 本地链接也都存在；这一点可以保留。新增 R13 前先确认不与任何现有 R 编号冲突；不要重编号被引用的旧条目。
- 唯一事实源应分开：**功能 → FEATURE_MAP；页面/状态 → PAGE_SPEC；动效 → 新 token/指南**。别在三处重复整段同一事实，否则每次改都会漂移。引用替代重复。
- 文档里的状态需三值以上：`已确认接入`、`仅资源/条件/未验证`、`设计提案`，而不是统一写成待核验；后两类不得用作 P0 验收。每个状态验证必须写日期、设备/版本、账号/配置和证据链接。
- 正式设计前完成一次“文档—源码—测试”三方对齐：本报告 P0 五项全部关闭或降级为明确非本轮目标；P1 中的 IA、token、动效 policy、predictive back 至少各有决定。否则文档越细，错误越贵。

## 10. 最终执行建议

### 10.1 分工与门禁

| 时间/门禁 | 必须做 | 完成标准 |
| --- | --- | --- |
| **正式视觉设计前（必须先做）** | 关闭 P0-01～P0-05 或明确排除并改文；修正隐私/深链/导航路由与用户口令；列出 R13 推荐位；修复 P1-03 问答栏目迁移，确认 Reader 主题刷新路径；决定四项根信息架构（A/B 低保真走查）；确定外观单源与 token guardrail；确定是否采用预测性返回进度 API 或临时退出；更新 Stitch MCP 版本适配。 | 每项有 owner、证据、代码/文档改动/验收；不存在“设计图画的是源码做不到的按钮”。 |
| **可在设计阶段解决** | 页面级线框/布局、同一组件变体、正常/空/错/无网/大字号/RTL 状态、每种口令的文案与视觉、设计 token 的完整值、动效的视觉分镜、无障碍语义顺序。 | 原型能在 360dp/390dp/600dp 和至少一种 200% 字号下使用；复杂手势（二楼/图库/浮球）有 Android 可运行样例，而非仅静态稿。 |
| **可在开发阶段解决** | 主题 HTML 失效处理、MotionPolicy 接入、统一 ReadingLibrary 壳、路由重构、Reader/Web 生命周期的具体实现、缓存和权限细节、部分性能优化。 | 先接基础组件/动效 token/路径，再接页面；每批可回退，不一次性替换全部入口。 |
| **可暂时搁置** | 高级动效速度/逐类开关、全页面动效预览、TTS 队列面板、行聚焦、文内查找、额外统计/签名/个性化特效；非关键页面粒子/复杂渐变。 | 不进入首期正式稿；保留为后续验证项，至少不挡住全量基础 UI。 |
| **建议的后续顺序** | 0 事实与 P0 校正 → 1 四种 IA 低保真+用户任务验证 → 2 token/组件基线 → 3 Android 动效/返回/大屏样例 → 4 Stitch 仅 6 个关键页方向 → 5 原生高保真与核心回归 → 6 分批扩面 → 7 全量状态/皮肤/语言/升级回归。 | 未过前一门不批量进入下一门；每门结束更新同一验收表与未决清单。 |

**不变量：** 日常阅读路径不能比现在多一步；旧功能有明确去向；用户取消不写入；主题、动效、皮肤互不污染；业务结果由状态驱动而不是动画回调；系统关闭动画时仍有静态结果；账号/本地数据边界写清；未实现的编辑不提供“保存成功”的假象。

### 10.2 对最终负责人十二问的直接回答

1. **是否认可全量重构方向？** 认可“全量重新设计”和“以任务为核心”的方向，也认可保留二楼/口令/浮层个性的产品判断；不认可把当前初稿直接当成可执行的全量设计规范。
2. **当前最大的五个问题？** ① P0 级既有链路与文档不一致（用户口令、隐私页、深链、导航路由、文末推荐）；② 信息架构只加入口不真正减负；③ 设计系统/适配/无障碍没有可执行 token 与数值；④ 动效风格和实现基础设施被估得过轻；⑤ Stitch 工具契约/容量/设计系统前置顺序已落后。 
3. **最值得保留的五个设计？** ① 首页二楼及可发现入口；② 按意图区分的玩口令；③ 阅读库直接分区与任务—状态原则；④ 外观/动效独立、可真实预览；⑤ “以事实和验收为底”的资源审计及未验证标记。第六个是阅读浮球/图片手势，但五个已够。
4. **哪里过度设计？** 首期 P26 全场景动效沙盘；为了覆盖五风格把每个场景做五份；在动画上加大面积模糊/粒子/多层深度；七批 56 页的静态稿规模；所有页面都追求专属动效。首页三方向本身不算过度，前提是只画选方向的页面。
5. **哪里过于保守？** 仍保留五项底栏+可选问答+独立导航+首页承载全部入口；没有把“我的”的非个人内容移出、没有合并相邻内容；把旧 Activity 结构/旧页面数量当成不可动的约束；只提议增加可见入口而不改教程/学习归属。
6. **哪些功能应重新组织？** 问答移入社区；教程/知识体系/网站导航移入学习；关于作者/开源/应用分享/关于应用从“我的”移入设置；阅读库留在“我的”但一次直达三区；外观统一为一个 P25，删除重复皮肤弹窗；P13 拆内容变体而不是拆数据源。
7. **哪些创意值得重点投入？** 二楼、K02/K04/K05 三种差异最大的口令、阅读器的文字/版式与继续阅读、低成本的动效 policy + 少量真实样例。值得投入的前提是 Android 原型能验证，而非 Stitch 图好看。
8. **哪些功能暂缓？** TTS 队列面板、逐类/速度高级动效设置、全页动效预览、行聚焦/文内查找的后续增强、跨文章划线笔记/账号同步、粒子/玻璃拟态等装饰。没有真实数据的签到、商城、AI 聊天、关注更不应进入。
9. **哪些可能实际实现不了？** 不是所有“可想象”都能按现有体系低成本实现：在不改主题/窗口资源架构的前提下切换五套窗口级转场；在不接预测性返回 API 的前提下实现“跟手可取消”的自定义返回；把 Stitch 的实时模糊/复杂玻璃效果当免费；在不新增可观察/前台能力的前提下承诺可靠后台 TTS 队列。它们应先原型，不能直接当承诺。
10. **如果由我重新主导？** 先修事实与 P0；用 4 根 IA 和四条任务路径验证；建立小型设计系统与组件状态；做 Android 动效/返回/大屏样例；只让 Stitch 选首页方向和少量关键页；选中后批量复用，再分批发开；每个阶段一个验收表。不会把 Stitch 当作项目事实或交互的验收器。
11. **正式使用 Stitch 前必须做的工作？** P0 关闭/改文、IA 决策、token guardrail 与组件目录、原生约束清单、Stitch MCP 版本探测（V2/V1）和项目归属确认、脱敏素材/样例数据集、每批进入和停止条件、负责人/证据记录。不要把真实账号、密钥、剪贴板、真实口令或日志上传。
12. **当前是否具备进入设计阶段的条件？** **只具备小范围低保真探索条件，不具备正式全量高保真阶段条件。** 如果必须二选一：不批准直接开 56 页设计和七批生成；批准在这五项 gate 通过后进入首轮 P01/P13/P17/P25 低保真或 Android 原型。

## 附录 A：独立功能盘点的覆盖说明

本次不是只从 FEATURE_MAP 反查，而是按 Manifest → 页面入口 → Adapter/Delegate → ViewModel/Repository → 路由/存储/权限的调用链，复核了 G01–G11、H01–H14、R01–R12、M01–M17 共 54 项原任务，以及 N01–N03 三项提案。三份提案均不是现状：N01 的可见探索/教程按钮、N02 的动效中心、N03 的规则管理快捷按钮都没有当前实现，不能拿它们做“已保留功能”的验收证据。

| 复核范围 | 独立确认涉及的功能 | 与文档的主要差异 |
| --- | --- | --- |
| 启动、全局、外部 | 启动任务队列、隐私、正式/内测更新、下载安装、广告、剪贴板普通链接、七类口令、稍后读顶部提醒、通用弹层、灰度/置顶/背景配置、诗词刷新、launcher icon 切换、通知 | G03 的 `wana`/RouterMap 外链、隐私本地页、K02 用户页、TTS 通知与权限、阅读器底部推荐位等见 P0/P1；Launcher icon 是活跃皮肤行为，不只是旧组件。 |
| 首页、社区、探索与学习 | 首页文章/开发者推荐与官方双源轮播/置顶/刷新/分页/回顶、搜索历史与热词、扫码与相册、14 个探索平台与管理、热榜、二楼书架/筛选/进度、教程详情、分享文章、用户主页、网站导航、知识体系、问答、文章卡字段 | 阅读器的开发推荐位与首页推荐不同；文章卡字段补充；搜索热词失败态漏写；Web 渲染进程/全屏视频漏写；导航站点类型与原设计不一致。 |
| 阅读、网页、预览、播放 | 文章/问答正文、WebView 浏览器与菜单、阅读浮球五动作、图库和代码、长文/讨论锚点、搜索、收藏/稍后读、语音朗读/AI 摘要、海报、应用分享、图片识码 | 阅读器主题重渲染、图片失败/进程恢复、TTS 权限/返回来源、真人朗读队列生命周期、多文章 WebDialog 死入口已单列。 |
| 我的、账号、设置与数据 | 资料只读、消息、积分/等级/排行、收藏文章/链接、稍后读、历史、我的分享、登录/注册/生物识别、语言、主题、皮肤/动态色、AI 密钥、拦截模式与名单、清缓存、隐私、退出、作者、开源、更新 | 资料编辑全部只是提示；动态色在“我的”与设置不一致；远程皮肤回退已失效；本地阅读库不是账号级；积分“今日/连续”只是明细推算；AI Key 明文；未读 GET 会批量置已读。 |
| 手势、异常与系统边界 | 底栏双击回顶、搜索历史长按删除、规则长按、Web 图片长按、浮球长按滑选、图片缩放/双击/下拉、下拉刷新与二楼阈值、四类行侧滑、TTS 通知、扫码权限、安装权限、系统分享、崩溃独立进程 | 这些是行为契约，不应被当作“装饰动效”；预测性返回/RTL/大屏/字体缩放的缺口见 P1；原生系统界面不可重绘。 |
| 只资源、遗留或仅测试 | 多文章 WebDialog、`UpdateStore.isTodayChecked()` 等无调用项、旧 Splash/BringToFront 已删除、被禁用的皮肤 Main 变体（运行时可由 LauncherIconManager 启停） | 不应全算作新功能；应做 dead-code 清理时单独确认。保留的单链接积分规则仍有生产入口。 |

**复核结论：** “主要页面级功能遗漏”是阅读器底部开发者推荐位；“状态/条件遗漏”集中于文章卡、搜索热词、Web 渲染恢复、积分语义、TTS 权限/返回、剪贴板取消去重、图片预览失败。功能表不是“已经不丢任何功能”的证明，只有 P0/P1 修复并有设备证据后才可以这样写。

---

*本报告基于 2026-12-30 当前工作区静态阅读。审查发现的运行时路径以“推断/待验证”明确标记；除查阅 Stitch 官方文档外，未调用应用/业务接口，未做真实账号操作、设备上的点击测试或 Gradle 构建，不应把上述分数理解为已通过真机验证的视觉质量评分。*
