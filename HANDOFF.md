# DroidLab 重构项目 AI 交接文档（HANDOFF）

> **后续优化请先读 [第二轮至第六轮交接手册](./DROIDLAB_HANDOFF.md)**。应用基线为 `cab72be6`，从第二轮 A0 开始。下文保留早期重构记录，涉及版本、变体与测试数量时请核对当前源码。
>
> **2026-12-24 进度**　第二轮 A～D、第三轮 3A 第一段、第四轮 4A～4F、第五轮 5A/5B 采样、第六轮 6D 已完成；3A 第二段、3B～3E、5C～5E、6A～6C/6E/6F 未做。逐项记录见 [DROIDLAB_HANDOFF.md](./DROIDLAB_HANDOFF.md) 第 11 节。

> **生成时间**：2026-12-23  
> **适用对象**：接手本项目的任意 AI 编程助手  
> **总计划文档**：[REFACTORING_PLAN.md](./REFACTORING_PLAN.md)  
> **当前接手起点**　原重构计划 Phase 0 ~ Phase 5 与 Step 6.1 ~ 6.4 已完成。后续按 [存量代码整理与等效验收方案](./CODE_QUALITY_PLAN.md) 第 11 节推进。第一轮已修复网络日志、异常、公开列表分页、首页四态和收藏取消问题，项目分类与知识体系复用了列表绑定。PerDebug 的 153 个 JVM 单测和 14 个设备测试通过。两页默认环境的 6 张对照图一致。下一批先验证父容器回顶和多配置显示，再评估扩展复用。
>
> **包结构说明（6 大顶层分层）**：`per.goweii.wanandroid` 下已彻底收口为 **`app` / `core` / `data` / `domain` / `ui` / `feature`** 六大顶层包（原 `per.goweii.refactory.*`、`common/`、`utils/`、`widget/`、`base/`、`ext/` 等已全部归位）。下文历史步骤记录中提及的旧路径请对应至当前 6 大顶层包。

---

## 一、当前进度快照

