# DroidLab 后续优化交接手册 · 第二轮至第六轮

**交接起点**　`refactory` 分支，应用代码基线 `cab72be6`。旧架构迁移和存量整理第一轮已完成。**已推进：第二轮 A～D、第三轮 3A 已完成（两段）、3E 已完成（两段）、3C 已完成两段、3D 已完成三段、3B 第一段、第四轮 4A～4F、第五轮 5A/5B 采样及真机 5C/5D/5E 部分采样、第六轮 6A～6F 的静态记录/构建矩阵（见第 11 节）。未做：3B 其余、3C 其余（菜单/快捷弹窗）、3D 其余（朗读）、5C～5E 其余（侧滑行/遮罩点击/阅读页旋转等）、6B 手工走查。** 本手册其余未勾选项只安排后续工作，不代表已实施或已验收。

> **先确认版本。** 编写手册时，本地 `refactory` 比本机记录的 `origin/refactory` 领先 19 个提交。接手者需要能读取该工作区或包含这些改动的代码副本。只拿到手册、截图或旧远端分支时，不能假定已拿到第一轮代码。无需为交接自动推送仓库。

## 0. 给下一位 AI 的启动指令

可直接复制下面这段，连同本文件一起交给新的会话。

```text
请在 DroidLab 的 refactory 分支继续存量代码整理。先读 DROIDLAB_HANDOFF.md，
再核对 git status、最近提交及现有实现。原技术栈、已有功能、视觉效果和交互都必须保留。
先确认 cab72be6 已包含在当前历史，或用手册里的关键文件核实等价版本。
按第 3 节从第一项未完成工作开始。第一批优先补项目和知识体系的回顶、多配置基线，
再做 A1 的四态渲染。A2 广场和搜索分开做。未明确要求全量推进时，先完成当前批次。
不要重做旧迁移，不要把用户的未提交改动一起提交，不要自动推送。
每个小批次都要检查差异、验证功能和 UI 并记录实际结果。无法运行的测试标为未验收。
若额度或时间不足，按第 10 节记录最后完成的提交、失败项和下一步，从可独立验证的位置续做。
```

### 0.1 五分钟核对

在 Windows PowerShell 的项目根目录执行。其他机器请替换本机路径。

```powershell
Set-Location 'F:\AndroidProj\DroidLab'
git status --short --branch
git log -12 --oneline
git rev-parse --short HEAD
git rev-list --left-right --count origin/refactory...HEAD
git merge-base --is-ancestor cab72be6 HEAD
$LASTEXITCODE
```

最后一条 Git 命令返回 0 表示基线在当前历史中，1 表示不在，其他值通常表示引用不存在或执行出错。远端跟踪引用可能过期，不能用领先数量代替版本核对。若仓库经过压缩提交、浅克隆或没有 Git 历史，先核对下面的实物。缺少关键实现时先取得正确工作副本，勿重置工作区或直接在旧版重做迁移。

| 检查点 | 应存在的实现 |
|---|---|
| `ui/state/PageViewState.kt` | 枚举和 `MultiStateView.renderPageState`，EMPTY / ERROR 使用 `force = true` |
| `ui/list/ArticleListBinding.kt` | `LifecycleOwner.bindArticleList`，当前由项目分类、知识体系两页使用 |
| `ui/viewmodel/ArticleCollectRequests.kt` | 同一文章防重、请求身份校验、取消和清理，已在 6 处使用 |
| `core/network/RetrofitClient.kt` | HTTP 诊断交给 `OkHttpEventListener`，无原始 BODY 日志拦截器 |
| `ui/state/MultiStateView.kt` | 工程内自研控件。ViewPager2 与新版 Banner 已接入 |
| `app/src/androidTest/…/ui/ArticleListScreenTest.kt` | 两个真实 Fragment 的固定响应、重试、生命周期和可选截图测试 |

**阅读顺序**　先看本手册的当前批次和第 9、10 节，再按需看根目录 `CODE_QUALITY_PLAN.md` 的验收矩阵、`HANDOFF.md` 的工程约束、`REFACTORING_PLAN.md` 的迁移历史。历史文档中的旧包名、测试数量、待替换库与 flavor 数量存在过期内容。以用户最新要求、当前源码和实测结果为准。

## 1. 项目约束和目录

当前任务是降低重复和耦合，保留原有使用体验。不要因某个页面代码长就改写它的业务规则。

| 维度 | 接手后应遵守的约束 |
|---|---|
| UI | 保留 AppCompat、XML、ViewBinding、TitleBar、MagicIndicator、原有加载图、空态、提示文案及所有现有视觉状态。默认、红、绿、粉、金五套皮肤和日夜模式独立验证 |
| 交互 | 保留点击热区、防抖、长按、回顶、焦点、键盘避让、滚动方向与惯性、二楼阈值、状态栏、转场、侧滑、返回顺序。布局可优化，必须先证明等效 |
| 技术 | Kotlin、协程、StateFlow、Channel / SharedFlow、MVVM、Repository、手动 DI、App Startup、OkHttp、Retrofit、kotlinx.serialization、Room + KSP、BRVAH 4、Coil 3。保持原有模块与依赖版本，技术栈替换不在本计划范围 |
| 数据 | API 参数、分页起点、缓存键、旧偏好数据、Room 表、账号切换、外链和 Intent 参数保持兼容。禁止把真实凭据、个人数据或完整网络报文放进测试或交接包 |
| 变更 | 纯整理、已确认缺陷修复、性能实验分开提交。新发现的行为问题先写复现步骤，不能用“代码清理”掩盖产品行为变化 |
| 工作区 | 先识别用户的改动。只暂存本批指定文件，检查暂存差异。不要批量格式化、覆盖其他会话的代码、清空真机应用数据或推送远端 |

四个运行模块为 `:app`、`:refresh-layout-kernel`、`:refresh-layout-ktx`、`:web-core`。`build-logic` 是独立的构建逻辑。以下源码路径默认相对 `app/src/main/java/per/goweii/wanandroid/`。

| 目录 | 主要职责 | 审查时先问 |
|---|---|---|
| `app/` | 启动、进程、全局依赖装配 | 谁创建对象，是否多次初始化 |
| `core/` | 网络、日志、认证、平台工具、主题、路由、Web 支撑 | 是否知道了不必要的业务页面 |
| `data/` | API、DTO、映射、存储、Repository | 是否保持协议与旧数据兼容 |
| `domain/` | 模型和可独立验证的业务规则 | 是否混入可以独立迁移的 Android 实现 |
| `ui/` | 公共控件、基础类、通用渲染和列表 | 是否因一个页面特例变得难复用 |
| `feature/` | 具体页面与业务交互 | 行为是否应留在页面内 |

## 2. 已完成的工作与不能丢失的行为

原 Phase 0～5 和 Step 6.1～6.4 已完成。ViewPager2、Banner、MultiStateView、SwipeBack 的替换已在第一轮前落地。当前 `android.nonTransitiveRClass=true`，无需重开 Jetifier。不要按旧交接记录重新执行这些迁移。

| 第一轮本地提交 | 内容 | 后续不可破坏的行为 |
|---|---|---|
| `5e75d5a0`、`e0e0ff98` | 试点列表设备测试与截图等待条件 | 首次 RESUMED 才请求，恢复不重复加载，移除 Fragment 后解绑 Adapter |
| `52b312d8` | 请求日志限制为受控摘要 | 不打印原始 URL、表单、请求头、响应体或异常原文，Release 保持关闭 |
| `3fdc2194` | 异常处理 | 取消正常传播，严重错误不转成普通失败，系统异常原文不直接展示 |
| `4f81a7fd`、`0675642b`、`be3f16dd` | 分页、搜索与首页四态 | 公开列表退出后保留下一页，刷新失败不退页，隐藏或空的辅助内容不掩盖首页主请求失败 |
| `c3f0632b` | 收藏请求管理 | 同 ID 防重、不同 ID 可并行、取消后可再次点击、旧账号结果不广播也不解锁新请求 |
| `2dc9cfae`、`cab72be6` | 两页公共绑定与记录 | 保留独立的回顶来源、XML、裁剪和页面加载时机 |

上一轮 PerDebug 记录为 **153 个 JVM 测试、14 个设备测试通过**，设备套件显式启用了联网问答用例。Android 14 模拟器为 1080 × 2280、440 dpi。两页各三种稳定状态的截图与改前一致。仅覆盖 Fragment 可见视图，未包含宿主整窗、所有皮肤及真机手势。上次创建的临时模拟器已删除，旧序列号不可复用。这些结果是历史基线，本轮必须重新验证。

## 3. 第二轮 A · 从这里开始

**目标**　先验证上次试点的缺口，再消除等价的页面四态重复，最后扩大标准文章列表绑定的适用范围。本批不改 XML、主题、资源、依赖、ViewModel 业务规则和手势参数。

### A0　补齐现有两页的基线

1. 先运行第 9 节的 PerDebug 单测与设备测试编译，核实原有通过数。若上游已有新增测试，以实际结果为准。
2. 复用 `ArticleListScreenTest` 的假数据和注入方式。现有用例只有两行且直接挂载子 Fragment，无法证明父容器回顶。新增**独立**的长列表场景，保留原有两行数据和截图。数据至少够滚动三屏，等待列表稳定后操作。
3. 项目分类通过真正的 `ProjectFragment` 或等效父 Fragment 宿主触发 `ProjectViewModel.requestScrollTop(position)`。知识体系通过 Activity 作用域的 `KnowledgeArticleHostViewModel.requestScrollTop(position)`。分别验证错误位置不响应、匹配位置回到第 0 行、重建视图没有重复订阅。
4. 固定同一设备、字体、数据和入口，补默认夜间与一套彩色皮肤对照。至少一次检查三键与手势导航、窄屏长标题、切页后返回。所有涉及公共样式的修改再扩展到完整主题矩阵。
5. 无设备时可以先做 JVM 测试、编译与可独立验证的整理，把设备项写为待验收。不要把编译通过写成视觉通过。

### A1　四态渲染，21 个等价候选

在 `cab72be6` 的 `feature` 下核对到 22 个包含 CONTENT 直接转换的文件，其中 **21 个完整四态分支一致**。另一个是用户主页的双层状态。此前的 23 个文件统计还包括只处理刷新的 `MineFragment`，不可直接按数字批量替换。

只替换下面这个完整分支，保留上下文中的状态提交、刷新开关、数据拼装、点击绑定和订阅顺序。

```kotlin
when (state.viewState) {
    PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
    PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
    PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
    PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
}
```

复用第一轮已经存在的扩展。若 `PageViewState` 已无其他引用，移除其 import。大部分页面仍使用 `MultiStateUtils.setEmptyAndErrorClick`，不能连同它的 import 一起删除。

```kotlin
import per.goweii.wanandroid.ui.state.renderPageState

// 原 when 所在位置
binding.msv.renderPageState(state.viewState)
```

下表中的文件均位于 `feature/`，只列文件名，不含行号。每小组可独立提交。A2 同一文件会再次整理，文件数不要重复计算。

