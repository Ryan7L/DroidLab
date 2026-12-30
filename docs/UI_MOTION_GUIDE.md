# DroidLab UI 动效规范与场景设计

适用于 Android View、XML、ViewBinding 和 Material Components。新增页面、M3 迁移和旧页面局部优化共用本规范。首个实现是 [登录与注册](../app/src/main/java/per/goweii/wanandroid/feature/login/ui/AuthMotionController.kt)。下文的场景建议供后续页面接入，未接入页面仍保留现状。

## 1. 风格与取舍

**大面积移动平稳，小控件有轻微弹性，用户操作始终能打断动画。** 一次交互只安排一个最醒目的动作。用户打开页面时先看到内容，按下后立即得到反馈，结果到达时看得出状态归属。

| 交互问题 | 默认做法 | 控制边界 |
| --- | --- | --- |
| 内容从哪里来、返回哪里 | 沿来源方向短距离移动并淡入，返回时方向相反 | 页面、抽屉、键盘和长列表不做弹跳 |
| 同一处内容发生什么变化 | 用同一个进度联动尺寸、颜色、透明度 | 相关元素同时起步，避免一个完成后另一个才动 |
| 点击被接受了吗 | 保留水波纹，主动作可轻压至 0.97 | 不缩小实际触控区，不吞掉点击、长按或滑动 |
| 正在处理还是处理完成 | 在原控件内反馈等待、成功和重试 | 成功来自真实业务结果，失败要能恢复操作 |
| 有没有必要表现个性 | 只在品牌、收藏等有明确含义的局部使用 | 每个视口至多一个装饰性循环，阅读和输入期间停止 |

**公共参数提供默认反馈，特色交互可以自行编排。** 先确定用户的动作和预期结果，再选择通用组件或场景专属实现。记录触发、进度来源、可打断方式和无动画终态。五套风格是[下轮改版方案](droidlab-3/PLAN.md)，下文的现有资源值用于说明基线。

| 交互类型 | 复用范围 | 场景自主决定 |
| --- | --- | --- |
| 普通点击、标签、提示与列表 | 默认时长、色彩语义、按压与状态反馈 | 根据内容密度选择布局，避免重复播放相同反馈 |
| 首页二楼、图片下拉和浮球滑选 | 动画开关、生命周期、触控取消和返回处理 | 跟手轨迹、阈值和落点。保持手势对应关系，风格只调节可选收尾和装饰 |
| 玩口令、登录表情、分享海报 | 标题层级、主操作含义、错误提示与业务结果 | 允许不同结构和专属动作。口令按类型选择呈现，眨眼不必用于每个分支 |

[场景设计与动效分工](droidlab-3/SCENE_DESIGN.md) 记录二楼的完整操作、六种有效玩口令和未知类型。系统或用户关闭动画时取消自动过渡与装饰，保留跟手进度、阈值提示与真实结果。

## 2. 公共默认参数

共用时长定义在 [motion.xml](../app/src/main/res/values/motion.xml)。Kotlin 从 [UiMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt) 获取，XML 使用同名资源。另有窗口时长、状态切换时长和组件内部计时，见[代码与资源复核](droidlab-3/RESOURCE_AUDIT.md)。表中为系统动画倍率 1× 的设计值。

| 用途 | Kotlin | XML 整数资源 | 时长 | 默认效果 |
| --- | --- | --- | ---: | --- |
| 按下 | `press` | `motion_duration_press` | 100 ms | 缩至 0.97～0.99 |
| 焦点、释放、颜色 | `short` | `motion_duration_short` | 180 ms | 平滑恢复，图标最大 1.08 |
| 退出、收拢、错误反馈 | `exit` | `motion_duration_exit` | 220 ms | 快速离开，错误横移不超过 4 dp |
| 内容切换、主动作完成 | `medium` | `motion_duration_medium` | 300 ms | 同步展开或淡换 |
| 品牌入场、共享容器 | `long` | `motion_duration_long` | 450 ms | 大范围形变只使用一次 |