| 阶段 | 状态 | 说明 |
|---|---|---|
| **Phase 0**（构建基建/KSP/ViewBinding/XXPermissions/主题皮肤） | ✅ 已完成 | 已提交 Git |
| **Phase 1**（依赖升级/SDK 37 Edge-to-Edge/死代码清理/三自研模块） | ✅ 已完成 | 已提交 Git |
| **Phase 2**（`per.goweii.refactory` 底座/AppContainer/Cookie/Startup） | ✅ 已完成 | 已提交 Git |
| **Phase 3**（本地刷新库 + `feature/question` 试点 + BRVAH 4 `ArticleListAdapter`） | ✅ 已完成 | 已提交 Git |
| **Phase 4 — Step 4.14**（`WebActivity` + `ReaderActivity` + 问答阅读模式 + 掘金恢复 + 彻底清除旧 `core/web`） | ✅ 已完成 | 已提交 Git（含 `readability4j`/`flexmark-all` 移除与 `refactory/web` 分包收口） |
| **Phase 4 — Wave 1（Step 4.1 ~ 4.6）** | ✅ 已完成 | 已提交 Git（`navigation`/`wxarticle`/`project`/`knowledge`/`book`/`explore` 六模块全量迁移） |
| **Phase 4 — Wave 2（Step 4.7 ~ 4.8b）** | ✅ 已完成 | 已提交 Git（`login`/`home` 搜索、用户主页与首页主视图全量迁移） |
| **Phase 4 — Step 4.9 `feature/mine` 批次 A** | ✅ 已完成 | 工作区已验收通过（`MineFragment` / `UserInfoActivity` / `CoinActivity` / `CoinRankActivity` + `MineRepository` 积分扩展 + BRVAH 4 + 本地刷新分页，删除 16 个旧文件及空目录） |
| **Phase 4 — Step 4.10 `feature/mine` 批次 B** | ✅ 已完成 | 工作区已验收通过（`CollectionRepository` + `CollectionActivity` / `CollectionArticleFragment` / `CollectionLinkFragment` / `EditCollectLinkDialog` / `MineShareActivity` + BRVAH 4 + 本地刷新分页，删除 14 个旧文件含 `UserPageBean` 与冗余 API/缓存键） |
| **Phase 4 — Step 4.11 `feature/mine` 批次 C** | ✅ 已完成 | 工作区已验收通过（`MessageRepository` + `ReadLaterActivity` / `ReadRecordActivity` / `MessageActivity` / `MessageUnreadFragment` / `MessageReadedFragment` 切至 Room `Flow` + BRVAH 4 + 本地刷新分页，删除 18 个旧文件含 `ReadRecordExecutor`） |
| **Phase 4 — Step 4.12 `feature/mine` 批次 D** | ✅ 已完成 | 工作区已验收通过（`DeveloperConfigRepository` + `SettingActivity` / `AiSettingActivity` / `AboutActivity` / `AboutMeActivity` / `OpenActivity` / `LanguageActivity` / `HostInterruptActivity` / `HostBlackFragment` / `HostWhiteFragment`；删除 21 个旧文件含 `MineRequest` 与空目录，`feature/mine` 全量迁移完毕） |
| **Phase 4 — Step 4.13 `feature/main` 批次 A** | ✅ 已完成 | 工作区已验收通过（`MainActivity` / `MainFragment` / `KnowledgeNavigationFragment` / `UserArticleFragment` / `BookmarkFragment` / `ShareArticleActivity` / `ArticleListActivity`；删除 25 个旧文件含 8 个旧 EventBus 事件类与 `feature/main/contract/` 空目录，大幅瘦身 `LegacyEventBridge`） |
| **Phase 4 — Step 4.15 `feature/main` 批次 C** | ✅ 已完成 | 工作区已验收通过（`SplashActivity` / `RouterActivity` / `InstallApkActivity` / `BringToFrontActivity` / `ScanActivity` (`PickVisualMedia`) / `ApkDownloader` + `DownloadDialog`（OkHttp 协程替代 `RxDownload`）/ `WebDialog` 协程解耦；删除 23 个旧文件含 `ReadLaterExecutor`/`DbExecutor`/`ArticleAdapter`/`SmartRefreshUtils`/`RvConfigUtils`/`PictureSelector` 及 5 个空目录，**Phase 4 全量收官**） |
| **Phase 5**（Glide → Coil 3 独立专场） | ✅ 已完成 | 工作区已验收通过：接入 Coil `3.6.3`（`coil` + `coil-network-okhttp` + `coil-gif`）与 `CoilInitializer`（共享 `RetrofitClient.getSharedOkHttpClient()` + 全局 `.allowHardware(false)` 解决软画布兼容闪退），迁移全部 9 处图片调用并彻底删除 `core/glide/`、`ImageLoader.java` 及 3 项 Glide 依赖；真机实测（启动、模糊弹窗、首页 Banner/列表、关于作者头像与全屏高斯模糊）通过 |
| **Phase 6 — Step 6.1**（清除退役框架与 6 项旧依赖） | ✅ 已完成 | 工作区已验收通过：彻底删除 `core/mvp`/`core/surface`/旧 `BaseActivity`~`BaseEntity`/旧 `data/remote`/`MainRequest`/`event/`/`LegacyEventBridge`；`ShiciRefreshHolder`/`RecommendManager`/`ListDialog`/`UserUtils`/`AiClient`/`ConfigUtils`/`SettingUtils` 全面切至新架构；移除 `rxhttp`/`bravh`/`eventbus`/`gson`/`lazyfragment`/`disklrucache` |
| **Phase 6 — Step 6.2 包名收口 + 弃用清理** | ✅ 已完成 | 原 `per.goweii.refactory.*`（173 主源码 + 8 测试）全量并入 `per.goweii.wanandroid.*` 同名子包，重写全部引用与 Manifest 注册；Kotlin/Java 弃用告警清零；修复 `ArticleCollectStoreTest` 总线隔离；103 单测全绿 + `compilePerDebugAndroidTestKotlin` 通过 |
| **Phase 6 — Step 6.2 D 类纯函数工具（三批 9 个）** | ✅ 已完成 | `StringUtils`/`MD5Coder`/`RandomUtils`/`CopyUtils`/`IntentUtils`/`ShareUtils`/`AppOpenUtils`/`UriUtils`/`ColorUtils` 转为 Kotlin 扩展/顶层函数，累计删除 9 个旧 Java 文件并更新全部调用点；清零 `ViewConfiguration.getTouchSlop`/`BigDecimal.ROUND_DOWN` 等残余告警 |
| **Phase 6 — 工具类全面 Kotlin 化（应用户要求）** | ✅ 已完成 | `core/util/**` 与 `utils/**` 全部剩余 Java 工具类（Utils/ResUtils/AppInfoUtils/LogUtils/DebugUtils/SPUtils/DisplayInfoUtils/FileUtils/CacheUtils/ClickHelper/InputMethodUtils/SoftInputHelper/EditTextUtils/AnimatorUtils/BitmapUtils/BitmapProcessor/FastBlur/listener/timer/SettingUtils/UpdateUtils/ADUtils/GuideSPUtils/MagicIndicatorUtils/RvScrollTopUtils）忠实转为 Kotlin，5 批提交；object+@JvmStatic / companion 单例 / fun interface / 属性兼容 Java getter-setter，API 与行为不变；两包已无 Java 文件，103 单测全绿、编译零告警 |
| **Phase 6 — 额外清理：AppLike 旧生命周期体系退场** | ✅ 已完成 | 删除死代码 `AppLike`/`BaseAppLike`/`App`/`BaseApp` 及 `CoreInit`（`APP_LIKE_LIST` 从未注册实现，从未有实现类）；`WanApp` 转为 Kotlin 直接继承 `Application`（保留 `appContainer`）；5 处 `WanApp.*` 静态调用迁至 `ActivityStackManager`（新增 `recreateAllExcept`）与 `ProcessManager`；`core/base` 目录删除 |
| **Phase 6 — 零引用旧控件死代码清理** | ✅ 已完成 | 删除 7 个零引用 Java View（`MoveCircleNavigator`/`ScaleCircleNavigator`/`EmailInputView`/`NoScrollViewPager`/`SignatureEditText`/`UserNameEditText`/`ColorCircleBackgroundView` + `attrs.xml` 的 `declare-styleable`）；删除死链 `ImageListPreviewDialog.kt` → `dialog_image_list_preview.xml` → `MultiTouchViewPager.java`；Java 文件 23 → 15，112 单测全绿 |
| **Phase 6 — 第二条零引用预览死链清理** | ✅ 已完成 | 删除 `ImagePreviewDialog.kt` / `ImageMenuDialog.kt` / `ImagePreviewView.kt` / `ImagePreviewContainer.kt` / `dialog_image_preview.xml` / `dialog_image_menu.xml`（6 文件，链外 0 引用）；112 单测全绿 |
| **Phase 6 — 剩余 Java 文件 Kotlin 化（第一批）** | ✅ 已完成 | `L10nManager` → Kotlin object；`FixedFragmentPagerAdapter` / `MultiFragmentPagerAdapter` / `TabFragmentPagerAdapter` → Kotlin（Page/FragmentCreator/TabAdapter 保持原 API）；Java 文件 15 → 11，112 单测全绿 |
| **Phase 6 — Step 6.3 Banner → 2.x** | ✅ 已完成 | `io.github.youth5201314:banner:2.2.3` 替换 `com.youth.banner:banner:1.4.10`；`HomeBannerHeaderAdapter` 重写为 `BannerImageAdapter` + `CircleIndicator`，以底部 40dp 半透明标题栏还原旧版 `CIRCLE_INDICATOR_TITLE_INSIDE` 样式与 5s 轮播；`NestedScrollableHost` 改读 `Banner.viewPager2` |
| **Phase 6 — Step 6.3 MultiStateView 替换** | ✅ 已完成 | 采用 WanAndroid 自研 `ui.state.MultiStateView`（`ViewState`/`StateAnimation`/状态恢复）；新增 `attrs_multi_state_view.xml`、`motion_duration_state_change`、`androidx.transition` 依赖；`MultiStateUtils` 改 `ViewState` 枚举；25 个布局同步换 FQCN；移除 `com.github.Kennyc1012:MultiStateView` |
| **Phase 6 — Step 6.3 移除 SwipeBack** | ✅ 已完成 | 删除依赖与 7 个 Activity 的 `SwipeBackAbility.*` 实现及 `LegacyInfraInitializer` 初始化；6 个转场动画 + 2 个 style 迁为本地 `activity_*` 资源；112 单测全绿、编译通过 |
| **Phase 6 — Step 6.3 去 Jetifier + 旧 ImageView 本地化** | ✅ 已完成 | 关闭 `android.enableJetifier`、`android.nonTransitiveRClass=true`；移除 PhotoView/KeyboardCompat 依赖；PercentImageView（Kotlin）与 CropImageView（Java）移植到 `ui.widget` + `attrs_image_views.xml` 并替换 11 个布局 FQCN；flexbox 升 `com.google.android.flexbox:flexbox:3.0.0`；库 attr 引用改 appcompat/material R（含 SkinTest）；依赖树无 com.android.support，112 单测全绿 |
| **Phase 6 — Step 6.4 第一批单测** | ✅ 已完成 | 新增 `FlowEventBusTest`(7) / `AuthManagerTest`(6) / `ArticleRepositoryTest`(7) 共 20 个 JVM 用例；:app:testPerDebugUnitTest 112 → 132 全绿 |
| **Phase 6 — Step 6.4 第二批单测** | ✅ 已完成 | 新增 `HomeRepositoryTest`(5)：双源 Banner 合并排序过滤、降级、双源皆败、置顶 isTop 映射；:app:testPerDebugUnitTest 132 → 137 全绿 |
| **Phase 6 — Step 6.4 第三批单测** | ✅ 已完成 | 新增 `KnowledgeAndNavigationRepositoryTest`(4)：getSystemTree 嵌套映射、getArticlesByChapter 参数透传 + 映射 + 错误路径、getNavigationList 过滤空分组；:app:testPerDebugUnitTest 137 → 141 全绿 |

