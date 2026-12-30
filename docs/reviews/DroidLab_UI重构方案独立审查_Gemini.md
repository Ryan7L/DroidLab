# DroidLab 全量 UI 重构方案独立审查报告（Gemini）

> **审查日期**：2026-12-30  
> **审查基线**：当前工作区实时源码（含未提交改动及新增文件，基于单渠道构建，`compileSdk/targetSdk = 37`、`minSdk = 24`、`Material 1.14.0`）  
> **审查原则**：先独立盘点 4 个模块（`:app`、`:web-core`、`:refresh-layout-kernel`、`:refresh-layout-ktx`）真实源码与资源，再逐行对照 `docs/droidlab-3/` 全套 8 份设计文档、4 份项目参考文档及 Google Stitch 最新官方规范。严格区分**【已确认事实】**、**【合理推断】**、**【设计建议】**与**【待验证事项】**。未修改任何业务代码或已有文档。

---

## 1. 总体结论

### 1.1 成熟度评估
当前 `docs/droidlab-3/` 方案的**产品思维底色非常扎实**（尤其是“不丢失功能、区分通用与特色场景、以数据可实现性为底线、先做三版同内容对比再铺量”的方法论），在文档工程化覆盖率上也达到了较高水准（P01–P33、X01–X16、K01–K07 全部对齐设计批次）。

**但当前方案尚不具备直接进入 Stitch 全量出图与正式设计阶段的条件。** 原因不是“方案不够细致”，而是存在 **7 个会直接导致设计返工或核心流程不可达的 P0 阻塞性问题**，以及 **信息架构、动效定量体系、Stitch 落地约束** 三个层面的结构性缺口。

### 1.2 主要优势（值得肯定）
1. **务实的功能边界意识**：坚持拒绝虚构后端接口（如不凭空画发帖编辑器、不伪造用户名片昵称、区分单渠道更新与本地实现），避免“PPT 式改版”。
2. **特色与一致性的正确哲学**：明确保护首页二楼教程书架、7 种多态玩口令、阅读浮球滑选与登录吉祥物，没有用“万能卡片模板”抹平产品灵魂。
3. **较强的底层资产基础**：源码侧 `:web-core` 引擎隔离、19 站点提取器 + 远程规则热更新、双 JS Bridge（`ReaderHost` / `WanDiscussionHost`）、5 套 M3 皮肤 46 角色色板、4 组高质量真机动画回归测试均已成型。

### 1.3 主要不足（核心短板）
1. **文档未识破源码中的“已坏链路与隐性冲突”**：例如 `RouterActivity` 未处理 `wana://`、`RouterMap.java:67` 参数拼接 `?`/`&` 反转导致用户口令失效、换肤禁用了默认 `MainActivity` 导致外链冷启动 `ActivityNotFoundException`、`HomeFragment.onStop()` 自动合上二楼抽屉打破“书架→详情→返回书架”闭环、Android 11+ 缺失 `<queries>` 导致 QQ 跳转恒失败、Android 13+ 缺失 `POST_NOTIFICATIONS` 申请导致朗读通知静默消失。
2. **信息架构偏保守且引入了新摩擦**：保留 4(+1) 变动底栏导致问答被边缘化且 5 项拥挤；把高频 14 源技术热榜「探索」继续藏在易与系统返回冲突的首页左滑侧页，同时在首页硬塞「探索+教程」显式入口挤压首屏文章阅读；强行将“需登录的双子页收藏”与“游客可读的稍后读/历史”合并进 P22 阅读库，制造权限混杂与双层嵌套切换。
3. **动效系统停留在形容词层面且底盘隐患未清**：5 套动效中「流光 Aurora」与「灵动 Fluid」边界模糊；缺少定量参数规范（`MOTION_SPEC.md`）；源码中有 18 处未接入 `UiMotion` 的动效及 5 个高危 Bug（如 `CropImageView` 在 0× 动画下存在无限递归、`RecreateAnimActivity` 异常中断后永久锁死换肤并泄漏整屏 Bitmap、`AdvertDialog` 0× 秒关）。
4. **Stitch 方案缺乏 Android XML 工程护栏与前置 `DESIGN.md`**：未针对 Stitch 的 Web/Tailwind 偏置设立 XML 落地禁忌，且全量使用 `apply_design_system` 存在刷平特色页的风险。

### 1.4 阶段结论
**结论：暂缓进入全量 Stitch 出图（有条件准入首轮方向探索）。**  
建议先花 **3–5 天** 完成「P0 源码真相校准 + 信息架构拍板 + `DESIGN.md` v0 与 `MOTION_SPEC.md` 定量规格补齐」，再启动 Stitch 首轮 A/B/C 首页与核心样板实验。

---

## 2. 评分表（100 分制）

> 说明：视觉稿尚未生成，本表不对未产出的视觉美观度打分，所有扣分均基于当前源码与文档的可验证依据。

| 评估维度 | 得分 | 扣分依据（已确认事实与架构评估） |
| --- | ---: | --- |
| **功能完整性** | **76** | 覆盖了主体 54 项任务，但遗漏 `ReaderActivity` 底部 `RecommendLoader` 推荐位、`AboutAuthorActivity` `?second_floor=true` 锚点、`AuthActivity` 生物识别绑定引导、`InstallApkActivity` 换肤重置图标分支；未发现 `RouterActivity` 丢弃 `wana://`、`RouterMap` 拼参反转、缺失 `<queries>` 与 `POST_NOTIFICATIONS` 运行时申请、导航网站误走阅读器等既有缺陷（-24） |
| **信息架构** | **72** | 主路径清晰，但存在三大结构失衡：① 首页同时堆叠搜索/扫码/探索/教程/Banner/置顶导致首屏过载；② 4(+1) 变动底栏既边缘化问答又挤压多语言空间，且「探索」与系统边缘返回手势冲突；③ P22 阅读库强合不同权限与层级列表，增加心智与手势冲突（-28） |
| **UI/UX 合理性** | **78** | 场景化思考优秀，但对无障碍（大量 28–36dp 触控热区 < 48dp）、大字体（27+ Activity 宣称接管 `fontScale` 却未处理、固定高度胶囊截断）、问答页「发起提问」假入口名实不符、双 Tab 入口分流（积分/排名均进榜单）缺乏具体解决方案（-22） |
| **设计系统** | **75** | 5 套皮肤 46 角色与 WCAG 核算扎实，但 `type.xml` 存在字阶倒挂且整体偏小（`BodyLarge=14sp`）、`shapes.xml` 仅 3 档导致 84 个碎片 `bg_*.xml` 泛滥、存在 18+ 处硬编码色与 `HomeActionBarDelegate` 深色模式阈值撕裂、尚未建立正式 `DESIGN.md` Token 契约（-25） |
| **动效系统** | **68** | 分层理念（全局 vs 场景 vs 手势）方向正确，但 5 套风格中「流光」与「灵动」概念重叠、缺乏定量参数（时长/阻尼/曲线/位移表）、未纳入 Android 14–17 预测性返回（Predictive Back）与窗口尺寸动画、未覆盖 18 处非 `UiMotion` 遗留动效及 5 个高危崩溃/泄漏缺陷（-32） |
| **产品创新性** | **84** | 首页二楼书脊书签与 7 种多态玩口令极具辨识度；扣分在于未能发掘利用项目 `WanApi` 已实现但闲置的 15 个高价值接口（工具/项目/公众号/鸿蒙/学习路线）以及 `:web-core` 已具备的阅读排版动态调节能力，创新广度偏保守（-16） |
| **技术可行性** | **70** | 坚持 Kotlin+XML+ViewBinding 务实可行，但存在多项未被识别的技术雷区：`MainActivity` 禁用致外链崩溃、`HomeFragment.onStop()` 破坏二楼返回态、`CropImageView` 0× 递归、`RecreateAnimActivity` 锁死、`app/` 无 `proguard-rules.pro`、AdMob Release 空 AppID 崩溃风险（-30） |
| **代码复用性** | **74** | `ui/base`、`AppContainer`、`AppEventBus`、`web-core` 架构干净；但存在 5 个 ViewModel 重复手写分页、两套收藏状态源并存、29 个布局复制粘贴 TopBar、84 个碎片 Drawable、低利用重依赖（`bravh4`/`banner`/`reveal-layout`/`refresh-layout-ktx` 闲置 API）（-26） |
| **可维护性** | **72** | 若按现状叠加 5 套动效风格 + 7 种玩口令 + 5 套皮肤，在不先收口 Drawable/TopBar/XML 转场动画和 7000+ 行自维护刷新内核的情况下，组合复杂度将急剧膨胀（-28） |
| **Stitch 执行方案** | **76** | 三版同内容比较、脱敏假数据、批次划分严谨；但 `DESIGN.md` 建立时机偏晚、未对齐最新官方 YAML+8 节规范与 linter、未针对 Web/CSS 偏置设立 Android XML 工程约束、未区分 `apply_design_system` 适用边界、单项目百屏管理风险高（-24） |
| **文档完整性** | **79** | 8 份文档结构清楚、编号映射齐整；但存在多处与源码事实矛盾（路由、导航落地页、二楼生命周期、布局归属错位），且缺少 `DESIGN.md`、`MOTION_SPEC.md`、可量化性能/无障碍验收标准，`README.md` 严重过时（-21） |
| **综合加权均分** | **74.9** | **基础扎实、思路正确，但需先排雷与补齐定量契约再启动大规模出图** |

---

## 3. 问题清单（P0 / P1 / P2 / P3）

