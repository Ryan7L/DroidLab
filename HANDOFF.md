# DroidLab 重构项目 AI 交接文档（HANDOFF）

> **生成时间**：2026-12-23  
> **适用对象**：接手本项目的任意 AI 编程助手  
> **总计划文档**：[REFACTORING_PLAN.md](./REFACTORING_PLAN.md)  
> **当前接手起点**：**Phase 5（Glide → Coil 3 独立专场迁移与真机逐场景验证）**（Phase 0 ~ Phase 4 全量 15 个业务模块迁移已 100% 完成并通过 21 个测试类 / 91 个用例验证）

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
| **Phase 5**（Glide → Coil 3 独立专场） | ⏳ 下一步起点 | **下一步从 Step 5.1 开始**：引入 Coil 3（共享 `RetrofitClient.getSharedOkHttpClient()`），逐场景真机验证后再删 Glide |
| **Phase 6**（旧框架退场/包名收口/去 Jetifier） | ⏳ 待开始 | 等 Phase 5 完结（或按需优先执行 Step 6.1 清理残余旧基建）后统一收口 |

> **提示**：Wave 1 & Wave 2 已提交 Git；当前工作区包含已通过全量单测验证的 **Wave 3 全部改动（Step 4.9 ~ 4.13 & Step 4.15）**（未 commit）。建议用户先做一次真机冒烟并提交 Wave 3 commit，再开启 **Phase 5（Glide → Coil 3）** 或 **Phase 6（旧框架退场）**。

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
   - `:app:testPerDebugUnitTest` 当前全部 21 个测试类（91 个测试用例）均通过（0 失败）。

---

## 三、严格开发红线（务必遵守）

1. **视觉样式 100% 保持原版 DroidLab 风格**
   - 沿用现有 XML 布局、AppCompat 主题（`Theme.AppCompat.DayNight.NoActionBar`）、5 套皮肤语义色（`?attr/color*`）、`ShiciRefreshHeader`、`DroidLabRefreshFooter`、`MultiStateUtils`、`ToastMaker`、`ActionBarEx` / `MagicIndicator`。
   - **禁止**引入 Material 3 专属控件/主题色替换现有页面外观，**不要**照搬 `F:\AndroidProj\WanAndroid` 的 Material 3 视觉改版。
2. **新迁移模块 100% 使用新架构链路（`per.goweii.refactory.*`）**
   - **网络**：OkHttp 5 + Retrofit 3 + 协程 `suspend`（`WanApi.kt` / `TrendingApi.kt` / `PoetryApi.kt` / `DeveloperApi.kt`），严禁新代码再依赖旧 `WanApi.java`、`BaseRequest.java`、`RxHttp`、`RxJava`。
   - **序列化与模型**：使用 `@Serializable` DTO（`per.goweii.refactory.data.remote.dto.*`）+ `WanMappers.kt` 映射为纯 Kotlin Domain Model（`per.goweii.refactory.domain.model.*`），严禁新代码再使用 `Gson` 或旧 `BaseBean` / `ArticleBean` / `ChapterBean`。
   - **通信与状态**：统一使用 `StateFlow` + `Channel`/`SharedFlow` + `AppEventBus`，严禁在新迁移模块中保留 GreenRobot `EventBus`（`CollectionEvent` / `LoginEvent` / `ScrollTopEvent`）。
   - **依赖注入**：统一注册到 `AppContainer.kt`，通过 `appContainer` + `viewModelFactory { ... }` 注入 ViewModel，不引入 Hilt/Dagger/Koin。
   - **暂不补离线磁盘 JSON 缓存**：用户已明确确认，列表页直接走新版 Repository + ViewModel 内存状态即可。
3. **列表与分页标准**
   - 列表适配器统一迁移至 **BRVAH 4**（`com.chad.library.adapter4.BaseQuickAdapter` + `ViewBindingViewHolder` + `DiffUtil`），不再使用 BRVAH 2（`com.chad.library.adapter.base.*`）。
   - **下拉刷新 + 上拉加载更多统一由本地 `:refresh-layout-kernel` + `:refresh-layout-ktx`（`bindPageRequests`）承担**，BRVAH 4 不再挂载 LoadMoreView。
   - **BRVAH 4 避坑**：`onViewRecycled` 的参数类型是 `RecyclerView.ViewHolder`（不是泛型 `VH`）；使用 `FlexboxLayout` 动态添加子 View 时必须在 `onBindViewHolder` 开头先回收/清空已有子 View，避免 DiffUtil 原地重绑时重复叠加。
   - **主 Tab 底栏避让**：嵌套在 `MainFragment` 下的列表页，需在 `applyInsets()` 中同时给 `rv.updatePadding(bottom = bottom)` 和 `srl.setFooterInsetStartPx(bottom)` 叠加 `bottom_bar_height + systemBars.bottom`。
