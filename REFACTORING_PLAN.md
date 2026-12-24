# DroidLab 现代化重构详细计划

> [存量代码整理与等效验收方案](./CODE_QUALITY_PLAN.md) 按现有架构安排缺陷修复、列表复用、页面拆分和 XML 优化，并列出保持功能、视觉与交互的验收用例。
>
> **存量整理第一轮**　已完成日志、异常、分页与收藏治理，项目分类和知识体系试点共用列表绑定。PerDebug 153 个 JVM 测试、14 个设备测试通过，6 张默认配置对照图相同。后续工作和覆盖边界见方案第 11 节。
>
> **2026-12-24 进度**　第二轮至第六轮的逐项进度、验证与未完成项见 [DROIDLAB_HANDOFF.md](./DROIDLAB_HANDOFF.md) 第 11 节。

> **目标技术栈**：Android View XML + ViewBinding + Kotlin + Coroutines / Flow + MVVM + 手动 DI（`AppContainer`）+ Jetpack App Startup + OkHttp 5 + Retrofit 3 + `kotlinx.serialization` + Room（KSP）+ BRVAH 4 + XXPermissions + 自研模块（`refresh-layout-kernel` / `refresh-layout-ktx` / `web-core`）+ Coil 3 + 全面生命周期感知。
>
> **当前总进度**：✅ **Phase 0 ~ Phase 5 与 Step 6.1 ~ 6.4 全部完成（全业务模块迁移 + Glide → Coil 3 + 旧框架退役 + 包名统一收口 + 弃用告警清零 + D 类纯函数工具 Kotlin 扩展化 + 工具类全面 Kotlin 化 + 老旧 UI 库治理 + 去 Jetifier）** ｜ ✅ **重构计划全部阶段（Phase 0 ~ Phase 5、Step 6.1 ~ 6.4）已完成**

---

## 一、核心原则与节奏设计

1. **先稳基线，再扩架构**：每个 Step 结束后都必须满足 **编译通过 + 真机/模拟器冒烟可用**，绝不把多个高风险替换混在同一步。
2. **依赖升级分两批**：无强业务耦合的基建依赖在 Phase 1 一次性升完；强耦合旧库（`RxHttp`、`BRVAH 2`、`EventBus`、`Gson`、`LazyFragment`）随业务重构自然替换或退场。
3. **工具类/管理类分 4 级重构**（避免提前重写待淘汰工具类）：
   - **A 类（核心状态/业务管理类）**：在 Phase 2 底座期优先迁为 `AppContainer` 托管的 Store / Repository。
   - **B 类（绑定旧库/旧架构的辅助类）**：在 Phase 3~4 随业务迁移自然淘汰。
   - **C 类（死代码 & 被 Kotlin/KTX 淘汰类）**：Phase 1 先删零引用死代码，其余在转 Kotlin 过程中自然替换。
   - **D 类（稳定纯函数工具类）**：放 Phase 6 按需整理为 Kotlin 扩展。
4. **图片库（Glide → Coil 3）独立成专门阶段（Phase 5）**：与业务 MVVM 迁移解耦，逐场景做真机验证（列表、Banner、高斯模糊、大图进度、WebView 缓存、通知栏封面、硬件位图保存）后再移除 Glide。
5. **Edge-to-Edge 与标题栏**
   - BaseActivity 统一调用 enableEdgeToEdge()，按皮肤设置系统栏图标。TopBarLayout 为 TitleBar 11.0 和自定义标题栏添加顶部安全边距，内部内容高度保持 44dp。
   - 普通页面由根布局处理侧边和底部系统栏。输入页面按系统栏和键盘的最大遮挡范围避让。扫码、图片预览和视频全屏单独处理内容与控件。
   - MainActivity 的外层容器统一处理系统导航栏。MainFragment 的分页区域在应用底栏上方结束，子页面无需为底栏单独增加列表和刷新页脚间距。二楼展开时复用底栏空间。
6. **本地刷新库统一承担刷新与加载更多（保留当前样式）**：
   - 在 Phase 3 起始即以本地自研 Kotlin 模块 `:refresh-layout-kernel` + `:refresh-layout-ktx` 替换远程 `com.scwang.smart:refresh-*:2.0.3`。
   - 所有重构后的分页列表页，**下拉刷新与上拉加载更多统一由本地 `SmartRefreshLayout` + `:refresh-layout-ktx` 承担**；BRVAH 4 仅负责列表项渲染、`DiffUtil` 局部刷新与可选 Header/Footer 组合，不再使用 BRVAH 2/4 的加载更多机制。
   - 刷新头、加载更多底栏的交互状态机与协程绑定方式可参考 `F:\AndroidProj\WanAndroid`，但**视觉样式严格保留 DroidLab 现有主题风格**（沿用 `ShiciRefreshHeader` 样式及 `layout_brvah_load_more` 的简洁风格与 5 套皮肤语义色，不引入 `WanAndroid` 的 Material 3 视觉改版）。

---

## 二、目标架构与模块结构

```mermaid
flowchart TD
    STARTUP["Jetpack App Startup DAG (AppStartupInitializer)"]
    UI["View 层 (XML + ViewBinding + BRVAH 4)"]
    VM["ViewModel 层 (BaseViewModel + StateFlow / SharedFlow)"]
    BUS["全局状态/事件中心 (AuthManager / AppEventBus)"]
    REPO["Repository 层 (Home / Mine / Poetry / Tutorial / ReadLater / ReadRecord)"]
    NET["Remote (Retrofit 3 + OkHttp 5 + kotlinx.serialization + PersistentCookieJar)"]
    DB["Local (Room KSP suspend/Flow + SharedPrefsHelper)"]
    DI["AppContainer (轻量手动 DI + viewModelFactory)"]

    STARTUP --> NET
    STARTUP --> BUS
    UI -- "用户操作" --> VM
    VM -- "collectWhenStarted / repeatOnLifecycle" --> UI
    VM --> REPO
    VM --> BUS
    REPO --> NET
    REPO --> DB
    REPO --> BUS
    DI -. 注入 .-> VM
    DI -. 注入 .-> REPO
```

### 模块结构
- [x] `:app`：主应用模块（Step 6.2 已将原 `per.goweii.refactory.*` 底座按同名子包全量并入 `per.goweii.wanandroid.*`，统一为单一包层级）
- [x] `:refresh-layout-kernel`：纯 Kotlin 刷新布局内核（已导入并迁移 `rules.keep`，在 Phase 3 Step 3.0 接入 `:app` 并替换远程 `smart-refresh`）
- [x] `:refresh-layout-ktx`：刷新布局协程/Flow 扩展（已导入并迁移 `rules.keep`，在 Phase 3 Step 3.0 接入 `:app`）
- [x] `:web-core`：现代 WebView 与阅读模式核心模块（已导入、迁移 `rules.keep` 并接入 `:app`，供 `per.goweii.refactory.web.*` 使用；旧 `core/web` 及冗余 `readability4j`/`flexmark-all` 依赖已彻底清除）

---

## 三、Phase 0：构建基建与基础替换 ✅（已完成）