| 编号 | 优先级 | 所属模块 | 问题描述 | 源码或文档依据 | 实际影响 | 建议方案 | 实现成本 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Q01** | **P0** | 路由与深链 | `AndroidManifest.xml` 声明了 `wana://wanandroid.com`（且重复两行 `host`，缺 `http`），但 `RouterActivity.handleOpenUrl` 仅放行 `http`/`https`，外部 `wana://` 路由被静默丢弃 | `AndroidManifest.xml#L56-L71`；`RouterActivity.kt#L59-L64`；`FEATURE_MAP.md` G03 | 外部唤起 `/main/web`、`/main/user_page`、`/mine/setting`、`/mine/about_me` 全部失效，与文档承诺完全矛盾 | 在 `RouterActivity.handleOpenUrl` 识别 `Router.SCHEME` 并委派 `Router.routeTo`；清单补 `http`、删重复 `host` | 低（0.5d） |
| **Q02** | **P0** | 玩口令与路由 | `RouterMap.url(Param...)` 拼接 `?` 与 `&` 条件写反（无 `?` 时拼 `&`），导致 `UserProfile` 口令生成非法 URL `wana://wanandroid.com/main/user_page&id=xxx` | `RouterMap.java#L65-L72`；`AppStartupInitializer.kt#L50`；`UserPageActivity.kt#L153-L159` | **所有用户主页玩口令（K02）当前均无法解析 `userId`**，打开空/错误主页 | 修复 `RouterMap.java` 为 `s.indexOf("?") == -1 ? "?" : "&"` 并补 JVM 单测 | 极低（0.2d） |
| **Q03** | **P0** | 皮肤与桌面图标 | 4 套皮肤入口是真实 Activity 子类而非 `<activity-alias>`；非默认皮肤退出后禁用默认 `MainActivity`，外部唤起 `RouterActivity` 显式启动 `MainActivity::class.java` | `LauncherIconManager.kt#L25-L56`；`MainActivity.kt#L195-L197`；`RouterActivity.kt#L27` | 非默认皮肤冷启动点击外部链接/分享文本直接抛出 `ActivityNotFoundException` 崩溃 | 改为统一 `MainActivity` + 4 个 `<activity-alias>`（目标均为 `MainActivity`），`MainActivity` 永不禁用；或启动当前启用组件 | 中（1d） |
| **Q04** | **P0** | 首页二楼 | `HomeFragment.onStop()` 无条件调用 `binding.dl.open(0)` 强制合上二楼抽屉 | `HomeFragment.kt#L192-L196`；`BookFragment.kt#L140-L143`；`INTERACTION_DESIGN.md` 01 | 从书架点进 `BookDetailActivity` 后返回，二楼已被强行关闭并落回首页，`BookFragment.onResume` 刷新进度逻辑永不生效 | 仅在用户主动切换底栏/侧页或明确退出二楼时收起抽屉，`onStop()` 不强制 `open(0)`，保留二楼返回栈心智 | 低（0.5d） |
| **Q05** | **P0** | 动效稳定性与内存 | ① `CropImageView` 自动平移动画在 `onAnimationEnd` 递归重启且无 `onDetachedFromWindow` 取消；② `RecreateAnimActivity` 静态持有整屏 `Bitmap` 仅在 `withEndAction` 清理 | `CropImageView.java#L402-L415,L438-L441`；`RecreateAnimActivity.kt#L16-L33,L80-L90` | ① 系统关闭动画（0×）下同步回调触发主线程死循环/`StackOverflowError`；② 换肤/切语言中断后永久泄漏整屏 Bitmap 并锁死所有后续主题切换 | ① `CropImageView` 接入 `UiMotion.enabled`，0× 禁自动平移，在 `onDetachedFromWindow` 取消；② `RecreateAnimActivity` 在 `onDestroy` 兜底释放并置空 | 低（0.5d） |
| **Q06** | **P0** | 平台权限与包可见性 | ① Android 11+ 清单无 `<queries>` 声明，导致 `isAppInstalled(PACKAGE_QQ)` 等恒为 `false`；② Android 13+ 声明了 `POST_NOTIFICATIONS` 但全工程无运行时申请 | `AndroidManifest.xml`（无 `<queries>`）；`AppStartupInitializer.kt#L54`；`TtsNotification.kt#L75-L83` | ① Android 11+ 上 `K03 QQ口令` 与作者页 QQ/群/支付宝/微信跳转校验失效；② Android 13+ 首次使用 TTS 朗读无通知栏控制 | ① 清单补 `<queries>` 声明 QQ/微信/支付宝包名与 `mailto` 意图；② 发起朗读时按需申请 `POST_NOTIFICATIONS`（拒绝时优雅降级为应用内播控条） | 低（1d） |
| **Q07** | **P0** | 广告与构建安全 | ① `app/` 缺失 `proguard-rules.pro` 却开启 Release `isMinifyEnabled=true`；② Release 构建 `GOOGLE_AD_APP_ID` 默认空字符串 `""` | `droidlab.android.application.gradle.kts#L92-L103`；`AndroidManifest.xml#L314-L316` | Release 无本地配置时 AdMob ContentProvider 冷启动直接崩溃；反射类（如 `CDKEY_CLASS`）有被 R8 误裁剪风险 | 补齐 `app/proguard-rules.pro`；在构建期对空 `GOOGLE_AD_APP_ID` 提供安全降级占位或延迟初始化，并删除死常量 `NATIVE_AD` | 低（0.5d） |
| **Q08** | **P1** | 信息架构（导航与首页） | 首页顶栏同时塞入搜索/扫码/探索/教程 + 轮播 + 置顶；4(+1) 变动底栏边缘化问答且 5 项拥挤；探索藏在首页左滑与 Android 边缘返回手势强冲突 | `INFORMATION_ARCHITECTURE.md`；`MainActivity.kt#L91`；`MainFragment.kt#L130-L162` | 首屏文章可读区被压缩；14 源高质量热榜发现率低且手势误触返回；多语言 5 Tab 折行拥挤 | 改用**固定 4 底栏（首页 / 发现[热榜·广场·问答] / 知识[体系·导航·教程] / 我的）**；首页顶栏仅放轻量「书签/书架」图标，不新占一整行 | 中（架构调整） |
| **Q09** | **P1** | 信息架构（P22 阅读库） | 强行合并「需登录的收藏（含文章+链接二级切换）」与「游客可用的稍后读、历史」进 P22 | `INFORMATION_ARCHITECTURE.md`；`PAGE_SPEC.md` P22 | 双层 Tab 嵌套混乱；游客切收藏触发登录拦截回退体验生硬；`ViewPager2` 横滑与 `NestedSwipeLayout` 行侧滑手势严重冲突 | 拆分：**「收藏」保持独立纯登录页（文章/链接双 Tab）**；**「稍后读 + 阅读历史」合并为纯游客「阅读足迹」双 Tab（或保持三入口各归独立轻容器）**，消除权限混杂 | 低（设计调整） |
| **Q10** | **P1** | 路由策略不一致 | `KnowledgeNavigationFragment` 点击导航网站调用 `UrlOpener.with(article)` 默认 `PREFER_READER` | `KnowledgeNavigationFragment.kt#L89`；`PAGE_SPEC.md` P11 | 非根域名/非黑名单的导航网站先经历正文提取再降级，违背「网站直达网页」规则 | 导航项点击显式调用 `UrlOpener.with(article).forceWeb()` | 极低（0.1d） |
| **Q11** | **P1** | 动效架构与倒计时 | ① `AdvertDialog` 用 `ValueAnimator` 驱动业务倒计时（0× 时秒关）；② `ReadLaterBannerDelegate` 的队列完成回调绑在 `withEndAction`；③ `WebContainer` 持续向 `mHeartAnimators` 添加却从不移除；④ `ScanActivity` cancel 触发 `onAnimationEnd` 误隐藏提示 | `AdvertDialog.kt#L154-L176`；`ReadLaterBannerDelegate.kt#L45-L56`；`WebContainer.java#L47,L174-L236`；`ScanActivity.kt#L278` | 0× 动画广告失效、队列阻塞、长文反复双击内存泄漏、扫码提示条闪烁消失 | 业务计时全部改用协程 `delay`/单调时钟；队列回调与动画解耦；`WebContainer` 结束即移除；`ScanActivity` 区分 `isCancelled` | 中（1.5d） |
| **Q12** | **P1** | 动效风格设计 | 5 套动效中「流光 Aurora」与「灵动 Fluid」定义重叠且无定量 Token 表；遗漏 Android 14–17 预测性返回（Predictive Back）与窗口尺寸变更动效；18 处动效未接入 `UiMotion` | `PLAN.md` 动效章节；`UiMotion.kt`；18 处源码清单（见第 9 节） | 视觉风格拉不开差异，研发无法按“柔和/轻跳”等形容词落地，且换风格时大量老控件不同步 | 新增 `MOTION_SPEC.md` 定量参数表；将「流光」校准为「墨韵/静谧（零位移纯淡换+柔色过渡）」；将 18 处非业务动效收归 `UiMotion` | 高（3–5d） |
| **Q13** | **P1** | 无障碍与大字体 | ① 27+ Activity 声明 `configChanges="fontScale|density|screenSize|orientation"` 却不覆写 `onConfigurationChanged`；② 大量高频图标热区 28–36dp（< 48dp）；③ 多个胶囊/工具条写死 28–36dp 高度 | `AndroidManifest.xml`；`item_article.xml#L200`；`activity_web.xml#L99-L117`；`styles.xml` | 系统调大字体后已开页面不生效或文字截断；拇指误触率高，无障碍审核不通过 | 移除不必要的 `fontScale`/`density` 拦截（改由 ViewModel 保状态自然重建）；全量控件用 `minWidth/minHeight=48dp` 或 `TouchDelegate`；胶囊改 `minHeight` + `wrap_content` | 中（2d） |
| **Q14** | **P1** | 皮肤与设置既有 Bug | ① `MineFragment` 快捷换肤未关闭动态取色且徽章不显示“动态取色”；② `SettingStore` 新装首次 `ThemeMode` 回退到 `LIGHT` 而非 `FOLLOW_SYSTEM`；③ 域名拦截内置 145 白名单/3 黑名单默认全 `enable=false`；④ AI Key 明文存 SP | `MineFragment.kt#L199-L231`；`SettingStore.kt#L178-L232` | 开动态取色后在「我的」换肤毫无反应；新装不随系统暗黑；开启拦截看似无效；API Key 安全隐患 | 统一收敛到 P25 外观页；新装回退 `FOLLOW_SYSTEM`；内置拦截规则默认启用或明确“一键启用推荐规则”；AI Key 复用 `BiometricCredentialStore` Keystore 加密 | 中（1.5d） |
| **Q15** | **P1** | 玩口令执行模型 | `PasswordDialog` 确认时先 `dismissAllowingStateLoss()` 再执行 `PasscodeExecutor.execute` | `PasswordDialog.kt#L60-L68`；`SCENE_DESIGN.md` G05 | 无法实现新版设计的「兑换券原位盖章/错误原因留驻」「开发者面板原位生成与复制」 | 拆分为两阶段：导航类（K01–K04/K07）确认后导航关闭；结果类（K05/K06）保持弹窗，接收 `PasscodeExecutionResult` 原位渲染成功/失败态 | 中（1.5d） |
| **Q16** | **P1** | 代码复用与技术债 | ① 84 个碎片 `bg_*.xml` 泛滥；② 29 个布局复制粘贴 TopBar 且 ID 混乱；③ 5 个 ViewModel 重复手写分页；④ 两套收藏状态源（`ArticleCollectRequests` vs `ArticleCollectStore`）弱同步 | `res/drawable/bg_*.xml`；29 份 layout；`HomeViewModel.kt` 等；`ArticleCollectStore.kt` | 全量改版改一个圆角/顶栏高度要改 30~80 个 XML，维护成本指数级上升 | 重构前先行建立统一 `DroidLabTopBar`、6 档 `shapes.xml` + `MaterialShapeDrawable`、收敛分页与收藏单一真相源 | 高（4–5d） |
| **Q17** | **P1** | Stitch 工作流风险 | `DESIGN.md` 滞后于跨场景出图；未约束 Stitch 的 Web/CSS 风格偏置；未区分 `apply_design_system` 与特色页边界；单项目百屏管理风险 | `STITCH_PLAN.md`；Google Stitch 官方文档 | 产出的稿件充满不可落地的毛玻璃/非标组件，或批处理刷平玩口令/图库个性 | 首轮选定方向后立即产出符合官方 YAML+8 节规范的 `DESIGN.md` 并注入 Android M3 XML 禁忌；拆分标准屏与特色屏应用策略 | 低（1d） |
| **Q18** | **P2** | 视觉与设计系统 | `type.xml` 字阶倒挂（`Headline=22sp < HeadlineSmall=24sp`）且正文偏小；`HomeActionBarDelegate` 深色模式状态栏与顶栏文字亮度阈值分裂（0.382 vs 0.1）；玩蓝日间 `colorTertiary` 对比度仅 4.50037:1 贴边；`WebDialog` 硬编码 `#BE123C` | `res/values/type.xml`；`HomeActionBarDelegate.kt#L97-L146`；`WebDialog.kt#L315`；`RESOURCE_AUDIT.md` | 信息层级偏挤、特定远端色下深色模式文字与状态栏对比度撕裂、多处收藏红心颜色不统一 | 修正 `type.xml` 对齐 M3 比例（正文 `16sp/14sp`）；统一状态栏与顶栏亮度判定；调深玩蓝日间 `colorTertiary` 至 ≥5.0:1；全面消除硬编码色 | 中（1.5d） |
| **Q19** | **P2** | 国际化与 RTL 细节 | `res/anim/page_*.xml` 未提供 `anim-ldrtl/` 镜像；`CopiedLinkDialog.kt:63` 用 `paddingLeft`；`NestedSwipeLayout` 未随 RTL 翻转侧滑方向 | `res/anim/page_enter.xml`；`CopiedLinkDialog.kt#L63`；`NestedSwipeLayout.kt` | 阿拉伯语（`ar`）下页面进退与行侧滑方向反直觉 | 补 `res/anim-ldrtl/`、改用 `paddingStart`、`NestedSwipeLayout` 按 `layoutDirection` 镜像 | 低（1d） |
| **Q20** | **P2** | 问答与积分交互体验 | ① `QuestionFragment` 顶栏按钮叫「发起提问」却打开「分享文章到广场」；② `MineFragment` 点积分卡和排名卡均进入 `CoinActivity` 榜单 Tab（未直达明细）；③ `CoinActivity` 内已实现的「今日获取/连续天数/下级进度」未在文档凸显 | `QuestionFragment.kt#L42-L46`；`MineFragment.kt#L87-L95`；`CoinActivity.kt#L183-L199` | 问答用户被误导；点“我的积分”却进了排行榜 | 问答页移除“发起提问”假按钮（或改名为明确语义）；`MineFragment` 点积分传 `CoinActivity.TAB_RECORD`，点排名传 `TAB_RANK` | 低（0.5d） |
| **Q21** | **P2** | 依赖治理与仓库清洁 | ① `bravh4`/`banner`/`reveal-layout`/`heart-view` 均属低利用或老旧三方库；② `codex` 托管于 Gitee 原始路径、`settings.gradle.kts` 残留 `jcenter`；③ `refresh-layout-ktx` 两个文件零调用；④ 工作区残留 `app/com/`、`droidlab`、`ui/list/`、`README.md` 严重过时 | `gradle/libs.versions.toml`；`settings.gradle.kts`；`git status`；`README.md` | 包体冗余、供应链与未来 AGP/Kotlin 升级脆弱 | 渐进替换 `bravh4`→`ListAdapter`、`banner`→`ViewPager2`、`reveal/heart`→自研 M3 动效组件；删 `jcenter` 与未用抽象；清理仓库杂物 | 中（分期） |
| **Q22** | **P3** | 产品创新与能力释放 | `WanApi` 已实现 15 个接口（项目/公众号/工具/鸿蒙/最受欢迎专栏与路线等）与 `:web-core` 动态字号/排版能力均闲置未暴露给用户 | `WanApi.kt`；`ReaderActivity.kt#L685`；`TrendingApi.kt#L28` | 浪费现成高质量内容源与阅读器差异化体验 | 按第 10 节路线图分期开放阅读器排版面板、开发者工具箱/学习路线与本地阅读年报 | 中（分期） |

---

## 4. 功能遗漏清单