| 分组 | 相对路径，省略 .kt | 特别检查 |
|---|---|---|
| A1a | `book/fragment/BookFragment` | 首页二楼中滚动、重试和退出 |
| A1a | `book/activity/BookDetailsActivity` | 章节分页、阅读进度和当前章节 |
| A1a | `knowledge/fragment/KnowledgeFragment` | 树形分类、点击跳转和回顶 |
| A1a | `knowledge/activity/KnowledgeArticleActivity` | 宿主状态、初始选中子页，不与已迁移的子 Fragment 混淆 |
| A1a | `navigation/fragment/NaviFragment` | 左右栏联动、标签、滚动定位 |
| A1a | `main/fragment/BookmarkFragment` | 先确认入口和测试引用，不能顺便删除 |
| A1b | `mine/activity/CoinActivity` | 头部积分、明细分页 |
| A1b | `mine/activity/CoinRankActivity` | 排行信息、末页、个人入口 |
| A1b | `mine/activity/MineShareActivity` | 删除、分享、收藏的局部刷新 |
| A1b | `mine/activity/ReadLaterActivity` | Room 更新、侧滑、删到空列表 |
| A1b | `mine/activity/ReadRecordActivity` | 阅读时间、清空、重新进入 |
| A1b | `mine/fragment/CollectionArticleFragment` | 取消收藏、原文章 ID、失败恢复 |
| A1b | `mine/fragment/CollectionLinkFragment` | 侧滑互斥、编辑、删除与确认弹窗 |
| A1b | `mine/fragment/MessageReadedFragment` | 已读列表刷新、回到原位置，保留现有拼写 |
| A1b | `mine/fragment/MessageUnreadFragment` | 已读后移除、未读数和空态 |
| A1c | `explore/ExploreFragment` | 平台切换、刷新后保留所选平台 |
| A1c | `home/fragment/HomeFragment` | Banner、置顶、普通列表、局部失败、二楼、底栏 |
| A1c | `question/fragment/QuestionFragment` | 收藏回滚、问答入口、刷新与回顶 |
| A1c | `wxarticle/fragment/WxArticleFragment` | 子 Tab、分类 ID 和懒加载 |
| A1c | `main/fragment/UserArticleFragment` | 广场标题双击、分享按钮、删除同步，A2 再复用列表 |
| A1c | `home/fragment/SearchResultFragment` | 搜索、清空、输入法和快速换词，A2 单独评估 |

**必须保留的差异**

- `home/activity/UserPageActivity` 的外层 `msv` 在 EMPTY 和 ERROR 都展示错误，内层 `msvList` 只区分 CONTENT 与其余情况，空态没有设置强制覆盖。保留用户信息头部、可见性和两套状态逻辑。
- `mine/fragment/MineFragment` 下拉刷新可用，追加请求返回 `PageResult.Cancelled`。不要启用加载更多。
- `MultiStateUtils.toEmpty/toError` 的默认 `force` 为 false。任何有自定义图文、不同目标控件、额外副作用或不同强制策略的分支都应保留。新分支若已改变，按现场实现重新判断。

**验收**　每组检查 diff，应只看到等价的 when 替换和必要 import 调整。验证 LOADING → CONTENT、CONTENT → EMPTY、CONTENT → ERROR、ERROR → 重试、EMPTY → 重试。区分刷新失败保留内容与首次失败整页错误。执行第 9 节命令，列出未替换位置及理由。

### A2　标准文章列表复用

先读 `ui/list/ArticleListBinding.kt`、`ui/viewmodel/PagedArticleViewModel.kt` 和 `ui/adapter/ArticleListAdapter.kt`。现有函数负责 LinearLayoutManager、关闭 change 动画、Adapter、空错重试、请求分发、数据提交、末页状态、收藏回滚和错误提示。每个视图生命周期只绑定一次。原页面负责加载时机、宿主事件、导航和销毁解绑。

**A2a 广场**　`feature/main/fragment/UserArticleFragment.kt` 是首选。保留标题双击的时间判断与右侧分享按钮，在原列表初始化处调用以下代码。

```kotlin
viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)
```

删除已由公共函数负责的旧初始化和两处重复收集。若 `observeState` 空了，可删除该覆盖，基类已有默认实现。保留 `onResume` 中的 `loadInitialIfNeeded()`、`scrollTop()` 与 `onDestroyView` 中先解绑 Adapter 再调父类。分享反馈和删除事件仍由 `UserArticleViewModel` 接收。验证一次点击只发一次请求、失败只提示一次、双击回顶、发布后刷新、删除后仅移除目标条目。

**A2b 搜索**　`feature/home/fragment/SearchResultFragment.kt` 按下列差异逐项检查后再决定复用范围。

| 当前差异 | 处理建议 |
|---|---|
| `setEnableOverScrollBounce(true)`、`setEnableOverScrollDrag(true)` | 保留显式设置和触底回弹，不假设库的默认值 |
| `setEnableNestedScroll(true)`、`setEnablePureScrollMode(false)` | 保留原嵌套滚动和下拉行为，回归键盘弹出与收起 |
| Activity 级 `SearchViewModel.commands` | 继续处理 `ExecuteSearch` 和 `ClearResult`，不引入 onResume 自动加载 |
| 原订阅顺序为命令、状态、事件 | 现有公共函数在 initView 就启动收集。先测首次搜索和重建时序，必要时只共享渲染部分 |
| 搜索快速切换 | 模拟旧词晚返回、清空后登录、重新输入同词、结果为空后重试。确认无旧数据闪回和重复请求 |

优先保留搜索页专属设置，再调用可证明等效的公共逻辑。若无法保持订阅顺序，可拆出无副作用的列表渲染函数，让搜索页保留初始化与命令订阅。若收益很小，保留 A1 的四态复用即可，记录原因。不要给所有列表增加“是否搜索页”开关。

**本批边界**　问答、公众号尚有独立 ViewModel。首页带 Banner、置顶和二楼，个人页有双层状态，我的分享有专属操作。A 阶段不强制接入整套绑定。新页面接入后不能保留第二份 `bindPageRequests`、`uiEvents` 或 Toast 逻辑。

## 4. 第二轮 B～D · 继续整理公共代码

### B　分页与 ViewModel

先写“输入页码 → 响应 curPage → 下一次请求”的参数化或表驱动测试。每个接口再验证过滤条件、取消、重试、末页和账号变化。只有规则相同才共用函数。

| 分类 | 当前入口 | 必须保留 |
|---|---|---|
| 从 0 开始 | 首页、知识体系、搜索、广场、收藏文章、书籍详情 | 常见下一页取 `curPage`，首两次请求 0、1 |
| 从 1 开始 | 项目分类、公众号、问答、用户主页、我的分享、消息、积分和排行 | 常见下一页取 `curPage + 1`，首两次请求 1、2 |
| 特例 | 最新项目接口、用户主页头部、首页多来源、Room 记录 | 最新项目与项目分类起点不同。无服务端分页的页面保持原策略 |

1. 对照通用分页基类和 `WxArticleViewModel`、`QuestionViewModel`，先比首次加载、刷新取消追加、跨页收藏与回顶。若状态和事件结构始终不同，仅提取页码计算、数据合并或任务判定，不新增通用大基类。
2. 验证两个公开列表加载两页后退出登录，序列应分别为 0、1、2 和 1、2、3。追加失败重试同页，末页不再发请求，刷新成功才替换列表和页码。私有数据遵守原有退出和账号隔离规则。
3. 模拟刷新先于旧追加返回、切关键词或用户 ID、账号切换后旧结果迟到、相同文章在置顶和普通列表同时存在。检查 `pageJob`、`changesDuringLoad` 与 `collecting` 不被旧任务误清理。
4. 事件发布保持单一来源，保留 `ArticleRepository` 与 `ArticleCollectStore` 各自的会话校验。不要把一次性事件替代可恢复状态。
5. 结束条件是已消除一组真实重复，或有测试证明不同实现需要保留。记录各页面的页码和例外，不能按“基类覆盖率”验收。

### C　依赖注入和包边界

| 次序 | 对象 | 实施步骤 | 回归重点 |
|---|---|---|---|
| C1 | `app/di/AppContainer.kt` 与 Repository | 查 `HomeRepository`、`TutorialRepository`、`PoetryRepository` 的构造、默认值和 getInstance 调用。先改生产调用点，再清无引用入口 | 启动顺序、实例作用域、测试可注入、备用启动路径 |
| C2 | `ui/widget/refresh/ShiciRefreshHolder.kt` | 当前仍调用 `PoetryRepository.getInstance()`。优先用现有容器或局部传入，确保网络初始化完毕 | 诗词头、断网回退、重复刷新、Token 获取 |
| C3 | `DailyNewsPlatform` 与 `InterceptHost` | 排查 `core/config/SettingUtils`、`InterceptHostCodec`、相关 UI 和测试。共享配置类型按用途归位，不改存储语义 | 平台编码和默认值、黑白名单 JSON 字段、按 host 判等、读旧数据再重启 |
| C4 | `domain/activation/ActivationStore.kt` | 保留记录与接口，将 SharedPreferences 实现移至 `data/local` 并由容器构造 | 偏好文件名、键、账号隔离、读取旧记录、退出后清理 |
| C5 | `domain/passcode/CopiedTextProcessor` | 分开平台剪贴板读取、业务解析和页面反馈。保留既有调用时机和去重 | 未同意隐私时、重复内容、无权限、空文本、回到前台 |
| C6 | `ui/adapter/ArticleListAdapter` | 梳理作者、分类和正文入口。优先复用已有路由或动作回调，同步核对 `CollectedArticleAdapter`、`MineShareArticleAdapter` | 作者为空、无分类、登录拦截、重复点击、外链返回栈 |

`RouterMap`、`UrlOpenUtils`、`TtsNotification`、`LauncherIconManager` 等可能必须知道目标组件。记录合理例外。移动组件前核对 Manifest、启动图标别名、PendingIntent、深链和外部入口。本阶段维持现有注入方式，无明确收益时保留单一 AppContainer。

### D　工具、命名与冗余清理

- 按纯函数、Android 平台操作、视图辅助和业务规则整理 `core/util`、`core/ext`、`ui/util`。同名方法先核对空值、单位、线程与副作用。一次只处理一组调用方。
- Kotlin 扩展迁移要核对 Java 调用、`@JvmStatic`、重载、XML 自定义控件构造、反射及序列化。命名变更与行为调整分开。
- 清理候选至少检查 Kotlin / Java、Manifest、XML、生成 Binding、字符串动态引用、测试和三个 flavor。旧名 `layout_brvah_load_more.xml` 仍由 `DroidLabRefreshFooter` 使用，不能凭名字删除。
- 每次删除附原路径、引用证据、保留原因或替代入口，清理本批造成的空目录。活跃布局合并留到第四轮。第二轮 65～90 个文件只是早期估算，不要求达到数量。

## 5. 第三轮 · 按交互拆分大型页面

**完成标准**　每次只迁走一个能明确描述输入、输出和释放时机的职责。界面代码仍使用原布局和绑定。行数只是基线，不设减行目标。先给原方法的进入条件、操作顺序、退出路径留记录，再移动逻辑。

| 批次与源码（相对 feature/） | 建议从这些方法开始 | 暂留原页 | 必测路径 |
|---|---|---|---|
| 3A　`home/fragment/HomeFragment.kt`，510 行 | 先迁 `updateActionBarByConfig`、背景与图标颜色计算。再单独处理 `initSecondFloor` 监听 | Banner 可见性、宿主状态栏通信、Fragment 事务与生命周期顺序 | 无远程配置、纯色/图片背景、夜间、快速切 Tab、普通刷新与深拉分界、把手返回、旋转或重建 |
| 3B　`main/activity/MainActivity.kt`，534 行 | 先拆稍后读横幅 `showReadLaterBanner` / `dismissReadLaterBanner`，再拆稳定版与测试版更新提示 | 隐私弹窗先后顺序、主窗口 Insets、前后台与剪贴板入口 | 冷启动、二次启动、横幅重复关闭、弹窗覆盖顺序、下载取消，googlePlay 不走应用内更新 |
| 3C　`web/WebActivity.kt`，649 行 | 先拆地址栏焦点和按钮状态，再拆菜单、快捷弹窗、`extractPageShareInfo` | PageHost 组装、导航策略、返回优先级、页面销毁 | URL 编辑、收键盘、网页前进后退、站内外链接、阅读切换、销毁后迟到回调 |
| 3D　`reader/ReaderActivity.kt`，997 行 | 参照现有 `reader/delegate/ReaderDiscussionDelegate`，分次处理 `setupFloatControls`、`toggleFloatIcons`、预览入口与朗读 | `mountReaderPageHost`、`mountBrowserFallbackHost`、锚点保存和 PageHost 释放 | 讨论锚点、阅读进度、掘金恢复、原文回退、TTS、站外收藏、渲染恢复、重建 |
| 3E　`reader/preview/ImagePreviewActivity.kt`，895 行 | 先拆 `setupThumbnails` 与 `updatePageChrome`，再评估保存、分享和 MIME 处理 | 缩放矩阵、拖拽退出、转场坐标和返回动画 | 横竖长图、双击与双指、切图后下拉取消/退出、缩略图同步、保存失败与分享回退 |

