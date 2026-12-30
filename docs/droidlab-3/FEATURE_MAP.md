# DroidLab 功能迁移表 · 初稿

[返回重构总纲](PLAN.md) · [应用清单](../../app/src/main/AndroidManifest.xml) · [业务源码](../../app/src/main/java/per/goweii/wanandroid/feature) · [路由映射](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java) · [代码与资源复核](RESOURCE_AUDIT.md) · [场景设计](SCENE_DESIGN.md) · [新版页面规格](PAGE_SPEC.md)

本表按任务编号，一个任务可跨多个页面，一个页面也可承担多个任务。旧版依据来自静态代码阅读。所有行均待运行核验，新入口是设计建议。类名用于追踪源码，不能据此推断功能在所有机型、账号和配置下都可用。

## 启动、全局与外部入口

| 编号 | 旧版依据 | 新版去向 | 验收重点 |
| --- | --- | --- | --- |
| G01 | MainActivity、RouterActivity | 启动与恢复 | 检查桌面启动、外链冷启动、回前台及原任务返回。启动窗口由主题承接 |
| G02 | MainActivityRed、MainActivityGreen、MainActivityPink、MainActivityGold | 保留兼容入口，共用主界面 | 核查旧皮肤启动组件启用状态与升级行为，不重复设计四个首页 |
| G03 | RouterActivity、RouterMap | 外部链接与分享分发 | 验证 HTTPS、wana 协议及 text/plain 分享，含无效输入和冷启动。旧路径 /main/web、/main/user_page、/mine/setting、/mine/about_me 逐一验证 |
| G04 | PrivacyPolicyDialog、AdvertDialog | 启动提示与设置中的隐私政策 | 首次隐私提示与配置广告分开验证。检查广告视差、倒计时、关闭、跳转及后续任务，空配置或未展示时继续执行 |
| G05 | CopiedTextProcessor、CopiedLinkDialog、PasscodeParser、PasswordDialog、PasscodeExecutor | 普通链接提示与[分类玩口令](SCENE_DESIGN.md) | 区分普通 HTTP(S) 链接、六种业务口令、Unknown 和无匹配。关闭、替换及确认只完成一次任务，验证跨重启去重 |
| G06 | ReadLaterBannerDelegate | 主界面稍后读提醒 | 顶部提醒点击按内容优先阅读策略打开，约 4 秒自动收起。核对提醒开关、点击与超时竞争、下个任务只执行一次 |
| G07 | UpdateStore、UpdateDialog、DownloadDialog、InstallApkActivity | 启动检查和关于页共用更新流程 | 当前单渠道启用应用内更新。核对正式版、测试版、强制更新、忽略版本、下载异常、备用地址和安装授权 |
| G08 | CrashActivity | 异常恢复界面 | 保留查看与复制日志、重启与退出行为，检查深色及长日志 |
| G09 | ListDialog、LoadingDialog、PermissionDialog、TipDialog | 通用选择、加载、权限及确认弹层 | 取消与返回、拒绝授权、旋转或界面重建、重复点击 |
| G10 | MainActivity、HomeActionBarDelegate、GrayFilterHelper | 远端外观与全局置灰 | 日期范围、标题和背景色图、状态栏图标对比度、二楼背景与模糊、全局置灰开关及恢复。验证配置失效与加载失败 |
| G11 | ShiciRefreshHeader、DroidLabRefreshFooter、MultiStateView、ToastMaker | 通用刷新、反馈与提示 | 诗词或默认提示、拉动与释放、成功和失败、无更多内容、空态切换、连续提示和退后台 |

## 首页、社区、探索与学习