| 原有功能 | 源码位置 | 当前设计去向 | 是否遗漏 | 建议处理方式 |
| --- | --- | --- | --- | --- |
| **阅读器底部开发者推荐位**（`RecommendLoader.articleFooter`，标题+图片+`Router.routeTo`，不受激活状态屏蔽） | `ReaderActivity.kt#L627-L642` | `FEATURE_MAP.md` R12 与 `PAGE_SPEC.md` P13 仅提及 `BannerAdProvider` 广告位 | **是（遗漏）** | 在 R12 / P13 补充“文章底部推荐位”设计规格，明确其与 AdMob 广告位同时存在时的排版与空态收起逻辑 |
| **开发者页 `?second_floor=true` 锚点自动滚至赞赏卡** | `AboutAuthorActivity.kt#L101-L106` | `FEATURE_MAP.md` G03/M16、`PAGE_SPEC.md` P31 未提及 | **是（遗漏）** | 在 G03、M16、P31 登记此路由参数，改版保留 `cardSponsor` 锚点定位能力 |
| **密码登录/注册成功后的生物识别首次绑定引导** | `AuthActivity.kt`（登录/注册成功回调 + `BiometricStatus.AVAILABLE`） | `FEATURE_MAP.md` M02、`PAGE_SPEC.md` P18 仅写了快捷登录与回退 | **是（遗漏）** | 在 P18 补全“登录成功后引导绑定生物识别”弹窗态（X14/独立轻量 BottomSheet），并在 P24 设置页增加“解除/管理生物识别快捷登录”入口 |
| **APK 更新安装前非默认皮肤桌面图标自动重置与自重启** | `InstallApkActivity.kt#L51-L63` | `FEATURE_MAP.md` G07、`PAGE_SPEC.md` X03 未提及 | **是（遗漏）** | 若按 Q03 改为 `<activity-alias>` 可大幅降低风险；若沿用旧机制必须在 G07/X03 明确说明与回归 |
| **阅读器掘金正文 DOM 自动恢复（`JuejinPageRecovery`）与 WebView 渲染进程崩溃自愈** | `ReaderActivity.kt#L149-L173,L189`；`JuejinPageRecovery.kt` | `PAGE_SPEC.md` P13 未覆盖此两类特殊恢复态 | **部分遗漏** | 在 P13 状态说明补充“降级原网页自动恢复阅读态提示”与“渲染进程重启恢复提示” |
| **阅读历史/稍后阅读的“本地阅读进度实时回写”与教程详情进度同步** | `BookDetailActivity.kt#L58`；`ReadRecordModel.percent` | P04 有写进度，但 P22（历史）未明确展示每条记录的阅读进度与域名来源 | **部分遗漏** | 在阅读历史 Item 保留“来源域名 + 阅读进度百分比/进度条”展示 |
| **积分页「今日获取 / 连续签到天数 / 距离下一级还差 X 积分」统计卡片** | `CoinActivity.kt#L183-L199`；`CoinStatsCalculator.kt` | `PAGE_SPEC.md` P21 仅概括为“积分与等级进度” | **部分遗漏** | 在 P21 规格中明确保留这 3 项已计算的激励数据，避免改版视觉降级 |
| **Android 13+ TTS 朗读通知权限运行时申请分支** | `TtsNotification.kt#L75-L83`（仅检查未申请） | `FEATURE_MAP.md` R08 / `PAGE_SPEC.md` X08 写到“通知权限”但源码缺失、交互未定触发点 | **实现与交互均缺口** | 在 P13/P14 点击朗读时增加前置权限说明（X14）并调用运行时申请，拒绝时降级页内迷你播控条 |
| **外部 `wana://` 深链分发**（Manifest 已声明但 `RouterActivity` 漏处理） | `AndroidManifest.xml#L65-L71`；`RouterActivity.kt#L59-L64` | 文档误以为已支持 | **源码缺陷（文档误判）** | 立即修复 `RouterActivity.handleOpenUrl` 并纳入 G03 自动化测试 |
| **多文章横滑预览 `WebDialog`**（含底部收藏/稍后读胶囊与双击收藏） | `WebDialog.kt#L335`（仅 `WebMotionTest` 调用，生产无入口） | `RESOURCE_AUDIT.md` 已标注待确认，`PAGE_SPEC.md` X12 仅画单链接模式 | **否（已妥善标注）** | 建议删除生产中无入口的多文章分支以减负，仅保留轻量化单链接规则预览面板（或改为 BottomSheet） |
| **`ShareArticleActivity` 内置隐藏 `WebPageHost` 自动抓 `<title>` 与网页预览校验** | `ShareArticleActivity.kt` | `PAGE_SPEC.md` P09 已写“刷新标题或手动修改” | **否（已保留）** | 建议在 P09 增加“自动抓取标题中”的加载微状态与抓取出错提示 |
| **`WanApi` 15 个已定义未接入接口 + `TrendingApi.getWebsiteMeta`** | `WanApi.kt`；`TrendingApi.kt#L28` | 文档未盘点 | **非旧功能遗漏（未启用资产）** | 作为高可行性创新弹药库纳入后续迭代规划（见第 10 节） |

---

## 5. 页面调整建议

> 建议操作类型：**保留 / 重新设计 / 合并 / 拆分 / 新增 / 移除页面容器**。

| 当前页面（源码 / 文档编号） | 建议操作 | 调整后页面 | 调整理由 | 功能保留方式 |
| --- | --- | --- | --- | --- |
| `HomeFragment`（P01 首页） | **重新设计** | **P01 首页** | 避免新增整行“探索+教程”入口挤压首屏阅读；移除外层左滑探索避免与系统边缘返回冲突 | 顶栏放搜索胶囊+扫码+轻量「书架书签」按钮（直达二楼）；完整保留远端节日顶栏、诗词刷新头、深拉二楼、可选轮播、可选置顶与文章流 |
| `ExploreFragment`（P02 探索侧页） | **合并并升级地位** | **P02 发现（Tab 2 主分栏：热榜 / 广场 / 问答）** | 14 源高质量编程热榜属于高频核心场景，不应藏在易与系统返回冲突的侧滑页；与广场、问答同属“发现与社区”心智 | 设为「发现」默认首分栏「热榜」，保留 14 平台订阅弹窗（X04）、3 分钟缓存、双击/重选回顶；老用户如需首页快捷感可保留可选手势或直达芯片 |
| `SquareFragment`（P07 广场） | **合并进 Tab 2** | **P02 发现 → 广场分栏** | 避免底栏在 4/5 项间动荡；与热榜、问答同一“发现内容”上下文，横向轻滑一步切换 | 完整保留广场文章流、作者跳转、收藏、分享文章入口（FAB/顶栏按钮）与双击回顶 |
| `QuestionFragment`（P08 问答） | **合并进 Tab 2 并修正入口** | **P02 发现 → 问答分栏** | 消除“默认藏在设置开关里没人知道，打开又挤爆 5 项底栏”的两难；修正顶栏“发起提问”却跳“分享文章”的名实不符 | 保留每日一问列表、收藏、进阅读讨论模式（X07）；设置中的 `isShowQA` 改为“在发现页显示问答分栏”（默认开启或保留开关）；移除误导性“发起提问”假按钮 |
| `BookFragment`（P03 教程书架） | **保留双入口 + 修复返回态** | **P03 教程书架（首页二楼 + 知识页直达）** | 既保留老用户喜爱的首页深拉仪式感，又通过首页顶栏书签与「知识」Tab 提供显式可达性 | 修复 `HomeFragment.onStop()` 强闭二楼缺陷；保留全部/在读/已读完筛选、封面进度卡、底部上拉与关闭按钮 |
| `BookDetailActivity`（P04 教程详情） | **重新设计** | **P04 教程详情** | 现有折叠 Hero + 目录筛选设计良好，优化大字体与未读/已学切换反馈 | 保留版权强制走 Web、继续阅读定位上次章节、0-based 正序分页与 Room 实时进度 |
| `SearchActivity` + 2 Fragment（P05 搜索） | **重新设计** | **P05 搜索** | 保留单页双态（历史/热词 ↔ 结果）减少层级；优化热词与历史删除态交互 | 保留长按历史删词（增加可见“管理/清空”显式入口）、空态/断网/翻页失败与返回先退结果态 |
| `ScanActivity`（P06 扫码） | **重新设计** | **P06 扫码** | 优化暗色悬浮控制热区（≥48dp）与权限被拒兜底页 | 保留相机扫码、相册识码、手电筒、震动/提示音与 `UrlOpener` 分流；修复提示条动画打断 Bug |
| `ShareArticleActivity`（P09 分享文章） | **重新设计** | **P09 分享文章** | 优化系统分享预填与自动抓标题反馈 | 保留链接校验、隐藏抓取标题、网页预览与提交后列表刷新 |
| `UserPageActivity`（P10 用户主页） | **重新设计** | **P10 用户主页** | 修复 `RouterMap` 口令跳转 Bug 后重构头部信息卡 | 保留 `singleTask` `onNewIntent` 切人、积分/排名/分享数、文章列表与复制加盐用户口令 |
| `KnowledgeNavigationFragment`（P11 导航） | **升级并重新设计** | **P11 知识（体系 / 网站导航 / 教程入口）** | 提升 Tab 3 价值，整合体系化学习资源并为后续接入已有 `WanApi`（项目/公众号/工具/鸿蒙）预留骨架 | 修复导航网站强制走 `WebActivity`；保留体系与导航双分区、搜索入口与双击回顶；顶部增加轻量教程书架入口卡片 |
| `KnowledgeArticleActivity` + Fragment（P12 分类文章） | **重新设计** | **P12 分类文章** | 优化横向 Chip 大字体高度与滚动居中联动 | 保留多入口解析（树/URL/Tag）、禁分类二次点击与回顶 |
| `ReaderActivity`（P13 正文阅读） | **重新设计 + 增强** | **P13 沉浸阅读器** | 释放 `:web-core` 已有排版能力；补全底部推荐位与通知权限申请 | 保留无顶栏沉浸正文、进度环浮球（含长按滑选）、双击收藏、问答讨论目录（X07）、掘金恢复、底部推荐位+条件广告位、朗读与降级原网页；新增轻量“排版设置”弹层 |
| `WebActivity`（P14 网页浏览） | **重新设计** | **P14 网页浏览** | 加大地址栏刷新/前进后退热区至 ≥48dp；精简冗余底栏动作与菜单重合项 | 保留地址栏编辑、前进后退、双击收藏、长按图片预览、`scrollToKeywords`、下载外跳、首次引导与菜单（X05） |
| `CodePreviewActivity`（P15 代码预览） | **重新设计** | **P15 代码预览** | 放大工具胶囊热区与优化暗色代码对比度 | 保留语法高亮、自动换行与动态行号对齐、字号调节、一键复制回弹 |
| `ImagePreviewActivity`（P16 图片预览） | **重新设计** | **P16 图片预览** | 固定沉浸深色画廊，扩大顶部/底部按钮热区至 ≥48dp | 保留源图位置转场、双击/双指/胶囊缩放、下滑关闭、缩略图条、保存、分享失败回退链接、**图内识码** |
| `MineFragment`（P17 我的） | **重新设计** | **P17 我的** | 降低信息堆砌感，修复换肤入口未关动态取色、积分/排名入口均进榜单两个问题 | 保留游客/登录态 Hero、消息角标、积分→明细 / 排名→榜单双直达、收藏/稍后读/历史、我的分享、外观快捷直达、设置、文本分享、开源与作者 |
| `AuthActivity` + `QuickLoginActivity`（P18 登录） | **保留双态 + 重新设计** | **P18 登录与注册**（保留透明生物识别路由壳） | 补齐缺失的“登录后绑定生物识别”流程态 | 保留登录/注册单页切换、吉祥物表情、键盘跟手、游客跳过、生物识别快捷登录与降级密码 |
| `UserInfoActivity`（P19 个人资料） | **重新设计（诚实化）** | **P19 个人资料** | 当前页面展示大量点下去只弹“暂不支持”的伪编辑行，体验挫败 | 改为诚实的**个人名片只读视图**（头像/昵称/UID一键复制/等级积分摘要/邮箱状态），收起伪表单交互，底部一行透明说明“资料修改请前往 WanAndroid 网页版”（可点击打开） |
| `MessageActivity`（P20 消息） | **重新设计** | **P20 消息中心** | 优化未读访问即自动标记已读的预期提示（WanAndroid 接口特性） | 保留未读/已读双 Tab、角标同步、已读侧滑删除与双击回顶 |
| `CoinActivity`（P21 积分与排名） | **重新设计** | **P21 积分与排名** | 突出已计算的「今日获取/连续天数/下级进度」，区分游客榜单与个人积分入口 | 保留排行榜（游客可达+前三领奖台+本人悬浮栏）、积分明细（需登录）、数字与进度同步动画、规则弹窗（X12） |
| `CollectionActivity`（原 P22 部分） | **独立保留（否决并入 P22）** | **P22A 我的收藏（纯登录态）** | 与稍后读/历史登录权限、数据结构、操作完全不同，强行合并制造双层嵌套 Tab 与登录回退痛点 | 保留收藏文章（取消收藏）与收藏链接（新增/编辑/复制/外跳/侧滑删除）双 Tab 与实时计数 |
| `ReadLaterActivity` + `ReadRecordActivity`（原 P22 部分） | **合并为游客双 Tab** | **P22B 阅读足迹（稍后读 / 阅读历史）** | 二者均为**纯本地 Room + 游客可达 + 同构行操作（打开/复制/浏览器/删除/清空）**，合并零权限冲突且复用意图天然一致 | 「我的」保留稍后读与历史两个直达入口，分别定位对应 Tab；清空确认明确标注当前分栏；历史行展示来源域名与进度 |
| `MyShareActivity`（P23 我的分享） | **重新设计** | **P23 我的分享** | 统一卡片与筛选 Chip 大字体自适应 | 保留 3 项统计（总/通过/审核中）、状态筛选、侧滑删除、收藏、发布分享入口与双击回顶 |
| `SettingActivity`（P24 设置） | **拆分瘦身 + 重新设计** | **P24 设置** | 将视觉/动效偏好独立出去，并显式暴露规则管理入口 | 保留首页开关、稍后读提醒、外观与动效入口、语言、链接拦截（模式选择+显式管理按钮+保留长按）、AI、生物识别管理、清缓存、关于、隐私、退出登录 |
| *(原在 SettingActivity)*（P25 + P26） | **合并 P25 与 P26** | **P25 外观与动效实验室** | 日夜模式、5 套皮肤、动态取色与 5 套动效本质同属“外观个性化”，单页顶部共享一个**实时可交互沙盒预览卡**，下方用分段切换「配色主题 / 动效风格」，少一层跳转且可联动观察“当前皮肤 + 当前动效”组合效果！ | 顶部预览卡支持点击收藏/切标签/试弹层/一键触发二楼或模拟玩口令；配色与动效偏好独立存储、支持取消放弃与应用保存；「我的」换肤快捷入口直达配色分栏 |
| `LanguageActivity`（P27 语言） | **重新设计** | **P27 语言** | 清晰展示跟随系统 + 6 语种本地原名 | 保留 `AppCompatDelegate.setApplicationLocales` 持久化与无闪烁重建 |
| `HostInterceptActivity` + `AddHostDialog`（P28 规则） | **重新设计 + 入口显性化** | **P28 链接拦截与规则** | 告别“必须长按才能发现”的反直觉暗门；解决默认 148 条规则全关困惑 | 保留白/黑名单双 Tab、启停开关、删除、添加规则（X13）与自动保存；新增“启用默认推荐规则”一键开关；保留原长按兼容入口 |
| `AiSettingActivity` + `InfoEditDialog`（P29 AI 配置） | **重新设计 + 加密加固** | **P29 AI 与朗读配置** | 明确说明当前 AI 仅用于朗读前流式总结；增加 Keystore 加密存储与朗读语速/通知权限状态 | 保留总开关、DeepSeek/Qwen 服务商与模型联动、掩码 Key 编辑 |
| `AboutAppActivity`（P30 关于应用） | **重新设计** | **P30 关于应用** | 精简信息密度，强化品牌识别 | 保留 `LogoAnimView`、版本与更新检查（X03）、内测说明、应用二维码分享（X10）、GitHub/官网/隐私/开源/作者直达 |
| `AboutAuthorActivity`（P31 关于作者） | **重新设计** | **P31 关于作者** | 兼容远端字段缺项与 Android 11+ `<queries>` | 保留口令复制、社交链接、邮箱打开/复制、支付宝/微信赞赏码保存与扫一扫跳转、**`?second_floor=true` 锚点定位** |
| `OpenSourceActivity`（P32 开源致谢） | **重新设计** | **P32 开源致谢** | 优化许可徽章可读性 | 保留全部开源库清单与点击强制走 Web |
| `CrashActivity`（P33 异常恢复） | **重新设计** | **P33 异常恢复** | 清理历史 `ponyo_crash_*` ID，强化深色与大日志可读性 | 保留独立 `:error_activity` 进程、设备摘要、64KB 截断堆栈、一键复制、重启与退出 |
| `MainActivityRed/Green/Pink/Gold` | **移除子类容器 → 改为 `<activity-alias>`** | `AndroidManifest.xml` 别名声明 | 根治 `RouterActivity` 显式启动已禁用 `MainActivity` 崩溃 Bug | 保留 5 套桌面图标与对应冷启动主题背景，升级兼容旧桌面快捷方式 |
| `WebDialog`（X12 积分规则） | **移除无入口多文章分支** | **X12 积分规则轻面板（BottomSheet/Dialog）** | 多文章模式在生产代码零入口，精简维护负担 | 保留单链接规则预览、加载失败重试与关闭返回 |
| `PasswordDialog`（K01–K07） | **升级为多态容器体系** | **K01–K07 分类玩口令** | 保留共享解析/去重/执行底座，按意图呈现专属结构与原位结果反馈 | 见第 7 节与第 10 节详细设计 |