**每个页面的做法**

1. 写出事件源、当前状态所有者、目标 View、延时任务、动画、监听器和销毁路径。在提取前记录一次打开、取消、返回和重建。
2. 纯计算优先用局部函数。需要多步协作时再引入本功能内的委托类，只传必要控件和回调。不要在 ViewModel、全局单例中保存 Activity、Fragment 或 Binding。
3. Fragment 在视图创建时绑定，在 `onDestroyView` 且 Binding 仍有效时释放。把原有解绑、动画取消、观察停止与资源释放顺序一起迁移。Activity 维持 `onPause` 的进度保存和 `onDestroy` 的释放。
4. 对照初次打开和连续多次进入退出。若出现重复监听、返回行为不同、动画起点偏移、视图残留或跨页面写入，退回该职责。若新类需要完整页面及大量可写字段，先保留原方法，记录为什么不拆。

## 6. 第四轮 · XML、样式与资源治理

**先留对照，再优化结构。** 当前 `app/src/main/res/layout` 有 141 个受跟踪布局，按文件内容重新核对为 **6 组、13 个字节相同的 XML**。旧计划中的 14 个是早期版本统计。`fragment_knowledge_navigation.xml` 已带 `NestedScrollableHost`，与三份 Activity 布局不同，必须单独保留该手势容器。

| 顺序 | 相同布局（省略 .xml） | 可行路线与风险 |
|---|---|---|
| 4A | `fragment_message_readed`、`fragment_message_unread` | 首批试点。先共享布局，保留两套 Adapter、已读逻辑、点击与刷新。下一提交单独评估最外层 LinearLayout |
| 4B | `fragment_project_article`、`fragment_wx_article` | 共用前先验证分类入参、裁剪、滚动条、子页可见性和回顶。不要把知识体系页顺手并进来 |
| 4C | `fragment_collection_article`、`fragment_collection_link` | 仅复用外壳，收藏文章、链接编辑、侧滑和删除交互仍独立 |
| 4D | `rv_item_read_later`、`rv_item_read_record` | 核对 Binding 类型、时间字段、复制与打开、删除、行间距、单开和复用复位 |
| 4E | `fragment_article_list`、`fragment_knowledge_article` | 先查前者是否仍在使用，若完全无引用单独删除，无需为死资源创造新抽象 |
| 4F | `activity_collection`、`activity_host_interrupt`、`activity_message` | 评估相同标题/Tab 容器。先核对各自的安全区、状态保存与返回，收益很小时保留 |

**4A 具体操作**

1. 固定已读、未读两页的空列表、短列表、长列表、失败和重试。截取顶部、列表中部、底部及页脚，录制切页、标已读、返回、刷新和加载更多。
2. 第一次只共用一份语义明确的消息列表 XML，同步更换两个 Fragment 的生成 Binding 类型与 inflate 引用。保留 View 树、ID、背景、`StateView_Center`、RecyclerView 属性。确认无旧引用后清理旧布局。单独验证和提交。
3. 第二次评估移除最外层 LinearLayout。它承担 `?android:attr/colorBackground` 和父布局参数，删除前确认 MultiStateView 可以接管。检查 Binding 的 root 与 msv 字段变化、根 ID、父容器 LayoutParams、状态恢复、背景覆盖和无障碍顺序。
4. 若去层后拿不到相同尺寸、绘制、触摸和恢复行为，保留原层级。共享 XML 的收益可单独保留。不要用负边距、强制延时、额外透明层或反复 requestLayout 掩盖差异。

**全局样式规则**

- 优先使用 `attrs_theme.xml`、`skins.xml`、`colors_skin.xml`、`values-night`、`styles_title_bar.xml`、`styles_text.xml`、`styles_widget.xml`、`dimens*.xml`。相同数值不代表同一语义，不全局替换所有 16dp。
- 区分 `StateView_Top` 和 `StateView_Center`。检查 pressed、selected、disabled、深色、五种皮肤、字体放大和 RTL。国际化保留占位符、格式参数与换行。
- 首页刷新控件与四态层级、二楼背景与遮罩、抽屉占位、主 Tab 底部 49dp 留位、侧滑双层、Web 容器和图片转场父布局均有交互职责。先核对父子索引、事件分发、Insets 与嵌套滚动，不能只凭层级截图判断冗余。
- 保持 `TopBarLayout` 的顶部避让，根容器处理左右和底部，键盘与底栏不能叠加。保留原来的标题、字体基线、心形收藏动画、页脚跟随及侧滑复位。

## 7. 第五轮 · 性能、内存与生命周期

先复现，再定位，最后单独修改。固定设备、构建类型、系统设置、数据、缓存冷热、操作路径和采样窗口。模拟器适合找功能差异，最终流畅度判断优先使用同一台测试真机。没有测量数据时不宣称性能提升。

| 批次 | 可复现操作 | 采集与定位 | 通过条件 |
|---|---|---|---|
| 5A 启动 | 同一入口冷启动、热返回、前后台切换，分开记录 | 系统跟踪、首帧和首个可交互时刻，检查 Startup、主线程 I/O 和重复初始化 | 可重复的耗时无退化，隐私、登录态和首屏初始化顺序不变 |
| 5B 列表 | 固定长列表往返滚动、收藏、刷新、追加 | 比较完整绑定与 CollectPayload 次数、DiffUtil 标识、Coil 加载、帧耗时、重复请求 | 单项变更不造成非必要整表刷新，无图片错位、闪烁或动态标签叠加 |
| 5C 主界面 | 切 Tab、拖二楼、侧滑行、关闭遮罩 | Layout Inspector、GPU 过度绘制、系统跟踪、动作录屏 | 绘制代价不升，原先的手势命中、动画速度和底栏位置保持一致 |
| 5D 阅读与预览 | 同内容循环进入退出 Web、阅读、图片预览，建议 10 次，分别记录第 1、5、10 次 | Profiler、堆引用链、`dumpsys meminfo`，查 PageHost、WebView、Handler、动画、TTS、Bitmap 和监听器 | 释放后无持续累积的旧页面引用。区分正常缓存与泄漏，不手动 recycle Coil 回调的 Bitmap |
| 5E 生命周期 | 旋转、后台恢复、销毁再建、快速切换用户或关键词 | 检查 `viewLifecycleOwner`、重复收集、旧任务、弹窗与事件次数 | 不访问已清空 Binding，无重复提示或旧数据回写，位置和输入按原约定恢复 |

建议耗时场景预热后至少重复 5 次，记录样本数、中位数和范围。长滚动另看慢帧与高分位耗时。不要拿不同设备、不同构建类型或不同网络的数据比较。发现问题后记录证据、最小修改、改后复测和撤销方式。不要为一次测量永久添加监控依赖。

## 8. 第六轮 · 全项目收尾与交付

- [ ] **6A 功能清单**　按 `book / explore / home / knowledge / login / main / mine / navigation / project / question / reader / web / wxarticle` 逐一登记入口、登录态、核心路径、异常路径、返回和恢复。补充扫码、深链、通知、设置、更新、语言、换肤和自定义图标。
- [ ] **6B 跨页一致性**　首页收藏 → 阅读页 → 收藏列表 → 取消 → 返回。搜索 → 用户页 → 登录或退出 → 返回继续翻页。消息标已读 → 切 Tab → 返回。检查数据、提示、位置和请求次数。
- [ ] **6C 源码与资源**　回扫旧包、重复依赖、反向引用、空目录、失效文档、废弃 API 和无调用资源。保留有用途的兼容代码，给出例外说明。禁止按单次静态扫描整批删除。
- [ ] **6D 构建矩阵**　汇总应用、刷新库与 Web 核心测试。涉及变体差异时核对三个 flavor、应用 ID、入口、资源和更新开关。签名与发布独立处理，不为验收上传包、动密钥或发布版本。
- [ ] **6E 验收归档**　记录测试命令、版本、通过/失败/跳过数、截图、录屏、性能对照、未验证项、回退点。同步三份根文档和本手册的进度，避免让下一位 AI 重做已完成工作。
- [ ] **6F 最终报告**　按用户可见行为写结论。分别陈述已验证、未覆盖、已知问题和保留原因。若存在阻塞或可重复的功能、视觉、性能回退，明确标记，不能宣称全部完成。

## 9. 构建、验证和验收命令

### 9.1 本地环境

本机项目根目录 `F:\AndroidProj\DroidLab`，JDK 17 在 `D:\JDK17`，SDK 在 `D:\SDK`。其他机器按实际位置调整。基线为 minSdk 24，compileSdk / targetSdk 37。版本定义见 `build-logic/convention/src/main/kotlin/ProjectConfig.kt`。日常以 PerDebug 为主。

| flavor | 应用 ID | 应用内更新 |
|---|---|---|
| per | `per.goweii.wanandroid` | 开启 |
| com | `com.goweii.wanandroid` | 开启 |
| googlePlay | `com.cuizhen.wanandroid` | 关闭 |

以 `build-logic/convention/src/main/kotlin/droidlab.android.application.gradle.kts` 为准。旧文档写的“两种 flavor”不适用于当前快照。不要把另一台机器的 local.properties、密钥或 Gradle 缓存一起提交。

### 9.2 日常验证

```powershell
$env:JAVA_HOME = 'D:\JDK17'
.\gradlew.bat :app:testPerDebugUnitTest --offline --console=plain
if ($LASTEXITCODE -ne 0) { throw 'PerDebug unit tests failed' }
.\gradlew.bat :app:compilePerDebugAndroidTestKotlin --offline --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Instrumentation compilation failed' }
git diff --check
git diff --stat
git status --short
```

`--offline` 依赖已有缓存。缺缓存时按当前环境权限正常获取依赖，别更改版本掩盖环境问题。Gradle 锁目录不可写时检查缓存路径与写权限。想强制重跑本地测试可将 `--rerun` 紧跟在测试任务后。设备测试编译成功不等于设备测试通过。

```powershell
$reports = Get-ChildItem 'app/build/test-results/testPerDebugUnitTest/TEST*.xml'
if (!$reports) { throw 'No test reports' }
$results = $reports | ForEach-Object {
    ([xml](Get-Content -Raw -Encoding UTF8 -LiteralPath $_.FullName)).testsuite
}
$results | Measure-Object -Property tests,failures,errors,skipped -Sum | Format-Table Property,Sum
```

涉及资源、依赖或公共构建配置时，按范围追加 `:app:assembleComDebug`、`:app:assembleGooglePlayDebug`、`:app:lintPerDebug`。刷新库或 Web 核心有改动时，分别运行 `:refresh-layout-kernel:testDebugUnitTest`、`:refresh-layout-ktx:testDebugUnitTest`、`:web-core:testDebugUnitTest`。若任务名变化，用对应模块的 `tasks --all` 核实。历史上 `ReaderRequestGuardTest` 可能受 Robolectric 与 SDK 37 兼容性影响，须复查并独立记录，不能预判为本轮回归或直接忽略。

### 9.3 设备测试

优先使用隔离测试设备。此前连接的手机已安装同包名应用，直接覆盖或某些 connected 测试流程可能影响原数据。先核实设备列表，明确指定测试模拟器。下例要求新建的专用模拟器。应用限制 ARM ABI，x86_64 模拟器需支持相应 ARM 转译。上一轮使用了 Android 14 Google APIs 镜像。