> **提示**：Phase 0 ~ Phase 5、Step 6.1、Step 6.2（包名收口、弃用清理、D 类纯函数工具扩展化）及工具类全面 Kotlin 化（`core/util` 与 `utils` 包已无 Java）均已提交 Git。重构计划 Phase 0 ~ Phase 5、Step 6.1 ~ 6.4 已全部完成并提交 Git。

---

## 二、构建环境与验证命令（Windows PowerShell 5.1）

1. **项目根目录**：`F:/AndroidProj/DroidLab`
2. **参考旧重构仓库（仅参考逻辑，不抄样式）**：`F:/AndroidProj/WanAndroid`
3. **JDK 路径**：本机默认 `PATH` 可能是旧 JDK，执行 Gradle **必须显式指定 JDK 17**：
   ```powershell
   $env:JAVA_HOME="D:\JDK17"
   .\gradlew.bat :app:testPerDebugUnitTest --console=plain
   ```
4. **验证策略（用户明确要求）**：
   - `:app` 有 `per` / `com` 两个 flavor，**平时开发验证只需跑单风味 `:app:testPerDebugUnitTest`**（已覆盖 PerDebug Kotlin/Java 编译 + 全量 JVM 单元测试），无需每次执行双 Variants 验证以节省时间。
   - PowerShell 5.1 不支持 `&&` / `||`，命令串联请用 `;` 并检查 `$LASTEXITCODE`。