---

## 6. 推荐信息架构（方案 B vs 现有方案 A）

### 6.1 方案对比

| 对比维度 | 现有提案（方案 A：4+1 变动底栏 + 首页左滑探索 + P22 三合一） | **推荐方案（方案 B：固定 4 底栏 + 发现整合 + 权限解耦阅读足迹）** |
| --- | --- | --- |
| **底部导航稳定性** | 4/5 项动态切换，6 语言 + 大字体下 5 项易拥挤，问答默认隐藏极难发现 | **恒定 4 项（首页 / 发现 / 知识 / 我的）**，零动荡、大字体与俄/西/法语绝不拥挤 |
| **首页首屏阅读效率** | 顶栏 + 探索/教程入口行 + Banner + 置顶，首屏文章露头少 | 首页回归纯粹阅读流，顶栏仅加 1 个轻量「书架书签」图标，首屏立见正文 |
| **探索热榜可达性** | 藏于首页左滑（与 Android 边缘返回冲突），新增首页按钮又挤空间 | 升格为「发现」默认首分栏，**一步直达 14 个技术热榜**，彻底消除返回手势冲突 |
| **广场与问答关系** | 两个独立底栏 Tab，功能单薄且问答按钮名实不符 | 收拢至「发现」下的「广场｜问答」同级分栏，同一心智滑切，移除伪提问按钮 |
| **收藏 / 稍后读 / 历史** | 强合进 P22，权限混杂（登录+游客）且收藏内再套一层（文章/链接） | **「我的收藏（纯登录）」独立**；**「阅读足迹（稍后读｜历史，纯游客）」合并**，零权限冲突 |
| **外观与动效路径** | 我的 → 设置 → 外观与动效 → 动效中心（3–4 级跳转） | 我的/设置 → **P25 外观与动效实验室**（单页共享实时预览，2 级直达，皮肤+动效同屏试） |

> *兼容策略*：若产品负责人对老用户「首页右滑拉出探索」手势有强情怀，可在不套双层 `ViewPager2` 的前提下，保留首页顶部横向轻滑快捷切到「发现-热榜」，但仍强烈推荐以**固定 4 底栏**作为主导航骨架。

### 6.2 推荐完整页面树

```text
MainActivity（唯一根容器，4 套皮肤图标改用 <activity-alias>）
├─ Tab 1 · P01 首页（纯净技术文章流）
│  ├─ 顶栏右侧轻量「书架书签」按钮 / 深度下拉手势 ─▶ P03 教程书架（二楼，修复 onStop 保持展开态）
│  │                                                   └─▶ P04 教程详情 ─▶ P13 沉浸阅读器
│  ├─ 顶栏搜索胶囊 ─▶ P05 搜索（热词/历史 ↔ 结果）
│  └─ 顶栏扫码图标 ─▶ P06 扫码（相机 / 相册）
│
├─ Tab 2 · P02 发现（顶部分段/Tab：热榜｜广场｜问答）
│  ├─ 分栏 1：热榜（原 ExploreFragment 14 平台）─▶ X04 平台订阅管理 / P13 沉浸阅读器
│  ├─ 分栏 2：广场 ─▶ P09 分享文章 / P10 用户主页 / P13 沉浸阅读器
│  └─ 分栏 3：问答（可选显示开关保留）─▶ P13 沉浸阅读器（自动启用 X07 讨论目录）
│
├─ Tab 3 · P11 知识（顶部分段：知识体系｜网站导航；顶部轻量教程快捷入口；右上角搜索）
│  ├─ 知识体系 ─▶ P12 分类文章（子分类 Chip + 文章流）
│  ├─ 网站导航 ─▶ P14 网页浏览（强制 forceWeb，不再误经阅读提取）
│  └─ 教程入口 ─▶ P03 教程书架（共用书架视图/数据）
│  *(未来二期零改造平滑扩展：开源项目 / 公众号 / 开发者工具 / 鸿蒙专栏)*
│
└─ Tab 4 · P17 我的
   ├─ Hero 身份卡 ─▶ P18 登录与注册（含生物识别绑定引导） / P19 个人资料（诚实只读名片）
   ├─ 顶栏消息铃铛 ─▶ P20 消息中心（未读 / 已读）
   ├─ 统计栏直达 ─▶ P21 积分与排名（点积分进明细 Tab，点排名进榜单 Tab ─▶ P10 / X12 规则）
   ├─ 资产入口（权限彻底解耦）
   │  ├─ P22A 我的收藏（纯登录态：收藏文章｜收藏链接 ─▶ X11 新增/编辑）
   │  ├─ P22B 阅读足迹（纯游客可用：稍后读｜阅读历史，点击各自入口直达对应分栏）
   │  └─ P23 我的分享（纯登录态 ─▶ P09 分享文章）
   ├─ 个性化直达 ─▶ P25 外观与动效实验室（单页顶部预览卡 + 分段：配色主题｜动效风格）
   ├─ P24 设置
   │  ├─ 内容与提醒（问答分栏开关、首页置顶、首页轮播、稍后读提醒）
   │  ├─ P25 外观与动效实验室 / P27 语言
   │  ├─ P28 链接拦截与规则（模式选择 + 显式规则管理 + 兼容长按 ─▶ X13）
   │  ├─ P29 AI 与朗读配置（Keystore 加密 Key + 朗读语速 + 通知权限状态）
   │  ├─ 账号安全（生物识别快捷登录开关/解绑、清除缓存、隐私政策、退出登录）
   │  └─ P30 关于应用（X03 更新下载 / X10 二维码分享卡）─▶ P31 关于作者 / P32 开源致谢
   └─ 快捷辅助 ─▶ 应用文本分享 / P32 开源致谢 / P31 关于作者

跨栏目全局层
├─ 内容工作台：P13 沉浸阅读器（X06 浮球 / 排版面板 / X07 讨论 / P15 代码 / P16 图片 / X09 海报）
│             P14 网页浏览（X05 菜单与引导 / 切阅读模式 / P16 图片 / X09 海报）
├─ 系统与后台：X08 朗读通知与页内播控条 / P33 异常恢复（:error_activity）
└─ 启动与剪贴板队列（PredefinedTaskQueen）：
   X01 隐私政策 ─▶ X03 正式/内测更新下载 ─▶ X01 活动广告 ─▶ K01–K07 玩口令 / X02 普通链接 ─▶ X15 稍后读提醒
```

### 6.3 关键高频用户流程步数校验
- **刷首页读文章**：冷启动 → 首页首屏立见文章 → 点击直达 P13（**1 步**，返回保留位置）。
- **刷今日技术热榜**：底栏点「发现」→ 直接展示上次平台热榜（**1 步**，无需记住左滑暗门且零边缘返回冲突）。
- **进入教程书架并连续学多章**：首页点顶栏书签或深拉二楼 → P03 书架 → P04 教程详情 → P13 章节 → 返回 P04（进度实时刷新）→ 返回 **仍在 P03 书架原位置**（修复既有断层）。
- **调配色与试动效**：我的 → 外观与动效实验室 → 同屏切皮肤并试 5 套动效（**2 步**，取消不落盘）。

---

## 7. 逐页面 UI/UX 审查要点（全量覆盖 P01–P33 / X01–X16 / K01–K07）