```powershell
.\gradlew.bat :app:assemblePerDebug :app:assemblePerDebugAndroidTest --offline --console=plain
if ($LASTEXITCODE -ne 0) { throw 'APK build failed' }
adb devices -l
$serial = Read-Host '输入专用测试模拟器序列号'
if ($serial -notmatch '^emulator-[0-9]+$') { throw 'Expected a test emulator' }
adb -s $serial shell getprop ro.boot.qemu.avd_name
adb -s $serial shell getprop ro.product.cpu.abilist
adb -s $serial shell pm list packages wanandroid
```

只在确认目标是本次可覆盖的测试环境后继续。以下路径对应基线产物，先核对实际文件名。

```powershell
adb -s $serial install -r -t app/build/outputs/apk/per/debug/app-per-debug.apk
if ($LASTEXITCODE -ne 0) { throw 'App install failed' }
adb -s $serial install -r -t app/build/outputs/apk/androidTest/per/debug/app-per-debug-androidTest.apk
if ($LASTEXITCODE -ne 0) { throw 'Test install failed' }
$runner = 'per.goweii.wanandroid.test/androidx.test.runner.AndroidJUnitRunner'
adb -s $serial shell am instrument -w -e capture true -e class per.goweii.wanandroid.ui.ArticleListScreenTest $runner
adb -s $serial shell am instrument -w $runner
```

如需复现上一轮含真实问答读取的验证，使用 `adb -s $serial shell am instrument -w -e liveSmoke true -e capture true $runner`。先确保可联网，使用测试环境，禁止真实账号写操作。该用例默认会跳过。除了退出码，还要检查输出中的 `OK`、`FAILURES`、超时、崩溃和条件跳过。设备相关用例包括 `SkinTest`、`EdgeToEdgeLayoutTest`、`MainTabLayoutTest`、`NestedSwipeLayoutTest`、`RefreshLayoutTest`、`QuestionViewModelTest`、`QuestionTabSmokeTest`、`ArticleListScreenTest` 与 `NetworkLogTest`。

### 9.4 截图对照和重现

交接压缩包内 `baseline/` 为第一轮验收后的 6 张固定数据截图。原本机路径 `build/quality-avd/AFTER/` 属于构建产物，清理 build 后可能消失。它们只适合同设备条件下复核两个旧试点，其他页面或新配置要重新采集自己的改前基线。

- 采集前记下提交号、系统镜像、分辨率、密度、字体比例、语言、主题、导航、数据、账号状态、入口与滚动位置。先检查本次测试报告和截图时间，防止读到上次缓存。
- `ArticleListScreenTest` 的截图保存在目标应用私有缓存，通过 `run-as` 读取 Debug 包。以下示例用 Base64 规避 Windows PowerShell 对二进制重定向的影响。目录按轮次和改前改后区分，避免覆盖基线。

```powershell
$out = Join-Path $PWD ('build/review-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $out | Out-Null
$pkg = 'per.goweii.wanandroid'
$files = @(adb -s $serial shell run-as $pkg ls cache | Where-Object {
    $_ -match '^(Project|Knowledge)ArticleFragment-(CONTENT|ERROR|EMPTY)\.png$'
})
if ($files.Count -ne 6) { throw 'Expected six screen captures' }
foreach ($name in $files) {
    $data = adb -s $serial exec-out run-as $pkg base64 "cache/$name"
    if ($LASTEXITCODE -ne 0) { throw "Capture failed $name" }
    [IO.File]::WriteAllBytes((Join-Path $out $name), [Convert]::FromBase64String(($data -join '')))
}
Get-ChildItem $out -Filter '*.png' | Get-FileHash | Format-Table Hash,Path
```

- 等待 View 完成布局、列表项有实际高度、透明度恢复、动画结束。不要为了过测试关闭生产动画或更改产品时序。截到白帧时先核实取图时机，再判断是否有 UI 回归。
- 静态图先比文件哈希。不同则核对像素差异位置、状态、字体和系统配置。同一设备同一数据下，任何未解释的偏移、裁剪、涟漪、文字换行变化都需排查。动态图片和时间只允许遮住已说明的变化内容，不遮容器边界。
- 手势录制要覆盖按下、越过阈值、松手、动画结束和再次操作。日间、夜间、一套彩色皮肤作为普通页面样本，公共样式覆盖五种皮肤 × 日夜。另测放大字体、英文长文本、阿拉伯语 RTL、窄屏、键盘弹出和两种系统导航。

## 10. 断点、提交和回退

每个批次的完成条件是改动范围可解释、目标测试通过、验收证据可定位、未覆盖项如实记录。首选小批本地提交，遵从当前会话的授权。已有用户暂存内容时保持其原状，不能把它一起提交。未经明确要求不推送。

| 批次 | 当前状态 | 完成证据或下一步 |
|---|---|---|
| 第一轮 | 已验收，有限覆盖 | `cab72be6`，见第 2 节 |
| A0 | 已完成（2026-12-24，`edc122e1`） | 第 11 节：父容器回顶设备用例、六张截图哈希一致与夜间/红皮肤/三键/窄屏对照 |
| A1a / A1b / A1c | 已完成（2026-12-24） | 第 11 节；`91069cd6` / `84470381` / `d1903208` |
| A2a / A2b | 已完成（2026-12-24） | 第 11 节；`48d513ea` / `509f8821` |
| 第二轮 B | 已完成（2026-12-24） | 第 11 节；`72176567` / `9763b980` |
| 第二轮 C | 已完成（2026-12-24） | 第 11 节；`d87b7b86` / `4ecbea3f`。D 仍待做 |
| 第二轮 D | 已完成（D1 死代码清理，2026-12-24） | 第 11 节；`49040e61`。目录拆分/命名未做，见记录 |
| 第三轮 3A | 已完成两段（2026-12-24） | 第 11 节；`bc60c44a`（actionBar）+ `fa31da31`（二楼监听） |
| 第三轮 3B | 部分完成（2026-12-24） | 第 11 节；`3499fd15`：稍后读横幅 → ReadLaterBannerDelegate；更新提示等其余未做 |
| 第三轮 3C | 部分完成两段（2026-12-24） | 第 11 节；`de9e82d9`（地址栏）+ `57bd447c`（分享信息解析）；菜单/快捷弹窗未拆 |
| 第三轮 3E | 已完成两段（2026-12-24） | 第 11 节；`4d6781a6`（缩略图/文案）+ `98dd4b2c`（保存/分享/MIME） |
| 第三轮 3D | 部分完成三段（2026-12-24） | 第 11 节；`a4d5be8f`（浮球状态/动画）+ `c56617ca`（点击/触摸监听）+ `e4f40f13`（预览入口）；朗读未拆 |
| 第四轮 4A | 已完成（2026-12-24） | 第 11 节；`8224c8ea`：两页共用 `fragment_message_list.xml`；去最外层未做 |
| 第四轮 4B～4F | 已完成（2026-12-24） | 第 11 节；`d62c6ead` / `d0065619` / `02d0eb01` / `46bb6a93` / `67506225` |
| 第五轮 5A～5E | 待做 | 有测量依据的专项优化 |
| 第六轮 6A～6F | 待做 | 全项目复核与交付 |

**续做记录模板**　每完成一组或必须中断时追加一条。若上下文紧张，优先保存前四行。

```text
日期、分支、最后通过的提交号
当前批次、已完成步骤、未提交文件
剩余任务、第一条可执行操作
已知失败、复现条件、不得覆盖的用户改动
目的、允许的行为变化、必须保留的差异
验证命令及通过/失败/跳过数
设备配置、截图/录屏位置、尚未覆盖的场景
本批提交、对应回退点、后续依赖
```

出现 UI 或交互回退、重复请求、跨账号数据污染、生命周期泄漏或明显性能下降时，暂停向同类页面推广。先固定复现，再修复本批或按授权撤销对应提交。已提交的依赖从后往前处理，保留有效回归测试。禁止用全仓库重置或清理未跟踪文件的方式回退。

**若只剩一次短会话**　优先完成一个可验证小组。不要为了完成文件数同时启动多个半成品。把现场写清，下一位 AI 可直接从记录继续。

---

## 11. 执行记录（第二轮起）

### A0 · 两页父容器回顶与配置基线（2026-12-24）

**基线与环境**
- 起点 `cab72be6`；接手时 `origin/refactory...HEAD` 为 0/19，`git merge-base --is-ancestor cab72be6 HEAD` 返回 0。`HANDOFF.md` 的 2 行链接修改与 `DROIDLAB_HANDOFF.md` 作为交接材料先提交（`7d5172bf`）。
- 改动前：`:app:testPerDebugUnitTest --offline` 153 通过 / 0 失败 / 0 跳过 / 0 错误；`:app:compilePerDebugAndroidTestKotlin --offline` 成功。
- 新建专用 AVD `droidlab-r2-api34`：Android 14 / API 34，google_apis x86_64，1080×2280，440 dpi，`hw.keyboard=yes`，4G RAM；`-no-window -no-snapshot -gpu swiftshader_indirect`，WHPX 可用。真机 `a3a30a23` 未安装、未操作。AVD 在 `D:\SDK\.android\avd\droidlab-r2-api34.avd`。

**新增用例与结果**
- 新增 `app/src/androidTest/java/per/goweii/wanandroid/ui/ArticleListScrollTopScreenTest.kt`（提交 `edc122e1`），独立于两行数据的 `ArticleListScreenTest`，不改它的数据和截图。40 条假数据，断言 `computeVerticalScrollRange() >= list.height * 3`。
  - `projectCategoryScrollTopFromProjectFragmentHost`：真正的 `ProjectFragment` 父宿主（`childFragmentManager`，注入 `ProjectViewModel` / `ProjectArticleViewModel`）；`requestScrollTop(1)` 不滚动；`requestScrollTop(0)` 回到第 0 行；detach/attach 重建视图后一次请求只触发一次 `smoothScrollToPosition`（计数 `LinearLayoutManager`），再请求一次累计 2 次。
  - `knowledgeArticleScrollTopFromActivityScopedHostViewModel`：Activity 作用域 `KnowledgeArticleHostViewModel`，同样三条断言通过。
- `am instrument -w -e capture true` 全量：`OK (16 tests)`；其中 `QuestionTabSmokeTest` 未传 `liveSmoke` 时按 `assumeTrue` 条件跳过。该类比传参单独运行 `-e liveSmoke true -e capture true`：`OK (1 test)`（联网问答，用后已恢复 `isShowQA`）。
- 六张 `ArticleListScreenTest` 截图（1080×2280）与第一轮 `build/quality-avd/AFTER` **逐文件 SHA-256 一致**（CONTENT `9470a3cf…`，EMPTY `298b5fb1…`，ERROR `81971af5…`；两页同哈希）。

**多配置对照（同 emulator / 数据 / 入口，`ArticleListScreenTest -e capture true`）**
- 夜间：App 默认主题是 LIGHT，`cmd uimode night yes` 不切换；改用 App 的 `shared_prefs/setting.xml` 中 `KEY_THEME_MODE=2`（DARK），force-stop 后重跑。六张均变化，CONTENT 平均亮度 245→22（Pillow 采样）。`KEY_SKIN=red`（日间）：CONTENT 78448→78098 字节且哈希变化；EMPTY/ERROR 与默认一致（这两态为中性配色）。
- 三键：`settings put secure navigation_mode 0` 后用例通过；Fragment 位图与默认一致（`drawToBitmap` 不含系统导航条，不能替代整窗检查）。随后恢复手势 `2`。
- 窄屏：`wm size 720x1560`（保持 440 dpi）后用例通过，三态位图均变小（89975/18464/22683），长标题换行生效；随后 `wm size reset`。
- 真实 UI 冒烟：首次 `MainActivity` 隐私弹窗 Agree 后，底部 **Square → Home** 切页并返回，`uiautomator dump` 文本确认两页内容；随后恢复 `navigation_mode 2`、`wm size` 与 `setting.xml` 原文件。
- 证据（未跟踪，在忽略的 `build/quality-r2/`）：`a0-instrument.txt`、`a0-live-smoke.txt`、`A0-AFTER/`（日间默认，同第一轮 AFTER）、`A0-AFTER-night/`、`A0-AFTER-red/`、`A0-AFTER-nav3/`、`A0-AFTER-narrow/`、`setting-default.xml`、`setting-night.xml`、`setting-red.xml`。

