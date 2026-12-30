# DroidLab 改版前代码与资源复核

[重构总纲](PLAN.md) · [功能迁移表](FEATURE_MAP.md) · [现有动效指南](../../UI_MOTION_GUIDE.md)

## 复核边界

扫描四个模块的 src/main，按实际扩展名统计 Kotlin、Java 和 XML，排除构建产物、备份和设计样稿。按 Manifest、布局和绑定、监听器、通知、WebView 脚本及资源引用交叉核对。以下数量用于检查覆盖范围。一个任务可以复用多个布局，一个布局也可服务多个任务。已找到引用仍需实机验证入口。

| 模块 | Kotlin 和 Java 文件 | XML 文件（含清单） | 额外核对项 |
| --- | ---: | ---: | --- |
| app | 468 | 324 | 104 个布局、窗口主题、颜色、语言、图片、隐私 HTML、讨论脚本及样式 |
| refresh-layout-kernel | 45 | 5 | 手势阈值、嵌套滚动、刷新状态机、回弹与结束时序 |
| refresh-layout-ktx | 4 | 0 | 刷新请求完成、取消和生命周期 |
| web-core | 23 | 1 | 正文渲染、导航、桥接、代码高亮资源、字体和阅读进度 |

## 先处理的风险

| 优先级 | 代码或资源证据 | 设计与验收决策 |
| --- | --- | --- |
| 高 | [AdvertDialog](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt) 的 startCloseAnimator 在 onAnimationEnd 关闭，MainActivity 在弹窗消失后继续任务 | 广告倒计时与装饰动画分开。测 0×、慢速、手动关闭、退后台后恢复。避免提前关闭、重复跳转或后续任务被阻塞 |
| 高 | [UiMotion](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt) 读取系统开关和固定资源。窗口、XML 按压、Java 爱心、轮播和刷新组件各有驱动 | 五套风格属于新增计划。仅替换 UiMotion 无法覆盖所有场景。分别测应用关闭、系统 Animator 关闭、窗口及转场倍率变化 |
| 高 | [TtsPlayable](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsPlayable.kt) 根据 AI 开关及密钥选择处理路径，[TtsManager](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt) 按来源排队 | AI 设置影响实际朗读。分别验证本地朗读和 AI 摘要的准备、失败与结束。通知上下一项切换文章，手动可首尾循环，自动播完末项应停止 |
| 高 | [构建渠道](../../build-logic/convention/src/main/kotlin/droidlab.android.application.gradle.kts) 设置 ENABLE_IN_APP_UPDATE，UpdateUtils 读取开关 | per、com 与 googlePlay 分别核对更新入口、权限和返回逻辑。关于页「申请内测」当前展示说明 |
| 高 | [讨论脚本](../../app/src/main/assets/reader/wan-discussion.js) 管理目录、回答位置与折叠回复图片。web-core 的 runtime.js 负责图片、代码与滚动进度 | 目录先于页面响应返回。折叠后再展开可预览图片。后台恢复、网页回退、用户手动滚动和回答消失分别测试 |
| 中 | [WebContainer](../../app/src/main/java/per/goweii/wanandroid/ui/widget/WebContainer.java) 处理多次点击和触点爱心。WebActivity、ReaderFloatIconsDelegate 另做登录与收藏判断 | 触点效果只能表示收到操作，成功以业务状态为准。连续点击、未登录、失败回退、关闭动效都要验收 |
| 中 | [HomeSecondFloorDelegate](../../app/src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeSecondFloorDelegate.kt) 协调抽屉、遮罩、触感和状态栏，HomeBannerHeaderAdapter 动态创建轮播 | 区分普通刷新与深拉。检查松手取消、返回、按下暂停轮播、标题同步和切到探索时的状态。关闭动效后仍能手动翻页 |
| 中 | [主清单](../../app/src/main/AndroidManifest.xml) 中默认桌面入口为 MainActivity，四个皮肤变体默认禁用。LogoAnimView 位于登录与关于布局 | 不把 SplashActivity 当作必经页面。核对系统启动背景、冷启动路由和任务恢复。保留兼容声明，先查外部调用再决定去留 |