| 编号 | 旧版依据 | 新版去向 | 验收重点 |
| --- | --- | --- | --- |
| H01 | MainFragment、MainActivity | 首页、广场、可选问答、导航、我的 | 开关问答后选中项正确，检查侧页返回、标签重选和双击回顶 |
| H02 | HomeFragment、HomeActionBarDelegate | 首页文章流与顶部操作 | 横幅轮播、标题同步、按下暂停和恢复，开发者路由与普通链接分流。置顶独立开关，搜索、扫码、刷新、分页、收藏和标题双击回顶 |
| H03 | ExploreFragment | 首页显式入口和原有侧页共用探索内容 | 平台选择弹窗支持全选、清空、空选拦截、取消和保存。记住启用平台与当前选项，重选当前平台或双击标题回顶 |
| H04 | HomeSecondFloorDelegate、BookFragment | 保留[首页二楼](SCENE_DESIGN.md)，教程按钮可联动同一书架 | 浅拉刷新、深拉提示与触感、拖回取消、松手揭开书架。联动背景裁切、遮罩、底栏和轮播。保留三种筛选、关闭按钮、提示区、遮罩、底部上拉和系统返回 |
| H05 | BookDetailActivity | 教程详情与章节列表 | 版权链接强制走网页、章节顺序、学习状态筛选、筛选空态、全部章节下的加载更多、继续阅读和返回后进度 |
| H06 | SearchActivity、SearchHistoryFragment、SearchHistoryAdapter | 搜索页的输入与历史状态 | 空输入、热词与历史、长按进入删除模式、单项删除与清空 |
| H07 | SearchResultFragment | 搜索结果状态 | 换词、无结果、分页、重试、返回时保留关键词及列表位置 |
| H08 | ScanActivity | 扫码页 | 相机与相册识别、手电筒状态、取消、无效码、拒绝后重试和从权限设置返回。停止扫码后收起提示及灯光控件 |
| H09 | SquareFragment、QuestionFragment、QuestionAdapter | 广场和可选问答 | 两处分享入口、刷新、加载更多、收藏和回顶。问答卡片与查看回答均可打开详情，关闭问答不影响广场 |
| H10 | ShareArticleActivity | 共用分享文章表单 | 链接校验、获取标题、手动修改、提交失败和成功返回 |
| H11 | UserPageActivity | 作者主页 | 作者入口、外链与新 Intent 切换目标用户，保留主页口令复制，返回原列表 |
| H12 | KnowledgeNavigationFragment | 导航内的网站与知识体系 | 分区切换、目录定位、链接打开及返回 |
| H13 | KnowledgeArticleActivity、KnowledgeArticleFragment | 知识分类下的文章列表 | 子分类选择、分页、刷新及返回时还原选中项。点击标题或重选当前分类回顶 |
| H14 | ArticleAdapter、ArticleCardRouter | 首页、搜索、广场、作者页及分类列表的文章卡片 | 正文、作者、分类、标签和收藏分别命中。无有效用户或分类 ID 时不显示伪入口，知识列表保留禁用分类跳转的规则 |

## 阅读、网页与分享

| 编号 | 旧版依据 | 新版去向 | 验收重点 |
| --- | --- | --- | --- |
| R01 | WebActivity、WebAddressBarDelegate | 网页浏览 | 地址编辑、历史前进后退、刷新与前往切换、双击收藏、长按网络图片进入预览、scrollToKeywords 定位、下载外部打开、错误重试及页面退出 |
| R02 | WebGuideDialog、WebMenuDialog | 网页首次引导与操作菜单 | 阅读模式、分享、分享文章、收藏、稍后读、复制口令、刷新、回顶、关闭、外部浏览器、朗读、设置和长按规则管理 |
| R03 | ReaderActivity、ReaderScrollProgressDelegate | 正文阅读 | 进度、原文、跨文章链接、外部应用缺失、加载失败和网页回退。返回先收浮球，再按当前模式处理网页历史或讨论目录，最后退出阅读器 |
| R04 | ReaderFloatIconsDelegate | 阅读操作区 | 点击或长按展开，滑过图标时提示与触感，移出取消。双击收藏、登录检查、分享、稍后读、原文与朗读。区分触点爱心和收藏成功 |
| R05 | ReaderDiscussionDelegate | 正文讨论区 | 讨论目录、回答定位、回复折叠与展开、重试、返回时先关闭目录。后台恢复优先用回答锚点，目标消失时按百分比恢复，用户开始滚动后停止自动定位 |
| R06 | CodePreviewActivity | 代码预览 | 正文代码块行内复制与预览、语法高亮、复制全部、换行、字号、超长行及关闭后阅读位置，复制提示自动复原 |
| R07 | ImagePreviewActivity、ImagePreviewSaveShareDelegate | 图片预览 | 缩略图、左右翻页和上下张按钮，单击显隐工具栏、双击和双指缩放、倍率按钮、下拉关闭或回弹、保存到相册、分享图片失败时的链接回退 |
| R08 | ReaderActivity、WebActivity、TtsNotificationReceiver | 阅读与网页朗读、系统通知控制 | 空闲直接播，播放中加入队列。小通知播放或暂停，大通知另有上一篇和下一篇，点击通知回到来源。验证连续播放、手动首尾切换、引擎失败与通知权限 |
| R09 | ArticleShareDialog、CardShareDialog | 文章海报和应用二维码分享 | 我的入口保留文本分享，关于应用保留二维码卡片。分别验证文章封面选择、生成、保存到相册、分享和取消。与 H10 的投稿流程分开 |
| R10 | ImagePreviewSaveShareDelegate | 图片预览 → 识别二维码 | 识别中、未找到、文本复制、链接打开或复制。与 H08 的相机和相册入口分别验证 |
| R11 | TtsPlayable、TtsManager、AiClient | 阅读或网页 → 朗读处理 | AI 开启且已配置密钥才走 AI 摘要朗读，否则走本地正文。分别验证准备中、发声、结束、错误和队列行为，关联 M14 |
| R12 | ReaderActivity、BannerAdProvider | 阅读器底部条件展示区 | 区分账号激活状态，加载成功后显示，未加载时检查留白、阅读位置及底部控件 |

