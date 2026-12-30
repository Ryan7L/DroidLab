# DroidLab 改版前代码与资源复核

[重构总纲](PLAN.md) · [功能迁移表](FEATURE_MAP.md) · [现有动效指南](../UI_MOTION_GUIDE.md) · [场景设计](SCENE_DESIGN.md)

## 复核边界

扫描四个模块的 src/main，按实际扩展名统计 Kotlin、Java 和 XML，排除构建产物、备份和设计样稿。按 Manifest、布局和绑定、监听器、通知、WebView 脚本及资源引用交叉核对。以下数量用于检查覆盖范围。一个任务可以复用多个布局，一个布局也可服务多个任务。已找到引用仍需实机验证入口。

| 模块 | Kotlin 和 Java 文件 | XML 文件（含清单） | 额外核对项 |
| --- | ---: | ---: | --- |
| app | 436 | 320 | 104 个布局、窗口主题、颜色、语言、图片、隐私 HTML、讨论脚本及样式 |
| refresh-layout-kernel | 45 | 5 | 手势阈值、嵌套滚动、刷新状态机、回弹与结束时序 |
| refresh-layout-ktx | 4 | 0 | 刷新请求完成、取消和生命周期 |
| web-core | 23 | 1 | 正文渲染、导航、桥接、代码高亮资源、字体和阅读进度 |

## 本轮重命名与清理核对

本轮按单渠道提交 af80c259 核对。与上一版清单相比，布局数仍为 104，已有 42 个资源名更换。先核对名称与任务，再按用户目标重新设计页面。下表按当前源码列出定位入口。