5. **已知非阻塞环境问题**：
   - `:web-core:testDebugUnitTest` 中的 `ReaderRequestGuardTest` 使用 Robolectric 4.18.1，在 `compileSdk = 37` 下会报 `DefaultSdkProvider` 不支持 API 37；属已知环境限制，勿误判为业务回归。
   - `:app:testPerDebugUnitTest` 当前全部 103 个测试用例均通过（0 失败）；`:app:compilePerDebugAndroidTestKotlin` 亦通过。

---

## 三、严格开发红线（务必遵守）

1. **视觉样式 100% 保持原版 DroidLab 风格**
   - 沿用现有 XML 布局、AppCompat 主题（`Theme.AppCompat.DayNight.NoActionBar`）、5 套皮肤语义色（`?attr/color*`）、`ShiciRefreshHeader`、`DroidLabRefreshFooter`、`MultiStateUtils`、`ToastMaker`、`TitleBar` / `MagicIndicator`。
   - **禁止**引入 Material 3 专属控件/主题色替换现有页面外观，**不要**照搬 `F:\AndroidProj\WanAndroid` 的 Material 3 视觉改版。
2. **新迁移模块 100% 使用新架构链路（`per.goweii.wanandroid.*`，原 `refactory` 底座已并入）**
   - **网络**：OkHttp 5 + Retrofit 3 + 协程 `suspend`（`WanApi.kt` / `TrendingApi.kt` / `PoetryApi.kt` / `DeveloperApi.kt`），严禁新代码再依赖旧 `WanApi.java`、`BaseRequest.java`、`RxHttp`、`RxJava`。
   - **序列化与模型**：使用 `@Serializable` DTO（`per.goweii.wanandroid.data.remote.dto.*`）+ `WanMappers.kt` 映射为纯 Kotlin Domain Model（`per.goweii.wanandroid.domain.model.*`），严禁新代码再使用 `Gson` 或旧 `BaseBean` / `ArticleBean` / `ChapterBean`。
   - **通信与状态**：统一使用 `StateFlow` + `Channel`/`SharedFlow` + `AppEventBus`，严禁在新迁移模块中保留 GreenRobot `EventBus`（`CollectionEvent` / `LoginEvent` / `ScrollTopEvent`）。
   - **依赖注入**：统一注册到 `AppContainer.kt`，通过 `appContainer` + `viewModelFactory { ... }` 注入 ViewModel，不引入 Hilt/Dagger/Koin。
   - **暂不补离线磁盘 JSON 缓存**：用户已明确确认，列表页直接走新版 Repository + ViewModel 内存状态即可。