共用曲线见 [interpolator 资源](../app/src/main/res/interpolator)。Kotlin 通过 `val motion = UiMotion(context)` 读取，XML 使用 `@interpolator/motion_standard`、`@interpolator/motion_enter` 和 `@interpolator/motion_leave`。登录品牌入场由 AuthMotionController 组合进场曲线和标准曲线。

| 运动方式 | 参数 | 适用条件 |
| --- | --- | --- |
| `motion.standard` | 贝塞尔 (0.2, 0, 0.2, 1) | 控件颜色、焦点、状态变化 |
| `motion.enter` | 贝塞尔 (0.05, 0.7, 0.1, 1) | 新内容快速显现，平稳落位 |
| `motion.leave` | 贝塞尔 (0.3, 0, 0.8, 0.15) | 移出视口或关闭浮层 |
| `UiMotion.progressSpring` | 阻尼比 0.82，刚度 460，最小进度变化 0.001 | 可连续改向的短距离选择器，无固定结束时长 |
| 系统或手势进度 | 原始进度 0～1 | 输入法、拖拽、返回手势，位置不再套第二层缓动 |
| 线性时钟 | 匀速转动或多段动画的时间基准 | 不直接用于大面积页面位移 |

页面内错峰间隔建议 16～32 ms，最多四组，同一表单作为一组。页面转场占主导时，子内容只移动 4～8 dp。局部回弹一般不超过目标尺寸的 3%。循环、物理弹簧、跟手运动不硬套固定时长。系统关闭动画时直接设置最终位置、可见性、颜色、焦点和可操作状态。

## 3. 各类页面如何复用

| 场景 | 主动作 | 跟随元素与约束 |
| --- | --- | --- |
| 首页、广场、可选问答、导航、我的 | 一级导航点击按选中目标淡换，手势翻页直接跟手 | 保留列表位置，导航选中态承担主要反馈，不重播列表入场 |
| 同级标签、筛选、分段选择器 | 点击用进度弹簧，滑动用 ViewPager2 实际位置 | 指示器、文字和内容共享进度，RTL 只反转水平方向 |
| 列表 → 文章、头像 → 个人页 | 有稳定 ID 和来源时使用共享容器，450 ms | 来源已回收或加载未完成时退化为 300 ms 淡入，返回保留滚动位置 |
| 搜索与设置子页 | 前进 300 ms、返回 220 ms，按层级短移 | 键盘控制可用空间，搜索结果更新只变更受影响区域 |
| 卡片、收藏、开关 | 普通卡片轻压，收藏图标允许一次轻微脉冲 | 保留原有水波纹和震动设置，失败回退；开关优先用原生状态 |
| 首页二楼 | 浅拉刷新，深拉露出教程提示，松手揭开书架。把手、遮罩、书架和底栏共享抽屉进度 | 拖回阈值内恢复刷新状态，保留上拉、按钮与系统返回。不要再叠加普通页面转场 |
| 玩口令 | 导航类强调目标，兑换类强调确认和结果，开发者工具强调权限，未知类型说明兼容性 | 展示和关闭不依赖装饰动画。不能把一次点击当成兑换成功或已加好友 |
| 侧滑与图片预览 | 触摸阶段使用原始位移，松手按实际速度与阈值收尾 | 处理方向反转和取消，避免与翻页、缩放、内容滚动争抢手势 |
| 弹窗、底部面板 | 遮罩和面板共用进度，入场 300 ms、退出 220 ms | 可拖动面板交给系统或 Behavior，避免窗口和内容双重滑动 |
| 登录、编辑、反馈表单 | 聚焦 180 ms，随键盘调整视口，在原按钮内显示请求状态 | 小屏优先露出当前输入框，再尽量让主按钮与键盘间保留 16 dp |
| 列表加载、空态与错误 | 保留布局骨架，局部淡换 180 ms | 快速返回的数据直接展示，禁止为播放动画推迟网络结果 |

## 4. 登录页实现与复用边界