- [x] **Step 0.1 Gradle 与构建基建**：Kotlin DSL + `gradle/libs.versions.toml` + `build-logic`；AGP `9.5.3` / Gradle `9.6.0` / Kotlin `2.5.0` / JDK 17 / `minSdk = 24` / `compileSdk = 37`。
- [x] **Step 0.2 单模块整理与资源规范化**：完成主题/皮肤切换（DayNight + 5 套皮肤）、默认简体中文多语言规范化、AGP 9.3+ `src/main/keepRules/rules.keep` 迁移；彻底移除 ButterKnife 与 `dataBinding`，全量 ViewBinding。
- [x] **Step 0.3 彻底移除 `legacy-kapt`**：Room `2.8.5` 切换至 **KSP `2.3.16`**，Glide 使用原生 Java `annotationProcessor`（零 kapt），移除 `lifecycle-compiler`。
- [x] **Step 0.4 权限库现代化**：AnyPermission（9 文件）全量替换为 **XXPermissions `28.3`** + `DeviceCompat 2.6`。
- [x] **Step 0.5 生命周期与旧异步清理**：`@OnLifecycleEvent` → `DefaultLifecycleObserver`；`LocalBroadcastManager` → `LoginNotifier`（`SharedFlow` + `repeatOnLifecycle`）；`AsyncTask` → 协程。

---

## 四、Phase 1：依赖升级 + SDK 37 适配 + 死代码清理 + 自研模块导入 ✅（已完成）

- [x] **Step 1.1 依赖全面升级**
  - 完成 AndroidX 全系（`core 1.20.0`、`activity 1.13.1`、`fragment 1.9.2`、`appcompat 1.8.0`、`webkit 1.18.0`、`biometric 1.4.0`、`lifecycle 2.11.1`）、`okhttp 5.5.1`、`retrofit 3.0.0`、`kotlinx-serialization 1.13.0`、`bravh4 4.4.2`、`glide 5.0.10`、`gson 2.15.0`、`xlog 1.11.1`、`material 1.14.0` 等升级与 Version Catalog 统一管理。
- [x] **Step 1.2 `targetSdk = 37` 核验与 Edge-to-Edge 适配**
  - 完成 Android 14~17 运行态风险审计（`PendingIntent` 全量 `FLAG_IMMUTABLE`，无动态 `registerReceiver` 风险）。
  - 实现 `EdgeToEdgeUtils`，在 `BaseActivity` 中默认启用底部 `systemBars` 安全边距（保留原有 padding），`WebActivity` 与 `ScanActivity` 单独处理输入法或全屏控件。
- [x] **Step 1.3 清理 C 类零引用死代码工具类**
  - 删除 20 个经静态扫描 + 语义复核零引用的旧工具/模型文件（含 `CountDownTimer` 4 类、`DeviceIdUtils`/`DeviceUtils`、`NotificationHtmlParser`/`NotificationBean`、`MosaicUtils`/`WatermarkUtils`、`NotchScreenUtils`、`CaptureUtils`、`DoubleBackUtils`、`IOUtils`、`NetUtils`、`RegexUtils`、`ViewUtils`、`AnimatorListenerWrapper`、`KeyboardHelper`、`TaskQueen`）。
- [x] **Step 1.4 导入自研库模块并迁移 `rules.keep`**
  - 导入 `:refresh-layout-kernel`、`:refresh-layout-ktx`、`:web-core` 三个模块，对齐 `JavaVersion.VERSION_17`，并将三模块的旧 `.pro` 文件迁移为 AGP 9.3+ `src/main/keepRules/rules.keep`。

---

## 五、Phase 2：MVVM 底座 + 手动 DI + 新网络/认证层 + Jetpack App Startup ✅（已完成）

- [x] **Step 2.1 引入并修复 `per.goweii.refactory` 现代架构底座**
  - 完成 113 个 Kotlin 文件的包名迁移、缺失辅助类/Domain Model 补齐（`FlowExt`、`SharedPrefsHelper`、`ArticleModel`/`BannerModel`/`ChapterModel`/`PageModel`/`ReaderRuleModel`）、资源映射（`HostInterceptUtils` 复用 6 语言词条，`Material3WebThemeSource` 对接 DroidLab 5 套皮肤语义色）。
  - 完整就绪：`BaseActivity`/`BaseBindingActivity`/`BaseFragment`/`BaseBindingFragment`/`BaseDialogFragment`/`BaseBottomSheetDialogFragment`/`BaseViewModel`、`RetrofitClient`/`NetworkConfig`/`NetworkMonitor`/`TokenManager`、`WanApi`/`PoetryApi`/`TrendingApi`/`DeveloperApi` + 全套 `@Serializable` DTO + `WanMappers`、`AppEventBus`、`AppResult`、`AuthManager`（含生物识别）、`AppManager`/`ActivityStackManager`/`ProcessManager`、`web/wan` 适配层。
- [x] **Step 2.2 统一 `PersistentCookieJar`、边到边过渡策略与事件桥接**
  - 新旧网络层（`RetrofitClient` 与旧 `RxHttp`/`CookieUtils`/`WebHolder`）共用同一个自研纯 Kotlin `PersistentCookieJar`，**彻底移除 `franmontiel/PersistentCookieJar` 依赖**。
  - `refactory/base/BaseActivity` 默认接入 `SkinManager` 主题覆盖并开启边到边，系统栏适配由 `EdgeToEdgeUtils` 和顶栏容器共同完成；新增 `LegacyEventBridge` 在过渡期内将 `AppEventBus` 关键事件同步至旧 EventBus / `LoginNotifier`。
- [x] **Step 2.3 轻量手动 DI 容器（`AppContainer`）与 Room `Flow` 仓库**
  - 新增 `per/goweii/refactory/di/AppContainer.kt` 与 `ViewModelFactoryExt.kt`，挂接于 `WanApp.getAppContainer()`，零反射统一装配网络、认证、Repository 与阅读器依赖。
  - 为 `ReadLaterDao` / `ReadRecordDao` 补齐 `Flow` 响应式查询，新增 `ReadLaterRepository` / `ReadRecordRepository`。
- [x] **Step 2.4 初始化全面迁移至 Jetpack App Startup**
  - 建立 6 节点拓扑初始化 DAG（`LoggerInitializer` → `AppLifecycleInitializer` / `NetworkMonitorInitializer` → `NetworkInitializer` → `LegacyInfraInitializer` → `AppStartupInitializer`），统一在 `AndroidManifest.xml` 中注册 `InitializationProvider`（兼顾 `:error_activity` 辅助进程）。
  - 删除旧 `InitTaskRunner` / `InitTasks.kt` / `InitTask.kt`，并通过全量编译验证。

---

## 六、Phase 3：本地刷新库切换 + 单模块全链路试点（`feature/question` + BRVAH 4 公共文章组件）✅（已完成）

> **目标**：先将刷新组件切换为本地 `:refresh-layout-kernel` + `:refresh-layout-ktx` 并沉淀保留现有样式的统一刷新/加载更多底座，再以最小纯 Kotlin 模块（`feature/question`，4 个文件、1 个 Presenter）跑通完整新架构样板与全项目复用的 **BRVAH 4** 文章列表组件。