3. **列表与分页标准**
   - 列表适配器统一迁移至 **BRVAH 4**（`com.chad.library.adapter4.BaseQuickAdapter` + `ViewBindingViewHolder` + `DiffUtil`），不再使用 BRVAH 2（`com.chad.library.adapter.base.*`）。
   - **下拉刷新 + 上拉加载更多统一由本地 `:refresh-layout-kernel` + `:refresh-layout-ktx`（`bindPageRequests`）承担**，BRVAH 4 不再挂载 LoadMoreView。
   - **BRVAH 4 避坑**：`onViewRecycled` 的参数类型是 `RecyclerView.ViewHolder`（不是泛型 `VH`）；使用 `FlexboxLayout` 动态添加子 View 时必须在 `onBindViewHolder` 开头先回收/清空已有子 View，避免 DiffUtil 原地重绑时重复叠加。
   - **主 Tab 底栏避让**由 MainActivity 根容器处理系统导航栏与两侧安全区，MainFragment 给 ViewPager 留出 49dp。子页面的列表、空状态和刷新页脚均使用可用高度。首页二楼展开时将底栏区域交给抽屉把手。
4. **Edge-to-Edge 与构建约束**
   - BaseActivity 统一开启边到边。TopBarLayout 负责顶部安全区，根布局默认处理左右和底部。自定义全屏页单独为可交互控件避让系统栏。
   - 禁止引入 `com.android.legacy-kapt` 或 `dataBinding`（Room 走 KSP，零 annotationProcessor，全量 ViewBinding）。
   - 图片加载已全面迁至 Coil `3.6.3`（`CoilInitializer` 全局开启 `.allowHardware(false)` 以兼容旧 View 软画布，禁止升级至要求 `compileSdk >= 37.1` 的 `3.7.0`，且禁止对 Coil 回调 `Bitmap` 手动调用 `recycle()`）。