| 分组 | 页面编号与名称 | 核心 UI/UX 诊断与具体改进建议 | 实现难度 |
| --- | --- | --- | --- |
| **首页与学习** | **P01 首页** | 避免新增整行按钮导致首屏下推。顶栏采用「品牌徽标/节日标题 + 胶囊搜索框 + 扫码 + 书签icon」单行布局；Banner 高度控制在 148–164dp 且支持设置隐藏；置顶文章用轻量置顶色标与普通文章拉开层级但不另起大卡；收藏按钮热区从 32dp 扩至 48dp。 | 中 |
| | **P02 发现（热榜/广场/问答）** | 整合后顶部用 M3 分段/精简 Tab；热榜子栏保留可横向滚动平台 Chip（高度改为 `minHeight=36dp` + 上下外扩热区至 48dp）+ 右侧固定“管理”按钮；广场保留发布文章入口；问答移除误导性“发起提问”按钮，突出“回答数”胶囊引导直达讨论模式。 | 中 |
| | **P03 教程书架** | 作为二楼容器须强化“从首页书封揭开”的空间隐喻：顶部保留书架标题、本数徽标与显式「返回首页」关闭钮（48dp）；筛选 Chip（全部/在读/已读完）支持横向滚动防 6 语言折行；每本卡片突出阅读进度条与上次阅读章次；断网无数据时保留顶部关闭钮防死锁。 | 高 |
| | **P04 教程详情** | 现有折叠 Hero + 粘性目录筛选优秀。改进：当 `items` 未加载完但用户切到「未读/已学」时给出明确提示（“当前仅筛选已加载的 N 章，切回全部可加载更多”），避免用户误以为缺失后续章节；版权链接加外链小图标表明走网页。 | 低 |
| | **P05 搜索** | 保留单页双态切换，避免栈层冗余。搜索历史增加显式「管理 / 清空」按钮（不再仅依赖隐藏长按）；输入过程中提供一键清除（48dp 热区）；切词时取消过期协程防止旧结果覆盖新词。 | 低 |
| | **P06 扫码** | 保持沉浸暗色取景，顶/底部控件热区 ≥48dp 并严格避让 `displayCutout` 与导航栏；首次拒绝相机权限时页面内直接展示清晰引导卡（支持重试/去设置/直接从相册选图，不强制必须给相机权限才能识图）。 | 低 |
| | **P09 分享文章** | 贴入 URL 失焦后展示“正在提取网页标题…”行内微加载态，抓取失败优雅提示手填而不阻塞提交；提交按钮沿用 `MotionActionButton` 防重提交；明确标注“文章将发布至广场社区”。 | 低 |
| | **P10 用户主页** | 修复 `RouterMap` 参拼接后，头部收敛为「用户名 + UID/等级 + 积分/排名/分享三指标 + 复制口令」紧凑卡；下方文章卡片隐藏重复作者名，增加空分享态友好文案。 | 低 |
| | **P11 知识 & P12 分类文章** | P11 顶部放「体系 / 网站导航」切换与搜索，并置顶轻量化「体系教程书架」横条入口；小屏下网站导航采用“左侧窄类目 rail + 右侧可折行站点胶囊”或“吸顶分类折叠组”，避免超长垂直列表迷失。P12 子分类 Chip 改自适应高度防大字体截断。 | 中 |
| **阅读与预览** | **P13 沉浸阅读器** | ① 浮球（X06）保持左下/可考虑后续支持左右手贴边，5 个子图标热区 ≥48dp，增加点击弹出轻量**「排版设置面板」**（字号/行距）；② 问答页自动露出底部或浮球旁“回答目录（N 条）”快捷入口；③ 明确排版底部 `RecommendLoader` 推荐卡与 `BannerAdProvider` 广告位的间距与收起规则；④ 降级原网页时顶部给出轻量可关闭提示条（“已切换原网页浏览”）。 | 高 |
| | **P14 网页浏览** | 精简顶栏与底栏重复操作：地址栏刷新/前往按钮热区扩至 48dp；前进/后退不可用时明确置灰（`alpha=0.38` + `isEnabled=false`）；菜单（X05）按「阅读辅助（阅读模式/朗读/排版）、保存分享（收藏/稍后读/海报/分享到广场/复制口令）、页面工具（刷新/回顶/拦截模式+显式规则管理/浏览器/设置）」三组清晰分区。 | 中 |
| | **P15 代码预览** | 保留语法高亮与动态行号，工具栏字号 `A-/A+`、换行、复制按钮最小热区扩至 48dp（视觉维持紧凑胶囊）；超长单行关闭换行时允许自由双向滚动；复制成功 1.4s 绿色回弹同步无障碍朗读。 | 低 |
| | **P16 图片预览** | 固定深色画廊不随日间变白；单图隐藏左右切换钮与缩略图条；工具栏按钮热区 ≥48dp；明确手势仲裁：放大态（scale > 1.02）优先双维平移，仅 1.0× 态纵向拖拽触发下拉关闭，防止误退出；底部操作栏突出「保存 / 识别二维码 / 分享」。 | 中 |
| **我的与资产** | **P17 我的** | 瘦身冗余重叠入口（如顶部统计栏已有积分/排名/收藏，下方四宫格不再重复放积分与收藏！改为「我的收藏 / 稍后读 / 阅读历史 / 我的分享」4 个纯资产瓷砖）；Hero 突出登录/游客态切换与消息铃铛；换肤徽章准确显示当前皮肤或「动态取色」并直达 P25。 | 中 |
| | **P18 登录与注册** | 保留当前高水准的 `AuthMotionController`（键盘跟手+吉祥物表情+单页切换）；补充密码登录/注册成功后“绑定生物识别快捷登录”轻量确认弹层；生物识别失败/取消明确回退密码输入并保持原任务恢复。 | 低 |
| | **P19 个人资料** | 取消当前点击后仅弹 Toast 报错的伪编辑项，改为诚实的只读身份名片（头像/昵称/UID 点击复制/邮箱状态），底部提供「前往 WanAndroid 网页版管理资料」真实跳转。 | 低 |
| | **P20 消息中心** | 在「新消息」分栏顶部加一行柔和说明（“查看未读消息后系统将自动标记为已读”），降低 WanAndroid 接口自动已读带来的困惑；已读消息保留侧滑删除与可见溢出操作兼容无障碍。 | 低 |
| | **P21 积分与排名** | 顶部 Hero 卡片充分展示已有数据（总积分滚动、等级进度条、距下一级差值、今日获取 `+N`、连续天数）；点「我的」积分直达明细、点排名直达榜单；游客进入榜单不拦登录，点击“积分明细”或底部“登录查看我的排名”再引导登录；规则按钮打开精简版 X12。 | 中 |
| | **P22A 收藏 & P22B 阅读足迹** | 拆分为纯登录「我的收藏（文章｜链接）」与纯游客「阅读足迹（稍后读｜历史）」。历史条目展示来源域名与阅读进度百分比；两处清空确认框明确写清对象范围（如“清空全部 N 条阅读历史？不影响收藏与稍后读”）；解决 `NestedSwipeLayout` 与 `ViewPager2` 横滑冲突（行内同时提供低干扰 `⋮` 更多按钮作为无障碍与手势兜底）。 | 中 |
| | **P23 我的分享** | 3 项统计（总分享/已通过/审核中）直接作为可点击筛选卡（合并原统计卡与下方重复的 Filter Chips，节省首屏垂直空间！），保留发布 FAB、收藏与侧滑删除。 | 低 |
| **设置与系统** | **P24 设置** | 精简为 4 个语义清晰的卡片组：**阅读与显示**（问答分栏、首页置顶、首页轮播、稍后读提醒）、**外观与语言**（外观与动效实验室、多语言）、**浏览与智能**（链接拦截[右侧独立“管理规则”按钮+保留长按]、AI 与朗读配置）、**账号与关于**（生物识别管理、清除缓存、隐私政策、关于应用、退出登录）。 | 中 |
| | **P25 外观与动效实验室** | 合并原 P25 与 P26：顶部固定交互式微缩预览卡（含文章项+收藏按钮+分段指示器+试弹窗+“体验二楼/模拟口令”切换）；下方分段切「配色主题（日夜/跟随 + 5 套皮肤色盘 + Android 12+ 动态取色）」与「动效风格（5 套风格 + 关闭 + 高级折叠项）」。配色与动效互不干扰，显式「应用 / 取消」仅针对动效草稿（或配色即时预览+保存）。 | 高 |
| | **P27 语言 & P28 链接拦截 & P29 AI** | P27 用各自母语+当前语双行显示（无国旗）；P28 首次列表为空或全关时展示“一键启用内置 148 条推荐规则”提示卡；P29 说明“开启后朗读前将先由 AI 流式总结正文”，增加 Keystore 加密存储说明、朗读语速滑块与通知权限状态引导。 | 中 |
| | **P30 关于应用 & P31 作者 & P32 开源 & P33 异常恢复** | P30 保留 `LogoAnimView`、版本检查、内测说明与二维码分享卡（X10）；P31 兼容远端字段缺项与 `?second_floor=true` 自动定位赞赏卡；P32 用分组卡片展示依赖名/版本/协议；P33 清理 `ponyo` 遗留 ID，强化高对比错误摘要与一键复制日志。 | 低 |
| **共用界面** | **X01–X16** | **X01**（隐私+广告分拆，广告倒计时彻底脱离 `ValueAnimator`）；**X02**（剪贴板普通链接升级为带域名徽标+「直接阅读 / 稍后读」轻卡）；**X03**（更新/下载/安装补齐非默认图标安全说明与断点重试）；**X04**（探索平台网格保留至少 1 项约束）；**X05–X07**（见阅读/网页）；**X08**（补 Android 13+ 通知权限申请与页内迷你播控降级）；**X09–X10**（海报切换封面仅过渡封面容器，导出纯静态完整图）；**X11–X16**（统一 M3 BottomSheet/Dialog 视觉与 48dp 热区）。 | 中 |
| **玩口令** | **K01–K07** | **K01 网页链接**（紧凑链接预判卡，标明站内路由或外链域名，附「加入稍后读」次动作）；**K02 神秘用户名片**（带一次眨眼探头微动效，展示合法 UID，修复 `RouterMap` 后直达 P10，绝不虚构昵称）；**K03 QQ 联系卡**（补 `<queries>` 后展示号码+离站提示，未装 QQ 明确提示并给「复制号码」兜底）；**K04 作者咖啡便笺**（咖啡纸笺纹理+一次性蒸汽线，直达 P31）；**K05 激活码兑换券**（锯齿票券形态、遮蔽码文，改为两阶段原位更新：仅收到 `Activated` 才盖章，未登录/无效/账号不符原位显示原因并可重试或跳登录）；**K06 开发者生成面板**（深色/工具风格确认卡，明确目标 UID 与权限范围，生成后原位展示已复制状态）；**K07 未知口令**（克制兼容卡，按钮改为「前往检查更新」直达 P30 关于页而非 P24 设置页！）。 | 中 |

---

## 8. 设计系统专项审查

### 8.1 视觉风格与 M3 Expressive 适用性
- **项目已升级 `com.google.android.material:material:1.14.0`**，完全具备 Material 3 Expressive 的技术底座（物理弹簧 Token、非对称/丰富形状体系、Expressive 分段按钮与浮动工具栏）。
- **适用边界建议**：DroidLab 的核心价值是**开发者高频技术阅读**。因此应采用 **「70% 理性 M3 阅读排版 + 30% M3 Expressive 活力点缀」**：
  - **克制区（文章正文、列表行、代码预览、设置表单）**：坚持干净的平面层级（`colorSurface` + `colorSurfaceContainerLowest/Low` 表面 tonal 区分，少投影）、清晰的字阶与高对比度。
  - **表现区（底栏选中胶囊、收藏/赞赏/兑换反馈、二楼书架书签、探索平台芯片、玩口令多态容器、登录吉祥物）**：运用 Expressive 的饱满形状（Pill / Squircle / 票券切口）与弹性物理反馈，建立独一无二的产品辨识度。

### 8.2 必须修复的 5 项设计系统技术债
1. **色彩对比度与一致性**：
   - **玩蓝日间 `colorTertiary` (`#C9510D` on `#FFFFFF`) 对比度为 4.50037:1**，几乎贴死 WCAG AA 4.5:1 红线，微调至 `#BA4707`（≈5.3:1）留出安全裕度。
   - **统一 `HomeActionBarDelegate` 亮度判定**：删除深色模式下特例 `calculateLuminance(color) > 0.1f`，与状态栏共用 `EdgeToEdgeUtils.isLight` 阈值，并对二楼远端背景图做顶部 16 点亮度采样决定诗词文字颜色（不再写死 `Color.WHITE`）。
   - **清除 18+ 处硬编码色值**：业务语义色（如 `bg_code_copied_pill`、`WebDialog` 红心 `#BE123C`）全部改走主题语义属性或自定义语义属性（`?attr/colorSuccess`、`?attr/colorFavorite`），仅保留沉浸深色画廊（P16）、扫码遮罩（P06）与二维码静区白底 3 类合理固定色并写明豁免注释。
2. **字体系统修正（`res/values/type.xml`）**：
   - 修正 `Headline (22sp) < HeadlineSmall (24sp)` 的命名倒挂。
   - 提升基础阅读字号以对齐 M3 规范并缓解小屏疲劳：`TitleMedium=16sp`、`BodyLarge=15sp~16sp`、`BodyMedium=13.5sp~14sp`、`LabelSmall=11sp`（弃用 `10sp`），并标准化 `MonoRegular`/`MonoMedium` 代码等宽层级。
3. **圆角、间距与 84 个 Drawable 治理**：
   - 补齐 `res/values/shapes.xml` 6 档标准圆角：`XS=4dp`、`S=8dp`、`M=12dp`、`L=16dp`、`XL=28dp`、`Full=50%`。
   - 建立 `res/values/dimens.xml` 4dp/8dp 间距网格（`space_xxs=4dp` ~ `space_xxl=32dp`）与标准控件尺寸（`touch_target_min=48dp`、`topbar_height=56dp`、`bottom_bar_height=68dp`）。
   - **废除 84 个碎片 `bg_*.xml`** 中超过 60 个“纯色+圆角”排列组合文件，统一改用 `MaterialCardView` / `ShapeableImageView` / `MaterialButton` 与主题 `shapeAppearanceOverlay` 驱动。