- [x] **Step 3.0 接入本地刷新库（`:refresh-layout-kernel` + `:refresh-layout-ktx`）并保留当前样式**
  - 在 `app/build.gradle.kts` 移除 `libs.bundles.smart.refresh`，接入 `project(":refresh-layout-kernel")` 与 `project(":refresh-layout-ktx")`，同步清理 `gradle/libs.versions.toml` 中的远程 `smart-refresh-*` 坐标与 bundle。
  - **保持当前刷新头样式不变**：调整 `ShiciRefreshHeader.java`，将原远程 `refresh-header-classics` 的 `ArrowDrawable` / `ProgressDrawable` 替换为本地同等视觉实现，不改变现有布局（`layout_shici_refresh_header.xml`）、诗词文案与主题着色。
  - **新增保留当前样式的加载更多底栏**：参考 `F:\AndroidProj\WanAndroid` 中 `WanRefreshFooter.kt` 的状态机与失败点击重试逻辑，但**视觉严格对齐 DroidLab 现有 `layout_brvah_load_more.xml`**（高度 `@dimen/button_height`、`progressBarStyleSmall`、`TextAppearance.DroidLab.Label.Muted`、`?android:attr/colorBackground` 及已有的 6 语言词条），实现通用 `RefreshFooter`（如 `DroidLabRefreshFooter`）。
  - 在 Jetpack App Startup DAG 中拆分/完善 `RefreshLayoutInitializer`（参考 `WanAndroid`），全局注册 `ShiciRefreshHeader` 与 `DroidLabRefreshFooter`（注意不破坏尚未迁移的旧页面默认 `enableLoadMore = false` 行为）。
  - 适配本地 Kotlin `OnMultiListener` 的非空签名（修复 `SimpleOnMultiListener.java`、`BookFragment.kt`、`BookmarkFragment.kt` 等，并验证现有旧页面编译与下拉/二楼交互正常）。
- [x] **Step 3.1 问答仓库、共享收藏能力与双向事件桥接**
  - 在 `per.goweii.refactory.data.repository` 中新增 `ArticleRepository`（复用 `WanApi.getWendaList` / `collectArticle` / `uncollectArticle` + `AppEventBus.tryPost(AppEvent.ArticleCollectChanged)`），纳入 `AppContainer`。
  - 升级 `LegacyEventBridge` 为**双向桥接**（增加防循环重入保护）：同时监听旧 EventBus 的 `CollectionEvent` / `LoginEvent` 转发给 `AppEventBus`，确保旧页面（`ArticleActivity` / `HomeFragment` / `AuthActivity`）中的收藏与登录变更能实时同步到新 MVVM 页面。
- [x] **Step 3.2 BRVAH 4 公共文章列表适配器**
  - 新增基于 `com.chad.library.adapter4.BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<RvItemArticleBinding>>`（内置 `DiffUtil.ItemCallback<ArticleModel>` 与收藏局部 Payload）的公共 `ArticleListAdapter`。
  - **严格保留现有 `rv_item_article.xml` 样式与点击交互**（为 `UrlOpenUtils` 补 `with(ArticleModel)` 重载）；**不包含 BRVAH 加载更多**（加载更多统一交由 `SmartRefreshLayout` 承担）。
  - 与旧 BRVAH 2 `ArticleAdapter.java` 包名天然隔离并存，供后续 6+ 个文章列表页直接复用。
- [x] **Step 3.3 重构 `feature/question`**
  - 新增 `QuestionUiState` + `QuestionViewModel`（继承 `BaseViewModel`，`StateFlow` 驱动列表/首屏加载/刷新/分页/局部收藏更新，订阅 `AppEventBus` 的 `ArticleCollectChanged` & `AuthStateChanged`）。
  - 改造 `QuestionFragment` 继承 `BaseBindingFragment<FragmentQuestionBinding>`，保留 `@JvmStatic fun create()` 与 `RvScrollTopUtils.ScrollTop` 实现，使用 `collectWhenStarted` + `ArticleListAdapter`。
  - **刷新与加载更多全面接入本地 `SmartRefreshLayout` + `:refresh-layout-ktx`**（参考 `WanAndroid` 结合 `bindPageRequests` 或状态对账模式），由 `MainFragment` 统一为分页控件预留底栏高度。
  - 删除 `QuestionPresenter.kt`、`QuestionView.kt`、`QuestionRequest.kt`。
- [x] **Step 3.4 试点验收**：补齐 `ShiciRefreshHeader` 刷新中旋转动画（`ShiciProgressDrawable`）并对齐 `QuestionUiState` 架构设计；`:app:assemblePerDebug`、`comDebug` 全量编译与单元测试（`RefreshLayoutTest`、`LegacyEventBridgeTest`、`QuestionViewModelTest`、`QuestionTabSmokeTest` 等）全部通过，并已完成装机运行验证。

---

## 七、Phase 4：按业务模块 3 波次渐进迁移（+ B 类辅助类淘汰）🔄（进行中）

> 每完成 1~2 个 Step 即执行全量编译与冒烟验证，确保随时可回滚、零积压风险。

### Wave 1：中小型独立模块（共 ~48 文件）✅（已完成）
- [x] **Step 4.1 `feature/navigation`**（6 Java 文件，1 Presenter）：新增 `NaviModel`、`NavigationRepository`、`PageViewState`、`NaviUiState`、`NaviViewModel`、BRVAH 4 `NaviAdapter` 与 Kotlin `NaviFragment`；清理旧 MVP 文件/空目录与 `WanApi.getNaviList`/`WanCache.NAVI_LIST`，补齐 `NaviViewModelTest`。
- [x] **Step 4.2 `feature/wxarticle`**（7 Java 文件，2 Presenters）：新增 `WxArticleRepository`、`WxViewModel`（含父子 Tab 置顶信号替代 `ScrollTopEvent`）、`WxArticleViewModel`（1-based 分页 + `AppEventBus` 同步）与 Kotlin `WxFragment` / `WxArticleFragment`（复用 BRVAH 4 `ArticleListAdapter` + 本地刷新分页）；清理旧 MVP 文件/空目录与 `WanApi`/`WanCache` 冗余项，补齐 `WxViewModelTest`。
- [x] **Step 4.3 `feature/project`**（7 Java 文件，2 Presenters）：沉淀通用 `PagedArticleViewModel`（统一兼容 0-based / 1-based 分页），新增 `ProjectRepository`、`ProjectViewModel`、`ProjectArticleViewModel` 与 Kotlin `ProjectFragment` / `ProjectArticleFragment`（复用 BRVAH 4 `ArticleListAdapter` + 本地刷新分页）；清理旧 MVP 文件/空目录与 `WanApi`/`WanCache` 冗余项，补齐 `ProjectViewModelTest`。
- [x] **Step 4.4 `feature/knowledge`**（10 Java 文件，2 Presenters）：新增 `KnowledgeRepository`、`KnowledgeViewModel`、`KnowledgeArticleHostViewModel`、`KnowledgeArticleViewModel`（0-based 分页复用 `PagedArticleViewModel`）、BRVAH 4 `KnowledgeAdapter` 与 Kotlin `KnowledgeFragment` / `KnowledgeArticleActivity` / `KnowledgeArticleFragment`；清理 10 个旧 Java 文件与 3 个空目录及 `WanApi.getKnowledgeList`/`WanCache.KNOWLEDGE_LIST`，补齐 `KnowledgeViewModelTest`。
- [x] **Step 4.5 `feature/book`**（9 文件）：直接复用 `AppContainer.tutorialRepository` 与 `readRecordRepository`（Room `Flow` 实时回显学习进度替代 `ReadRecord*Event`），新增 `BookViewModel`、`BookDetailsViewModel`、BRVAH 4 `BookAdapter`/`BookChapterAdapter`，改造 `BookFragment`（保留二楼上拉关闭手势）与 `BookDetailsActivity`（接入本地刷新分页）；清理 7 个旧文件与 2 个空目录及 `WanApi`/`WanCache` 冗余项，补齐 `BookViewModelTest`。
- [x] **Step 4.6 `feature/explore`**（9 文件，1 Presenter）：对齐 `ApiHosts.TRENDING_BASE_URL` 至 `https://orz.ai/api/v1/`，新增 `DailyNewsModel`、`ExploreRepository`（注册至 `AppContainer`）、`ExploreUiState`、`ExploreViewModel`（平台切换自动取消旧平台在途请求防错位）、BRVAH 4 `DailyNewsAdapter` / `DailyNewsPlatformAdapter` 并重构 `ExploreFragment`（接入本地刷新 + `bindPageRequests`，保留 `DailyNewsPlatform` 偏好兼容与原版弹窗样式）；删除 7 个旧文件及 `WanApi`/`RxHttpRequestSetting`/`WanCache` 冗余项，补齐 `ExploreViewModelTest`。

