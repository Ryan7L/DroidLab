# 组件规范与代码复用

[交接](HANDOFF.md) · [页面规格](PAGE_SPEC.md) · [视觉基线](DESIGN.md) · [动效](MOTION_SPEC.md) · [实现顺序](IMPLEMENTATION_PLAN.md)

以下是设计和实现约定。链接指向现有代码，建议中的新接口尚未实现。优先用 XML 样式、包含布局和小型绑定器实现相同结构。只有需要测量、绘制或手势协作时才考虑独立 View。当前分层和依赖注入入口 [AppContainer](../../app/src/main/java/per/goweii/wanandroid/app/di/AppContainer.kt) 保留。

## 设计稿中的组件状态

| 组件与使用处 | 输入和结构 | 事件与状态 | 实现边界 |
| --- | --- | --- | --- |
| 顶栏与操作区 · P01、P04、P20、P24 | 标题、返回或关闭、可选副标题、最多两个高频动作，长尾放更多 | 顶栏双击回顶只在已有该能力时提供。长标题可增高，描述与图标一致 | 共用安全区、48dp 命中区与系统栏对比度。首页图色和网页地址栏保留专属结构 |
| 主导航与分区 · H01、P11、P20、P22 | 稳定栏目 ID、图标、文字、选中与角标 | 选择、重选、切换失败。数量变化按 ID 恢复 | [MainFragment](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/MainFragment.kt) 和 [TabFragmentPagerAdapter](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/TabFragmentPagerAdapter.kt) 负责底栏。分区可以用同一外观，手势按页面决定 |
| 文章行 · H14 | 标题、作者和时间、可选封面与摘要、最多两枚标签、收藏、置顶及新鲜标记 | 行打开正文，作者、标签和收藏各自消费点击。缺少有效标识时移除对应操作 | [ArticleAdapter](../../app/src/main/java/per/goweii/wanandroid/ui/adapter/ArticleAdapter.kt)、[ArticleCardRouter](../../app/src/main/java/per/goweii/wanandroid/core/router/ArticleCardRouter.kt)。保留分类页禁止自跳，问答回答摘要和章节进度独立布局 |
| 加载与刷新 · X16 | 内容快照、首载、刷新、分页、异常原因和可重试动作 | 首载失败整区重试，热词失败局部重试，分页失败仅重试页脚。空筛选可清除 | [MultiStateHelper](../../app/src/main/java/per/goweii/wanandroid/ui/state/MultiStateHelper.kt)、[PagedListExt](../../app/src/main/java/per/goweii/wanandroid/ui/util/PagedListExt.kt)。避免因单个局部错误清空页面 |
| 行操作 · M17 | 稳定条目标识、允许操作集合、正在提交的动作 | 同组单行展开，有可见菜单替代。滑出按钮后仍需显式点按，失败恢复 | [NestedSwipeLayout](../../app/src/main/java/per/goweii/wanandroid/ui/widget/NestedSwipeLayout.kt)、[SwipeGroup](../../app/src/main/java/per/goweii/wanandroid/ui/widget/SwipeGroup.kt)。按逻辑起止方向放置，复用前清状态 |
| 设置行 · P24–P29 | 标题、解释、当前值与一种操作类型 | 开关原地变更，选择弹出选项，跳转显示去向。关闭动态取色与恢复皮肤同步 | 复用间距、分组和禁用语义。网页进入阅读模式用动作行，避免假开关 |
| 表单 · P09、P18、P29、X11、X13 | 标签、输入、示例、错误、必填条件和提交状态 | 编辑、校验中、可提交、提交中、失败重试。保留普通草稿，敏感值不跨进程保存 | 只共用输入外观与反馈。凭据、网址、域名有各自校验与登录条件 |
| 通用反馈 · X14、X15 | 提示、对象、确认与取消、可选进度 | 外点、返回、超时、主动关闭分别处理，一次任务最多结算一次 | 复用焦点、系统栏、按钮和遮罩。强制更新、权限、启动任务的关闭规则由宿主决定 |
| 正文与站点 · P13、P14 | 内容标识、来源、加载模式、标题、主题、进度和工具可用性 | 收藏、稍后读、分享、朗读动作同名。浮球、地址栏、目录各自组织 | [WebPageHost](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt) 共用宿主能力。保留网页策略与正文渲染差异，不能混用滚动百分比 |
| 推荐与条件广告 · R13、R12 | 推荐用标题、图片、路由。广告用资格和加载结果 | 两个独立可见状态。推荐图失败不隐藏已有标题。无资格不占广告位 | 各自绑定容器和清理逻辑，[ReaderActivity](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L626) 仅作旧版功能依据 |
| 特色容器 · P03、X06、P16、K01–K07 | 共用标题、操作、关闭、错误与权限反馈，可替换中间内容 | 拖动进度与结果由各场景拥有，取消恢复入口 | [HomeSecondFloorDelegate](../../app/src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeSecondFloorDelegate.kt) 和 [PasswordDialog](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PasswordDialog.kt) 分别演进。名片、便笺、票券、工具表单只复用局部结构 |
| 预览 · P25、P26 | 当前主题或临时风格、假数据与本地事件接收器 | 点击只改变示例状态。重置不触发真实收藏、跳转或激活 | 复用以上组件的渲染和手势能力，避免复制一套仅用于预览的页面 |