5. **每完成一个 Step 的必做收尾清单**
   - 删除该模块所有旧 Java MVP 文件（Fragment / Activity / Adapter / Presenter / View / Request / Bean / Contract）。
   - **必须删除因删文件而变空的目录**（如 `model/`、`presenter/`、`view/`、`contract/`），用户非常在意不留空目录。
   - 检查旧 `WanApi.java` 与 `WanCache.java`，若接口/缓存键已无任何其他旧模块调用，立即清理。
   - 补齐对应模块的 JVM 单元测试（`app/src/test/java/per/goweii/wanandroid/feature/<module>/`）。
   - 更新根目录 [REFACTORING_PLAN.md](./REFACTORING_PLAN.md) 勾选对应 Step 并简述改动。
   - 运行 `:app:testPerDebugUnitTest --console=plain` 确保 `BUILD SUCCESSFUL`。

---

## 四、已沉淀的可复用底座与代码样板

### 4.1 核心复用组件

| 类别 | 路径 | 用途与注意点 |
|---|---|---|
| **DI 容器** | `app/src/main/java/per/goweii/wanandroid/app/di/AppContainer.kt` | 新增 Repository 统一注册于此；Fragment/Activity 用 `appContainer` + `viewModelFactory { ... }` |
| **通用页面四态** | `app/src/main/java/per/goweii/wanandroid/ui/state/PageViewState.kt` | `LOADING / CONTENT / EMPTY / ERROR`，驱动 `MultiStateUtils` |
| **通用分页 VM 基类** | `app/src/main/java/per/goweii/wanandroid/ui/viewmodel/PagedArticleViewModel.kt` | 同时支持 0-based（`firstPage = 0`）与 1-based（`firstPage = 1`），统一用 `nextPage = page.curPage + firstPage`；内置刷新取消加载更多、收藏并发防抖与失败回滚、`AppEventBus` 跨页同步 |
| **公共文章适配器** | `app/src/main/java/per/goweii/wanandroid/ui/adapter/ArticleListAdapter.kt` | BRVAH 4 + `rv_item_article.xml` + `CollectPayload` 局部刷新；直接复用于所有标准文章列表 |
| **通用 VB ViewHolder** | `app/src/main/java/per/goweii/wanandroid/ui/adapter/ViewBindingViewHolder.kt` | 所有 BRVAH 4 自定义 Adapter 统一使用 |
| **Activity/Fragment 基类** | `per.goweii.wanandroid.ui.base.BaseBindingActivity` / `BaseBindingFragment` | `initView` / `observeState` / `loadData` / `applyInsets` 标准生命周期钩子 |
| **生命周期流收集** | `per.goweii.wanandroid.core.ext.FlowExt.kt` | `collectWhenStarted` / `collectLatestWhenStarted` |
| **Web 与阅读引擎** | `per.goweii.wanandroid.core.web.*`（`policy` / `reader` / `reader/discussion` / `reader/rules` / `reader/site` / `state` / `theme`） | 旧 `core/web` 已彻底删除；`WebContainer` 与自研 `NestedSwipeLayout`/`VerticalTwoPageLayout` 统一位于 `per.goweii.wanandroid.ui.widget` |
| **图片加载引擎** | `per.goweii.wanandroid.core.image.*` + `app/startup/CoilInitializer.kt` | Coil `3.6.3`（共享 OkHttp + `ImageProgressInterceptor` + `CoilBlurTransformation` + `CoilScaleDownTransformation` + `CoilImageLoaderHelper`，全局 `allowHardware(false)`）；`ImageLoader.kt` 同步收口在 `core/image/` |