**未覆盖 / 注意**
- 当前模型不能读图，未做整窗、系统栏、皮肤页的人工目视比对；上述只用哈希、尺寸与平均亮度等数值，不宣称“目视通过”。
- 未录屏，未在真机验证三键/手势切换动画，未做五皮肤×日夜完整矩阵（本批没改公共样式，按手册只补默认夜间 + 红色皮肤）。
- 待第六轮核对：`ProjectFragment` 在 `app/src/main` 内**无生产引用**（主 Tab 为 Home / Square / [QA] / Navigation / Mine），入口可能已在早期迁移中移除，不是本批引入。`KnowledgeFragment` / `KnowledgeArticleActivity` 仍有引用（Navigation 主 Tab 的“知识体系”、文章标签）。
- 复跑：`adb -s emulator-5554 shell am instrument -w -e capture true -e class per.goweii.wanandroid.ui.ArticleListScrollTopScreenTest per.goweii.wanandroid.test/androidx.test.runner.AndroidJUnitRunner`。

### A1 · 四态渲染等价替换（2026-12-24）

- `91069cd6` A1a：BookFragment、BookDetailsActivity、KnowledgeFragment、KnowledgeArticleActivity、NaviFragment、BookmarkFragment（6）。
- `84470381` A1b：CoinActivity、CoinRankActivity、MineShareActivity、ReadLaterActivity、ReadRecordActivity、CollectionArticleFragment、CollectionLinkFragment、MessageReadedFragment、MessageUnreadFragment（9）。
- `d1903208` A1c：ExploreFragment、HomeFragment、QuestionFragment、WxArticleFragment、UserArticleFragment、SearchResultFragment（6）。
- 每组只把与手册样例逐字一致的 5 行 `when (state.viewState)` 换成 `binding.msv.renderPageState(state.viewState)`；移除不再使用的 `PageViewState` import，在原 state import 位置补 `renderPageState`。`MultiStateUtils` 仍被 `setEmptyAndErrorClick` 使用，保留。
- **现场差异**：`QuestionFragment` 原用 `feature/question/viewmodel/PageViewState`（与公共枚举四值完全相同的局部枚举）。同组内删除该局部枚举，`QuestionUiState` 改用 `ui.state.PageViewState`（`QuestionFragment`、`QuestionViewModelTest` 的 import 同步），随后完成该页 when 替换。枚举常量、顺序、语义相同，纯类型统一。
- **未替换**：`UserPageActivity`（外层 EMPTY/ERROR 都展示错误，内层 `msvList` 只分 CONTENT 与其余；保留两套状态），`MineFragment`（只处理刷新）。`feature` 内现在只剩 `UserPageActivity` 1 处 `PageViewState.CONTENT -> MultiStateUtils.toContent`。
- 验证（每组）：`git diff --check`；`:app:testPerDebugUnitTest --offline` 153 通过 / 0 失败 / 0 跳过；`:app:compilePerDebugAndroidTestKotlin --offline` 成功。A1 完成后重新安装 APK 跑 `am instrument -w -e capture true`：`OK (16 tests)`；六张截图与第一轮 AFTER 逐文件哈希仍一致（`build/quality-r2/A1-AFTER/`、`a1-instrument.txt`）。
- 未覆盖：未对 A1 涉及的 21 页逐页真机走查；视觉复核仅限原有的两页六态截图。

### A2 · 标准文章列表复用（2026-12-24）

- `48d513ea` A2a 广场：`UserArticleFragment` 的 `LinearLayoutManager`、关闭 change 动画、Adapter、空错重试、刷新设置、`bindPageRequests`、两处 collect 改成 `viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)`。保留标题双击回顶（`Config.SCROLL_TOP_DOUBLE_CLICK_DELAY`）、右侧分享按钮、`onResume` 的 `loadInitialIfNeeded()`、`scrollTop()`、`onDestroyView` 先 `rv.adapter = null` 再 `super`。`observeState` 覆写变空后删除（基类默认即可）。`UserArticleViewModel` 的 `ArticleShared` 重试、`ArticleDeleted` 仅移除目标条目未改。
- `509f8821` A2b 搜索：保留搜索页专属 `setEnableOverScrollBounce(true)`、`setEnableOverScrollDrag(true)`、`setEnableNestedScroll(true)`、`setEnablePureScrollMode(false)`（在 `bindArticleList` 前设置，公共函数不覆盖这四个），再 `bindArticleList`。`observeState` 只保留 activity 作用域 `SearchViewModel.commands` 的 `ExecuteSearch` / `ClearResult` 订阅。
  - 订阅顺序评估：原为“命令 → 状态 → 事件”，复用后状态/事件由 `bindArticleList` 在 `initView` 启动、命令仍在 `observeState`；两者同一 `onViewCreated`、同一 `viewLifecycleOwner` STARTED 开始。命令只在用户提交时发射且 SharedFlow 无 replay，状态为 StateFlow（订阅即得当前值），两条路径没有相互依赖注册先后；因此采用完整复用。若后续回归出现时序问题，可退回到只共享列表渲染。
- 验证：每组 `git diff --check`；`:app:testPerDebugUnitTest --offline` 153/0/0/0；`:app:compilePerDebugAndroidTestKotlin --offline` 成功。A2 完成后重装 APK 跑全量 instrument `OK (16 tests)`（`build/quality-r2/a2-instrument.txt`、`a2b-instrument.txt`）。
- 模拟器真 UI 冒烟：主界面 Square Tab 加载真实列表成功；从首页搜索按钮打开 `SearchActivity`，输入 `Android` 提交 → 列表显示 Android 结果；点 `aiv_clear` 清空，输入 `Kotlin` 提交 → 列表刷新为 Kotlin 结果；无崩溃。未做登录写操作。
- 未覆盖（自动化）：未新增专项 UI 计数用例验证“一次点击只发一次请求、失败只提示一次、失败提示次数、双击回顶、发布后刷新、删除后仅移除目标条目”。其中 0-based 分页、`ArticleShared` 刷新、`ArticleDeleted` 移除由既有 `MainBatchAViewModelTest` 覆盖；列表四态、分页/重试、收藏回滚的绑定由 A0 的公共函数设备用例与既有 JVM 覆盖。搜索的旧词晚返回、清空后登录、同词重搜、空结果后重试、首次搜索与重建时序没有专项自动化，保留到 5E 继续。
- 备份/回退点：`48d513ea`（A2a）、`509f8821`（A2b）；再之前 `5d9bcea3` 为 A1 文档。

### B · 分页与 ViewModel（2026-12-24）

- `WxArticleViewModel` / `QuestionViewModel` 与 `PagedArticleViewModel` 逐段重复（只有校验文字、firstPage、fetch 不同）。两者改为继承 `PagedArticleViewModel`，删除 `QuestionUiState.kt` / `WxArticleUiState.kt`，fragment 与测试改用 `ArticlePageUiState` / `ArticlePageUiEvent`（`72176567`）。`QuestionViewModel` 增加默认 `eventBus = AppEventBus` 参数，与 Paged 对齐，调用方可省略。
- 页码表：0-based = 知识体系、搜索、广场（0,1,2）；1-based = 项目分类、公众号、问答（1,2,3）。下一页 = 响应 `curPage + firstPage`（0-based 接口的响应 curPage 从 1 开始）。最新项目接口、用户主页头部、首页多来源、Room 记录未改。
- 新增 `app/src/test/java/.../ui/viewmodel/PagedArticleContractTest.kt`（7 个 `@Test`，表驱动覆盖六种来源，`9763b980`）：首次请求页；连续两页的请求页序列；curPage=10 时下一次请求 = 10+firstPage；过滤参数（cid / keyword / chapterId / 无）；末页后 loadMore 返回 Cancelled 不再请求；追加失败保留内容并重试同页；退出登录不重载且游标续接；追加在途中 refresh 取消旧任务并回到首页替换；搜索换词取消旧请求且旧结果不回来。
- 验证：`:app:testPerDebugUnitTest --offline` **160** 通过 / 0 失败 / 0 跳过（原 153 + 7）；`:app:compilePerDebugAndroidTestKotlin` 成功；重装后全量 instrument `OK (16 tests)`（`build/quality-r2/b-instrument.txt`）。
- 未覆盖：没有新增跨页收藏的专项契约（沿用既有 ArticleCollectRequests / ArticleCollectStore / Wx 测试）；“首页同文章同时置顶与普通”“切换用户 ID”仍只有既有 HomeRepository/HomeViewModel 测试；B 后未逐页真机走查。

### C · 依赖注入与包边界（2026-12-24）

- C1/C2（`d87b7b86`）：`HomeRepository` / `TutorialRepository` 的 `getInstance()` 无调用方，`PoetryRepository.getInstance()` 只有 `ShiciRefreshHolder` 一处，三者都删除。`ShiciRefreshHolder` 构造注入 `PoetryRepository`；`RefreshLayoutInitializer`（App Startup，主进程）调用 `ShiciRefreshHolder.install(context.appContainer.poetryRepository)`。解析容器 `poetryRepository` 会确保 NetworkInitializer / tokenManager 已就绪，`AppStartupInitializer.dependencies()` 里 NetworkInitializer 也排在 RefreshLayoutInitializer 之前。
- C3：`DailyNewsPlatform` 从 `feature/explore` 移到 `core/config`；`InterceptHost` 从 `feature/mine/model` 移到 `core/web/policy`，引用 import 同步。prefs 文件名、键、JSON 字段、枚举 code 与 `fromCode` 默认值未改（`LegacyModelsMigrationTest`、`ExploreViewModelTest` 通过）。
- C4：`SharedPrefsActivationStore` 移到 `data/local/SharedPrefsActivationStore.kt`（prefs 名 `wanandroid_activation_prefs`、键 `activation_user_id` / `activation_code` 未改）；`ActivationRecord` / `ActivationStore` 留在 domain；删除无引用的 `ActivationManager.getInstance()`，`PasscodeExecutor.activationManager` 改为必填（容器总是传入）。
- C5：新增 `core/util/ClipboardTextReader.readPrimaryText()`（原读剪贴板代码原样搬运）；`CopiedTextProcessor` 构造为 `(readClipboardText, parsePasscode, logIgnored = { LogUtils.d(...) })`，移除 `getInstance()` 及其 Android / AppContainer 依赖；`AppContainer.copiedTextProcessor` 为唯一实例，`MainActivity`、`CopiedLinkDialog`、`PasswordDialog` 改用容器实例。`processed()`、`isDiff` 去重、回调、`onStart` 的 500ms 调用时机未改。
- C5 测试：新增 `CopiedTextProcessorTest` 3 条（空文本 ignored 且不解析；口令解析→反馈→`processed()` 后同文本 ignored 且不再解析；普通文本解析后 ignored）。局限：JVM 单测里 `android.util.Log` 未 mock，日志改为可注入 `logIgnored`（生产默认仍 `LogUtils.d`）；链接判定依赖 `toUri()`（Android Uri），JVM 无法运行，**链接分支未加 JVM 用例**（分支代码未改，最初写的 1 条链接用例已删除）。
- C6（`4ecbea3f`）：新增 `core/router/ArticleCardRouter`（openArticle / openAuthor / openCategory / openTag），复用原有 `UrlOpenUtils.with(article).open`、`UserPageActivity.start`、`KnowledgeArticleActivity.start/startTag`，`ArticleListAdapter` 不再 import feature 页面；`CollectedArticleAdapter.openCollectedArticle` 改用 `UrlOpenUtils.with(item.article)` 再覆盖 articleId / collectId / collected（最终参数与改前一致）；`MineShareArticleAdapter` 经同一 `bindArticleCard` / `bindArticleCardCollection` 自动覆盖。“作者为空 / 无分类 / 登录拦截 / 重复点击 / 外链返回栈”没有新增自动化，沿用原实现与既有测试；本次只集中跳转入口，未加行为守卫。
- 验证：`d87b7b86` 后 JVM **163** 通过（153 + 7 B + 3 C5）/ 0 失败 / 0 跳过；`compilePerDebugAndroidTestKotlin` 成功；重装后全量 instrument `OK (16 tests)`（`build/quality-r2/c-instrument.txt`）。C6 后同样通过（`build/quality-r2/c6-instrument.txt`）。