### Wave 2：核心账号与首页模块（共 ~35 文件）✅（已完成）
- [x] **Step 4.7 `feature/login`**（16 文件，4 Presenters）：全面接入 `AppContainer.authManager`（含 Keystore AES-GCM 硬件生物识别绑定与快捷登录），新增 `AuthHostViewModel` / `LoginViewModel` / `RegisterViewModel` 并重写 Kotlin `AuthActivity` / `QuickLoginActivity` / `LoginFragment` / `RegisterFragment`（完整保留原版视差/Logo 眼睛动画与多语言校验）；升级 `LegacyEventBridge` 与 `UserUtils.syncLogin` 实现过渡期新旧登录/退出双向状态同步；删除 14 个旧 MVP/Request/LoginBean 文件及旧 `core/biometric`（2 文件 + 3 个空目录）与 `WanApi.login`/`register`，补齐 `LoginViewModelTest`。
- [x] **Step 4.8a `feature/home`（搜索 & 用户主页）**：新增 `HotKeyModel`、`UserPageModel`、`SearchHistoryStore`（`kotlinx.serialization` 兼容原 `search_history` SP）、`SearchRepository`、`UserPageRepository`（注册至 `AppContainer`），扩展 `PagedArticleViewModel` 支持关键词重置；新增 `SearchViewModel`、`SearchResultViewModel`、`UserPageViewModel` 及 BRVAH 4 `HotKeyAdapter` / `SearchHistoryAdapter`，重写 Kotlin `SearchActivity` / `SearchHistoryFragment` / `SearchResultFragment` / `UserPageActivity`（接入 `ArticleListAdapter` + 本地刷新分页，完整保留流式删除动效、视差模糊背景与玩口令分享）。
- [x] **Step 4.8b `feature/home`（首页主视图）**：新增 `HomeViewModel`（直接复用 `AppContainer.homeRepository` 并发加载双源 Banner / 置顶文章 / 0-based 文章分页）与 `HomeBannerHeaderAdapter`（搭配 `ConcatAdapter` + `ArticleListAdapter`），重写 Kotlin `HomeFragment`（完整保留二楼教程抽屉、诗词刷新头、远程顶栏皮肤配置、底部导航安全边距与 `AppEventBus` 跨页同步，通过 `LegacyEventBridge` 过渡期桥接旧事件）；删除 17 个旧文件（含 `SearchHistoryUtils`）及 `WanApi`/`WanCache`/`MainRequest` 冗余项（保留仍被 `feature/main` 引用的 `ImageBean`/`WebDialogPresenter`/`WebDialogView`），补齐 `HomeViewModelTest`。