### 4.2 已有 Repository（`per.goweii.wanandroid.data.repository`）
- `ArticleRepository`（问答、文章/站外网址收藏）
- `HomeRepository`（首页文章、置顶、Banner、热词、常用网站等 — **Step 4.8 直接复用**）
- `MineRepository`（个人资料、积分、收藏列表等 — **Step 4.9/4.10 直接复用**）
- `TutorialRepository`（教程清单、章节目录与本地学习进度 — **Step 4.5 直接复用**）
- `PoetryRepository`（每日诗词）
- `ReadLaterRepository` / `ReadRecordRepository`（Room `Flow` 仓库 — **Step 4.11 直接复用**）
- `NavigationRepository` / `WxArticleRepository` / `ProjectRepository` / `KnowledgeRepository`

### 4.3 推荐参考样板（写新模块前直接对照）
- **单列表 + Flexbox 标签**：`feature/navigation`（[NaviFragment.kt](app/src/main/java/per/goweii/wanandroid/feature/navigation/fragment/NaviFragment.kt)、[NaviAdapter.kt](app/src/main/java/per/goweii/wanandroid/feature/navigation/adapter/NaviAdapter.kt)）
- **多 Tab 容器 + 1-based 分页子页**：`feature/project`（[ProjectFragment.kt](app/src/main/java/per/goweii/wanandroid/feature/project/fragment/ProjectFragment.kt)、[ProjectArticleFragment.kt](app/src/main/java/per/goweii/wanandroid/feature/project/fragment/ProjectArticleFragment.kt)、[ProjectArticleViewModel.kt](app/src/main/java/per/goweii/wanandroid/feature/project/viewmodel/ProjectArticleViewModel.kt)）
- **Activity 容器 + 0-based 分页子页 + 多入口兼容**：`feature/knowledge`（[KnowledgeArticleActivity.kt](app/src/main/java/per/goweii/wanandroid/feature/knowledge/activity/KnowledgeArticleActivity.kt)、[KnowledgeArticleHostViewModel.kt](app/src/main/java/per/goweii/wanandroid/feature/knowledge/viewmodel/KnowledgeArticleHostViewModel.kt)）
- **纯 JVM ViewModel 单测写法**：`app/src/test/java/per/goweii/wanandroid/feature/knowledge/KnowledgeViewModelTest.kt`（注意 `WanResponse` 构造参数是 `code = 0`，不是 `errorCode`）

---

## 五、后续任务详细作战地图

### Wave 1（Step 4.1 ~ 4.6）✅ 全部完成

### Wave 2（Step 4.7 ~ 4.8b）✅ 全部完成
- ~~**Step 4.7 `feature/login`**~~：✅ 已完成（全面接入 `AuthManager` + 硬件生物识别，`UserEntity.kt` 保留至 Wave 3 `MineFragment`/`UserInfoActivity` 迁完后统一移除）。
- ~~**Step 4.8a & 4.8b `feature/home`**~~：✅ 已完成（搜索、用户主页、首页主视图全量迁移；`ImageBean.kt` / `WebDialogPresenter.java` / `WebDialogView.java` 因仍被 `feature/main` 引用，延后至 Step 4.13/4.15 一并清理）。