### D · 工具、命名与冗余清理（2026-12-24）

- D1（`49040e61`）：用跨文件引用扫描（`app/src` 全部 Kotlin/Java/XML，排除 build）确认 33 个 util 函数其名称全仓库只出现一次（仅声明），删除：ViewExt `measureSize`/`setOnDebouncedClickListener`；AnimatorUtils `changeLargeViewSize`/`changeViewBgColor`/`changeViewHeight`/`changeViewWidth`/`doStringAnim`/`rotateCenter`；AppOpenUtils `openQQ`/`openWechat`/`openZFB`；ClickHelper `getDelay`/`onlyFirstIgnoreView`/`setDelay`；EditTextUtils 7 个；InputMethodUtils `disableShowSoftInput`；ResUtils `getAssets`；ShareUtils `shareLink`；SoftInputHelper `moveWithTranslation`；BitmapUtils `getBitmapFromPath`/`saveGallery2`；DisplayInfoUtils `dp2sp`/`px2sp`/`sp2dp`/`sp2px`；CacheUtils `getFilesDir`；Timer `setIncrease`（14 文件，475 行）。
- 保留 override 方法（SoftInputHelper `onGlobalLayout`/`onGlobalFocusChanged`、ViewExt 匿名 `onViewAttachedToWindow`、Timer `handleMessage` 等）不删；同名/可能反射用的保守保留。曾误删 `ViewPager2Ext.disableOverScroll`/`reduceDragSensitivity`（被同文件 `configureStandard` 调用，扫描漏算），已回退该文件——静态计数还需检查同文件内调用。
- 未做：`core/util` / `core/ext` / `ui/util` 的目录重排与同名方法语义归一（未发现确定可合并的同名冲突，未移动文件以免无谓 import 变动）；命名改动；资源无用扫描（`layout_brvah_load_more.xml` 仍被 `DroidLabRefreshFooter` 使用，不动）。D 的实质产出是 D1 的无调用函数清理。
- 验证：`:app:testPerDebugUnitTest --offline` **163** / 0 失败 / 0 跳过；`:app:compilePerDebugAndroidTestKotlin` 成功；`:app:assembleComDebug`、`:app:assembleGooglePlayDebug` 成功（三 flavor）；重装后全量 instrument `OK (16 tests)`（`build/quality-r2/d-instrument.txt`）；`git diff --check` 干净（修掉两处 EOF 空行）。

### 3A · HomeFragment（2026-12-24，第一段）

- `bc60c44a`：把 `updateActionBarByConfig`、`changeActionBarBgColor`、`setSecondFloorDefBgColor`、`isColorLight`、`setHeaderContentColor`、`changeActionBarMode` 以及 `backgroundVersion` / `headerDarkIcons` 状态迁到 `feature/home/delegate/HomeActionBarDelegate`。HomeFragment 只在 `initView` 创建（`HomeActionBarDelegate(this, binding) { main?.updateStatusIcons() }`）、两处调用（observeState 的 `HomeActionBarConfig` 事件、`loadData` 的 config）与 `onDestroyView` 失效并置 null；`darkStatusIcons` getter 改读 delegate（`view == null` 或 `dl.isClosed()` 时仍返回 null）。505 → 406 行。
- 行为保持点：图片背景的 version 校验、bitmap 顶栏采样 16 点、浅色判定（夜间优先）、主题色 fallback、二楼默认背景、标题 `setText(R.string.homepage)`、状态栏回调（lambda 实时解析 `main`，调用时机不变）都与原实现一致，仅改持有位置。
- **未做**：3A 第二段 `initSecondFloor` 监听拆分（同时接触 MainFragment 的 status/secondFloor/translateBottomBar、子 Fragment 事务、banner adapter、OnBackPressedCallback、动画与 `enteringSecondFloor` 状态，需要完整手势验证，本轮未动）；3B～3E 未开始。
- 验证：`:app:testPerDebugUnitTest --offline` 163 / 0 / 0；`compilePerDebugAndroidTestKotlin` 成功；重装后全量 instrument `OK (16 tests)`（`build/quality-r2/3a-instrument.txt`）；六张截图与第一轮 AFTER 哈希仍一致（`build/quality-r2/3a-AFTER/`）。未做首页真机走查（无远程配置/纯色/图片背景/夜间/快速切 Tab/深拉分界/把手返回/旋转未验）。

### 3B · MainActivity（2026-12-24，第一段）

- `3499fd15`：把 `showReadLaterBanner` / `dismissReadLaterBanner` 与 `readLaterBannerView` 状态迁到 `feature/main/delegate/ReadLaterBannerDelegate`（构造只接 Activity）。MainActivity 用 `ReadLaterBannerDelegate(this)` 懒初始化字段，`onDestroy` 调 `readLaterBanner.dismiss()`、`handleReadLater` 调 `readLaterBanner.show(readLaterModel) {...}`；删除 `readLaterBannerView` 字段、旧两方法与 8 个不再使用的 import。
- 行为保持：decorView 为空 / isFinishing / isDestroyed 时立即 onDismiss；先 dismiss 旧横幅；`applySystemBarsPadding(top,left,right)`；4s 自动消失（220ms 动画、位移 `-height` 至少 200f、alpha 0），点击打开 `UrlOpenUtils.with(link).open(activity)`；动画与状态与原文一致，仅改持有位置。
- 未做：3B 的稳定版/测试版更新提示拆分；3C～3E 未开始；没有横幅专项设备手工走查（重复关闭、弹窗覆盖顺序、下载取消、googlePlay 更新开关未验）。

### 3C · WebActivity（2026-12-24，第一段）

- `de9e82d9`：把地址栏编辑框的提交/焦点监听、焦点切换时 ivReader/ivInto 显隐与输入法、`updateAddressBarText`、`switchIconEnable`，以及 observeState 的地址栏/前进后退状态回显，迁到 `feature/web/delegate/WebAddressBarDelegate`。WebActivity 用 `WebAddressBarDelegate(binding, ::activeUrl, ::activeTitle, ::loadFromAddressBar, ::showQuickDialog, ::dismissQuickDialog)` 创建，`bindInputs()` 替代原两个监听器；移除 `etTitle`/`ivReader`/`ivInto` 三个 lateinit 字段，改用 `addressBar.editor` 与 `binding.ab.*`。删除旧 `updateAddressBarText` / `switchIconEnable` 与 5 个不再使用的 import（EditorInfo、EditText、ImageView、BuildConfig、InputMethodUtils）。
- 行为保持：IME 动作、失焦回显、快捷弹窗开关、输入法 show/hide 的调用顺序与原实现一致；observeState 的 canGoBack 图标与 canGoForward 图标透明度（0.382f）一致。
- 未做：3C 的菜单、快捷弹窗成员、`extractPageShareInfo` 等其余拆分；无 Web 页专项设备走查（返回优先级、地址编辑、键盘、站内外链接未验）。

### 3E · ImagePreviewActivity（2026-12-24，第一段）

- `4d6781a6`：把 `setupThumbnails` 与 `updatePageChrome` 迁到 `feature/reader/preview/ImagePreviewChromeDelegate`（构造传入 activity、binding 以及 images / isMultiImage / articleTitle / initialIndex 的读取回调）。`setupThumbnails(onThumbClick)` 返回 `ImagePreviewActivity.ImageThumbAdapter?`（多图时建立并返回，单图 null），Activity 保留 thumbAdapter 字段供翻页 `select`；`ImageThumbAdapter` 由 private 改 internal。
- Activity 删除两旧方法并改用 `chromeDelegate.updatePageChrome(...)`；删掉 setupThumbnails 后 `LinearLayoutManager` import 未用而删除。
- 行为保持：多图/单图切换、初始滚动位置、缩略图布局方向、页码、按钮启用与 0.35 透明度、标题 alt→caption→articleTitle→默认、caption 文案与格式化字符串均一致。
- 未做：3E 的保存、分享、MIME、缩放矩阵/下拉退出等其余拆分；无图片预览专项设备走查（横竖长图、双击双指、转场动画未验）。

### 3D · ReaderActivity（2026-12-24，第一段）

- `a4d5be8f`：把 `FloatIcon` 数据类、`floatIcons`（5 个图标的 View 引用列表）、`floatIconsVisible` / `floatIconsAnim` 状态以及 `doFloatTipAnim`、`toggleFloatIcons` 动画迁到 `feature/reader/delegate/ReaderFloatIconsDelegate`（构造只接 `ActivityArticleBinding`）。ReaderActivity 用懒加载字段 `floatIconsDelegate`；`setupFloatControls` 的 `FloatIconTouchListener` 图标列表/命中改为 `floatIconsDelegate.icons` / `iconFor(v)` / `showTip(matched)`，可见性判断与 toggle 改走 delegate；`onDestroy` 改 `cancelAnimations()`。删 `FloatIcon` 私有类与旧两方法，移除 6 个不再使用的 import。ReaderActivity 997 → 808 行。
- 行为保持：图标容器/阴影/tip 的引用集合、`isVisible` 初值 false、200ms tip 动画、300ms 展开动画、rotation/translation/alpha 数值与监听器顺序照搬；`setupFloatControls` 的点击回调（分享/稍后读/原文/收藏/朗读/双击收藏/返回）仍留在 Activity、逐字未改。
- 真机冒烟（a3a30a23，Android 12）：从首页点文章 → ReaderActivity；长按 fl_back → 浮球 5 个图标及 iv_close 的 UI 节点出现（y 1193–2243）→ 单点 fl_back 收起（图标节点消失）→ 返回 MainActivity；logcat 无 FATAL。设备套件 `OK (16 tests)`（`build/quality-r2/3d-phone-instrument.txt`）；JVM 163 通过。
- 未做：3D 的 `setupFloatControls` 监听体、朗读、预览入口等其余拆分；未逐项验证讨论锚点/阅读进度/掘金恢复/原文回退/TTS/站外收藏/渲染恢复/重建。

### 3A · HomeFragment（2026-12-24，第二段）

- `fa31da31`：把 `initSecondFloor` 的监听体整体迁到 `feature/home/delegate/HomeSecondFloorDelegate`（fragment、binding + 4 个宿主回调：status icons / setSecondFloorExpanded / translateBottomBar / bannerAutoPlay）。此前 `bookFragment`、`onBackPressedCallback`、`abcAnim`、`enteringSecondFloor` 字段也移入 delegate；`resetEntering()` 供 onStop 与 CloseSecondFloor 事件调用，`release()` 供 onDestroyView（取消动画并清进入状态）。HomeFragment 只在 initView 创建 delegate 并调用 setup()。
- 内部把 activity→fragment.activity、childFragmentManager→fragment.childFragmentManager、viewLifecycleOwner→fragment.viewLifecycleOwner、getString→fragment.getString、view→fragment.view 机械替换；`main?.` / `bannerHeaderAdapter?.` 改走回调。手势与动画常数、顺序未改（百分数 1.5、haptic、abcAnim、onDragging 的 alpha/scale、SimpleMultiListener 的 isSecondFloor 状态等）。406 → 219 行。
- 真机冒烟（a3a30a23，Android 12）：启动 MainActivity → 深拉 3 次 → UI 显示「书籍教程」二楼 → `input keyevent 4` 返回「首页」；logcat 无 FATAL。设备套件 OK (16 tests)（`build/quality-r2/3a2-phone-instrument.txt`）；JVM 163 通过。
- 未做：3A 相关交互未逐项复验（快速切 Tab、把手返回、旋转或重建、夜间/图片背景等）；按代码等价迁移 + 真机深拉/返回已验。