## 动效资源与代码入口

| 范围 | 静态核对结果 | 对应动效 |
| --- | --- | --- |
| [窗口动画](../../app/src/main/res/anim) | 14 个 XML。普通页面和底层进退 4 个、底部及透明度 4 个、登录 2 个、浮层 2 个、启动缩放 2 个。分别查 themes_activity、AuthActivity、ScanActivity、SplashActivity | A01、A02、A06 |
| [属性动画](../../app/src/main/res/animator) | content_in、content_out 用于搜索。press 在 54 个布局直接出现 110 次，styles.xml 另有 4 处。核对样式继承和代码按压是否重复缩放 | A05、A09 |
| [时间与位移](../../app/src/main/res/values/motion.xml) | 5 档常用时长，另有 550 ms 预留、350 ms 窗口及 120 ms 状态切换。MultiStateView 的样式可覆盖默认时长。values-ldrtl 中页面偏移方向相反 | A02、A08 |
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
| G07、G08 | `basic_ui_dialog_update`、`dialog_download`、`activity_crash` |
| G09 | `basic_ui_dialog_list`、`basic_ui_rv_item_dialog_list`、`basic_ui_dialog_loading`、`basic_ui_dialog_permission`、`basic_ui_dialog_tip` |
| G11 | `basic_ui_toast`、`layout_refresh_footer`、`layout_shici_refresh_header`、`layout_state_empty_center`、`layout_state_error_center`、`layout_state_loading_center`、`page_refresh_list` |
| H02、H09、H14 | `fragment_home`、`fragment_user_article`、`fragment_question`、`rv_item_article`、`rv_item_question` |
| H03 | `fragment_explore`、`dialog_choice_daily_news_platform`、`rv_item_choice_daily_news_platform`、`rv_item_daily_news` |
| H04、H05 | `fragment_book`、`rv_item_book`、`activity_book_details`、`item_book_directory_header`、`rv_item_book_chapter` |
| H06、H07 | `activity_search`、`fragment_search_history`、`fragment_search_result`、`rv_item_search_history`、`rv_item_search_hot` |
| H08、H10、H11 | `activity_scan`、`activity_share_article`、`activity_user_page` |
| H03、H12、H13 | `fragment_knowledge_navigation`、`rv_item_knowledge`、`rv_item_knowledge_child`、`activity_knowledge_article`、`item_knowledge_tab_chip` |
| R01、R02 | `activity_web`、`layout_web_error`、`dialog_web_guide`、`dialog_web_menu` |
| R03、R04、R12 | `activity_article`、`activity_article_float_btn` |
| R01、R04 | `layout_article_collect_view_checked`、`layout_article_collect_view_unchecked`、`layout_collect_view_checked`、`layout_collect_view_unchecked` |
| R06、R07、R10 | `activity_code_preview`、`activity_image_preview`、`item_image_preview_page`、`item_image_preview_thumb` |
| R08、R11 | `layout_tts_notification_big`、`layout_tts_notification_small` |
| R09 | `dialog_article_share`、`rv_item_article_share_cover`、`dialog_card_share`、`layout_app_qrcode_share` |
| M01、M02、M03 | `fragment_mine`、`activity_auth`、`activity_quick_login`、`activity_user_info` |
| M04、M17 | `activity_message`、`rv_item_message_readed`、`rv_item_message_unread` |
| M05 | `activity_coin`、`item_coin_podium`、`rv_item_coin_rank`、`rv_item_coin_record`、`dialog_web`、`dialog_web_vp_item` |
| M06、M17 | `activity_collection`、`dialog_edit_collect_link`、`rv_item_collected_article`、`rv_item_collection_link` |
| M07、M08、M15 | `activity_list_page`、`rv_item_read_list`、`rv_item_read_record`、`rv_item_open` |
| M09、M17 | `activity_mine_share`、`rv_item_mine_share_article` |
| M10、M11、M12 | `activity_setting`、`activity_language`、`rv_item_language` |
| M13 | `activity_host_interrupt`、`dialog_add_host`、`rv_item_host_interrupt`、`rv_item_host_interrupt_footer` |
| M14 | `activity_ai_setting`、`dialog_info_edit` |
| M15、M16 | `activity_about`、`activity_about_me` |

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