- [SegmentMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/SegmentMotion.kt) 用于等宽双选项。中点横向展开 6%、纵向压缩 3%，颜色和文字描边同时变化。滑块中心与 [确认框可见高度](../app/src/main/java/per/goweii/wanandroid/feature/login/ui/AuthRevealLayout.kt) 共享进度。弹簧越界只影响形状，布局、透明度和位移都限制在合法范围。
- [InputMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/InputMotion.kt) 用于 Material 描边输入框。焦点改变时过渡主题色和起始图标。错误时边框转为错误色并衰减，保留可读错误消息。密码按钮保留 Material 的切换、选区和无障碍行为。
- [MotionActionButton](../app/src/main/java/per/goweii/wanandroid/ui/widget/MotionActionButton.kt) 适合单一主任务。布局宽高固定，只裁剪绘制区域。加载中阻止重复提交，成功显示对勾，失败回到可重试状态。单圈 900 ms，在不可见或离开窗口时停止。关闭动画时保留静态等待标识和状态描述。
- [AuthMascotMotion](../app/src/main/java/per/goweii/wanandroid/feature/login/ui/AuthMascotMotion.kt) 仅属于登录页。外层负责入场和停靠，内层负责表情。入场缩放 0.85 → 1.03 → 1，空闲浮动 2 dp，用户名聚焦时轻微低头，密码聚焦或明文显示时闭眼，错误摇头，成功轻跳。其他页面不复制这套表情。
- [键盘与滚动](../app/src/main/java/per/goweii/wanandroid/feature/login/ui/AuthKeyboardController.kt) 只用滚动容器的 `scrollY` 驱动表单和顶部停靠。系统栏留给外层布局，键盘超出系统栏的高度计入滚动容器底部内边距。容器使用 `clipToPadding=false`，弹出前预留滚动范围，收起完成后再释放。焦点切换和布局变化在绘制前统一计算，避免同时启动平滑滚动和临时平移。
- 同一次输入期间按已观察到的最大键盘高度规划避让，空间不足时先保证当前输入框完整可见。普通键盘与安全键盘切换时可能短暂返回零高度。仅在输入框有焦点且无系统动画时延后 150 ms 复核这次消失，正常收起仍跟随系统进度。

### 接入示例

以下示例放在持有 ViewBinding 的页面控制器中。点击时由业务层先决定选中项，再渲染目标。若组件由滑动手势驱动，手势开始前取消弹簧，直接调用 `render`。

```kotlin
private val motion = UiMotion(binding.root.context)
private val tabs = SegmentMotion(binding.indicator, binding.first, binding.second)
private var progress = 0f

private fun render(value: Float) {
    progress = value.coerceIn(0f, 1f)
    tabs.render(value)
    binding.details.alpha = progress
}

private val spring = UiMotion.progressSpring(0f, ::render)

fun select(second: Boolean, animate: Boolean) {
    val target = if (second) 1f else 0f
    if (!animate || !motion.enabled || !binding.root.isLaidOut) {
        spring.cancel()
        render(target)
        return
    }
    if (!spring.isRunning) spring.setStartValue(progress).setStartVelocity(0f)
    spring.animateToFinalPosition(target)
}

fun dispose() = spring.cancel()
```

主按钮使用 `MotionActionButton`，设置明确的背景色、前景色及 `android:accessibilityLiveRegion="polite"`。用实际请求状态驱动展示，业务层仍需独立防重。按钮不发请求、不决定导航。

```kotlin
// 分别在请求开始、失败、成功时调用对应分支
when {
    completed -> button.show(MotionActionButton.State.SUCCESS, successMessage)
    submitting -> button.show(MotionActionButton.State.LOADING, loadingMessage)
    else -> button.show(MotionActionButton.State.IDLE)
}
```

## 5. 开发与验收清单