| 范围 | 当前实现 | 迁移注意事项 |
| --- | --- | --- |
| 首页、广场、教程 | SquareFragment、ArticleAdapter、BookDetailActivity、BookFragment | 文章行与分类入口复用，二楼的交互单独设计。书架有可见入口后仍保留深拉和上拉 |
| 我的与关于 | MyShareActivity、HostInterceptActivity、OpenSourceActivity、AboutAppActivity、AboutAuthorActivity | 旧外部路径 /mine/about_me 仍指向作者页，不能随类名直接改协议 |
| 路由与偏好 | UrlOpener、ReaderRoutePolicy、AppConfigStore、SettingStore、UpdateStore | 阅读优先、默认网页、强制网页按调用入口区分。见[跨页面规则](FEATURE_MAP.md#跨页面规则) |
| 图片与安装包 | [文件共享配置](../../app/src/main/res/xml/file_path.xml)、CacheUtils、BitmapUtils、FileUtils | shared_images 与 apk 目录分别管理。当前清理阈值为分享图 24 小时或 20 MiB、安装包 7 天或 200 MiB。验证临时文件、相册成品和下载中状态互不影响 |
| 旧组件清理 | 已移除两个独立启动与回前台组件、旧启动缩放资源和未使用的动画工具等 | 全局置灰由 GrayFilterHelper 负责，二楼由 BottomDrawerLayout 负责。清理遗留类不应让对应用户体验消失 |

## 先处理的风险

| 优先级 | 代码或资源证据 | 设计与验收决策 |
| --- | --- | --- |
| 高 | [AdvertDialog](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt) 的 startCloseAnimator 在 onAnimationEnd 关闭，MainActivity 在弹窗消失后继续任务 | 广告倒计时与装饰动画分开。测 0×、慢速、手动关闭、退后台后恢复。避免提前关闭、重复跳转或后续任务被阻塞 |
| 高 | [UiMotion](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt) 读取系统开关和固定资源。窗口、XML 按压、Java 爱心、轮播和刷新组件各有驱动 | 五套风格属于新增计划。仅替换 UiMotion 无法覆盖所有场景。分别测应用关闭、系统 Animator 关闭、窗口及转场倍率变化 |
| 高 | [TtsPlayable](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsPlayable.kt) 根据 AI 开关及密钥选择处理路径，[TtsManager](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt) 按来源排队 | AI 设置影响实际朗读。分别验证本地朗读和 AI 摘要的准备、失败与结束。通知上下一项切换文章，手动可首尾循环，自动播完末项应停止 |
| 高 | [单渠道配置](../../build-logic/convention/src/main/kotlin/droidlab.android.application.gradle.kts) 启用 ENABLE_IN_APP_UPDATE，UpdateStore 读取开关 | 核对启动与关于页的更新入口、安装权限和返回逻辑。关于页「申请内测」展示说明 |
| 高 | [讨论脚本](../../app/src/main/assets/reader/wan-discussion.js) 管理目录、回答位置与折叠回复图片。web-core 的 runtime.js 负责图片、代码与滚动进度 | 目录先于页面响应返回。折叠后再展开可预览图片。后台恢复、网页回退、用户手动滚动和回答消失分别测试 |
| 中 | [WebContainer](../../app/src/main/java/per/goweii/wanandroid/ui/widget/WebContainer.java) 处理多次点击和触点爱心。WebActivity、ReaderFloatIconsDelegate 另做登录与收藏判断 | 触点效果只能表示收到操作，成功以业务状态为准。连续点击、未登录、失败回退、关闭动效都要验收 |
| 中 | [HomeSecondFloorDelegate](../../app/src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeSecondFloorDelegate.kt) 协调抽屉、遮罩、触感和状态栏，HomeBannerHeaderAdapter 动态创建轮播 | 区分普通刷新与深拉。检查松手取消、返回、按下暂停轮播、标题同步和切到探索时的状态。关闭动效后仍能手动翻页 |
| 中 | [主清单](../../app/src/main/AndroidManifest.xml) 默认入口为 MainActivity，四个皮肤变体默认禁用。LogoAnimView 位于登录与关于布局 | 验证系统启动背景、冷启动路由和任务恢复。不要额外绘制启动内容页 |
| 高 | [首页二楼](../../app/src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeSecondFloorDelegate.kt) 分别使用刷新头和抽屉进度，回撤时会恢复提示 | 不用统一转场替换跟手操作。验证深拉回撤、越线后松手、底部退出和返回过程中重新进入 |
| 高 | [玩口令](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PasswordDialog.kt) 先关闭再执行，现有结构无法直接承载券内成功态 | 区分导航、原位结果和错误。开发者权限、重复文本处理、启动任务完成通知独立于界面。QQ 未安装时需补提示，未知口令当前按钮与实际设置去向需对齐 |

## 动效资源与代码入口

| 范围 | 静态核对结果 | 对应动效 |
| --- | --- | --- |
| [窗口动画](../../app/src/main/res/anim) | 12 个 XML。普通页面和底层进退 4 个、底部及透明度 4 个、登录 2 个、浮层 2 个。分别查 themes_activity、AuthActivity、ScanActivity | A01、A02、A06 |
| [属性动画](../../app/src/main/res/animator) | content_in、content_out 用于搜索。press 在 54 个布局直接出现 110 次，styles.xml 另有 4 处。核对样式继承和代码按压是否重复缩放 | A05、A09 |
| [时间与位移](../../app/src/main/res/values/motion.xml) | 5 档常用时长，另有 350 ms 窗口及 120 ms 状态切换。普通页面顶层横移 100%，下层反向移动 12%。当前无单独 RTL 偏移资源，需验证实际方向 | A02、A08 |
| [插值器](../../app/src/main/res/interpolator) | motion_standard、motion_enter、motion_leave。另查 UiMotion.progressSpring、MotionFraction 和 ViewPager2 滑动进度 | A02、A03、A05 |
| 列表与层级 | NestedSwipeLayout、SwipeGroup、刷新内核、BottomDrawerLayout、CropImageView、ParallaxStackLayout。检查横向翻页与行侧滑、下拉刷新与二楼拖动的竞争 | A03、A04、A06、A07 |
| 非页面反馈 | ToastMaker、LoadingDialog、ShiciProgressDrawable、MotionActionButton、CoinActivity、WebAddressBarDelegate、ReadLaterBannerDelegate。区分进度、旋转、短暂提示和自动消失 | A05、A06、A07、A08 |
| 手势与内容 | AuthKeyboardController 跟随输入法，FloatIconTouchListener 按滑过目标提示，ZoomableImageView 负责缩放和下拉退出。系统通知只同步状态 | A09、A10、A11 |
| 外观与装饰 | RecreateAnimation、RecreateAnimActivity、GrayFilterHelper、AuthMascotMotion、LogoAnimView、PasswordDialog。覆盖语言与皮肤重建、远端置灰、空闲循环停止和页面位置恢复 | A02、A12 |

直接使用数字设置 duration 或 setDuration 的 10 个候选文件如下。此扫描只匹配直接数字赋值，常量、延时任务与第三方控件另查。业务计时保持独立。

| 文件 | 直接数字时长（毫秒） | 核对重点 |
| --- | --- | --- |
| SearchHistoryAdapter、HomeSecondFloorDelegate | 各 300 | 删除模式图标、二楼收尾和抽屉开合 |
| ScanActivity、ReadLaterBannerDelegate | 260 / 240、220 / 260 | 提示进退与识别处理、提醒停留时间分开 |
| CopiedLinkDialog、PasswordDialog | 200、240 / 280 | 链接提示和口令眨眼，退后台停止循环 |
| LogoAnimView、AuthMascotMotion | 110 / 190 / 400、1900 | 品牌表情与空闲浮动 |
| MotionActionButton、WebContainer | 900、300 / 500 | 等待循环与双击爱心，保留真实业务状态 |

## 布局逐项归属

下表列出 [res/layout](../../app/src/main/res/layout) 的全部布局，省略 .xml。编号表示主要核验任务，通用组件还应在宿主页面复测。轮播平台标签、系统对话框、WebView 内控件等动态内容需另外检查。

| 功能编号 | 布局资源名 |
| --- | --- |
| G01、H01 | `activity_main`、`fragment_main`、`tab_item_main` |
| G04 | `dialog_privacy_policy`、`dialog_advert` |
| G05、G06 | `dialog_copied_link`、`dialog_password`、`dialog_read_later_notification` |
| G07、G08 | `dialog_update`、`dialog_download`、`activity_crash` |
| G09 | `dialog_list`、`item_dialog_list`、`dialog_loading`、`dialog_permission`、`dialog_tip` |
| G11 | `layout_toast`、`layout_refresh_footer`、`layout_shici_refresh_header`、`layout_state_empty_center`、`layout_state_error_center`、`layout_state_loading_center`、`page_refresh_list` |
| H02、H09、H14 | `fragment_home`、`fragment_square`、`fragment_question`、`item_article`、`item_question` |
| H03 | `fragment_explore`、`dialog_explore_platforms`、`item_explore_platform`、`item_daily_news` |
| H04、H05 | `fragment_book`、`item_book`、`activity_book_detail`、`item_book_directory_header`、`item_book_chapter` |
| H06、H07 | `activity_search`、`fragment_search_history`、`fragment_search_result`、`item_search_history`、`item_search_hot` |
| H08、H10、H11 | `activity_scan`、`activity_share_article`、`activity_user_page` |
| H03、H12、H13 | `fragment_knowledge_navigation`、`item_knowledge`、`item_knowledge_child`、`activity_knowledge_article`、`item_knowledge_tab_chip` |
| R01、R02 | `activity_web`、`layout_web_error`、`dialog_web_guide`、`dialog_web_menu` |
| R03、R04、R12、R13 | `activity_reader`、`layout_reader_float_btn` |
| R01、R04 | `layout_reader_collect_checked`、`layout_reader_collect_unchecked`、`layout_collect_view_checked`、`layout_collect_view_unchecked` |
| R06、R07、R10 | `activity_code_preview`、`activity_image_preview`、`item_image_preview_page`、`item_image_preview_thumb` |
| R08、R11 | `layout_tts_notification_big`、`layout_tts_notification_small` |
| R09 | `dialog_article_share`、`item_article_share_cover`、`dialog_card_share`、`layout_app_qrcode_share` |
| M01、M02、M03 | `fragment_mine`、`activity_auth`、`activity_quick_login`、`activity_user_info` |
| M04、M17 | `activity_message`、`item_message_read`、`item_message_unread` |
| M05 | `activity_coin`、`item_coin_podium`、`item_coin_rank`、`item_coin_record`、`dialog_web`、`dialog_web_vp_item` |
| M06、M17 | `activity_collection`、`dialog_edit_collect_link`、`item_collected_article`、`item_collection_link` |
| M07、M08、M15 | `activity_list_page`、`item_read_later`、`item_read_record`、`item_open_source` |
| M09、M17 | `activity_my_share`、`item_my_share_article` |
| M10、M11、M12 | `activity_setting`、`activity_language`、`item_language` |
| M13 | `activity_host_intercept`、`dialog_add_host`、`item_host_intercept`、`item_host_intercept_footer` |
| M14 | `activity_ai_setting`、`dialog_info_edit` |
| M15、M16 | `activity_about_app`、`activity_about_author` |

## 五套皮肤与动效叠加

[日间主题](../../app/src/main/res/values/themes.xml)和[夜间主题](../../app/src/main/res/values-night/themes.xml)的五套皮肤使用相同的 46 个颜色角色，每套包含 34 个明暗相关角色和 12 个固定角色。默认玩蓝由 Theme.DroidLab 提供，另外四套通过覆盖样式实现。

以资源原色的相对亮度计算对比度，每种皮肤和明暗模式各对照 31 组，共 310 组。包括 14 组同名色与对应前景色、背景色与其前景、9 组固定色补充组合，以及 7 种表面色与主文字。下表列出各模式最低值，显示到小数点后两位。

| 皮肤 | 日间最低 | 夜间最低 |
| --- | ---: | ---: |
| 玩蓝 | 4.50∶1 | 5.12∶1 |
| 翡冷翠 | 5.51∶1 | 5.48∶1 |
| 琥珀橘 | 5.41∶1 | 5.41∶1 |
| 暮光紫 | 5.45∶1 | 5.45∶1 |
| 蔷薇粉 | 5.49∶1 | 5.49∶1 |

- 玩蓝日间 colorTertiary 与 colorOnTertiary 的原色为 #C9510D 和 #FFFFFF，约 4.50037∶1。流光风格下优先让背景过渡，检查可操作文字在中间帧及取消后的清晰度。
- 7 个布局中有 18 处直接写入的十六进制色值，其中 11 处位于 activity_image_preview。其余分布在 activity_scan、dialog_advert、dialog_article_share、dialog_card_share、dialog_web、layout_app_qrcode_share。逐项判断沉浸式图片背景、遮罩和二维码白底是否需要保持固定颜色。
- 本次计算未覆盖系统动态取色、透明合成、图片背景、图标着色、网页内嵌样式和运行时状态。用实际界面检查这几类情况，尤其是换肤或浮层关闭到一半时的文字和图标。

## 资源变体及待核验项

- **语言和方向**　默认中文及 ar、en、es、fr、ru 的 strings.xml 各有 509 个可翻译字符串键，键集和常用格式占位符静态比对一致。还需验证译文语义、长文字换行、阿拉伯语下图标与手势方向。对照 [locale_config.xml](../../app/src/main/res/xml/locale_config.xml) 和 [页面进场](../../app/src/main/res/anim/page_enter.xml)。
- **夜间与系统版本**　检查 values-night 下的颜色、主题和窗口，drawable-night 的 splash_bg、shape_image_place_holder，以及 values-v29 和 mipmap-anydpi-v26。启动背景、系统栏、图片占位和双尺寸通知分别检查，不能只看首页配色。
- **外部与内嵌资源**　核对 [阅读器脚本](../../web-core/src/main/assets/reader/runtime.js)、runtime.css、highlight.min.js、JetBrainsMono 字体与许可，另查 app 中讨论样式、隐私政策 HTML 和文件分享路径。脚本触发的目录、折叠、代码复制与返回定位没有独立 Android 布局。
- **待确认入口**　单链接 WebDialog 已在积分规则找到调用，多文章模式的收藏与稍后读分支尚未找到业务调用。保留兼容性记录，待确认实际入口再纳入出图清单。
- **实现边界**　个人资料中头像、改密等入口目前显示限制提示。动效中心、显式教程与探索入口、规则管理快捷按钮仍是提案。以现有逻辑为基准记录新增项，避免把设计稿上的按钮当作已上线能力。

## 交叉复核后的补充

[报告中的定位证据](../reviews/CROSS_CHECK.md)按当时工作区记录。[实施计划](IMPLEMENTATION_PLAN.md)按可复现条件安排验证。保留原报告日期与计数口径，新版独立增加 R13。

| 范围 | 代码或资源事实 | 迁移时要检查 |
| --- | --- | --- |
| 本地协议与路由 | [协议文件](../../app/src/main/assets/doc/privacy_policy.html)存在，首载仍经过网页策略。RouterMap 参数拼接、外部 wana 分发有断点 | 三个内置入口、用户 ID、旧路径与重复 Intent。不能为本地协议放开任意文件 |
| 阅读底部 | activity_reader 的开发者推荐与广告是两个独立容器 | R13 按内容展示，R12 按激活状态与广告结果展示。缩放和回退时不丢锚点 |
| 窗口适配 | 35 个 Activity 都声明 fontScale、density、screenSize、orientation。无独立宽屏布局目录。网页前往与刷新容器为 28dp | 在页面打开时改变字号与窗口，测实际触控区、读屏、RTL、视频方向及返回 |
| 复用 | drawable 下 87 个 bg_*.xml，29 个布局匹配 topBar 或 top_bar。已有分页基类及收藏事件同步 | 数量用于定位候选，先比对语义和行为。参见[组件规范](COMPONENT_SPEC.md) |
| 主题与规则 | 新装没有旧偏好时现有逻辑回退 LIGHT。InterceptHost 第二个参数是 custom，第三个 enable 默认为真 | 保留首次行为和旧键迁移。内置白名单 148 条、黑名单 3 条，启用状态与全局拦截模式分开测 |
| 构建与系统 | 本机单渠道 Release 合并清单的广告 ID 为空。依赖已合并 queries，未见明确 QQ 包名 | 复核实际发版配置与冷启动。QQ 查询失败需要可恢复提示，不推断所有机型均失败 |

## 验证记录与适用范围

页面设计已按当前单渠道工作区复核。前次交叉复核在单渠道下执行了 Release 清单任务与六类 Debug 单元测试，32 项通过。该结果不覆盖实机 UI 与本次设计目标。本轮仅更新文档及静态核验。

- 静态校验通过。四个模块共 508 个 Kotlin 或 Java 源文件、326 个 XML 文件。104 个 app 布局均在上表登记一次。迁移表含 55 项现有任务与 3 项新增提案，覆盖主清单中的 35 个 Activity，以及 feature 和 ui/dialog 下按文件名识别的 11 个 Fragment 和 18 个 Dialog。编号和本地文档链接已交叉检查。
- 单渠道切换前的 JVM 测试曾通过 294 项，其中应用 204 项、web-core 19 项、refresh-layout-kernel 63 项、refresh-layout-ktx 8 项。旧构建任务名已失效，当前全量结果需另行验证。
- 当前主清单直接声明安装权限。旧渠道占位符造成的重复权限警告只属于历史构建，后续按单渠道合并清单验收。
- 上轮构建逻辑在 JBR 21 下提示 Java 目标为 17、Kotlin 目标为 21。后续统一构建逻辑的编译目标，与运行 Robolectric 所需的 JDK 分开配置。 另有 bundleOf 弃用提示，后续随对应组件维护处理。
- 尚未用新版原型在设备上验证手势、帧率、外部应用跳转、账号权限或远端配置。以下为后续验收路径。

## 回归顺序

1. 先跑已有 AuthMotionTest、MineMotionTest、QuestionNavigationMotionTest、WebMotionTest、NestedSwipeLayoutTest、RefreshLayoutTest、MainTabLayoutTest、EdgeToEdgeLayoutTest、SkinTest，记录设备、语言和系统动画倍率。编译测试包不能代替设备执行。
2. 优先补测 G04 广告倒计时与后续提醒、G05 玩口令七个分支与普通链接分流、H04 松手取消、R05 目录与回答恢复、R08 朗读队列、R10 图片识码、M17 行侧滑互斥。对需要网络、账号或权限的场景分别记录具备和缺失条件的结果。
3. 动效中心实现后按 A01 至 A12 重跑。对系统关闭、应用关闭、切换过程中返回、深浅色重建和 RTL 单独记录，确认操作结果和原有入口均保留。