4. **图标系统**：统一 24dp 视口、1.5dp~2dp 线宽的 Material Symbols Rounded（选中态填充、未选态线性），严格区分“页面内操作”与“跳转外部应用（外链箭头）”语义。
5. **通用与特色边界（三层隔离法则）**：
   - **L1 刚性一致层**（所有页面不可违背）：语义色角色、字阶、48dp 最小热区、Edge-to-Edge 安全区、返回键优先顺序、真实业务状态反馈。
   - **L2 主题可变层**（随日夜/5 套皮肤/动态取色/动效风格自动联动）：色彩映射、选中态指示器、通用列表/弹层转场。
   - **L3 场景自主层**（保留产品特色，拒绝同质化）：首页二楼书封揭开、7 种玩口令容器结构、登录吉祥物、阅读浮球滑选、深色沉浸画廊、分享海报导出卡。

---

## 9. 动效系统专项审查与架构建议

### 9.1 对当前「5 套动效 + 12 类范围」的独立诊断
1. **「流光 Aurora」与「灵动 Fluid」概念重叠严重**：现有文档对流光的描述（交叉淡换、背景渐变、轻微放大）既不像真正的流光，又难以在低端机 XML View 上无卡顿实现，且在技术阅读器里频繁做色彩渐变反而干扰注意力。
   - **推荐重塑 5 套动效风格（真正拉出 5 种可感知、可量化、低成本落地的差异化维度）**：
     1. **灵动 Fluid（默认）**：M3 Expressive 标准物理节奏，阻尼 `0.82`、刚度 `460`，平滑过渡 + 轻微跟随感。
     2. **墨韵 Silk（替换原「流光 Aurora」）**：**零大位移、纯透明度交叉淡换 + 柔和色调过渡**，无任何弹性过冲，专为长时间护眼专注阅读打造（差异度远高于“流光”且零性能负担）。
     3. **跃动 Bounce**：高弹性低阻尼（阻尼 `0.62`、刚度 `520`），小控件（收藏/Tab 图标/印章）带明显弹性反馈，大面积页面保持克制不眩晕。
     4. **极简 Minimal**：超短时长（0.55× 倍率）、极微位移（≤4dp）、无装饰循环，追求极致干脆与高效率。
     5. **空间 Spatial**：强调 Z 轴景深与容器层级（来源卡片微放大展开、底层页面微缩至 `0.96` + 遮罩压暗、面板从触发点锚定浮现），突出空间连续性。
     6. **关闭 Off**：跳过所有自动过渡与装饰循环，直接落位终态；保留跟手拖拽、缩放、进度条与必要静态状态标识。
2. **12 类动效范围需扩充至 14 类（补齐 2 个高感知平台场景）**：
   - 新增 **A13 预测性返回（Predictive Back）**：项目已升级 `targetSdk = 37`，Android 14–17 系统返回手势的跟手预缩、弹窗/二楼跟手回撤必须纳入设计验收。
   - 新增 **A14 键盘与窗口形态变化（IME & Fold/Split）**：将 `WindowInsetsAnimation` 键盘跟手与分屏/横竖屏/折叠屏尺寸平滑衔接独立建档，不再混杂在 A09 输入里。

### 9.2 动效分级边界（避免过度复杂与千篇一律）

| 动效层级 | 包含范围 | 是否随 5 套风格切换 | 驱动方式与关闭降级 |
| --- | --- | --- | --- |
| **L1 全局通用动效** | 页面转场、底栏/Tab/分段切换、Dialog/BottomSheet 进退、Toast、状态淡换 | **完全跟随**（由 `MotionStyle` 映射参数） | `UiMotion` + `MotionTokenSet`；关闭时直接无动画到位 |
| **L2 组件级微交互** | 按钮按压、收藏图标、开关、输入框聚焦/抖错、Chip 筛选、刷新头收尾 | **跟随风格曲线与强度**（如 Bounce 有弹性，Silk 仅色调淡换） | 统一 `PressFeedback` / `SegmentMotion` / `FilterChipMotion`；关闭时保留静态态与水波纹 |
| **L3 场景专属动效** | 首页二楼（书脊+书签+书封揭开）、7 种玩口令专属表达、登录吉祥物、阅读浮球、分享海报切封面 | **结构与剧本独立，仅借用全局风格的收尾节奏与局部强调** | 各自独立 Delegate/Controller，仅读取 `motion.accentProfile` 与 `motion.isDecorativeEnabled` |
| **L4 手势直驱物理** | 二楼拖拽、图片双指缩放与下拉退出、浮球长按滑选、行侧滑、ViewPager2 横滑、预测性返回 | **拖拽期 1:1 跟手绝不套风格缓动**；仅松手后 settle 阶段读取风格阻尼 | 原始位移进度 `0f..1f`；**关闭动效时拖动仍完全跟手**，松手瞬间落位 |
| **L5 业务计时与系统控制** | 广告倒计时、稍后读 4s 停留、网络超时、长按判定、TTS 播放进度、系统输入法/权限弹窗 | **绝对独立，严禁随动效风格或系统 0× 倍率改变** | 协程 `delay` / `SystemClock.elapsedRealtime()`，彻底剥离 `ValueAnimator` |

### 9.3 低成本可维护技术实现思路（XML + Kotlin 一致性）
1. **数据结构设计**：
   - `enum class MotionStyle { FLUID, SILK, BOUNCE, MINIMAL, SPATIAL, OFF }`，独立持久化于 `SettingStore.motionStyle`（与 `themeMode`、`skinKey`、`isUseDynamicColor` 完全正交）。
   - `data class MotionTokenSet(val pressMs: Long, val shortMs: Long, val mediumMs: Long, val exitMs: Long, val longMs: Long, val enterInterpolator: TimeInterpolator, val leaveInterpolator: TimeInterpolator, val standardInterpolator: TimeInterpolator, val springDamping: Float, val springStiffness: Float, val pageTransitionType: PageTransitionType, val enableParallax: Boolean, val enableDecorativeLoop: Boolean)`。
   - **单一全局判定**：`UiMotion.effectiveEnabled = systemAnimatorsEnabled && (userStyle != MotionStyle.OFF)`。所有现有 18 处未接入组件统一读取 `UiMotion`。
2. **避免 `5 × 12 = 60` 个 XML 动画爆炸**：
   - 页面转场只保留 **3 组基础 XML 动画资源**（`slide`、`fade`、`scale_spatial`，并配 `anim-ldrtl/` 镜像），由 `BaseActivity` 根据当前 `MotionStyle.pageTransitionType` 统一调用 `overrideActivityTransition`（API 34+）/ `overridePendingTransition`（API 24–33）映射：Fluid/Bounce→`slide`、Silk/Minimal→`fade`、Spatial→`scale_spatial`、Off→`0, 0`。
   - **消灭 54 个布局中 110 处硬编码 `android:stateListAnimator="@animator/press"`**：改为通用按压辅助或控件自定义属性，动态读取当前 `MotionStyle`（如 Silk/Off 跳过缩放只留水波纹，Bounce 释放微回弹），避免 XML 静态写死与动态风格割裂。
3. **连续点击、打断与预览隔离**：
   - **所有状态动画遵循“单一写入方 + 状态先行”**：业务状态先更新（ViewModel StateFlow），渲染层按当前进度 `cancel()` 旧动画并从当前帧值接续至目标值；严禁在 `onAnimationEnd` 里执行业务提交、队列推进或页面销毁（或必须在 `onDestroy`/`onCancel` 具备幂等兜底）。
   - **实时预览零污染**：P25 动效实验室持有一份临时 `previewStyle: MotionStyle`，直接构造 `UiMotion(context, overrideStyle = previewStyle)` 注入预览沙盒卡片，不触碰 `SettingStore`、不调用真实收藏/剪贴板接口；点「应用」才写入持久化。

---

## 10. 特色交互与创新功能审查

### 10.1 现有创意客观评估（`SCENE_DESIGN.md` & `INTERACTION_DESIGN.md`）

| 现有创意 | 客观评估（价值 / 趣味 / 可发现性 / 风险 / 可行性） | 改进建议 |
| --- | --- | --- |
| **首页二楼书脊+书签提示** | **极高价值、高辨识度**。解决了老版“深拉才能发现二楼”的致命发现性短板，书脊+书签隐喻高度契合“教程书架”。风险在于：① 必须先修 `HomeFragment.onStop()` 强闭二楼缺陷；② 书签入口若在静止态占整行会挤压首屏，应收敛为顶栏右上角微书签图标 + 浅拉时动态展开书脊。 | **重点投入（P0 修完即做）** |
| **7 种多态玩口令** | **高趣味、高实用**。名片/便笺/兑换券/工具卡一眼可区分风险与意图（尤其避免把“激活码兑换”和“打开外链”混淆）。但需注意：① 必须先修 `RouterMap.java:67`（否则 K02 不可用）与清单 `<queries>`（否则 K03 在 Android 11+ 恒判未安装）；② 需改造 `PasswordDialog` 支持两阶段原位结果展示；③ 避免为 7 种形态写 7 套完全重复的窗口壳代码，应共享 `PasscodeSheetContainer` 仅替换中间内容卡。 | **重点投入** |
| **阅读器左下角浮球长按滑选** | **老用户口碑极佳、单手高频高效**，但新用户不易发现“长按滑选”。风险：单手左撇子/右撇子偏好差异、浮球遮挡正文最后一行。建议在首次进入阅读器给一次轻量非阻塞提示（或在浮球点击态保留明确图标+文字），并保留长按滑选作为高阶快操。 | **保留优化** |
| **图片预览下拉退出** | **符合 Android 直觉**。需严格保证放大态（`scale > 1.02`）禁止触发下拉关闭，优先平移看图细节。 | **保留优化** |
| **登录页吉祥物表情** | **已高标准实现且有 `AuthMotionTest` 护航**，非常讨喜，直接保留并仅随 `enableDecorativeLoop` 控制空闲浮动。 | **直接保留** |
| **朗读队列候选** | 需求真实（`TtsManager` 已有内存队列），但文档标注“仅可行性验证、暂不进首轮”过于保守——结合补齐 `POST_NOTIFICATIONS` 权限，只需一个轻量 BottomSheet 即可闭环听文体验。 | **建议升级为可落地小创新** |

### 10.2 新增创新功能建议（100% 基于已有 API 或本地能力，宁缺毋滥）

| 功能 | 用户价值 | 交互方式 | 实现依据（源码实证） | 实现难度 | 风险 | 推荐程度 |
| --- | --- | --- | --- | --- | --- | --- |
| **1. 阅读器「沉浸排版控制台」** | 解决长文阅读字号不可调的核心痛点（目前 `ReaderActivity` 写死 `16sp`），大幅提升核心留存体验 | 阅读浮球点击展开新增「Aa 排版」子入口 → 弹出半透明轻量底栏，实时调节字号（13–22sp）、行距、等宽代码字号，即时生效并本地持久化 | `:web-core` 已有 `ReaderTypography` + `WebThemeCss` CSS 变量引擎，仅需向 `SettingStore` 加 2 个偏好键并动态重注入 CSS 变量 | **低** | 需注意切换字号后按百分比/锚点保持阅读位置 | **强烈推荐（本期必做）** |
| **2. 「听文队列迷你抽屉 + 语速/定时」** | 把已有但“看不见队列、停不下来”的 TTS + AI 摘要朗读变成真正好用的通勤听文工具 | 朗读激活时在页面底部或阅读浮球旁显示轻量迷你播控条，点击展开 BottomSheet：查看队列、切篇、移除、调节语速（0.8×–1.5×）、定时停止（播完本篇/15分/30分） | `TtsManager.kt` 已有内存队列、上下篇切换；`TtsClient.kt` 已有 `setSpeechRate` 接口能力；只需暴露 `StateFlow<TtsQueueState>` 并补 `POST_NOTIFICATIONS` 申请 | **中** | 后台保活受系统限制，需明确为前台/通知期播放，不承诺强后台常驻 | **强烈推荐（本期可做）** |
| **3. 本地「学习脉搏 & 阅读卡片」** | 赋予「我的」页面独特情感价值与分享传播点，无需任何新后端 | 「我的」顶部或二级卡片展示本周阅读篇数、累计阅读教程进度、连续签到天数与常用阅读时段，支持一键导出带个人签名的精美分享卡片 | 100% 本地真实数据：Room `ReadRecordModel`（含 `lastTime`/`percent`）+ `ReadLaterModel` + `BookDetail` 进度 + `CoinStatsCalculator`（今日/连续天数）+ 现有 `ArticleShareDialog` 海报导出引擎 | **中** | 卸载或清数据会重置统计，需明确标注“本机学习记录” | **推荐（二期优先）** |
| **4. 剪贴板链接「直达阅读 / 一键稍后读」微卡** | 用户在微信/浏览器复制技术文章后切回 DroidLab，不必先开网页再点菜单加稍后读，1 步完成收藏待读 | 升级 `CopiedLinkDialog`（X02）与 `K01`：本地解析域名显示站点来源徽标（可选调用已有 `TrendingApi.getWebsiteMeta` 异步补标题，失败纯展示 URL），提供「直接阅读」「稍后读」双动作 | `CopiedLinkDialog` + `ReaderRoutePolicy` + `ReadLaterRepository` + `TrendingApi.kt#L28`（已定义接口，无网络/超时直接降级纯 URL） | **低** | 需严格控制异步抓取超时（≤1.5s），绝不阻塞弹窗弹出 | **推荐（本期可做）** |
| **5. 「知识」页扩展开发者工具箱 & 开源项目/公众号/鸿蒙** | 释放 `WanApi` 中已经写好却沉睡的 15 个高质量官方内容接口，让「知识」Tab 丰满立体 | 在「知识」Tab 下方或顶部快捷入口接入「常用工具（`getTools`）」「开源项目（`getProjectTree/getProjects`）」「技术公众号（`getWxArticleChapters`）」「学习路线（`getPopularRoute`）」「鸿蒙专栏（`getHarmonyIndex`）」 | `WanApi.kt` 全部 15 个接口与对应 DTO（`ToolDto`、`HarmonyIndexDto`、`PopularColumnDto` 等）均已在源码中定义完毕并经接口核验 | **中** | 首期范围不宜过大，避免拖慢全量 UI 重构节奏 | **推荐（二期分批上线）** |
| **6. 代码预览「按语言一键朗读/精简对比分享」→ 改为「代码卡片截图导出」** | 开发者常把文章里精彩的代码片段分享给同事或发社交媒体 | `CodePreviewActivity` 顶栏新增「导出代码图」按钮，渲染带行号、语法高亮与等宽字体的圆角窗口卡片并复用分享/保存能力 | `CodePreviewActivity` 已有 `CodeSyntaxHighlighter` 与 `JetBrainsMono` 字体；`BitmapUtils` 与 `FileProvider` 导出链路现成 | **低** | 超长代码需限制单图最大行数（如前 40 行）防止 OOM | **探索推荐（P3）** |