1. 写出触发动作、起点、终点和可打断方式。首次绑定、主题切换、旋转恢复直接渲染当前状态。不要因每个字符输入或重复订阅而重播。
2. 每个属性只有一个写入方。位移、缩放、透明度需要叠加时使用父子层或在同一渲染函数内合成。优先使用变换与裁剪，真实布局高度变化只用于需要推动邻接内容的场景。
3. 进度达到终态后移除隐藏内容的焦点和无障碍入口。切换中保证可点击区域符合当前业务状态。不要以颜色、动画或振动作为唯一提示。
4. 用户快速连点、反向、返回、切后台时，从当前帧接续或落到明确终态。取消过期回调，隐藏时暂停装饰循环，销毁 View 时清理 Animator、监听器和延迟任务。列表复用时恢复变换。
5. 保留原业务路径。网络、鉴权、持久化由原有状态管理驱动，不能依赖动画结束事件。成功、异常、取消和重试都要能独立完成。
6. 验证默认倍率、关闭动画、慢放，检查中途反向和最终像素位置。覆盖日夜主题、RTL、长文本、大字体、小屏、手势与三键导航、键盘开合及系统返回。持续动画在页面不可见时应停止。
7. 对高频交互用帧时间或系统跟踪检查卡顿。60 Hz 每帧约 16.7 ms，120 Hz 约 8.3 ms。避免逐帧创建大型对象、解码图片、反复测量整页或启动另一条动画。自动化断言不能代替手感验收。

### 每个页面提交时附带的记录

| 项目 | 填写内容 |
| --- | --- |
| 交互与页面 | 哪个元素响应什么输入，用户应看到什么结果 |
| 复用与专属设计 | 哪些反馈随全局风格变化，哪些由本场景决定，哪些由系统或手势驱动 |
| 打断与降级 | 反向操作、重复请求、系统关闭动画时的终态 |
| 验证 | 设备与系统版本、通过的测试、仍需人工检查的情况 |