### Wave 3：大型综合模块（共 ~144 文件，7 个独立子步）✅（已完成）
- [x] **Step 4.9 `feature/mine` 批次 A（个人主页 & 积分）**：扩展 `MineRepository` 补齐个人积分/积分明细/排行榜接口并新增 `CoinRecordModel`，新增 `MineViewModel` / `CoinViewModel` / `CoinRankViewModel` 与 BRVAH 4 `CoinRecordAdapter` / `CoinRankAdapter`（保留前三名奖牌与进度条动画），重写 Kotlin `MineFragment` / `UserInfoActivity` / `CoinActivity` / `CoinRankActivity`（接入 `AuthManager.authState` 与本地刷新分页，经 `LegacyEventBridge` 桥接 `MessageCountEvent`/`MessageUpdateEvent`）；删除 16 个旧文件及 `feature/mine/contract/` 空目录与 `WanApi`/`MineRequest` 冗余项，补齐 `MineViewModelTest`。
- [x] **Step 4.10 `feature/mine` 批次 B（收藏 & 我的分享）**：新增 `CollectedArticleModel`/`CollectWebsiteModel`、`CollectionRepository`（注册至 `AppContainer`）并在 `ArticleListAdapter` 抽出公共 `bindArticleCard` 复用；新增 `CollectionArticleViewModel` / `CollectionLinkViewModel` / `MineShareViewModel` 及 BRVAH 4 `CollectedArticleAdapter` / `CollectionLinkAdapter` / `MineShareArticleAdapter`（`SwipeLayout` 监听改在 `onCreateViewHolder` 一次性绑定杜绝复用泄漏），重写 Kotlin `CollectionActivity` / `CollectionArticleFragment` / `CollectionLinkFragment` / `EditCollectLinkDialog` / `MineShareActivity` 并接入本地刷新分页与 `AppEventBus`（含 `WebsiteCollectChanged`/`ArticleShared`/`ArticleDeleted` 桥接）；删除 14 个旧文件（含 `UserPageBean`）及 `WanApi`/`WanCache`/`MineRequest` 冗余项，补齐 `CollectionViewModelTest`。
- [x] **Step 4.11 `feature/mine` 批次 C（阅读记录 & 稍后阅读 & 站内消息）**：扩展 `WanApi.kt` 新增 `deleteMessage` 并新增 `MessageModel` / `MessageRepository`（注册至 `AppContainer`，自动广播 `MessageUnreadUpdated` / `MessageDeleted`）；新增 `ReadLaterViewModel` / `ReadRecordViewModel`（直接响应式订阅 Room `ReadLaterRepository.observeAll()` / `ReadRecordRepository.observeAll()` Flow）与 1-based 分页共享 `MessageListViewModel`；新增 BRVAH 4 `ReadLaterAdapter` / `ReadRecordAdapter` / `MessageUnreadAdapter` / `MessageReadedAdapter`（单实例 `SwipeListener` 防泄漏），重写 Kotlin `ReadLaterActivity` / `ReadRecordActivity` / `MessageActivity` / `MessageUnreadFragment` / `MessageReadedFragment`；删除 18 个旧文件（含 `ReadRecordExecutor` 与 4 个旧消息/阅读记录 Event，`ReadLaterExecutor`/`DbExecutor` 暂保留至 Step 4.15 清理 `WebDialogPresenter`）及 `WanApi`/`MineRequest`/`LegacyEventBridge` 冗余项，补齐 `ReadAndMessageViewModelTest`。
- [x] **Step 4.12 `feature/mine` 批次 D（设置 & 关于 & 拦截配置 & 语言）**：新增 `DeveloperConfigRepository`（封装全部 `DeveloperApi` 静态配置接口并注册至 `AppContainer`）、`SettingViewModel`（接入 `AuthManager.logout()` 与协程磁盘缓存统计/清理）、`AboutViewModel`（正式版/内测版更新检测与分享）、`AboutMeViewModel` 及 BRVAH 4 `LanguageAdapter` / `HostInterruptAdapter`（含 `ConcatAdapter` 页脚）/ `OpenAdapter`；重写 Kotlin `SettingActivity` / `AiSettingActivity` / `AboutActivity` / `AboutMeActivity` / `OpenActivity` / `LanguageActivity` / `HostInterruptActivity` / `HostBlackFragment` / `HostWhiteFragment` 与 `AddHostDialog` / `InfoEditDialog`；删除 21 个旧文件（含 `MineRequest.java`）及 `feature/mine/presenter/` / `feature/mine/view/` 空目录与 `WanApi`/`WanCache` 冗余项，至此 **`feature/mine` 全量迁移完毕**，补齐 `SettingAndAboutViewModelTest`。
- [x] **Step 4.13 `feature/main` 批次 A（主框架 & 广场 & 书签 & 发布分享）**：扩展 `ArticleRepository`（`getSquareArticles` / `shareArticle`）与 `PagedArticleViewModel.removeArticleById`，新增 `MainViewModel`（统一承接远程首页/灰化配置、广告弹窗、正式/内测更新及 `ReadLaterRepository.getLately(1)`）、`UserArticleViewModel`、`BookmarkViewModel`（Room `Flow`）、`ShareArticleViewModel` 与 BRVAH 4 `BookmarkAdapter` / Kotlin `MainTabAdapter`；重写 Kotlin `MainActivity`（`open class` 兼容 `MainActivities` 图标别名，保留 `PredefinedTaskQueen` 编排与 `AppEventBus` 派发）/ `MainFragment`（响应 `MessageUnreadCountChanged` 与 `HomeSettingChanged.showQaChanged`）/ `KnowledgeNavigationFragment` / `UserArticleFragment`（接入 `ArticleListAdapter` + 本地刷新分页 + 浮层底栏 Insets）/ `BookmarkFragment` / `ShareArticleActivity` / `ArticleListActivity`；同步 `BookFragment` 切至 `AppEventBus`，大幅瘦身 `LegacyEventBridge`（仅留收藏/登录兼容 `WebDialog`）并删除 25 个旧文件（含 8 个旧 EventBus 事件类）及 `feature/main/contract/` 空目录与 `MainRequest`/`WanApi`/`WanCache` 冗余项，补齐 `MainBatchAViewModelTest`。
- [x] **Step 4.14 `feature/main` 批次 B（文章阅读 & WebView — 老版 UI 外壳 + `:web-core` 新内核 + 彻底清除旧 `core/web`）**：
  - [WebActivity](app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt) & [WebViewModel](app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt)：保留老版 UI 外壳，底层全面切换至 `:web-core` `WebPageHost` + `WanNavigationPolicy` + `WanCookieBridge` + `Material3WebThemeSource`；新增地址栏与 `WebMenuDialog` 阅读模式双向开关（支持从阅读页切回防叠栈）、修复「回到首页」逻辑与反馈、将「回到顶部」升级为平滑滚动（兼容 SPA 内部滚动容器与原生动画兜底）。
  - [ReaderActivity](app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt) & [ReaderViewModel](app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt)：以自研零依赖 `WebViewFooterLayout` 替代 `ConsecutiveScrollerLayout` 保留底部 Banner，补齐 5 套皮肤 + 日/夜主题 WCAG 对比度适配、问答专属渐进式阅读模式（独立于 `:web-core` 放在 App 层 `reader/discussion/`，支持局部重试、回答数追踪与回答 ID 锚点恢复）、掘金 `/post/` 首次打开 DOM 正文恢复与会话隔离缓存落盘，以及 50+ 项 JVM 单元测试保护。
  - **包结构收口与旧 `core/web` 彻底退场**：优化 `per.goweii.refactory.web` 分包（`policy/`、`reader/`、`reader/discussion/`、`reader/rules/`、`reader/site/`、`state/`、`theme/`）；将 `WebContainer` 迁至 `per.goweii.wanandroid.widget`，将 `HostInterceptUtils`、`TtsPlayable`、`ShareArticleActivity`、`WebDialogPagerAdapter` 全部迁离旧实现，移除废弃 `ReadingModeManager`/`HtmlCacheManager` 预加载，彻底删除全部 22 个旧 `core/web` 文件及无用的 `readability4j` / `flexmark-all` 依赖。
- [x] **Step 4.15 `feature/main` 批次 C（启动 & 路由 & 下载 & 扫码 & 退役辅助类清理）**：
  - 重写 Kotlin `SplashActivity`、`RouterActivity`（`lifecycleScope` 协程替代 `Handler` 轮询）、`InstallApkActivity`、`BringToFrontActivity`，全面迁离旧 `core/base/BaseActivity.java`。
  - 重构 `ScanActivity` 继承 `BaseBindingActivity`，使用 Activity Result `PickVisualMedia` 替换旧 `PictureSelector` 与存储权限申请，删除 `ScanPresenter` / `ScanView` / `PictureSelector` 及空目录。
  - 新增纯 OkHttp 5 + 协程流式下载器 `ApkDownloader`（注册至 `AppContainer`，支持 `.part` 原子写入、取消同步中断、进度与网速计算、主备链接重试），重写 `DownloadDialog` 彻底摆脱 `RxDownload`。
  - 重写 Kotlin `WebDialog` 直接接入 `AppContainer.readLaterRepository` 与 `articleRepository`，彻底删除 `WebDialogPresenter` / `WebDialogView` / `ReadLaterExecutor` / `DbExecutor` 及 5 个空目录；同步清理退役 B 类辅助类与旧模型（`RvConfigUtils`、`ArticleDiffCallback`、`SmartRefreshUtils`、`BravhLoadMoreView`、`ArticleAdapter`、`NativeAdBean`、`CoinInfoBean`、`CollectArticleEntity`、`CollectionLinkBean`、`ListBean`）及 `MainRequest`/`WanApi` 冗余项，补齐 `ApkDownloaderAndRouterTest`。