## 我的、账号与设置

| 编号 | 旧版依据 | 新版去向 | 验收重点 |
| --- | --- | --- | --- |
| M01 | MineFragment | 我的总览 | 登录与游客、头像、未读数、积分排名、收藏、我的分享、稍后读、历史、换肤、分享应用、开源致谢、开发者及设置入口 |
| M02 | AuthActivity、QuickLoginActivity | 登录、注册和快捷登录 | 游客跳过、输入校验、生物识别取消或失败、密码登录回退及原任务恢复 |
| M03 | UserInfoActivity | 个人资料 | 展示头像、昵称和邮箱状态，支持复制用户 ID。头像修改、昵称、简介、技术栈、邮箱绑定、GitHub、改密等受限项保留说明，不承诺写入 |
| M04 | MessageActivity | 消息 | 已读与未读切换、分页、目标链接、未读角标刷新，已读列表侧滑删除。核验已读状态的实际变化时机 |
| M05 | CoinActivity、WebDialog | 积分记录、排名和规则 | 我的排名可直达榜单，单独验证游客路径。前三名与列表均可进入用户主页。有个人数据时展示自己的悬浮排名，积分数字与进度条同步，保留两页滚动位置，规则弹窗可返回 |
| M06 | CollectionActivity、EditCollectLinkDialog | 我的 → 收藏 → 文章或链接 | 登录门槛、文章取消收藏、链接新增、打开、复制、外部浏览器、编辑与删除，核对侧滑与可见按钮、新增成功后切换至链接列表、列表同步及空状态 |
| M07 | ReadLaterActivity | 我的 → 稍后读（阅读库直达） | 游客可达，详情、复制、浏览器打开、单条删除和清空确认，联动 R04 |
| M08 | ReadRecordActivity | 我的 → 历史（阅读库直达） | 游客可达，详情、复制、浏览器打开、删除和清空确认。与稍后读的数据分开 |
| M09 | MyShareActivity | 我的 → 我的分享 | 全部、已通过、待审核筛选，保留分享、收藏、删除、分页及双击回顶 |
| M10 | SettingActivity | 设置总览 | 问答、置顶、横幅、稍后读提醒、缓存清理与大小刷新、网页隐私政策、退出登录时隔离阅读缓存与清理会话，保留确认与取消 |
| M11 | SettingActivity、MineFragment、RecreateAnimActivity | 外观与动效，保留我的快捷入口 | 浅色、深色、跟随系统、五套皮肤、动态取色、旧偏好和切换重建，验证当前页面与滚动位置 |
| M12 | LanguageActivity | 设置 → 语言 | 跟随系统、手动选择、重启恢复及长文本布局 |
| M13 | HostInterceptActivity、AddHostDialog | 设置 → 链接拦截 → 规则管理 | 区分模式选择和黑白名单管理，保留设置与网页菜单长按路径。验证顶部与列表底部添加、逐条启停和删除、标签双击回顶以及退出后保存 |
| M14 | AiSettingActivity、InfoEditDialog | 设置 → AI | 开关、服务商、模型、密钥输入与取消。设计样例只用虚构占位值 |
| M15 | AboutAppActivity、AboutAuthorActivity、OpenSourceActivity | 关于应用、开发者、开源致谢 | 保留版本检查、内测申请说明、忽略版本、应用分享、GitHub、官网、隐私、开源协议与开发者入口。核验外部应用缺失时的反馈 |
| M16 | AboutAuthorActivity | 开发者详情 | 开发者口令、GitHub、简书、QQ 联系与群、邮件打开或复制、两种二维码保存与外部应用跳转。验证远端缺项和权限拒绝 |
| M17 | NestedSwipeLayout、SwipeGroup | 已读消息、收藏链接、稍后读、历史、我的分享 | 同组仅展开一行。验证半途取消、换行、列表复用、滑动翻页冲突、点击与删除反馈 |

## 跨页面规则