登录页的 [AuthMotionTest](../app/src/androidTest/java/per/goweii/wanandroid/feature/login/AuthMotionTest.kt) 可作为样例。逐帧比较滑块与表单位移，记录切换三个输入框时是否闪回，检查键盘中断、受限视口、焦点和按钮状态。测试不提交凭据。可在专用测试设备执行以下命令。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --tests "per.goweii.wanandroid.feature.login.*"
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=per.goweii.wanandroid.feature.login.AuthMotionTest"
```

设计稿和现状有差异时分别记录目标与当前参数。公共参数变动后，同时回归一处普通控件和一处专属场景，检查是否影响二楼阈值、完成回调或返回路径。

## 6. 「我的」及子页面接入记录

| 交互与页面 | 复用与范围 | 打断与降级 |
| --- | --- | --- |
| 底栏点入或离开「我的」 | 仅对标记了 `fadeThrough` 的一级页启用。300 ms 内先淡出，进度 30% 时直接定位，再淡入。标签立即选中，列表保留位置 | 再点按时取消旧目标，拖动时交回 ViewPager2，关闭动画直接定位 |
| 普通页面窗口 | [AppTheme.Normal](../app/src/main/res/values/themes_activity.xml) 使用 Animation.DroidLab.Page。进入 300 ms、返回 220 ms。顶层横移整页宽度，下层向左移动 12% 后在返回时还原 | 当前 XML 使用固定水平方向，RTL 镜像需要实际验证。图片预览自行管理进退，外部应用与底部面板遵循各自容器 |
| 头像、统计、快捷入口、领奖台、收藏和主要按钮 | `@animator/press` 根据系统按压状态缩至 0.97，保留点击、水波纹和长按。开关仍用原生反馈 | 取消按压恢复原尺寸，无额外触摸监听。列表侧滑跟手，关闭动画后松手即定位 |
| 消息、收藏、域名管理 | 消息与收藏复用 [TwoPageMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/TwoPageMotion.kt)。点击翻页和手势都读取 ViewPager2 的实际位置，域名管理保留 TabLayoutMediator | `onPageSelected` 可先触发加载，滚动中不能用它把滑块推至终点。静止时校准，关闭动画直接切页 |
| 积分与我的分享 | 积分滑块和列表使用同一弹簧进度，列表位移最多 6 dp，两个标签各自记录滚动位置。分数首次直显，刷新时在 300 ms 内与进度条同步。分享筛选用 [FilterChipMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/FilterChipMotion.kt) 渐变颜色与描边 | 快速反向延续当前位置。积分新值从当前显示数字起算，停止或关闭动画后到达业务终态 |
| 阅读历史、稍后阅读、用户主页及其他列表 | `StateView.Center` 只淡换状态根视图，180 ms。不对已有列表逐项播放入场 | 首次布局、恢复、同状态不重播，切换前结束上一次过渡 |
| 收藏网址、域名、AI 配置、发布分享 | `bindInputMotion` 按视图生命周期绑定焦点。发布按钮使用 `MotionActionButton`，空字段有可读错误提示，真实请求驱动等待与恢复 | 切换网址输入框不主动收起键盘。提交成功直接返回，无等待动画的额外延时。主题与语言重建淡换 300 ms，关闭动画跳过截图 |

自动化入口为 [MineMotionTest](../app/src/androidTest/java/per/goweii/wanandroid/feature/mine/MineMotionTest.kt)。测试不提交登录、分享或域名配置。验证时区分系统窗口转场倍率和 Animator 时长倍率。关闭 Animator 后检查点击当帧的终点，不能要求系统产生中间帧。

历史验证使用 Android 14（API 34）只读模拟器，720 × 1520，293 dpi。7 项动效测试在默认、0× 和 2× Animator 时长倍率下分别通过。另有 5 项侧滑与系统栏布局测试、42 项相关单元测试通过。真实账号刷新、真实发布结果、RTL 与深色主题的视觉效果、高刷新率真机手感仍需人工验收。

## 7. 网页、阅读、预览与分享

| 交互与页面 | 规则 | 打断与降级 |
| --- | --- | --- |
| 网页地址栏与加载 | 刷新和前往共用固定宽度，在 180 ms 内淡换。历史按钮可用性立即生效，透明度跟随。进度由实际加载状态驱动 | 编辑中只允许目标图标响应点击。新请求取消旧进度条的淡出。触摸网页时停止自动回顶 |
| 阅读浮球 | 使用 [MotionFraction](../app/src/main/java/per/goweii/wanandroid/ui/motion/MotionFraction.kt) 管理展开进度。300 ms 展开，220 ms 收回。五个入口最多分四组，关闭图标只转 45°。提示沿水平方向移动 8 dp，RTL 镜像 | 快速反向从当前进度返回。取消触摸清除待执行的长按。离开页面时菜单到达目标位置并清除提示 |
| 网页弹窗、网页引导、文章二维码和卡片分享 | 透明窗口共用 [applyOverlayMotion](../app/src/main/java/per/goweii/wanandroid/ui/motion/OverlayMotion.kt)，沿纵向移动窗口高度的 2% 并淡换，进入 300 ms，退出 220 ms。网页菜单沿用原生底部面板 | 恢复弹窗时跳过入场。弹窗内翻页跟随 ViewPager2 实际偏移，异步结果只更新对应文章 |
| 二维码封面 | 只刷新新旧选中项。新封面淡入 180 ms，卡片从原屏幕位置过渡到新布局位置，耗时 300 ms | 连续点选取消旧请求。封面完成布局后即可导出，绘制时使用完整透明度。加载失败回到已显示的选项 |
| 图片预览 | 有有效来源位置且图片已就绪时用 450 ms 衔接，否则用 300 ms 淡入。入场、工具栏和下拉进度共同决定每帧的透明度和位置。下拉取消与退出均为 220 ms | 手势按屏幕坐标跟随。多指缩放接管时取消下拉。翻页保留工具栏显隐，边界箭头与工具栏同步。关闭动画时仍保留直接操作 |
| 代码预览 | 沿用主题窗口转场。换行按钮使用 FilterChipMotion，字号和换行状态立即生效 | 快速切换时忽略过期的滚动校正。内容不重复播放入场 |

回归入口为 [WebMotionTest](../app/src/androidTest/java/per/goweii/wanandroid/feature/web/WebMotionTest.kt)。使用本地图片、空文章和页面绑定，检查地址栏宽度、加载反向、浮球复位、换行、缩放、下拉取消、工具栏跨页状态、网页弹窗和封面连续点选。Animator 倍率控制属性动画，窗口转场需另行观察。

历史记录曾在 Android 14（API 34）只读模拟器上验证，分辨率 720 × 1520，293 dpi。4 组界面测试在默认、0× 和 2× Animator 时长倍率下分别通过。应用模块相关单元测试 42 项、网页核心模块 19 项通过。未使用真实账号、在线文章或实际分享目标，真机帧率和手感需另行验收。