---

## 八、Phase 5：图片库独立专场迁移（Glide → Coil 3）✅（已完成）

> **目标**：与核心业务重构解耦，逐场景真机排查并彻底解决 Coil 3 运行问题后再移除 Glide。

- [x] **Step 5.1**：引入 `coil`、`coil-network-okhttp`、`coil-gif`（锁定 `3.6.3` 匹配 `compileSdk = 37` / `android-37.0`，避免 `3.7.0` 要求 `37.1`），新增 `per/goweii/refactory/image/`（`ImageProgressInterceptor`、`CoilBlurTransformation`、`CoilScaleDownTransformation`、`CoilImageLoaderHelper`）与 `CoilInitializer` 接入 Jetpack App Startup DAG，共享 `RetrofitClient.getSharedOkHttpClient()`，配置 25% `MemoryCache` + 100MB `DiskCache`（`cacheDir/image_cache`）+ `AnimatedImageDecoder`/`GifDecoder`，并**全局启用 `.allowHardware(false)`** 彻底解决旧版 View / `Banner` / `AnyLayer` / `CircleImageView` 软渲染画布下 `Software rendering doesn't support hardware bitmaps` 闪退。
- [x] **Step 5.2**：全量迁移 9 处图片调用点（`ImageLoader.kt`、`ArticleListAdapter`、`HomeFragment`、`AboutMeActivity`、`AdvertDialog`、`ArticleShareDialog`、`ImagePreviewDialog`、`ImagePreviewActivity`、`TtsNotification`（移除对缓存位图的手动 `recycle()` 并改由 `Disposable.dispose()` 管理））；补齐 `ImageProgressInterceptorTest`（总计 **22 suites / 93 tests** 全绿），并在真机（Xiaomi M2007J3SC）验证启动页、隐私政策模糊弹窗、首页 Banner/列表、关于作者头像与全屏高斯模糊背景均正常渲染无报错。
- [x] **Step 5.3**：彻底删除 `app/src/main/java/per/goweii/wanandroid/core/glide/`、`utils/ImageLoader.java` 及 `glide` / `glide-compiler` / `glide-okhttp3` 依赖。

---

## 九、Phase 6：旧框架退场、包结构收口、去 Jetifier 与单元测试 🔄（Step 6.1、6.2 已完成）

- [x] **Step 6.1 清除全部退役框架与依赖**
  - 将最后残余调用全面迁至新架构：`ShiciRefreshHolder` → `PoetryRepository`、`RecommendManager` → `DeveloperConfigRepository`、`ListDialog` → BRVAH 4、`UserUtils` → 直接代理 `AuthManager`、`AiClient`/`ConfigUtils`/`SettingUtils`（`HostEntityCodec`）→ `kotlinx.serialization`、`ArticleRepository` & `AppStartupInitializer` → `AppEventBus` 直连；清理 `BaseApp.java` 废弃 `RxJavaPlugins` 回调与 8 个 POJO 的 `BaseBean`/`BaseEntity` 继承；同步更新 `androidTest`（`QuestionTabSmokeTest`/`QuestionViewModelTest`）。
  - 彻底删除 `core/mvp/`、`core/surface/`、旧 `BaseActivity.java` / `BaseFragment.java` / `BasePresenter.java` / `BaseView.java` / `BaseEntity.java`、旧 `data/remote/`（`WanApi.java` / `BaseRequest.java` / `WanCache.java` / `RxHttpRequestSetting.java` 等 10 文件）、`MainRequest.java`、`wanandroid/event/`、`LegacyEventBridge.kt`、`LegacyEventBridgeTest.kt`、`JsonFormatUtils.kt`、`UserEntity.kt` 及无引用旧 Bean 与空目录。
  - 从 `gradle/libs.versions.toml` 与 `app/build.gradle.kts` 彻底移除 `rxhttp`、`bravh`（v2）、`eventbus`、`gson`、`lazyfragment`、`disklrucache` 6 项退役依赖，单测（21 suites / 91 tests）与 `compilePerDebugAndroidTestKotlin` 均通过。