### 3E · ImagePreviewActivity（2026-12-24，第二段）

- `98dd4b2c`：把 `saveCurrentImage` / `shareCurrentImage` 以及私有的 `shareImageUrlFallback`、`downloadImageBytes`、`downloadAndSaveToGallery`、`downloadToShareCache`、`inferMimeType`、`mimeToExtension` 和 `DownloadedImage`/`CachedShareImage` 两个嵌套类迁到 `ImagePreviewSaveShareDelegate`（activity: ComponentActivity、currentItem 回调、showHint 回调）。`isSavingOrSharing` 状态移入 delegate；按钮监听改为 `saveShare.saveCurrentImage()/shareCurrentImage()`；`showHint` 留在 Activity 传入 `::showHint`。
- 行为保持：防重入、下载超时 10s/15s、重定向、contentType 优先 image/ 前缀、MediaStore IS_PENDING 原子写入、Android <10 落盘 + MediaScanner、缓存目录 `shared_images`、FileProvider 分享与文本链接回退、MIME/扩展映射原样。ImagePreviewActivity 858 → 688 行。
- 验证：JVM 163；androidTest 编译；真机设备套件 OK (16 tests)（`build/quality-r2/3e2-phone-instrument.txt`）。**未做**：图片预览的保存/分享真机手工走查（未进入图片预览页），未验证 MIME 结果；3E 的缩放/下拉退出等仍未动。

### 3C · WebActivity（2026-12-24，第二段）

- `57bd447c`：把 `extractPageShareInfo` 的 DOM 分享信息解析抽成 `feature/web/PageShareInfoParser.kt`（data class `PageShareInfo` + internal object 解析）。原 `JSONArray("[$raw]").optString(0)` 解一层字符串再 `JSONObject` 的写法改为 kotlinx.serialization 的 `parseToJsonElement(...).jsonPrimitive.content` → `jsonObject`；标题空回退 fallbackTitle、desc 缺省 ""、covers 过滤空白、解析失败返回 fallback，行为与原来一致。
- WebActivity 的 evaluateJavascript 回调只调用 `PageShareInfoParser.parse(raw, url, fallbackTitle)` 再 callback；删掉原手写 JSON 遍历块（JSONArray / JSONObject import 仍在别处使用）。
- 新增 `PageShareInfoParserTest` 4 条（有效解析、空标题回退 + 缺字段、非法 raw、空 cover 跳过）→ JVM 163 → **167** 通过。
- 未做：3C 的菜单与快捷弹窗（WebMenuDialog / WebQuickDialog）拆分；Web 页真机专项走查（分享菜单 / 朗读 / 地址栏）未做。

### 3D · ReaderActivity（2026-12-24，第二段）

- `c56617ca`：给 `ReaderFloatIconsDelegate` 加 `Callbacks` 接口与 `bindControls(callbacks)`，把原 `ReaderActivity.setupFloatControls` 的监听体（FloatIconTouchListener、vBack 点击/长按、分享/稍后读/原文/收藏/朗读的点击、wc 触摸收起、双击收藏）整体迁入。ReaderActivity 的 setupFloatControls 仅剩回调实现：onBack→onBackPressedDispatcher、onShare→shareQrcode、onReadLater→viewModel.toggleReadLater、onOpenOriginal→openOriginalPage、onListen→startListen、isLoggedIn→UserUtils.doIfLogin(this@ReaderActivity)、onCollectChecked→collectArticle/uncollectArticle、onCollectBlocked→switchCollectView(...)、onDoubleTapCollect→changeRevealLayoutCenterXY(rl 中心)+collectArticle。删 4 个未用 import（SuppressLint、View、FloatIconTouchListener、CollectView）。ReaderActivity 811 → 757 行。
- 行为保持：CollectView 仍先走自己的 doIfLogin 包装再回调；回调内再次 doIfLogin 的顺序未改；每次点击后 `if (isVisible) toggle()` 相同；TouchListener 的 Icon 列表、onTouched→showTip(iconFor(v))、长按 toggle、wc 的 TouchDown/双击行为一致。
- 真机冒烟（a3a30a23）：首页点“预防远大于治理：Android 架构指南” → ReaderActivity → 长按 fl_back 展开 → 点 aiv_read_later → 无 FATAL → 浮球图标节点消失（toggle 收起）→ back 回 MainActivity。设备套件 OK (16 tests)（`build/quality-r2/3d2-phone-instrument.txt`）；JVM 167 通过。
- 未做：3D 的朗读 startListen 内部与预览入口（openCodePreview / openImagePreview）等未拆；未逐项验证讨论锚点/阅读进度/掘金恢复/原文回退/TTS/站外收藏/渲染恢复/重建。

### 3D · ReaderActivity（2026-12-24，第三段）

- `e4f40f13`：把 `openCodePreview`、`openImagePreview`、`mapViewportRectToScreen` 迁到 `feature/reader/delegate/ReaderPreviewDelegate`（activity、binding、articleTitle 回调）。ReaderActivity 用 lazy 字段 `previewDelegate` 创建，两处 bridge 回调改调 `previewDelegate.openCodePreview(...)` / `previewDelegate.openImagePreview(...)`。`this`→activity、`viewModel.resolvedTitle()`→articleTitle() 机械替换；转场动画常量（preview_enter/preview_hold、0/0）与视口坐标换算公式未改。删 5 个未用 import（Rect、ActivityOptionsCompat、roundToInt、CodePreviewActivity、ImagePreviewActivity）。ReaderActivity 757 → 708 行。
- 验证：JVM 167；真机设备套件 OK (16 tests)（`build/quality-r2/3d3-phone-instrument.txt`）。**未做**：未从 Read 页面实际点代码块/图片进入预览验证（preview 入口的真机手工冒烟）；3D 的朗读 `startListen` 内部仍留 Activity。

### 4A · 消息列表布局共用（2026-12-24）

- `8224c8ea`：`fragment_message_readed.xml` 与 `fragment_message_unread.xml` 原为字节相同（`git diff --no-index` 无输出）；把前者 `git mv` 为 `fragment_message_list.xml`（内容未改，rename similarity 100%），删除后者；`MessageReadedFragment` / `MessageUnreadFragment` 的 Binding 改为 `FragmentMessageListBinding`（每文件仅 import + 泛型行 2 处）。保留两套 Adapter、已读/未读逻辑、点击与刷新、`StateView_Center` 及所有 ID / 属性。
- 未做：4A 第二次评估“移除最外层 LinearLayout”（保留原层级）；未对已读/未读页做设备截图或切页 / 标已读 / 返回 / 刷新 / 加载更多走查（消息页需要登录；本轮用字节相同 + 编译/单测/设备套件验证）。
- 验证：JVM 163 / 0 / 0；`compilePerDebugAndroidTestKotlin` 成功；全量 instrument `OK (16 tests)`（`build/quality-r2/4a-instrument.txt`）；`:app:assembleComDebug`、`:app:assembleGooglePlayDebug`、`:app:lintPerDebug` 成功（lint SARIF 443 条既有告警，未逐条分类）。

### 4B～4F · 其余相同布局（2026-12-24）

- 4B `d62c6ead`：`fragment_project_article` / `fragment_wx_article`（字节相同）→ `fragment_category_article_list.xml`；`ProjectArticleFragment` / `WxArticleFragment` Binding → `FragmentCategoryArticleListBinding`。知识体系布局未并入。
- 4C `d0065619`：`fragment_collection_article` / `fragment_collection_link` → `fragment_collection_list.xml`；两个 Fragment → `FragmentCollectionListBinding`。
- 4D `02d0eb01`：`rv_item_read_later` / `rv_item_read_record` → `rv_item_read_list.xml`；`ReadLaterAdapter` / `ReadRecordAdapter` → `RvItemReadListBinding`。
- 4F `46bb6a93`：`activity_collection` / `activity_host_interrupt` / `activity_message` → `activity_tab_host.xml`；三个 Activity → `ActivityTabHostBinding`；`EdgeToEdgeLayoutTest` 的 `R.layout.activity_message` 改为 `R.layout.activity_tab_host`。
- 4E `67506225`：`fragment_article_list.xml` 无 Binding 引用 / 无文本引用 → 删除；`fragment_knowledge_article` 保留独立。
- 每组均只改布局文件归属与 Binding 类型（rename similarity 100%，`git diff` 每 Fragment 仅 import + 泛型 2 行；4D 的 Adapter 因 `RvItemReadLaterBinding` 文本换成 `RvItemReadListBinding` 约 10 行）。验证：JVM 163 / 0 / 0；`compilePerDebugAndroidTestKotlin`；重装后全量 instrument `OK (16 tests)`（`4b/c/d/f-instrument.txt`）；4B 后六张截图与基线一致（`4b-AFTER/`）。4E 只做编译 + 单测（删死资源）。未做 4A 去最外层 LinearLayout；未做 4B～4F 的人工设备截图 / 切页 / 返回走查；4F 安全区/状态/返回由 `EdgeToEdgeLayoutTest` 及全量套件间接覆盖。

### 5 · 性能、内存与生命周期（2026-12-24，只采集）

- 环境：emulator-5554（Android 14 / API 34，google_apis x86_64，1080×2280，440 dpi，swiftshader_indirect，no-window，PerDebug）。模拟器 + 软件渲染不能用于判断真机流畅度；本轮**未改代码**，不宣称性能提升。
- 5A：force-stop 后 `am start -W` 5 次 TotalTime = 7250 / 4238 / 4208 / 5038 / 4558 ms（均值 5058，范围 4208–7250）；随后 `dumpsys meminfo` TOTAL PSS 110350 KB。热返回：HOME 后 `am start -W` 得 TotalTime 0（"intent has been delivered to currently running top-most instance"），无有效数值。
- 5B：`dumpsys gfxinfo reset` → 首页上滑 5 次 → Total frames 65，Janky 63（96.9%），50th 73ms / 90th 300 / 95th 450 / 99th 800 ms，Missed Vsync 16，Slow UI thread 35。仅作同设备复现步骤的起点。
- 5C / 5D / 5E 未做（Layout Inspector、GPU 过度绘制、PageHost/WebView 堆、10 次进出、旋转/后台恢复等未采集）。

### 6D · 构建矩阵（2026-12-24）

- app JVM（JDK17）：`:app:testPerDebugUnitTest` **163** 通过 / 0 失败 / 0 跳过；`:app:compilePerDebugAndroidTestKotlin` 成功；`:app:assemblePerDebug`、`:app:assembleComDebug`、`:app:assembleGooglePlayDebug` 成功；`:app:lintPerDebug` 成功（SARIF 443 条既有告警，未逐条分类）。
- 设备（emulator-5554，已安装 PerDebug APK）：`am instrument -w -e capture true ...AndroidJUnitRunner` → `OK (16 tests)`（含 QuestionTabSmoke 条件跳过）；单独 `-e liveSmoke true` 的 QuestionTabSmokeTest → `OK (1 test)`（A0 时）。六张固定数据截图与第一轮 `build/quality-avd/AFTER` SHA-256 一致（A0 / A1 / 3A / 4B 后均复核）。
- 模块 JVM：`refresh-layout-ktx:testDebugUnitTest` 8 / 0 / 0（JDK17）；`refresh-layout-kernel:testDebugUnitTest` 63 / 0 / 0、`web-core:testDebugUnitTest` 19 / 0 / 0。
  - **注意**：先用 JDK17 跑时，kernel 5 个、web-core 1 个 Robolectric 用例失败，信息 `Failed to create a Robolectric sandbox: Android SDK 37 requires Java 21 (have Java 17)`（`ReaderRequestGuardTest` 即手册提到的历史问题）。换用 Gradle 已缓存工具链 `C:\Users\QYQ\.gradle\jdks\jetbrains_s_r_o_-21-amd64-windows.2`（JBR 21.0.11，`JAVA_HOME` 指向它）离线复跑，两个模块全绿。app 的单测/设备测试依然在 JDK17 下通过。