4. **Edge-to-Edge（方案 A）与构建约束**
   - 保持 `per.goweii.refactory.base.BaseActivity.enableEdgeToEdgeByDefault = false` + `applyDefaultBottomSystemBarInset = true`。
   - 禁止引入 `com.android.legacy-kapt` 或 `dataBinding`（Room 走 KSP，Glide 走原生 Java `annotationProcessor`，全量 ViewBinding）。
   - 暂不迁移 Glide → Coil 3（留待 Phase 5 专场）。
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
| **DI 容器** | `app/src/main/java/per/goweii/refactory/di/AppContainer.kt` | 新增 Repository 统一注册于此；Fragment/Activity 用 `appContainer` + `viewModelFactory { ... }` |
| **通用页面四态** | `app/src/main/java/per/goweii/refactory/ui/state/PageViewState.kt` | `LOADING / CONTENT / EMPTY / ERROR`，驱动 `MultiStateUtils` |
| **通用分页 VM 基类** | `app/src/main/java/per/goweii/refactory/ui/viewmodel/PagedArticleViewModel.kt` | 同时支持 0-based（`firstPage = 0`）与 1-based（`firstPage = 1`），统一用 `nextPage = page.curPage + firstPage`；内置刷新取消加载更多、收藏并发防抖与失败回滚、`AppEventBus` 跨页同步 |
| **公共文章适配器** | `app/src/main/java/per/goweii/refactory/ui/adapter/ArticleListAdapter.kt` | BRVAH 4 + `rv_item_article.xml` + `CollectPayload` 局部刷新；直接复用于所有标准文章列表 |
| **通用 VB ViewHolder** | `app/src/main/java/per/goweii/refactory/ui/adapter/ViewBindingViewHolder.kt` | 所有 BRVAH 4 自定义 Adapter 统一使用 |
| **Activity/Fragment 基类** | `per.goweii.refactory.base.BaseBindingActivity` / `BaseBindingFragment` | `initView` / `observeState` / `loadData` / `applyInsets` 标准生命周期钩子 |
| **生命周期流收集** | `per.goweii.refactory.ext.FlowExt.kt` | `collectWhenStarted` / `collectLatestWhenStarted` |
| **Web 与阅读引擎** | `per.goweii.refactory.web.*`（`policy` / `reader` / `reader/discussion` / `reader/rules` / `reader/site` / `state` / `theme`） | 旧 `core/web` 已彻底删除；`WebContainer` 已迁至 `per.goweii.wanandroid.widget.WebContainer` |
| **双向事件桥接** | `per.goweii.refactory.event.LegacyEventBridge` | 过渡期内自动双向同步 `AppEventBus <-> EventBus`（收藏与登录），无需在新建 MVVM 页面再注册 EventBus |

### 4.2 已有 Repository（`per.goweii.refactory.data.repository`）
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
- **Phase 5**：独立专场将 Glide 迁移到 Coil 3，逐场景真机验证（列表、Banner、模糊、大图进度、TTS 通知栏封面）后再删 Glide。
- **Phase 6**：删除 `core/mvp`、旧 `BaseActivity.java`/`BaseFragment.java`、旧 `WanApi.java`/`BaseRequest.java`/`WanCache.java`/`event/`/`LegacyEventBridge`、`rxhttp`/`bravh`(v2)/`eventbus`/`gson`/`lazyfragment`/`disklrucache`；统一 `per.goweii.refactory.*` 与 `per.goweii.wanandroid.*` 包结构；按需治理老旧 UI 库与去 Jetifier。

---

## 六、新 AI 接手标准启动流程（5 步 SOP）

1. **读文档**：先通读本文件与 [REFACTORING_PLAN.md](./REFACTORING_PLAN.md)，并跑一次 `git status --short` 确认工作区状态。
2. **定边界**：读取目标 Step 模块下全部现有文件 + 布局 XML + 全仓外部引用（`Select-String`），确认是否有 Java 调用方需要 `@JvmStatic` 兼容。
3. **写新代码**：复用 `per.goweii.refactory.*`（Repository → `AppContainer` → ViewModel/UiState → BRVAH 4 Adapter → `BaseBindingFragment`/`BaseBindingActivity`），严格保持原 XML 样式与视觉一致。
4. **清旧资产**：删除该模块旧 Java 文件 → **删除变空的子目录** → 清理 `WanApi.java` / `WanCache.java` 中已无引用的旧项 → 补齐 JVM 单元测试 → 更新 `REFACTORING_PLAN.md`。
5. **单风味验收**：运行 `$env:JAVA_HOME="D:\JDK17"; .\gradlew.bat :app:testPerDebugUnitTest --console=plain`，确认编译与全部单测通过后再向用户汇报。