### Wave 3：大型综合模块（Step 4.9 ~ 4.15）✅ 全部完成
- ~~**Step 4.9 `feature/mine` 批次 A**~~：✅ 已完成（`MineFragment`、`UserInfoActivity`、`CoinActivity`、`CoinRankActivity`；注意 `UserEntity.kt` 仍被 `UserUtils.java` 引用，待 Phase 6 淘汰 `UserUtils` 时一并清理）。
- ~~**Step 4.10 `feature/mine` 批次 B**~~：✅ 已完成（`CollectionActivity`、`CollectionArticleFragment`、`CollectionLinkFragment`、`EditCollectLinkDialog`、`MineShareActivity`）。
- ~~**Step 4.11 `feature/mine` 批次 C**~~：✅ 已完成（`ReadLaterActivity`、`ReadRecordActivity`、`MessageActivity` / `MessageUnreadFragment` / `MessageReadedFragment` 全面切至 Room `Flow` + `MessageRepository`；已删 `ReadRecordExecutor`）。
- ~~**Step 4.12 `feature/mine` 批次 D**~~：✅ 已完成（`SettingActivity`、`AiSettingActivity`、`AboutActivity`、`AboutMeActivity`、`OpenActivity`、`HostInterruptActivity`、`LanguageActivity` 及 `DeveloperConfigRepository`；`feature/mine` 全量迁移完毕，已删 `MineRequest.java` 与空目录）。
- ~~**Step 4.13 `feature/main` 批次 A**~~：✅ 已完成（`MainActivity`、`MainFragment`、`KnowledgeNavigationFragment`、`UserArticleFragment`、`BookmarkFragment`、`ShareArticleActivity`、`ArticleListActivity`；已删 8 个旧 EventBus 事件类与 `feature/main/contract/` 空目录）。
- ~~**Step 4.14 `feature/main` 批次 B**~~：✅ 已完成（`WebActivity`、`ReaderActivity` 与旧 `core/web` 彻底退场）。
- ~~**Step 4.15 `feature/main` 批次 C**~~：✅ 已完成（`SplashActivity`、`RouterActivity`、`InstallApkActivity`、`BringToFrontActivity`、`ScanActivity` 改用 `PickVisualMedia`、`ApkDownloader` + `DownloadDialog` 替代 `RxDownload`、`WebDialog` 协程解耦；已删 `ReadLaterExecutor`/`DbExecutor`/`PictureSelector`/`RvConfigUtils`/`SmartRefreshUtils`/`ArticleDiffCallback`/`BravhLoadMoreView`/`ArticleAdapter`/`NativeAdBean` 等 23 个旧文件与 5 个空目录）。

### Phase 5 & Phase 6
- ~~**Phase 5**~~：✅ 已完成（Glide → Coil `3.6.3` 迁移完毕，新增 `per.goweii.refactory.image.*` 与 `CoilInitializer`，全局 `allowHardware(false)` 解决软画布兼容问题，删除 `core/glide/` 及 3 项 Glide 依赖，真机冒烟与 22 suites / 93 tests 全绿）。
- ~~**Phase 6 — Step 6.1**~~：✅ 已完成（旧 MVP/RxHttp/EventBus/Gson/BRVAH 2/LazyFragment/DiskLruCache 及 `LegacyEventBridge` 全部清除完毕）。
- ~~**Phase 6 — Step 6.2 包名收口 + 弃用清理**~~：✅ 已完成（`refactory` 全量并入 `wanandroid` 同名子包，Kotlin/Java 弃用告警清零）。
- ~~**Phase 6 — Step 6.2 D 类纯函数工具（三批 9 个）**~~：✅ 已完成（`StringUtils`/`MD5Coder`/`RandomUtils`/`CopyUtils`/`IntentUtils`/`ShareUtils`/`AppOpenUtils`/`UriUtils`/`ColorUtils` → Kotlin 扩展/顶层函数）。
- **Phase 6 — Step 6.3 / 6.4**：治理老旧 UI 库与去 Jetifier（可选）；补齐核心单测。

---

## 六、新 AI 接手标准启动流程（5 步 SOP）

1. **读文档**：先通读本文件与 [REFACTORING_PLAN.md](./REFACTORING_PLAN.md)，并跑一次 `git status --short` 确认工作区状态。
2. **定边界**：读取目标 Step 模块下全部现有文件 + 布局 XML + 全仓外部引用（`Select-String`），确认是否有 Java 调用方需要 `@JvmStatic` 兼容。
3. **写新代码**：复用 `per.goweii.wanandroid.*` 新架构底座（Repository → `AppContainer` → ViewModel/UiState → BRVAH 4 Adapter → `BaseBindingFragment`/`BaseBindingActivity`），严格保持原 XML 样式与视觉一致。
4. **清旧资产**：删除该模块旧 Java 文件 → **删除变空的子目录** → 清理 `WanApi.java` / `WanCache.java` 中已无引用的旧项 → 补齐 JVM 单元测试 → 更新 `REFACTORING_PLAN.md`。
5. **单风味验收**：运行 `$env:JAVA_HOME="D:\JDK17"; .\gradlew.bat :app:testPerDebugUnitTest --console=plain`，确认编译与全部单测通过后再向用户汇报。