- **语言和方向**　默认中文及 ar、en、es、fr、ru 的 strings.xml 各有 589 个可翻译字符串键，键集和常用格式占位符静态比对一致。还需验证译文语义、长文字换行、阿拉伯语下图标与手势方向。对照 [locale_config.xml](../../app/src/main/res/xml/locale_config.xml) 和 [方向偏移](../../app/src/main/res/values-ldrtl/motion.xml)。
- **夜间与系统版本**　检查 values-night 下的颜色、主题和窗口，drawable-night 的 splash_bg、shape_image_place_holder，以及 values-v29 和 mipmap-anydpi-v26。启动背景、系统栏、图片占位和双尺寸通知分别检查，不能只看首页配色。
- **外部与内嵌资源**　核对 [阅读器脚本](../../web-core/src/main/assets/reader/runtime.js)、runtime.css、highlight.min.js、JetBrainsMono 字体与许可，另查 app 中讨论样式、隐私政策 HTML 和文件分享路径。脚本触发的目录、折叠、代码复制与返回定位没有独立 Android 布局。
- **待确认入口**　单链接 WebDialog 已在积分规则找到调用，多文章模式的收藏与稍后读分支尚未找到业务调用。SplashActivity、BringToFrontActivity、VerticalTwoPageLayout、GrayLayout、AnimatorUtils、selector_article_tag_text 未发现明确的外部调用点或直接资源引用。全局置灰实际走 GrayFilterHelper。先检查动态调用和旧版本兼容需求，暂不删除或新增产品入口。
- **实现边界**　个人资料中头像、改密等入口目前显示限制提示。动效中心、显式教程与探索入口、规则管理快捷按钮仍是提案。以现有逻辑为基准记录新增项，避免把设计稿上的按钮当作已上线能力。

## 本次验证记录

- 静态校验通过。四个模块共 540 个 Kotlin 或 Java 源文件、330 个 XML 文件。104 个 app 布局均在上表登记一次。迁移表含 54 项现有任务与 3 项新增提案，覆盖主清单中的 37 个 Activity，以及 feature 和 ui/dialog 下按文件名识别的 11 个 Fragment 和 18 个 Dialog。编号和本地文档链接已交叉检查。
- 本轮 JVM 测试报告合计 284 项通过，失败、错误和跳过均为 0。app 的 perDebug 为 194 项，web-core 为 19 项，refresh-layout-kernel 为 63 项，refresh-layout-ktx 为 8 项。SDK 37 的 Robolectric 测试需使用本地 JBR 21，JDK 17 无法启动对应环境。
- 合并清单中 perDebug 和 comDebug 各有一个安装权限声明，googlePlayDebug 无安装权限。Google Play 渠道将安装权限占位符替换为 INTERNET，与主清单原有声明重复。建议后续只在需要安装权限的渠道声明，改动后重新检查三个合并清单。
- 构建逻辑在 JBR 21 下提示 Java 目标为 17、Kotlin 目标为 21。后续统一构建逻辑的编译目标，与运行 Robolectric 所需的 JDK 分开配置。
- 本轮未在设备上执行界面测试，无法据此确认手势手感、动画帧率、外部应用跳转、账号权限和远端配置效果。以下为下一轮验收路径。

## 回归顺序

1. 先跑已有 AuthMotionTest、MineMotionTest、QuestionNavigationMotionTest、WebMotionTest、NestedSwipeLayoutTest、RefreshLayoutTest、MainTabLayoutTest、EdgeToEdgeLayoutTest、SkinTest，记录设备、语言和系统动画倍率。编译测试包不能代替设备执行。
2. 优先补测 G04 广告倒计时与后续提醒、H04 松手取消、R05 目录与回答恢复、R08 朗读队列、R10 图片识码、M17 行侧滑互斥。对需要网络、账号或权限的场景分别记录具备和缺失条件的结果。
3. 动效中心实现后按 A01 至 A12 重跑。对系统关闭、应用关闭、切换过程中返回、深浅色重建和 RTL 单独记录，确认操作结果和原有入口均保留。