- [x] **Step 6.2 包名统一收口 & D 类工具类 Kotlin 扩展化**（包名收口 ✅ / 弃用清理 ✅ / D 类纯函数工具 ✅）
  - 已完成口令与激活码模块（`core/cdkey` + `core/wanpwd` + `CopiedTextProcessor`）迁移至 `domain.activation` / `domain.passcode`（接入 `AppContainer` 与 `AppStartupInitializer` 的 `PasscodeNavigator`，删除旧 `core/cdkey`、`core/wanpwd` 目录及 11 个 Java 文件，补齐纯 JVM 单元测试）。
  - ✅ **包名统一收口**：将原 `per.goweii.refactory.*`（173 个主源码文件 + 8 个测试文件）按同名子包全量并入 `per.goweii.wanandroid.*`（`base`/`data`/`domain`/`network`/`auth`/`di`/`event`/`ext`/`image`/`log`/`result`/`runtime`/`startup`/`storage`/`ui`/`web`/`download`），同步重写全部 `package`/`import`/全限定名引用与 `AndroidManifest.xml` 的 `AppStartupInitializer` 注册；零包冲突、零空目录，`refactory` 包层级彻底退场。修复 `ArticleCollectStoreTest` 测试隔离（Repository 改用本地 `FlowEventBus`，避免全局总线泄漏订阅者在无 `Dispatchers.setMain` 时触发 `DispatchException`）。
  - ✅ **源码弃用警告清理**：`RecreateAnimActivity` 改用 `drawToBitmap()` 替代废弃 `drawingCache`、`overrideActivityTransition`（API 34+）兼容替代 `overridePendingTransition`；`CrashActivity` 改用 `IntentCompat.getSerializableExtra` 与 `Char.code`；`MagicIndicatorUtils` 改用 `HtmlCompat.fromHtml`；`SPUtils` 移除废弃 `android.preference.PreferenceManager`；`UpdateUtils`/`ADUtils` 以 `Calendar` 替代废弃 `Date.getYear/getMonth/getDay`；`EditTextUtils` 改用 `ContextCompat.getDrawable` 与 `PorterDuffColorFilter`；删除零引用 `DisplayInfoUtils.getAppUsableScreenSize`；`SettingActivity` 补 `when` null 分支；`ToastMaker.showShort(resId)` 调用点改 `getString`；`BiometricCryptoEngine.deleteKey` 改 try/catch。Kotlin 与 Java 弃用告警全部清零。
  - ✅ **D 类稳定纯函数工具类 Kotlin 扩展化（三批共 9 个）**：首批 `StringUtils.removeAllBank` → `String?.removeAllBank(count)`、`MD5Coder.encode` → `String.md5()`（清理 4 个零引用重载）、`RandomUtils.randomLetter` → `Int.randomLetter()`；第二批 `CopyUtils.copyText` → 顶层 `copyText(CharSequence)`（改用 `ClipData` 替代废弃 `setText`）、`IntentUtils.openBrowser` → `Context.openBrowser`、`ShareUtils.shareBitmap/shareLink` → `Context.shareBitmap/shareLink`、`AppOpenUtils.*` → `Context.openQQChat/openZFBScan/openWechatQRCode/joinQQGroup` 等扩展；第三批 `UriUtils.getFileUri` → `File.getFileUri()`、`ColorUtils.changingColor` → `Int.changingColor`（清理零引用 `alphaColor`），并修复 `AnimatorUtils` 废弃 `BigDecimal.ROUND_DOWN`（改 `RoundingMode.DOWN`）。累计删除 9 个旧 Java 文件、更新全部调用点，Kotlin/Java 编译零告警。剩余 `core/util` 多为有状态/Android 重度辅助类（`SPUtils`/`DisplayInfoUtils`/`ResUtils`/`AppInfoUtils`/`FileUtils`/`CacheUtils`/`BitmapUtils`/`BitmapProcessor`/`FastBlur`/`AnimatorUtils`/`EditTextUtils`/`InputMethodUtils`/`SoftInputHelper`/`ClickHelper`/`listener`/`timer` 等），不属于 D 类纯函数范畴。
  - ✅ **工具类全面 Kotlin 化（应用户要求，超出 D 类范畴）**：将 `core/util/**` 与 `utils/**` 下全部剩余 Java 工具类忠实转为 Kotlin（5 批提交）：基础静态工具 `Utils`/`ResUtils`/`AppInfoUtils`/`LogUtils`/`DebugUtils`；存储/显示/文件 `SPUtils`/`DisplayInfoUtils`/`FileUtils`/`CacheUtils`；输入/视图/动画 `ClickHelper`/`InputMethodUtils`/`SoftInputHelper`/`EditTextUtils`/`AnimatorUtils`；位图 `BitmapUtils`/`BitmapProcessor`/`FastBlur`；`listener`/`timer` 与 utils 包 `SettingUtils`/`UpdateUtils`/`ADUtils`/`GuideSPUtils`/`MagicIndicatorUtils`/`RvScrollTopUtils`。静态工具用 `object` + `@JvmStatic`、单例用 companion `getInstance()`、SAM 接口用 `fun interface`（Void 无参回调改 `SimpleCallback<Void?>`）、设置类以 Kotlin 属性兼容 Java getter/setter，公共 API 与行为保持不变。`core/util` 与 `utils` 包已无 Java 文件。
  - ✅ **旧 AppLike 生命周期体系退场（额外清理）**：`AppLike`/`BaseAppLike`/`App`/`BaseApp` 为旧 Application 代理扩展体系（`APP_LIKE_LIST` 从未注册任何实现，纯死代码），且 `App` 的 Activity 跟踪 / 前后台判断已由 `ActivityStackManager` / `AppManager` 取代。删除上述 4 类及死代码 `CoreInit`；`WanApp` 改为 Kotlin 直接继承 `Application`（保留 `appContainer`）；5 处 `WanApp.*` 静态调用迁至 `ActivityStackManager`（新增 `recreateAllExcept`）与 `ProcessManager`；`core/base` 目录删除。单测全绿、`compilePerDebugAndroidTestKotlin` 通过。
  - ✅ **残留 Bean / Entity 清零与 6 大顶层分包整理**：
    - 清理全部 10 个残留 Bean / Entity：`UpdateBean`、`ChapterBean`、`ArticleBean`、`RecommendBean`、`AdvertBean`、`ImageBean` 分别替换为已有 `AppVersionDto` / `ChapterModel` / `ArticleModel` / `RecommendDto` / `AdvertDto` 并删除（移除 `AdvertDialog` 视差多图死分支与 `toLegacyAdvertBean()`/`toLegacyBean()` 冗余映射）；`ConfigBean` → `@Serializable data class AppAppearanceConfig`、`DateRangeEntity` → `data class DateRange`、`TabEntity` → `data class MainTabItem`、`HostEntity` → `@Serializable class InterceptHost`（配套 `InterceptHostCodec`，消除 `ConfigSnapshot`/`HostDto` 包装并保持旧 SP JSON 兼容）。
    - 将 22 个碎片顶层包彻底收口为 **`app` / `core` / `data` / `domain` / `ui` / `feature`** 6 大清晰顶层分层（迁移 168 个源码/测试文件、同步 57 个 XML 布局控件包名及 `AndroidManifest.xml`；合并 `core/util/ext/ViewExt.kt` 至 `core/ext/ViewExt.kt`、`common/Config` & `Constant` 转 Kotlin 迁入 `app/`、删除零引用 `core/common/*` 与 `CoreInit`；消除 `utils/` 与 `core/util/`、`widget/` 与 `core/ui/widget/` 三处分散重叠）。
  - ✅ **零引用旧控件死代码清理**：删除 7 个零引用 Java 自定义 View（`MoveCircleNavigator` / `ScaleCircleNavigator` / `EmailInputView` / `NoScrollViewPager` / `SignatureEditText` / `UserNameEditText` / `ColorCircleBackgroundView`，并从 `attrs.xml` 删除 `ColorCircleBackgroundView` 的 `declare-styleable` 及 5 个 `ccbv_color*` 属性）；删除死链 `ImageListPreviewDialog.kt` → `dialog_image_list_preview.xml` → `MultiTouchViewPager.java`。剩余 Java 文件 23 → 15；单测 112 用例全绿 + `compilePerDebugAndroidTestKotlin` 通过。
  - ✅ **第二条零引用预览死链清理**：删除 `ImagePreviewDialog.kt`、`ImageMenuDialog.kt`、`ImagePreviewView.kt`、`ImagePreviewContainer.kt` 与 `dialog_image_preview.xml`、`dialog_image_menu.xml`（共 6 文件，链内互引、链外 0 引用）；112 单测全绿、androidTest 编译通过。
  - ✅ **剩余 Java 文件 Kotlin 化（第一批）**：`core/l10n/L10nManager.java` → Kotlin `object`（@JvmStatic 兼容）；3 个 Pager Adapter（`FixedFragmentPagerAdapter` / `MultiFragmentPagerAdapter` / `TabFragmentPagerAdapter`，仍继承已废弃的 `FragmentPagerAdapter`/`FragmentStatePagerAdapter`，加 `@Suppress("DEPRECATION")` 保持原行为）→ Kotlin，嵌套 `Page` / `FragmentCreator` / `TabAdapter` / `PageTitle` API 保持。Java 文件 15 → 11。