---

## 11. 代码结构与复用性审查

### 11.1 应当保留与复用的优秀资产
- `ui/base/*`（9 个基类）、`app/di/AppContainer.kt`（零反射纯手动 DI）、`core/event/AppEventBus.kt`（强类型 FlowEventBus）、`:web-core` 模块隔离、11 个 Feature Delegate 拆分模式、4 组真机动效仪器测试框架。

### 11.2 重构前/中必须收口的结构问题（避免边改 UI 边堆新债）
1. **建立 3 个基础 UI 积木再开工**：
   - **`DroidLabTopBar` 统一顶栏组合控件/模板**：消灭 29 个布局复制粘贴，统一返回钮（48dp）、标题、副操作、双击回顶、Edge-to-Edge 顶部安全区。
   - **收敛 84 个 `bg_*.xml` 至标准 M3 形状与 Style**：大幅减少换肤与改圆角时的机械修改量。
   - **统一 `MotionStyle` 感知能力到 `UiMotion`**：收口 18 处散落动效，移除 110 处 XML 硬编码 `stateListAnimator`。
2. **收口 2 处核心状态重复**：
   - **分页控制收口**：将 `HomeViewModel`、`BookDetailViewModel`、`CoinViewModel`、`ExploreViewModel`、`CollectionLinkViewModel` 迁移复用 `PageRequestController`。
   - **收藏状态单一真相源**：统一 `ArticleCollectRequests`（列表页）与 `ArticleCollectStore`（阅读/网页页），杜绝双源弱同步导致列表与详情收藏态偶发不一致。
3. **三方库与模块减负（不求形式漂亮，只做高收益清理）**：
   - **保留 `:refresh-layout-kernel`**（首页二楼重度依赖其手势回调，短期替换风险远大于收益），但**删除 `:refresh-layout-ktx` 中零调用的 `RefreshLayoutFlowExt.kt` 与 `RefreshLayoutSuspendExt.kt`**，减少无效 API 维护。
   - **替换低利用老旧库**：`bravh4` → 原生 `ListAdapter`（项目几乎未用其高阶特性）；`reveal-layout` & `heart-view` → 结合 `UiMotion` 自研轻量收藏微动效组件（解决 `WebContainer` 泄漏与风格割裂）；`banner` → 原生 `ViewPager2` + 定时轮播（原生支持 `UiMotion.enabled` 停轮播与 RTL）。
   - **处理供应链与配置雷区**：补齐 `app/proguard-rules.pro`；清理 `settings.gradle.kts` 残留 `jcenter`；治理 `AndroidManifest.xml` 中 27+ Activity 拦截 `fontScale`/`density` 却不刷新界面的问题；清理未提交杂物（`app/com/`、`droidlab`、`ui/list/`）。

---

## 12. Stitch 使用方案审查（结合最新官方规范）

### 12.1 现有 `STITCH_PLAN.md` 的优点
- 同内容三版首页（A/B/C）横向公平对比思路非常科学。
- 严格采用脱敏真实感中文假数据、禁止编造业务按钮、用 P/X/K 编号追踪交付物。
- 清醒认识到“Stitch 静态稿不能代替 Android 手势与帧率验证”。

### 12.2 发现的 5 个核心不足与改进工作流
1. **不足 1：`DESIGN.md` 建立时机偏晚，且未对齐官方格式与 Linter**  
   - *依据*：Google Stitch 2.0 官方规范中，`DESIGN.md` 采用 **YAML Frontmatter（色彩/字阶/圆角/间距 Token）+ 8 节标准 Markdown**（`Overview / Colors / Typography / Layout / Elevation & Depth / Shapes / Components / Do's and Don'ts`），并支持通过 `npx @google/design.md lint` 自动校验 WCAG 对比度与 Token 合法性。
   - *改进*：建立 **两阶段 `DESIGN.md`**：① 首轮 A/B/C 探索前先准备一份轻量 `DESIGN-base.md`（锁定玩蓝日间色板、Android M3 规范与中文排版禁忌）；② 首页方向一经选定，**立刻冻结并校验正式版 `DESIGN.md`**，调用 `upload_design_md` + `create_design_system_from_design_md` 再进入二楼、长文、外观与玩口令生成，避免前期出图风格漂移。
2. **不足 2：未针对 Stitch 的 Web/CSS 偏置设立 Android XML 落地护栏**  
   - *依据*：Stitch 底层倾向生成 Web/Tailwind 审美（易出现多层 `backdrop-filter` 毛玻璃、复杂 CSS 阴影、固定 px 字号、Web 风格 Select 下拉框、桌面式悬停元素），与本项目 `Kotlin + XML + ViewBinding + Material 3` 存在落地鸿沟。
   - *改进*：调用 `generate_screen_from_text` 必须显式传 `deviceType: "MOBILE"`，并在 `DESIGN.md` 的 **`Do's and Don'ts`** 与每条 Prompt 中硬性声明 Android 原生约束：
     - 禁止全屏/卡片级实时毛玻璃（仅允许 Android 12+ 弹窗窗体级轻模糊降级）；
     - 禁止多层次投影叠加，层级通过 M3 Tonal Surface 色阶区分；
     - 所有交互按钮明确对应 Android 原生组件（`MaterialButton`、`MaterialCardView`、`Chip`、`ModalBottomSheet`、`TabLayout`/`SegmentedButton`）且保留 ≥48dp 触控热区；
     - **严禁直接套用 Stitch 导出的 HTML/CSS 布局结构**，只提取视觉规范、间距比例与组件层次作为 Android XML 实现蓝图。
3. **不足 3：无差别 `apply_design_system` 会摧毁特色页面个性**  
   - *改进*：将全部屏幕分为 **A 类标准系统屏**（首页列表、发现、知识、我的、设置、表单等，全部绑定并适用 `apply_design_system` 保障高度统一）与 **B 类特色独立屏**（P03 二楼书架、P06 扫码暗色取景、P16 沉浸深色图库、K01–K07 玩口令、X09–X10 分享海报——**仅共享基础字体与主品牌色，禁止全量覆盖 `apply_design_system`**）。
4. **不足 4：单项目塞入 56+ 视图 × 多状态（轻松破百屏）极易失控**  
   - *依据*：Stitch MCP 的 `edit_screens` 单次上限为 20 屏，单项目内百屏会造成命名混乱、配额浪费与上下文检索困难。
   - *改进*：按生命周期拆分为 **3 个 Stitch 项目**：
     - `DroidLab-01-Explore`：仅放首页 A/B/C（使用 `generate_variants` 的 `creativeRange: "EXPLORE"`，`aspects: ["LAYOUT"]`）及 5 组关键样板验证；
     - `DroidLab-02-Core`：绑定正式 Design System，放批次 1–5 核心业务主屏；
     - `DroidLab-03-Special`：放批次 6–7 启动/异常与 7 种多态玩口令及分享海报。
5. **不足 5：皮肤/日夜与动效的去冗余策略不够明确**  
   - *改进*：**皮肤与日夜不做笛卡尔积生图**！仅全量出「玩蓝日间」，抽样 6–8 个代表屏用 `generate_variants`（`creativeRange: "REFINE"`、`aspects: ["COLOR_SCHEME"]`）验证「玩蓝夜间」与「翡冷翠/琥珀橘」语义色映射即可；其余 5×2 皮肤验证交由现有 `SkinTest` 与 Android 真机。**动效绝不在 Stitch 中画多帧过渡**，仅画关键起止态（如二楼浅拉/越线/展开 3 帧、兑换券确认前/失败/成功 3 态），动效手感全部交由 Android 原生微交互 Demo 页面真机评审。

---

## 13. 文档修改建议（逐文件清单）

| 文档路径 | 需要修改 / 新增 / 删除的内容 |
| --- | --- |
| **`docs/droidlab-3/PLAN.md`** | ① 将导航草案更新为推荐的固定 4 底栏（或记录 4 固定 vs 4+1 最终决策）；② 动效章节校准「流光 Aurora」为「墨韵 Silk」并链接新增的 `MOTION_SPEC.md`；③ 动效覆盖清单新增 **A13 预测性返回** 与 **A14 键盘与窗口形态变化**；④ 补充“前置排雷阶段 0（修复 7 个 P0 源码阻塞缺陷）”后再进入出图。 |
| **`docs/droidlab-3/FEATURE_MAP.md`** | ① G03 标注 `RouterActivity` 当前未处理 `wana://` 需先修复、`RouterMap.java:67` 拼参 Bug 需先修复；② G05 标注 K03 依赖 Android 11+ `<queries>`、K05/K06 需改两阶段执行；③ H04 标注 `HomeFragment.onStop()` 强闭二楼缺陷；④ R08 补 Android 13+ `POST_NOTIFICATIONS` 申请；⑤ R12 补全 `RecommendLoader` 底部推荐位；⑥ M02 补生物识别绑定引导；⑦ M16 补 `?second_floor=true` 锚点；⑧ G07 补 `InstallApkActivity` 图标处理分支；⑨ 跨页面规则补充“导航网站需改 `forceWeb()`”；⑩ 新增项表补充阅读器排版控制台与听文队列面板。 |
| **`docs/droidlab-3/RESOURCE_AUDIT.md`** | ① 修正布局归属表错误：`H03、H12、H13 -> fragment_knowledge_navigation` 中**删除 H03**（H03 属于 `fragment_explore`）；② 在高风险表新增 `CropImageView` 0× 无限递归、`RecreateAnimActivity` 静态 Bitmap 泄漏与锁死、`MainActivity` 换肤禁用导致外链崩溃、27+ Activity 拦截 `fontScale` 失灵、清单缺失 `<queries>`、`app/` 缺 `proguard-rules.pro`、AdMob Release 空 AppID 崩溃；③ 明确说明 18 个 Dialog = 17 独立类 + 1 内联 `ExplorePlatformsDialog`；④ 刷新单渠道切换后的最新测试结果与清理工作区杂物清单。 |
| **`docs/droidlab-3/INFORMATION_ARCHITECTURE.md`** | ① 用推荐的**固定 4 底栏（首页 / 发现[热榜·广场·问答] / 知识 / 我的）**替换现有 4+1 与左滑方案（或做 A/B 决策留痕）；② 将 P22 拆分为 **P22A 我的收藏（纯登录）** 与 **P22B 阅读足迹（纯游客）**；③ 合并 P25 与 P26 为单页 **P25 外观与动效实验室**；④ 修正“导航网站进 P14”与源码 `PREFER_READER` 的矛盾记录；⑤ 修正 K07 未知口令去向为 P30 关于页（检查更新）而非 P24 设置页。 |
| **`docs/droidlab-3/PAGE_SPEC.md`** | ① 同步页面拆并（P02/P07/P08、P22A/P22B、P25 合并 P26）；② 补齐 P13 底部推荐位与掘金/崩溃恢复态、P18 生物识别绑定态、P19 诚实只读名片、P21 今日/连续天数/下级进度、P28 默认规则启用引导、P31 `?second_floor=true`；③ 补全 A01–A14 动效编号映射遗漏（如 P01 补 A12、P14 补 A11、P25 补 A02）；④ 在共用验收条件强制加入 **48dp 最小触控热区** 与 **Android 14–17 预测性返回**。 |
| **`docs/droidlab-3/SCENE_DESIGN.md`** | ① H04 补充修复 `HomeFragment.onStop()` 与远端二楼背景采样要求；② G05 补充 K02 修复 `RouterMap`、K03 补 `<queries>` 与无 QQ 复制兜底、K07 改为跳 P30 检查更新；③ 同步 5 套风格名称与定量参数引用。 |
| **`docs/droidlab-3/INTERACTION_DESIGN.md`** | ① 更新“01 首页”取消与系统边缘返回冲突的横向侧滑探索（或说明改由发现 Tab 承接）；② 更新“02 阅读到重读”对齐 P22A/P22B 解耦路径；③ 升级“05 创意”纳入阅读器排版控制台与听文队列抽屉。 |
| **`docs/droidlab-3/STITCH_PLAN.md`** | ① 提前 `DESIGN.md` 建立时机并按官方 YAML+8 节规范 + `design.md lint` 执行；② 增加 **Android M3 XML 工程约束条款**防 Web 化；③ 区分 A 类标准屏（适用 `apply_design_system`）与 B 类特色屏（独立设计）；④ 拆分 3 个 Stitch 项目规避百屏失控；⑤ 明确 `generate_variants` 抽样策略，拒绝 5×2 全量重复出图。 |
| **`docs/UI_MOTION_GUIDE.md`** | 补充与未来多套动效架构的衔接说明，移除与新版冲突的单一硬编码参数假设。 |
| **`README.md`（参考文档）** | 严重过时（仍列 RxHttp/ButterKnife/Glide/Gson/EventBus 等已删库），建议更新为当前 Kotlin + ViewBinding + MVVM + Coil 3 + Retrofit 3 + Material 3 真实栈，避免误导后续协作或 AI 上下文。 |
| **【建议新增 3 份前置文档】** | ① `docs/droidlab-3/DESIGN.md`（官方格式设计 Token + Android M3 XML 禁忌）；② `docs/droidlab-3/MOTION_SPEC.md`（5 套风格 + 关闭的定量毫秒/曲线/阻尼/位移参数表）；③ `docs/droidlab-3/ACCEPTANCE_CRITERIA.md`（帧率/内存/48dp 热区/6 语种/RTL/大字体/升级迁移量化验收门禁）。 |