## 数据与工具职责

| 复用点 | 现状和目标 | 必须保留的差异 |
| --- | --- | --- |
| 分页 | [PagedArticleViewModel](../../app/src/main/java/per/goweii/wanandroid/ui/viewmodel/PagedArticleViewModel.kt) 已服务广场、问答、搜索结果和知识列表。提取页码提交、取消过期请求、错误恢复和去重测试 | 首页还合并横幅与置顶。积分有双分区，教程有筛选和进度。先验证分页语义再复用，不能把所有列表改成同一基类 |
| 收藏 | [ArticleCollectRequests](../../app/src/main/java/per/goweii/wanandroid/ui/viewmodel/ArticleCollectRequests.kt) 协调请求，[ArticleRepository](../../app/src/main/java/per/goweii/wanandroid/data/repository/ArticleRepository.kt#L86) 发事件，[ArticleCollectStore](../../app/src/main/java/per/goweii/wanandroid/core/web/state/ArticleCollectStore.kt#L56) 订阅。以条目标识合并进行中的动作，结果同步到列表、正文和网页 | 文章 ID、收藏 ID、网址身份分别传递。退出登录后忽略旧账号的迟到响应，网站收藏不能误删文章 |
| 推荐配置 | [RecommendLoader](../../app/src/main/java/per/goweii/wanandroid/core/config/RecommendLoader.kt) 与 [HomeRepository](../../app/src/main/java/per/goweii/wanandroid/data/repository/HomeRepository.kt) 都可获取推荐。先记录同一次启动的调用次数，再考虑复用同一进行中的请求与有效结果 | 首页开发者横幅、官方横幅与阅读推荐独立渲染，单路失败不隐藏其他来源。明确刷新时机，再决定缓存期限 |
| 主题与动效 | [SettingStore](../../app/src/main/java/per/goweii/wanandroid/core/config/SettingStore.kt) 保存偏好，[SkinManager](../../app/src/main/java/per/goweii/wanandroid/core/theme/SkinManager.kt) 解析颜色，[UiMotion](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt) 提供默认风格和关闭判定 | 场景持有自身位移和资源，预览注入临时值。禁止长期持有 Activity、整屏截图或已回收的 View |
| 路由与登录 | [UrlOpener](../../app/src/main/java/per/goweii/wanandroid/core/router/UrlOpener.kt) 与 [ReaderRoutePolicy](../../app/src/main/java/per/goweii/wanandroid/core/router/ReaderRoutePolicy.kt) 统一决策，[LoginGate](../../app/src/main/java/per/goweii/wanandroid/core/auth/LoginGate.kt) 只做身份校验。入口传递来源和操作意图 | 受限操作回到原内容再确认。内置文档、外部链接、旧站内路由和通知分别解析 |
| 阅读状态 | [ReadRecordDao](../../app/src/main/java/per/goweii/wanandroid/data/local/dao/ReadRecordDao.kt#L49) 记录最高进度，[ReaderScrollProgressDelegate](../../app/src/main/java/per/goweii/wanandroid/feature/reader/delegate/ReaderScrollProgressDelegate.kt) 管理会话内显示 | 讨论锚点、当前滚动位置、最高历史进度和稍后读成员身份分别存取。不要把四者压成一个百分比 |
| 口令 | [PasscodeExecutor](../../app/src/main/java/per/goweii/wanandroid/domain/passcode/PasscodeExecutor.kt) 负责校验与执行。展示层只接收已解析目标、可用动作与脱敏结果 | 导航型确认后离开，结果型原位更新。预览只消费模拟结果，不允许调用执行器 |

## 新组件完成条件

1. 为每个组件列出谁提供状态、谁接收动作、谁处理重试、谁负责离屏清理。页面组织任务，绑定器只渲染和转发动作。通用工具函数不暗中发网络请求或打开页面。
2. 先在两个确有共同需求的页面验证共享部分。单场景特有参数留在业务层。只有颜色、圆角或文字不同优先用主题属性和样式，保留不同的选中、按压和禁用状态。
3. 重复绑定同一状态不会重复发请求、叠加监听或重播入场。列表回收、页面重建和快速切区后检查条目标识、无障碍焦点和事件次数。
4. 对十套配色组合、动态取色、关闭动画、长文本、RTL 与大字号记录通过证据。命名对照[现有 View ID 规范](../ANDROID_XML_VIEW_ID_NAMING.md)。