- **打开内容**　按 [UrlOpener](../../app/src/main/java/per/goweii/wanandroid/core/router/UrlOpener.kt) 与 [ReaderRoutePolicy](../../app/src/main/java/per/goweii/wanandroid/core/router/ReaderRoutePolicy.kt) 核对落地页。文章模型、正数文章 ID、探索热榜、稍后读及提醒、历史优先走阅读器。下载、影音、文档工具、登录或站点首页等网页专用内容直接走网页。普通 URL 默认网页，强制网页优先于文章 ID。外部路由和口令按各自分发逻辑另测。
- **网页专用入口**　普通首页横幅、版权、隐私、关于与开源项目链接等直接打开网页。开发者横幅保留内部路由。用相同 URL 从文章和功能入口打开，确认不会先闪现阅读器再跳转。
- **保存、分享与清理**　R07、R09 和 M16 分别核对相册权限、保存结果和取消。应用缓存、临时分享图及已保存到相册的内容分开验收。核对临时文件清理后重新分享、下载中取消与退出登录后的账号隔离。
- **玩口令分支**　G05 在[场景设计](SCENE_DESIGN.md)中逐项覆盖 WebLink、UserProfile、QqContact、AboutAuthor、RedeemActivationCode、GenerateActivationCode、Unknown。为每种记录真实目标、主操作和失败反馈。可选不同容器、构图和动效，保留现有校验及去重。

## 建议新增项与实现条件

| 编号 | 建议 | 可复用的能力 | 需要先验证 |
| --- | --- | --- | --- |
| N01 | 探索和教程的可见入口 | H03、H04 的现有侧页及二楼容器 | 点击与手势进入同一处，返回时还原位置。远端背景不可用时仍保留教程功能 |
| N02 | 外观与动效 → 动效中心，独立预览、应用五套风格或关闭动效 | M11 的偏好体系、UiMotion、现有转场资源 | 预览卡片进退、导航、收藏、弹窗和开关、二楼和模拟玩口令。取消不写入，应用后重启保留，日夜与皮肤偏好不变。按 A01 至 A12 分别验证默认、专属和关闭表现 |
| N03 | 可见的规则管理按钮 | M13 的已有管理页 | 点击和长按到达同一路径，返回后规则立即一致 |

## 动效迁移范围

动效中心提供默认风格，页面可按任务设计专属动作。走查时标明哪些部分跟随风格、哪些跟随手势或真实结果。每个功能可关联多项动效，按[重构总纲中的动效覆盖清单](PLAN.md#动效覆盖清单)核对具体交互、五套风格的区别、关闭和中断行为。

| 核对范围 | 动效编号与内容 | 典型走查路径 |
| --- | --- | --- |
| 进入与切换 | A01 应用启动、A02 页面转场、A03 导航切换 | 冷启动 → 首页 → 侧滑探索 → 返回 → 打开文章 → 返回原列表 |
| 内容与控件 | A04 列表与卡片、A05 按钮与控件、A06 弹窗与浮层 | 稍后读 → 点击清空 → 弹出确认框 → 取消 → 检查列表和焦点 |
| 拖动与等待 | A07 刷新与滚动、A08 加载与状态、A09 输入与搜索 | 首页下拉刷新 → 搜索 → 切换结果 → 加载失败 → 重试 |
| 阅读与个性化 | A10 阅读与预览、A11 业务操作、A12 个性化与品牌 | 正文 → 图片预览 → 返回 → 收藏 → 切换皮肤 → 核对阅读位置与收藏状态 |

## 走查记录模板

每个编号可记录多条场景。先在当前版本验证原流程，再把新版设计和实现对应到同一条记录。页面拆分或合并后同步更新功能与动效编号。记录实际测试的风格、关闭模式或系统禁用动画状态，未验证项单独标注原因。

| 功能编号 | 动效编号 | 账号、设备与配置 | 旧版步骤与实际结果 | 新版页面和返回路径 | 设计稿或测试证据 | 结论 |
| --- | --- | --- | --- | --- | --- | --- |
| H04 | A02、A07 | 游客，关闭动效 | 待实测 | 浅拉刷新 → 深拉越线后回撤 → 再次深拉并释放 → 底部上拉退出，检查首页位置 | 待补 | 待核验 |
| G05 | A06、A11、A12 | 六种口令和未知类型，含未登录与关闭动效 | 当前一套布局按类型切换文字 | 逐项对照场景设计，测试关闭、连续确认、失败、重建和替换 | 待补 | 待核验 |
| N02 | A02、A03、A05、A06、A11、A12 | 沿用当前皮肤，灵动切到极简 | 新增能力 | 预览通用操作与专属场景 → 取消 → 再次预览并应用 → 重启核对偏好 | 待补 | 待核验 |