- 未覆盖：其它 flavor 的 androidTest 编译/设备测试、release 构建、签名/发布（按手册不处理）。

### 6A · 功能清单（静态登记，未逐项设备验证）

| 域 | 入口 | 登录 | 核心 / 异常 / 返回（静态） |
|---|---|---|---|
| home | MainActivity 外层 vp 第 1 页 → MainFragment 第 0 Tab → HomeFragment | 公开（收藏需登录） | Banner / 置顶 / 普通流 / 二楼；四态、失败重试；二楼返回优先级、把手关闭 |
| explore | MainActivity 外层 vp 第 0 页 → ExploreFragment | 公开 | 平台选择 → 热榜 → ReaderActivity / WebActivity；失败 Toast |
| knowledge | 主导航 Tab 的 KnowledgeNavigationFragment “知识体系”段 → KnowledgeFragment → KnowledgeArticleActivity（标签/分类） | 公开 | 树分类、文章列表、四态；返回保留 Tab |
| navigation | KnowledgeNavigationFragment 的“导航”段 → NaviFragment | 公开 | 左右栏联动、标签、滚动定位 |
| main | MainActivity → MainFragment：Home / Square / [QA] / Navigation / Mine | QA 仅 isShowQA | 外层第二页（MainFragment）为默认；系统返回处理 |
| login | AuthActivity / QuickLoginActivity；UserUtils.doIfLogin → LoginGate | 登录流程 | 登录 / 注册 / 退出；未逐项复验 |
| mine | MainFragment 最后 Tab → MineFragment → CoinActivity / CoinRankActivity / MineShareActivity / ReadLaterActivity / ReadRecordActivity / CollectionActivity / MessageActivity / SettingActivity / AboutActivity 等 | 需登录 | 收藏、积分、排行、消息、稍后读、分享、设置 |
| question | isShowQA=true 时 MainFragment Tab 2 → QuestionFragment | 公开（收藏需登录） | 问答列表、收藏回滚、刷新、回顶 |
| book | 首页二楼下拉 → BookFragment → BookDetailsActivity | 公开 | 教程章节分页、阅读进度、当前章节 |
| reader | 文章正文点击（UrlOpenUtils.with(article).open）→ ReaderActivity；Explore 热榜 → ReaderActivity | 公开 | 讨论锚点、恢复、原文 WebActivity 回退、返回 |
| web | UrlOpenUtils 回退 / 链接触发 → WebActivity | 公开 | URL 栏、菜单、站内外导航、返回优先级 |
| wxarticle | WxFragment → WxArticleFragment | 公开 | **WxFragment 在 app/src/main 内无生产引用 → 当前无 UI 入口（历史遗留）** |
| project | ProjectFragment → ProjectArticleFragment | 公开 | **ProjectFragment 在 app/src/main 内无生产引用 → 当前无 UI 入口（历史遗留，A0 已发现）** |
| 扫一扫 | MainActivity / HomeFragment 左按钮 → ScanActivity | — | 权限、返回 |
| 深链 / 路由 | RouterMap（WEB / USER_PAGE / …）、Router.routeTo、KnowledgeArticleActivity.startTag | — | 外部 Intent、路由参数兼容 |
| 设置 / 换肤 / 语言 / 更新 / 通知 / 图标 | SettingActivity、SkinManager、ThemeModeManager、UpdateDialog、TtsNotification、LauncherIconManager | — | 原实现，本轮未改 |

另：`BookmarkFragment` 同样在 `app/src/main` 内无生产引用。以上是快速静态登记，未逐项执行设备回归；“历史遗留”的页面未删（见 6C 待确认）。

### 6B · 跨页一致性

未执行（需登录态）：首页收藏 → 阅读页 → 收藏列表 → 取消 → 返回；搜索 → 用户页 → 登录/退出 → 返回继续翻页；消息标已读 → 切 Tab → 返回。相关逻辑由既有单测/设备用例间接覆盖（ArticleCollectRequests、ArticleCollectStore、PagedArticleViewModel、收藏列表单测），未做端到端手工复核。

### 6C · 源码与资源回扫

- 已删除（有提交）：D1 的 33 个无调用 util 函数；4E 的 `fragment_article_list.xml`（0 引用）。
- 已记录但未删除：`ProjectFragment`、`WxFragment`、`BookmarkFragment` 在 `app/src/main` 内无生产引用（可能为早期迁移遗留）；未擅自删，待确认。
- `layout_brvah_load_more.xml` 仍由 `DroidLabRefreshFooter` 使用（未动）。
- 未做：依赖重复扫描、旧包/废弃 API 全量扫描、未用资源全量扫描、失效文档整理；`lintPerDebug` 443 条既有告警未分类。

### 6E · 验收归档

- 提交与逐批记录：本手册第 11 节按 A0 / A1 / A2 / B / C / D / 3A / 4A–4F / 5 / 6D 记录；每个批次写明提交号、验证与未覆盖项。回退点 = 各批提交本身（可单独 revert）。
- 测试命令：第 9.2 节（`:app:testPerDebugUnitTest --offline`、`:app:compilePerDebugAndroidTestKotlin --offline`、`:app:assemblePerDebug` 等）；第 9.3 节（instrument）；6D 的模块测试；`git diff --check`。
- 通过 / 失败 / 跳过：JVM **163** 通过 / 0 / 0；instrument **16 tests OK**（`QuestionTabSmokeTest` 无 `liveSmoke` 时按 assume 跳过，传 `liveSmoke=true` 时 1 test OK）；`refresh-layout-kernel` 63、`refresh-layout-ktx` 8、`web-core` 19 全通过（kernel 与 web-core 需 JDK21，见 6D）。
- 截图 / 录屏：`build/quality-r2/`（被忽略，未跟踪）：`A0-AFTER{,-night,-red,-nav3,-narrow}`、`A1-AFTER`、`3a-AFTER`、`4b-AFTER`；六张固定数据截图与 `build/quality-avd/AFTER` SHA-256 一致；**无录屏**。
- 性能：第 5 节的冷启动与 gfxinfo 数字（无真机、无改前基线）。
- 未验证项：3A 第二段、3B～3E、5C～5E、6B 的跨页手工走查、6A 的逐项设备回归、4A 去最外层布局、各页真机交互。

### 6F · 最终报告

- **已验证**：三 flavor 可以 assemble（PerDebug / ComDebug / GooglePlayDebug）；app JVM 163 通过；设备 instrumentation 16 通过（+ liveSmoke 1 通过）；六张固定数据截图哈希与第一轮基线一致；模块 JVM 测试 63 / 8 / 19 通过（JDK21 用于 kernel/web-core）；A0 的父容器回顶设备用例、A1 四态替换、A2 列表绑定、B 分页契约、C 依赖边界、D 死代码清理、4A–4F 布局共用都有各自提交与验证记录。
- **未覆盖 / 已知问题**：3A 第二段与 3B～3E 未做；5C～5E 未做；6B 跨页手工验证未做；6A 是静态清单而非逐项回归；夜间/红皮肤/三键/窄屏只做了哈希+亮度等数值验证，无人工目视；未录屏、未在真机验证手势；`lintPerDebug` 443 条既有告警未分类；`ProjectFragment`、`WxFragment`、`BookmarkFragment` 无生产入口且未删除（待确认）；Robolectric 用例需 Java 21（Gradle 缓存里有 JBR 21）。
- **保留原因**：为保持 UI/交互等效，没有在没有设备验证的情况下继续拆 3B～3E 的大型页面；无入口页面未删以免误删兼容入口。
- **结论**：本轮在有限验证范围内完成并提交了上述批次；**未宣称全部完成**，未完成项与下一步见上述记录。

### 第五轮 · 真机补充（2026-12-24，用户连接的 M2007J3SC）

- 设备：Xiaomi M2007J3SC（apollo），Android 12 / API 31，1080×2400，440dpi，MIUI V14.0.5.0.SJDCNXM，animation_scale=1.0，navigation_mode=2（手势），序列号 `a3a30a23`。安装了 PerDebug（`per.goweii.wanandroid`，与用户原有的 `com.goweii.wanandroid` 并存；首次启动在 per 测试实例上点了隐私政策同意）。未操作 `com.goweii.wanandroid`。
- 设备套件：`adb -s a3a30a23 shell am instrument -w -e capture true per.goweii.wanandroid.test/androidx.test.runner.AndroidJUnitRunner` → **`OK (16 tests)`**，Time 21.776s（`build/quality-r2/phone-instrument.txt`）。六张截图 1080×2400：CONTENT `ee6f855db769…`、EMPTY `449df3f39fbf…`、ERROR `a235e62eb72e…`（两页相同），存 `build/quality-r2/phone-AFTER/`；与 1080×2280 的模拟器基线不可直接比哈希，未做像素对比。
- **5A 真机**：cold（force-stop）x5 = 717 / 731 / 721 / 715 / 730 ms（均值 **722.8**，范围 715–731）；warm（HOME 后 `am start -W`）x3 = 113 / 105 / 91 ms（均值 **103**）；启动后 TOTAL PSS 149686 KB。
- **5B 真机**：gfxinfo reset 后首页上滑 5 次：33 帧，Janky 2（6.06%），legacy 100%，50th 23 / 90th 28 / 95th 48 / 99th 4950 ms，Missed Vsync 0，Slow UI thread 1。
- **5C 真机（部分）**：底部 Tab 坐标 tap 6 次（广场→导航→我的→首页→广场→首页）：143 帧，Janky 7（4.90%），50th 8 / 90th 12 / 95th 26 / 99th 4950 ms，Missed Vsync 1，Slow UI thread 7。深拉二楼（`input swipe 540 500 → 540 1900` 3 次）：1034 帧，Janky 2（0.19%），50th 8 / 90th 9 / 95th 9 / 99th 12 ms，Missed Vsync 0；UI 出现“书籍教程”二楼，`input keyevent 4` 后回到首页（“首页”文字）。仍未测：侧滑行、点击遮罩关闭。
- **5D 真机（部分）**：从首页点文章进 ReaderActivity→BACK 循环 10 次，TOTAL PSS = 262607 → 265546 → 266709 → 272985 → 279789 → 283827 → 284455 → 285183 → 269489 → 267825；循环前 262839；15s 后回落到 **259457**（低于循环前）。无单调增长；只做 PSS 采样，没有堆转储 / 引用链 / PageHost 计数。`ReaderActivity` 不能由 adb shell `am start` 直接启动（`not exported from uid`），改用首页点标题进入；activity dump 里仅 `mLastPausedActivity` 一条。
- **5E 真机（部分）**：主界面 `wm user-rotation lock 1` 后 `cur=2400x1080 ROTATION_90`，MainActivity 焦点不变（manifest 的 configChanges 含 orientation），uiautomator dump 仍有文字；`wm user-rotation lock 0` 恢复 1080×2400 ROTATION_0。未测阅读页内旋转、进程死亡重建、后台恢复。
- **5E 真机补充**：HOME → `am kill per.goweii.wanandroid` → `am start -W`：TotalTime 677 ms，焦点回到 MainActivity，logcat 无 FATAL。未逐项比对恢复后的滚动位置/输入。
- 观察（未定性）：Android 12 真机上 uiautomator 报底栏 `fl_bottom_bar`/`ll_bottom_bar`/`ll_tab` bounds 仅 1px 高、tab 文字 bounds [0,0]，但截图 y≈2285–2340 有图标/文字深色像素（2265–2400 带内 9584 个深色像素），点 Tab 坐标也可正常切换 → 疑似 MIUI/Android 12 accessibility bounds 行为，未确认为产品缺陷，未改代码。