---

## 14. 整体方案独立评价（产品最终负责人视角 · 12 问直答）

1. **是否认可本次全量重构方向？**  
   **高度认可大方向，但调整执行切口。** DroidLab 已完成底层架构现代化，现在正是做体验跃升的最佳窗口；用“统一设计系统 + 局部高辨识度特色交互 + 可切换动效”打差异化方向极对，但必须先修补 7 个 P0 底座隐患并理顺信息架构，再进视觉设计。
2. **当前方案最大的五个问题是什么？**  
   ① 7 个未被文档发现的 P0 源码/平台缺陷（`wana://` 丢弃、`RouterMap` 拼参反转、换肤禁 `MainActivity` 致外链崩溃、`onStop` 强关二楼、`CropImageView`/`RecreateAnimActivity` 崩溃锁死、缺 `<queries>` 与通知权限、缺 ProGuard 与 AdMob 空 ID 风险）；② 首页首屏过载 + 4(+1) 变动底栏 + 左滑探索与系统返回冲突；③ P22 阅读库硬塞不同权限与双层 Tab；④ 5 套动效缺少定量规范且「流光/灵动」同质、18 处老动效游离于 `UiMotion` 之外；⑤ Stitch 计划缺少前置 `DESIGN.md` 与 Android XML 落地护栏。
3. **当前方案最值得保留的五个设计是什么？**  
   ① 首页二楼书架与“书脊+书签”可发现性演进；② 7 种多态玩口令（名片/咖啡便笺/兑换券/工具卡）；③ 同内容 A/B/C 三版首页盲评机制；④ 坚持“零虚构接口、真实业务驱动反馈”的产品纪律；⑤ 保留 5 套 M3 皮肤 + 动态取色并让动效系统与之完全正交。
4. **哪些地方存在过度设计？**  
   ① P25「外观与动效」再拆一层 P26「动效中心」，增加无谓跳转；② 动效中心计划塞入“动效速度/页面转场/列表入场/控件反馈/装饰动效”5 项独立高级子开关，在 5 套预设之外再造排列组合地狱（首期只做“5 套预设 + 关闭 + 独立触感开关”足够）；③ `:refresh-layout-ktx` 中零调用的 Flow/Suspend 扩展；④ `WebDialog` 生产无入口的多文章横滑预览模式。
5. **哪些地方过于保守？**  
   ① 死守旧版 4(+1) 变动底栏与左滑探索，不敢用固定 4 底栏解放 14 源热榜和问答；② 没利用 `:web-core` 现成的排版引擎做阅读器字号/行距调节；③ 没把 `TtsManager` 现成队列做成可见的迷你听文抽屉；④ 个人资料页（P19）仍保留一堆点下去报错的伪编辑项而非诚实重构成个人名片。
6. **哪些功能应该重新组织？**  
   ① 探索 + 广场 + 问答 → 合并为「发现」Tab 三分栏；② 收藏（纯登录）与稍后读+历史（纯游客阅读足迹）→ 解耦分离；③ 外观设置 + 动效中心 → 合并为单页「外观与动效实验室」；④ 我的分享统计卡 + 状态筛选 Chip → 合并为可点统计筛选条；⑤ 拦截规则管理 → 从长按暗门变为显式按钮（兼容长按）。
7. **哪些创意值得重点投入？**  
   ① **阅读器沉浸排版控制台**（投入极低、核心阅读体验提升最大）；② **首页二楼书脊书签 + 返回态保持**（产品王牌记忆点）；③ **K02/K04/K05 三种差异最大的多态玩口令**；④ **听文队列迷你抽屉**（盘活现有 AI+TTS 亮点）；⑤ **外观与动效同屏实验室**。
8. **哪些功能应该暂缓？**  
   ① 动效中心里细碎的 5 项“高级动效子开关”；② `WanApi` 15 个未接入接口（项目/公众号/工具/鸿蒙）的全部 UI 落地（建议二期按需分批上线，首期只预留「知识」Tab 架构位）；③ 代码卡片截图导出与本地学习年报（二期锦上添花）。
9. **哪些设计可能实际实现不了（或极高代价）？**  
   ① 若不把 `PasswordDialog` 改为两阶段状态机，券内盖章/失败留驻无法实现；② 若在 Android View XML 里强做「流光 Aurora」式全屏/组件动态流光渐变，在低端机极易掉帧且易触碰 WCAG 对比度红线；③ 若在 Android 11+ 不补 `<queries>`，K03 QQ 口令永远无法判断 QQ 是否安装；④ 若不移除 27+ Activity 滥用的 `configChanges="fontScale"`，大字体切换体验永远不合格；⑤ 首页广告倒计时若仍用 `ValueAnimator`，0× 动画下永远不成立。
10. **如果由我重新主导这次重构，我会如何设计？**  
    采用 **「先排雷定骨架 → 定量规范先行 → 少量高保真样板真机验证 → 模块化分批替换」** 四步法：固定 4 底栏解放发现与首页；把 P25 做成“皮肤+动效一体的交互实验室”；把 P13 阅读器打造成全应用最精致的旗舰体验（补齐排版控制台+听文抽屉+完善浮球）；用 3 个核心积木（`DroidLabTopBar` + 6 档 Shape 体系 + 统一 `MotionTokenSet`）支撑全量换肤与换动效，绝不盲目铺开 60 张静态图。
11. **正式使用 Stitch 之前还有哪些必须完成的工作？**  
    ① 拍板信息架构（采纳固定 4 底栏与 P22A/P22B 解耦，或明确最终取舍）并同步修订文档；② 产出并通过校验的 `DESIGN.md`（含 Android M3 XML 禁忌）与 `MOTION_SPEC.md`（5 套风格定量参数）；③ 修复 7 个 P0 源码缺陷（可与首轮视觉探索并行，但必须在进开发前清零）；④ 确定 Stitch 3 项目分治策略与 A/B 类屏幕边界。
12. **当前是否已经具备进入设计阶段的条件？**  
    **否（距准入门槛仅差临门一脚）。** 当前可以**立刻**做信息架构拍板与 `DESIGN.md`/`MOTION_SPEC.md` 撰写（约 1–2 天），完成后即可进入 **Stitch 首轮 A/B/C 首页探索**；待首轮方向选定且 7 个 P0 缺陷修复后，全面进入全量出图与分批重构开发。

---

## 15. 最终执行建议与落地路线图

### 15.1 任务分级排期

- **阶段 0 · 正式设计前必须解决（阻塞项，约 2–3 天）**
  1. 拍板信息架构最终版（固定 4 底栏 vs 4+1、P22 拆分、P25/P26 合并）并同步更新 `INFORMATION_ARCHITECTURE.md` / `PAGE_SPEC.md` / `STITCH_PLAN.md`。
  2. 产出官方格式 `DESIGN.md`（含 WCAG 校验与 Android M3 XML 工程约束）及 `MOTION_SPEC.md`（5 套风格定量参数，将「流光」校准为「墨韵 Silk」）。
  3. 同步修正文档与源码事实偏差（`FEATURE_MAP.md` / `RESOURCE_AUDIT.md` 遗漏项）。

- **阶段 1 · 可在首轮视觉探索期并行解决的 P0 源码排雷（约 3–4 天）**
  1. 修复 `RouterActivity` 外部 `wana://` 路由、`RouterMap.java:67` `?`/`&` 拼参反转。
  2. 将 4 套皮肤启动入口改造成 `<activity-alias>`，根治外链冷启动崩溃。
  3. 修复 `HomeFragment.onStop()` 强闭二楼抽屉、`KnowledgeNavigationFragment` 改 `forceWeb()`。
  4. 修复 `CropImageView` 0× 无限递归、`RecreateAnimActivity` 静态 Bitmap 泄漏与锁死、`AdvertDialog` 脱离 `ValueAnimator` 倒计时。
  5. 补齐 `AndroidManifest.xml` `<queries>`、`POST_NOTIFICATIONS` 运行时申请、`app/proguard-rules.pro` 与 AdMob Release 防空保护；修复 `MineFragment` 换肤未关动态取色与 `SettingStore` 新装默认跟随系统。

- **阶段 2 · 设计阶段解决（Stitch 探索 + 原生微交互 Demo，约 5–7 天）**
  1. 在 `DroidLab-01-Explore` 用 `DESIGN-base.md` 生成首页 A/B/C 并盲评定型；冻结正式 `DESIGN.md` 同步至 Stitch Design System。
  2. 生成 5 组核心样板（二楼 3 帧、阅读器+排版栏、外观与动效实验室、K02/K04/K05 玩口令、阅读足迹）。
  3. 同步写一个轻量 Android 原生 **Motion Sandbox Demo** 真机验证 5 套动效曲线、二楼手势回撤、预测性返回与 0× 降级。
  4. 分 `DroidLab-02-Core` 与 `DroidLab-03-Special` 完成全量核心屏出图，仅抽样验证深色/多皮肤与 RTL/大字体。

- **阶段 3 · 开发阶段解决（基础积木 → 分批替换，按批次迭代）**
  1. **基础设施批**：落地 `DroidLabTopBar`、6 档 `shapes.xml`（清退 84 个碎片 `bg_*.xml`）、修正 `type.xml`、升级 `UiMotion` 支持 `MotionTokenSet` 并收口 18 处遗留动效、全量补齐 48dp 热区与移除滥用的 `fontScale` 拦截。
  2. **核心体验批**：首页 + 二楼书架 + 阅读器（含排版控制台 + 底部推荐位 + 听文队列抽屉）+ 网页浏览。
  3. **社区与知识批**：发现（热榜/广场/问答）+ 知识（体系/导航）+ 搜索 + 扫码 + 分享与用户主页。
  4. **个人与玩口令批**：我的 + 收藏/阅读足迹 + 积分/消息 + 外观与动效实验室 + 设置/拦截/AI（Keystore 加密）+ 7 种两阶段多态玩口令。
  5. **收口清理批**：统一分页与单一收藏源、按需替换 `bravh4`/`banner`/`reveal-layout`/`heart-view`、补齐 0×/DynamicColor/RTL/大字体自动化回归测试。

- **阶段 4 · 暂时搁置（不纳入首轮重构范围）**
  1. 动效中心 5 项细粒度高级子开关（避免配置爆炸）。
  2. `WanApi` 15 个闲置接口的全面 UI 接入（二期按工具箱 → 开源项目 → 公众号 → 鸿蒙分批上线）。
  3. 本地学习年报海报与代码截图导出功能（二期运营增强）。