- [x] **Step 6.3 老旧 UI 库治理、全面边到边与去 Jetifier（可选进阶，适配 AGP 10）**
  - 已将标题栏迁移到 `TitleBar 11.0` 和自定义布局，并**彻底移除 `AnyLayer` 依赖**：全部底部/全屏/居中弹窗迁移至 `BaseBindingBottomSheetDialogFragment` / `BaseBindingDialogFragment`，Popup/顶部通知改用原生 `PopupWindow` 与窗口浮层，`ToastMaker` 改用前台栈顶浮层 + 原生 Toast 回退，自研 `MaxSizeFrameLayout` 替换 XML 控件。
  - 已**彻底移除 `com.daimajia.swipelayout` 依赖**：新增基于 `androidx.customview` `ViewDragHelper` 的 Kotlin 自研 `NestedSwipeLayout` + `SwipeGroup` 替换 5 处列表侧滑项（保留 `rv_item_collection_link` 行间距、方向过滤不劫持 `ViewPager`/`SwipeBack`、单开互斥与复用安全复位），新增 `VerticalTwoPageLayout` 替换 `AboutMeActivity` 底部二屏推拉；删除旧 `NestedSwipeLayout.java` 并补齐单测/布局测试。
  - 已将全仓 `ViewPager` 全面迁移至 **`ViewPager2`**（显式引入 `androidx-viewpager2`）：新增官方增强版 `NestedScrollableHost` 解决多级同向嵌套滑动冲突（`MainActivity` ↔ `MainFragment` ↔ `KnowledgeNavigationFragment`、`Project`/`Wx`、首页 `Banner`、`WebDialog` 内 `WebView`），新增 `ViewPager2Ext` 解决内部 `RecyclerView` 灵敏度过高与 `overScrollMode` 失效问题；4 个适配器全部升级为 `FragmentStateAdapter` / `RecyclerView.Adapter`（带稳定 `itemId` 与 `containsItem` 支持动态增删 Tab），`MagicIndicatorUtils` 改用 `OnPageChangeCallback` 桥接，14 个子 Fragment 懒加载从 `setMenuVisibility` 迁至 `ViewPager2` 官方 `onResume()` 生命周期。
  - 已**升级 Banner 1.4.10 → `io.github.youth5201314:banner:2.2.3`**：`HomeBannerHeaderAdapter` 重写为 `BannerImageAdapter`（继续用 Coil `ImageLoader.banner`），以底部 40dp 半透明标题栏 + 白色标题 + 右侧 `CircleIndicator` 还原旧版 `CIRCLE_INDICATOR_TITLE_INSIDE` 样式与 5 秒轮播；`NestedScrollableHost` 改读 `Banner.viewPager2`（旧 `bannerViewPager` 资源 id 已不存在）。
  - 已**替换 `MultiStateView` 为 WanAndroid 自研实现**：新增 `ui/state/MultiStateView.kt`（`ViewState` enum / `StateAnimation` / `showState` / 状态恢复）；新增 `attrs_multi_state_view.xml`、`motion_duration_state_change` 与 `androidx.transition` 依赖；`MultiStateUtils` 改用 `ViewState` 枚举，25 个布局的本地 FQCN 同步替换；移除 `com.github.Kennyc1012:MultiStateView`。
  - 已**彻底移除 `SwipeBack`**：删除依赖与 7 个 Activity 的 `SwipeBackAbility.*` 实现及 `LegacyInfraInitializer` 的 `SwipeBack.init`；用到的 6 个窗口转场动画与 2 个 style 迁为本地 `res/anim/activity_*.xml` + `ActivityAnim*` 样式（复用 `activity_anim_duration`）。
  - ✅ **已去 Jetifier 并启用 nonTransitiveRClass**：`gradle.properties` 删除 `android.enableJetifier=true`、`android.nonTransitiveRClass=true`；移除无引用的 `PhotoView`/`KeyboardCompat` 依赖；将 `PercentImageView`（Kotlin）与 `CropImageView`（Java，support 导入换 androidx）移植到 `ui.widget` + 新增 `attrs_image_views.xml`，替换 11 个布局的 FQCN；flexbox 由 `com.google.android:flexbox:1.0.0` 升级为 `com.google.android.flexbox:flexbox:3.0.0`；`R.attr.colorPrimary`/`colorOnPrimary` 等库属性引用改为 `androidx.appcompat.R` / `com.google.android.material.R`（含 SkinTest）；依赖树已无 `com.android.support`，112 单测全绿 + androidTest 编译通过。
- [x] **Step 6.4 补齐核心单元测试**
  - 使用已配置的 `junit`、`robolectric`、`kotlinx-coroutines-test`、`turbine` 为 `Repository`、`AuthManager`、`AppEventBus` 与核心 `ViewModel` 补齐本地 JVM 单测。
  - ✅ 第一批（+20 用例，112 → 132 全绿）：`FlowEventBusTest`（observe 子类型过滤、tryPost 投递 / 无订阅者不重放、粘性事件按类型隔离 / removeSticky / clearAllSticky、subscriberCount）、`AuthManagerTest`（登录 trim 与密码脱敏 + AuthStateChanged、输入校验、断网 logout 仍清本地会话并执行 cleaners、handleAuthExpired 幂等 + 一次性跳转标记、refreshUserInfo -1001 清理）、`ArticleRepositoryTest`（收藏 / 取消收藏 / 分享 / 网址收藏事件、失败不误发事件、getSquareArticles DTO→Domain 映射）。
  - ✅ 第二批（+5 用例，132 → 137 全绿）：新增 `HomeRepositoryTest`（双源 Banner 合并顺序 + 官方可见项按 order 排序过滤、单源失败降级、双源皆败错误信息、getTopArticles 全部 isTop 映射）。
  - ✅ 第三批（+4 用例，137 → 141 全绿）：新增 `KnowledgeAndNavigationRepositoryTest`（getSystemTree 嵌套章节映射、getArticlesByChapter 的 page/cid/pageSize 透传与文章映射、错误响应、getNavigationList 过滤空分组）。

---

## 十、执行进度总览

| 阶段 | 核心产出 | 状态 |
|---|---|---|
| **Phase 0** | AGP 9.5 + KSP + ViewBinding + XXPermissions + 主题/皮肤/多语言 + 生命周期基础清理 | ✅ 已完成 |
| **Phase 1** | 依赖升级 + SDK 37 Edge-to-Edge 适配 + 清理 20 个死代码 + 导入 3 个自研模块 & `rules.keep` | ✅ 已完成 |
| **Phase 2** | `per/goweii/refactory` 底座修复 + 手动 DI `AppContainer` + 统一 `PersistentCookieJar` + Room Flow 仓库 + Jetpack App Startup | ✅ 已完成 |
| **Phase 3** | 切换本地刷新库（刷新+加载更多一体化）+ `feature/question` 全链路试点 + BRVAH 4 公共 `ArticleListAdapter` | ✅ 已完成 |
| **Phase 4** | Wave 1~3 全业务模块渐进迁 Kotlin + MVVM + BRVAH 4 + 本地刷新分页 + 接入 `:web-core`（Step 4.1 ~ 4.15 全量完成） | ✅ 已完成 |
| **Phase 5** | Glide → Coil 3（`3.6.3`）独立专场迁移（`CoilInitializer` + 全局 `allowHardware(false)` + 移除 `core/glide` 与 Glide 依赖）与真机验证 | ✅ 已完成 |
| **Phase 6** | 旧框架退场（Step 6.1 ✅）+ 包结构收口 & 弃用清理 & D 类纯函数工具 Kotlin 化（Step 6.2 ✅）+ 工具类全面 Kotlin 化 + 老旧 UI 库治理 & 去 Jetifier（Step 6.3 ✅）+ 单元测试（Step 6.4 ✅） | ✅ 已完成（Step 6.1 ~ 6.4 全部完成） |
