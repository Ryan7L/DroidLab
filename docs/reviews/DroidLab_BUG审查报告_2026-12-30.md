# DroidLab 代码缺陷审查报告

- 审查日期：2026-12-30（同日完成二次独立源码核实、增补及首批修复标记；2026-12-31 完成 B21–B32 修复）
- 审查基线：`194dae02`（源码与 `af80c259` 相同；`194dae02` 仅补全设计文档）
- 审查范围：`app`、`web-core`、`refresh-layout-kernel`、`refresh-layout-ktx`，重点是运行期缺陷
- 性质：缺陷审查与修复进度跟踪（**已修复 32 项，B01–B32 全部修复**）

## 0. 摘要

结论：**共确认 32 条源码级运行期缺陷**（原 B01–B27 经二次独立逐条复核 **27/27 全部属实，0 误报**，另增补 5 条同等级缺陷 B28–B32）。其中 **2 条 P0 发布阻断（均已修复）、8 条 P1 高优先级功能/稳定性缺陷（均已修复）、18 条 P2 状态/交互缺陷（已修复 18 条）、4 条 P3 边界体验问题（均已修复）**。
B01–B32 已全部完成修复（含 B28–B32 增补项）。详细验证结果见第 5 节。
此外反编译了 `play-services-ads-api:25.6.0` 的字节码确认 AdMob 的 app ID 校验会在空值时抛异常。除单测与构建验证外，运行期交互仍建议在真机上回归。

### 严重度定义

| 级别 | 含义 |
| --- | --- |
| P0 | 发布阻断：安装后启动即崩，或隐私合规核心入口全部不可用 |
| P1 | 明确功能失效、崩溃/死循环风险或明显错误，用户必经路径受影响 |
| P2 | 条件触发的主流程错误、状态不一致或数据/身份风险 |
| P3 | 低概率、边界条件或次要体验问题 |

### 问题总览

| 编号 | 级别 | 状态 | 问题 | 关键位置 |
| --- | --- | --- | --- | --- |
| B01 | P0 | ✅ 已修复 | release 冷启动必崩：AdMob Application ID 为空（暂回退 debug 示例 ID） | [gradle 脚本:85-106](../../build-logic/convention/src/main/kotlin/droidlab.android.application.gradle.kts#L85-L106) |
| B03 | P0 | ✅ 已修复 | 隐私政策 `file:///android_asset/...` 遭导航策略与 `allowFileAccess=false` 双重拦截，全部入口白屏 | [Constant.kt:9-25](../../app/src/main/java/per/goweii/wanandroid/app/Constant.kt#L9-L25) |
| B02 | P1 | ✅ 已修复 | `RouterMap.url(Param...)` 的 `?`/`&` 条件写反，用户主页口令失效 | [RouterMap.java:65-72](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java#L65-L72) |
| B04 | P1 | ✅ 已修复 | 清单声明的 `wana://` 外部深链被 RouterActivity 丢弃 | [RouterActivity.kt:48-83](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L48-L83) |
| B05 | P1 | ✅ 已修复 | 非默认皮肤 + 冷启动外链 → 启动被禁用的 MainActivity → 崩溃 | [LauncherIconManager.kt:39-77](../../app/src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt#L39-L77) |
| B06 | P1 | ✅ 已修复 | 20–30 MiB 图片刚下载成功就被 20 MiB 裁剪上限删除（且时钟回拨也会误删） | [ImagePreviewSaveShareDelegate.kt:269](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ImagePreviewSaveShareDelegate.kt#L269) |
| B07 | P1 | ✅ 已修复 | 换肤/夜间重建后 Reader 仍用旧主题 HTML | [ReaderViewModel.kt:136-152](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L136-L152) |
| B08 | P1 | ✅ 已修复 | Reader 重建后阅读位置 / 问答锚点回退到打开时的旧值 | [ReaderDiscussionDelegate.kt:71-118](../../app/src/main/java/per/goweii/wanandroid/feature/reader/delegate/ReaderDiscussionDelegate.kt#L71-L118) |
| B28 | P1 | ✅ 已修复 | Android 11+ 清单缺失 `<queries>`，QQ 口令与作者页外部应用安装检测恒返回 `false` | [AndroidManifest.xml](../../app/src/main/AndroidManifest.xml#L35)、[ExternalAppExt.kt](../../app/src/main/java/per/goweii/wanandroid/core/ext/ExternalAppExt.kt#L21) |
| B29 | P1 | ✅ 已修复 | `CropImageView` 0× 动画无限递归且无 detach 取消；`RecreateAnimActivity` 静态持有整屏 Bitmap 中断后锁死换肤 | [CropImageView.java](../../app/src/main/java/per/goweii/wanandroid/ui/widget/CropImageView.java#L104)、[RecreateAnimActivity.kt](../../app/src/main/java/per/goweii/wanandroid/core/theme/recreate/RecreateAnimActivity.kt#L14) |
| B09 | P2 | ✅ 已修复 | TTS 暂停/播完后再次点「听书」完全无反应 | [TtsManager.kt](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt#L77) |
| B10 | P2 | ✅ 已修复 | Android 13+ 从未申请 `POST_NOTIFICATIONS`，朗读通知不可用 | [TtsPlaybackController.kt](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsPlaybackController.kt#L17) |
| B11 | P2 | ✅ 已修复 | TTS 通知点击一定进入 WebActivity 而非 Reader | [TtsNotification.kt](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L123) |
| B12 | P2 | ✅ 已修复 | 会话失效后不会弹登录：`LoginNotifier.observe()` 无任何调用方 | [AppStartupInitializer.kt](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L63) |
| B13 | P2 | ✅ 已修复 | 旧请求的 -1001 可清掉刚成功的新登录会话（竞态） | [AuthManager.kt](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L215) |
| B14 | P2 | ✅ 已修复 | 收藏/消息/积分页不响应登录态变化，旧账号数据残留 | [AuthModels.kt](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthModels.kt#L40) |
| B15 | P2 | ✅ 已修复 | 检查更新失败被显示成「已是最新版本」 | [AboutAppViewModel.kt](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/AboutAppViewModel.kt#L112) |
| B16 | P2 | ✅ 已修复 | logout 返回业务错误时本地已清会话，UI 仍显示已登录 | [SettingViewModel.kt:81](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/SettingViewModel.kt#L81) |
| B17 | P2 | ✅ 已修复 | Fallback 阅读策略把无手势 JS/meta 跳转当成初始重定向，可改绑文章身份 | [FallbackReaderNavigationPolicy.kt:48](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/FallbackReaderNavigationPolicy.kt#L48) |
| B18 | P2 | ✅ 已修复 | WebActivity 重建后重放 intent 的初始 URL，当前页与历史丢失 | [WebActivity.kt:138](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L138)、[WebPageHost.kt:142](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L142) |
| B19 | P2 | ✅ 已修复 | `onPageFinished` 迟到回调的保护只在旧 URL 为初始文章时生效 | [WebViewModel.kt:220](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt#L220) |
| B20 | P2 | ✅ 已修复 | WebDialog 只 `pauseAllWeb()` 不恢复，回前台后 WebView 仍暂停 | [WebDialog.kt:152-160](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/WebDialog.kt#L152-L160)、[WebDialogPagerAdapter.kt:48](../../app/src/main/java/per/goweii/wanandroid/feature/main/adapter/WebDialogPagerAdapter.kt#L48) |
| B21 | P2 | ✅ 已修复 | 未处理 `onReceivedSslError`，可恢复证书错误时无错误 UI | [WebPageHost.kt:335-363](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L335-L363) |
| B22 | P2 | ✅ 已修复 | Reader（及 27+ Activity）接管了 `fontScale` 配置变化却不重算排版（已解除 B07 阻塞） | [ReaderActivity.kt:303-306](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L303-L306) |
| B24 | P2 | ✅ 已修复 | 首页二楼 `onStop` 无条件关闭，从教程详情返回后二楼已关且进度刷新失效 | [HomeFragment.kt:192-196](../../app/src/main/java/per/goweii/wanandroid/feature/home/fragment/HomeFragment.kt#L192-L196) |
| B30 | P2 | ✅ 已修复 | 动态取色开启时，从「我的」页快捷换肤未关闭动态取色导致切换无效 | [MineFragment.kt:199-231](../../app/src/main/java/per/goweii/wanandroid/feature/mine/fragment/MineFragment.kt#L199-L231) |
| B31 | P2 | ✅ 已修复 | 导航页点击网站项默认走 `PREFER_READER` 而非 `forceWeb()` | [KnowledgeNavigationFragment.kt:89](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/KnowledgeNavigationFragment.kt#L89) |
| B32 | P2 | ✅ 已修复 | 广告弹窗倒计时直接由 `ValueAnimator` 驱动，系统关闭动画（0×）时秒关 | [AdvertDialog.kt:154-176](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt#L154-L176) |
| B23 | P3 | ✅ 已修复 | 退出前 `flushReadProgress` 的写入挂在 `viewModelScope`，可能被销毁取消 | [ReaderViewModel.kt:427-433](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L427-L433) |
| B25 | P3 | ✅ 已修复 | 朗读切到无封面文章后仍显示上一条文章封面 | [TtsNotification.kt:27-41](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L27-L41) |
| B26 | P3 | ✅ 已修复 | WebView IO 线程的 `shouldInterceptRequest` 中同步 `CookieManager.flush()` | [WanCookieBridge.kt:21-34](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanCookieBridge.kt#L21-L34) |
| B27 | P3 | ✅ 已修复 | HTTP 4xx/5xx 后进度回调又把 `isLoading` 置 true，与错误态冲突 | [WebViewModel.kt:233-240](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt#L233-L240) |

---

## 1. P0：发布阻断

### B01. release 冷启动必崩：AdMob Application ID 为空 `✅ 已修复`

**位置**：[droidlab.android.application.gradle.kts:85-106](../../build-logic/convention/src/main/kotlin/droidlab.android.application.gradle.kts#L85-L106)、[AndroidManifest.xml:313-314](../../app/src/main/AndroidManifest.xml#L313-L314)

构建脚本在 release 中用 `manifestPlaceholders["GOOGLE_AD_APP_ID"] = prop("GOOGLE_AD_APP_ID")` 注入占位符，
`prop` 的缺省值是空串；当前仓库的 [local.properties](../../local.properties) 没有这个键（只有 `sdk.dir`）。
重新生成的 release 合并清单实际为 `android:value=""`，同时 `MobileAdsInitProvider` 仍在清单中。

**为什么确定会崩（已反编译核实）**：`play-services-ads-api:25.6.0` 的 `MobileAdsInitProvider.attachInfo`
调用 `com.google.android.gms.ads.internal.client.zzeu.attachInfo`，其中用
`^ca-app-pub-[0-9]{16}~[0-9]{10}$` 校验 `com.google.android.gms.ads.APPLICATION_ID`，空值直接抛
`IllegalStateException("Invalid application ID...")`。ContentProvider 会在应用进程启动阶段被系统自动创建，
因此 release 包启动即崩。debug 构建用示例 ID（脚本第 98 行），因此日常调试不会暴露。

**修复记录**：已在 `droidlab.android.application.gradle.kts` 中为 `release` 缺失 `GOOGLE_AD_APP_ID` 时暂时回退至 debug 示例 ID（`ca-app-pub-3940256099942544~3347511713`），`:app:processReleaseMainManifest` 合并验证通过（后续上线真实广告时在 `local.properties`/CI 注入正式 ID 即可）。

### B03. 隐私政策打不开（`file://` 遭导航策略与 `allowFileAccess=false` 双重拦截） `✅ 已修复`

**位置**：[Constant.kt:9-25](../../app/src/main/java/per/goweii/wanandroid/app/Constant.kt#L9-L25)、
[PrivacyPolicyDialog.kt:53](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/PrivacyPolicyDialog.kt#L53)、
[SettingActivity.kt:116](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L116)、
[AboutAppActivity.kt:94](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/AboutAppActivity.kt#L94)、
[WanNavigationPolicy.kt:15-35](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanNavigationPolicy.kt#L15-L35)、
[WebActivity.kt:179-194](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L179-L194)

隐私地址原为 `file:///android_asset/doc/privacy_policy.html`。首次启动弹窗、设置页、关于页均通过
`UrlOpener(...).forceWeb().open()` → `WebActivity.start()`。存在**双重封杀**：
1. `WebPageHost.loadUrl()` 先过 `WanNavigationPolicy`，该策略只允许 `http`/`https` 与 7 个外部白名单 scheme，`file` 直接 `BLOCK`；
2. 即使放行 `file://`，`WebViewConfig.browser()` 中 `fileAccessEnabled` 默认为 `false`（`allowFileAccess = config.fileAccessEnabled`），本地资产依然加载失败。

**修复记录**：已将 `Constant.PRIVACY_POLICY_URL` 迁移至安全来源 `https://appassets.androidplatform.net/assets/doc/privacy_policy.html` 并新增 `Constant.isLocalDocAssetUrl()`（经 `URI.normalize()` 防路径穿越）；`WanNavigationPolicy` 放行 `/assets/doc/` 且不受域名拦截影响；`WebActivity` 仅在打开内置文档资产时挂载 `WebAssetHost(this)`，已补单测通过。

---

## 2. P1：功能断链、崩溃与稳定性隐患

### B02. `RouterMap.url(Param...)` 的 `?`/`&` 条件写反，用户主页口令全部失效 `✅ 已修复`

**位置**：[RouterMap.java:65-72](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java#L65-L72)、
[Router.java:27-32](../../app/src/main/java/per/goweii/wanandroid/core/router/Router.java#L27-L32)、
[AppStartupInitializer.kt:50](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L50)、
[UserPageActivity.kt:153-159](../../app/src/main/java/per/goweii/wanandroid/feature/home/activity/UserPageActivity.kt#L153-L159)

`url(Param...)` 原写法把 `s.indexOf("?") != -1` 与 `== -1` 写反，导致 `PasscodeTarget.UserProfile`
生成非法地址 `wana://wanandroid.com/main/user_page&id=42`，`uri.getQueryParameter("id")` 返回 null。

**修复记录**：已修正 `RouterMap.url(Param...)` 为 `if (s.indexOf("?") == -1) s.append("?"); else s.append("&");`，并使 `Router.createUrlByPath` 不再依赖 `TextUtils.isEmpty`，已在 `ApkDownloaderAndRouterTest` 补齐无参/单参/多参单测并通过。

### B04. 清单声明的 `wana://` 深链全部被丢弃 `✅ 已修复`

**位置**：[AndroidManifest.xml:65-71](../../app/src/main/AndroidManifest.xml#L65-L71)、
[RouterActivity.kt:48-83](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L48-L83)、
[WebActivity.kt:148-157](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L148-L157)

清单的 `VIEW` 过滤器接收 `wana://wanandroid.com/...`，但 `RouterActivity.handleOpenUrl()` 原先在
`scheme != "http" && scheme != "https"` 时直接 `return`，外部 `wana://` 深链全部被丢弃。

**修复记录**：已清理清单中重复的 `<data android:host="wanandroid.com" />`；`RouterActivity` 新增 `classifyExternalRoute()` 将 `wana://` 分发至 `Router.routeTo()`；同时在 `WebActivity` 补全 `wana://wanandroid.com/main/web?url=...` 的目标 URL 提取，已补单测通过。

### B05. 非默认皮肤 + 冷启动外链 → 启动被禁用的 MainActivity 崩溃 `✅ 已修复`

**位置**：[LauncherIconManager.kt:39-77](../../app/src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt#L39-L77)、
[MainActivity.kt:465-469](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L465-L469)、
[RouterActivity.kt:27](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L27)

选择非默认皮肤后，`LauncherIconManager.update()` 会禁用默认 `MainActivity`；冷启动外链经 `RouterActivity`
调用 `MainActivity.start(this)` 硬编码 `MainActivity::class.java`，触发 `ActivityNotFoundException`。

**修复记录**：已在 `LauncherIconManager` 新增 `resolveActiveMainComponent()` / `createMainIntent()` / `pickEnabledSkin()`，动态启动当前启用态主入口组件（全禁用极端情况自动恢复当前皮肤组件），`MainActivity.start()` 改走该方法，兼容既有桌面快捷方式且已补单测通过。

### B06. 20–30 MiB 的图片刚下载成功就被 20 MiB 裁剪上限删除 `✅ 已修复`

**位置**：[ImagePreviewSaveShareDelegate.kt:269](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ImagePreviewSaveShareDelegate.kt#L269)、
[CacheUtils.kt:36-81](../../app/src/main/java/per/goweii/wanandroid/core/util/file/CacheUtils.kt#L36-L81)、
[FileUtils.kt:73-116](../../app/src/main/java/per/goweii/wanandroid/core/util/file/FileUtils.kt#L73-L116)

下载校验上限 `MAX_IMAGE_BYTES = 30 MiB`，但落盘后立即按 `SHARED_IMAGES_MAX_BYTES = 20 MiB` 裁剪，
导致 20–30 MiB 大图（或时钟回拨产生 `ageMs < 0` 的新文件）刚下载完就被自己删除，保存与分享均异常。

**修复记录**：`FileUtils.pruneDirectory` 新增 `protectedFileNames` 保护参数，`CacheUtils.SHARED_IMAGES_MAX_BYTES` 提升至 `40 MiB` 并透传 `protectedFileName`，`ImagePreviewSaveShareDelegate` 裁剪时保护刚写入的 `targetFile.name`，已在 `FileUtilsTest` 补单测通过。

### B07. 换肤/夜间切换重建后，阅读正文仍用旧主题 HTML `✅ 已修复`

**位置**：[ReaderActivity.kt:298-301](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L298-L301)、
[ReaderViewModel.kt:136-152](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L136-L152)、
[ReaderViewModel.kt:260-296](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L260-L296)

`recreate()` 保留同一个 `ReaderViewModel`，原 `loadArticle()` 在 `!forceRefresh && pageState !is Loading` 时直接 return，
导致换肤/夜间切换后继续加载旧主题 `renderedHtml`。

**修复记录**：`ReaderViewModel` 新增 `renderedTheme` / `renderedTypography` 记录与 `reRenderCurrentContent()`，在主题或排版变化时基于当前文档与讨论原地重渲染 HTML 并保留当前会话最新进度与锚点（零网络重载），已在 `ReaderProgressGuardTest` 补单测通过。

### B08. Reader 重建后阅读位置 / 问答锚点回退到打开时的旧值 `✅ 已修复`

**位置**：[ReaderViewModel.kt:434-447](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L434-L447)、
[ReaderDiscussionDelegate.kt:71-118](../../app/src/main/java/per/goweii/wanandroid/feature/reader/delegate/ReaderDiscussionDelegate.kt#L71-L118)、
[ReaderActivity.kt:247-261](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L247-L261)

`restoreProgress` / `restoreAnchor` 原先只在 `handleLoadSuccess` 中写入一次；滚动上报只更新
`latestSessionProgress` / `latestSessionAnchor`，Activity 重建（即便主题未变化）仍读取初始加载时的旧值。

**修复记录**：`ReaderViewModel` 将 `latestSessionProgress` 改为可空 `Float?` 以区分“未滚动”与“主动滚回顶部 `0f`”，并新增 `resolveRestoreProgress()` / `resolveRestoreAnchor()`；`ReaderDiscussionDelegate.onContentState()` 与 `ReaderActivity` 重建路径统一透传当前会话最新位置与问答锚点（且 `forceRefresh` 时清理旧会话位置），已在 `ReaderProgressGuardTest` 补单测通过。

### B28. Android 11+ 清单缺失 `<queries>`，QQ 口令与作者页外部应用检测恒返回 `false` `✅ 已修复`

**修复记录**　清单补充 QQ、微信、支付宝、邮件、网页和 TTS 服务的可见性声明。QQ 口令和作者页直接尝试唤起目标应用，失败时复制联系方式并提示。扫码应用不可用时提示从相册打开已保存的二维码。

**原审查记录**

**位置**：[AndroidManifest.xml](../../app/src/main/AndroidManifest.xml)（无 `<queries>` 或 `QUERY_ALL_PACKAGES`）、
[AppStartupInitializer.kt:54-56](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L54-L56)、
[AboutAuthorActivity.kt](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/AboutAuthorActivity.kt)

项目 `targetSdk = 37`。在 Android 11+（API 30+）包可见性限制下，未在清单声明 `<queries>` 时，
`PackageManager` 无法查询其他非系统应用，`AppManager.isAppInstalled(PACKAGE_QQ)` 恒返回 `false`。
导致 `PasscodeTarget.QqContact` 口令确认后静默无反应，作者页 QQ / QQ 群等外部应用探测同样受影响。

**建议**：在 `AndroidManifest.xml` 中补充 `<queries>`，显式声明 QQ、微信、支付宝等目标包名及 `mailto` / `VIEW` 等意图过滤，
并在未安装或拉起失败时给出可见提示与复制兜底。

### B29. `CropImageView` 0× 动画无限递归风险；`RecreateAnimActivity` 中断后泄漏 Bitmap 并永久锁死换肤 `✅ 已修复`

**位置**：[CropImageView.java](../../app/src/main/java/per/goweii/wanandroid/ui/widget/CropImageView.java#L104)、[RecreateAnimActivity.kt](../../app/src/main/java/per/goweii/wanandroid/core/theme/recreate/RecreateAnimActivity.kt#L14)

1. **`CropImageView`（首页二楼背景）**：`mAutoMoveAnim` 在 `onAnimationEnd` 内直接递归调用 `initAutoMoveAnim()` 且 `onDraw()` 持续触发 `invalidate()`，
   未检查 `UiMotion.enabled` 也未在 `onDetachedFromWindow()` 中取消。系统关闭动画（`ANIMATOR_DURATION_SCALE = 0`）时，
   `ValueAnimator.start()` 同步触发 `onAnimationEnd`，存在主线程死循环 / `StackOverflowError` 及 View 泄漏风险。
2. **`RecreateAnimActivity`（换肤 / 日夜 / 语言切换过渡）**：伴生对象静态持有 `recreateSource`（包含全屏截图 `Bitmap`），
   仅在 `imageView.animate().withEndAction` 中调用 `recycle()` 并置 `null`，**缺少 `onDestroy()` 兜底清理**。
   一旦动画期间页面被系统返回、来电/通知顶掉或异常销毁，`recreateSource` 将永久非空——既泄漏整屏 Bitmap，
   又会导致 `if (recreateSource != null) return` **永久锁死应用内后续所有换肤、日夜和语言切换**。

**修复记录**

- `CropImageView` 在系统关闭动画时直接应用裁剪位置。动画帧驱动重绘，结束回调只清理引用。控件移出窗口时取消自动平移和平滑移动。
- `RecreateAnimActivity` 创建时接管截图并清空静态引用。动画结束、页面停止或销毁时共用清理逻辑，解除图片绑定、回收截图并允许下次切换。

---

## 3. P2：状态、TTS、账号与 Web 交互

### B09. TTS 暂停/播完后再次点「听书」完全无反应 `✅ 已修复`

**修复记录**　相同 URL 复用播放实例并再次调用 `start()`。暂停后从当前段续播，播完后从头重播。切换文章时释放旧实例，并忽略暂停前队列迟到的回调。

**原审查记录**

**位置**：[ReaderActivity.kt:562-569](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L562-L569)、
[TtsManager.kt:74-83](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsManager.kt#L74-L83)、
[TtsPlayable.kt:93-100](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsPlayable.kt#L93-L100)

暂停/播完后 `state = STOPPED`，`isSpeaking` (只算 THINKING/SPEAKING) 为 false。
Reader 里 `if (!ttsManager.isSpeaking) ttsManager.playSource(source)`；但 `playSource` 在
`playable?.source == source` 时既不会重建 `playable`，也不会调 `start()`。
`TtsPlayable.start` 里其实已经实现了 `STOPPED` 续播分支（第 93–100 行），但这条路径永远进不去。
能续播的只剩通知里的 `ACTION_PLAY → resume()`。

### B10. Android 13+ 从未申请 `POST_NOTIFICATIONS`，朗读通知不可用 `✅ 已修复`

**修复记录**　Reader 和 Web 在用户主动听书时按需申请 Android 13+ 通知权限。授权后立即补发当前朗读通知，拒绝时仍可朗读。

**原审查记录**

**位置**：[AndroidManifest.xml:33](../../app/src/main/AndroidManifest.xml#L33)、
[TtsNotification.kt:56-60](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L56-L60)、
[TtsNotification.kt:76-85](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L76-L85)

清单声明了 `POST_NOTIFICATIONS`，但全工程只有 `checkSelfPermission`，没有申请代码；
`PermissionHelper` 也只处理存储和安装权限。`targetSdk = 37`，Android 13+ 新安装时该权限默认拒绝，
`update()` 因 `hasPermission()` 为 false 直接跳过 `notify()`。通知与暂停/上一首/下一首控制不会出现，
除非用户手动进系统设置打开。

### B11. TTS 通知点击一定进入 WebActivity 而非 Reader `✅ 已修复`

**修复记录**　朗读条目保存来源、文章 ID、收藏 ID 与收藏状态。通知直接使用对应页面的 `createIntent`，只传递定位文章所需的信息，不传 HTML。

**原审查记录**

**位置**：[TtsNotification.kt:121-124](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L121-L124)、
[RouterActivity.kt:56-61](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L56-L61)、
[UrlOpener.kt:80-105](../../app/src/main/java/per/goweii/wanandroid/core/router/UrlOpener.kt#L80-L105)

通知的 PendingIntent 只带文章 URL 并指向 RouterActivity；RouterActivity 用
`UrlOpener.with(url).open(this)`，默认 intent 为 `PREFER_WEB`，`ReaderRoutePolicy.decide` 必返回 WEB。
从 Reader 发起朗读、切到后台再点通知，会打开 WebActivity 而不是原来的 Reader，
原阅读上下文也丢了（`TtsSource` 没有记录来源）。

### B12. 会话失效后不会弹登录：`LoginNotifier.observe()` 无任何调用方 `✅ 已修复`

**修复记录**　通过页面生命周期注册 `LoginNotifier.observe`，在前台原子消费会话过期标记并通过 `LoginGate` 拉起登录页。后台过期会等到恢复前台，已处于登录页时不重复跳转。

**原审查记录**

**位置**：[AppStartupInitializer.kt:64-68](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L64-L68)、
[LoginNotifier.kt:17-41](../../app/src/main/java/per/goweii/wanandroid/core/event/LoginNotifier.kt#L17-L41)、
[AuthManager.kt:231](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L231)

`AppEvent.AuthExpired` 被转成 `LoginNotifier.sendNotLogin()`，但全工程（main+test）没有任何
`LoginNotifier.observe(...)` 的调用点；`_events` 是无 replay 的 `MutableSharedFlow`，
无订阅者时 `tryEmit` 直接丢弃。`consumeSessionExpiredRedirect()`（会话失效待跳转标记）也已无消费者。
结果：-1001 后只把 `authState` 变成 `LoggedOut`，不弹登录页、不提示，用户停留在原页面。
`AuthWatcher` 虽在 af80c259 被删，但在 26bf211d 时也已无引用——属于长期存在的断链。

### B13. 旧请求的 -1001 可清掉刚成功的新登录会话（竞态） `✅ 已修复`

**修复记录**　需登录的请求发出前捕获登录批次，收到 `-1001` 后在 `authMutex` 内核对批次。同一账号重新登录也会产生新批次，刷新用户资料时保持批次不变。

**原审查记录**

**位置**：[AuthManager.kt:126-136](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L126-L136)、
[AuthManager.kt:203-207](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L203-L207)、
[AuthManager.kt:418-446](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L418-L446)、
[AuthGuard.kt:15-24](../../app/src/main/java/per/goweii/wanandroid/data/repository/AuthGuard.kt#L15-L24)

`login()` 全程持有 `authMutex`。旧会话发出的需登录请求（通过 `onAuthExpired = authManager::handleAuthExpired`）
在登录期间返回 -1001 时，它的 `handleAuthExpired` 在锁上排队；新登录成功写 `_authState = LoggedIn`
并释放锁后，排队的 `handleAuthExpired` 拿到锁，`clearSessionInternal` 只判断 `wasLoggedIn == true`
就无条件 `cookieJar.clear()/sessionStore.clear()/_authState=LoggedOut` 并广播失效。
`AuthGuard` 只把 message 传给回调，没有会话版本/epoch/userId 校验，无法区分旧会话的 401。

### B14. 收藏/消息/积分页不响应登录态变化，旧账号数据残留 `✅ 已修复`

**修复记录**　收藏文章、收藏网址、已读与未读消息、积分页订阅会话变化。切换时取消旧任务、清空列表和计数、重置分页，登录后重载已访问的页面。公开排行在退出后仍可查看。

**原审查记录**

**位置**：[CollectionArticleViewModel.kt:62-86](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/CollectionArticleViewModel.kt#L62-L86)、
[MessageListViewModel.kt:63-71](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/MessageListViewModel.kt#L63-L71)、
[CoinViewModel.kt:86-104](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/CoinViewModel.kt#L86-L104)

这三个 ViewModel 没有订阅 `authState` / `AppEvent.AuthStateChanged`：
收藏文章只处理 `ArticleCollectChanged`，消息只处理 `MessageDeleted`，积分页只用一次性
`isLoggedInProvider()`。在页面停留时收到 -1001，或从设置页退出登录后，旧账号的收藏列表、
未读消息、积分明细/排行继续显示；`hasLoadedOnce` 保持 true，`loadInitialIfNeeded()` 也不会重新加载。
同范围的 `MineViewModel`、`PagedArticleViewModel` 等都有订阅并清空。

### B15. 检查更新失败被显示成「已是最新版本」 `✅ 已修复`

**修复记录**　正式版和内测版检查失败时显示可重试状态。手动检查或分享失败时显示错误提示，分享失败保留上一次检查结果。

**原审查记录**

**位置**：[AboutAppViewModel.kt:81-86](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/AboutAppViewModel.kt#L81-L86)、
[AboutAppViewModel.kt:111-116](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/AboutAppViewModel.kt#L111-L116)

`AppResult.Error` 分支（稳定版和 beta）都直接写 `UpdateStatus.Latest`；`NOTICE` 触发时还会发
`ShowLatestToast`，界面显示"已是最新版本"。无网/服务器报错被等同为"确定没有新版本"。
另外 `trigger == SHARE` 走 Error 分支时不发任何事件，点分享失败后什么都不发生。

### B16. logout 返回业务错误时本地已清会话，UI 仍显示已登录 `✅ 已修复`

**修复记录**　设置页持续订阅登录状态。服务端返回业务错误且本地会话已清理时，隐藏退出入口，提示“已在本机退出登录，服务器未确认退出。”并关闭设置页。

**原审查记录**

**位置**：[AuthManager.kt:169-195](../../app/src/main/java/per/goweii/wanandroid/core/auth/AuthManager.kt#L169-L195)、
[SettingViewModel.kt:72-91](../../app/src/main/java/per/goweii/wanandroid/feature/mine/viewmodel/SettingViewModel.kt#L72-L91)

`AuthManager.logout()` 的 `finally` 无条件 `clearSessionInternal(notifyExpired=false)`，
已清 cookieJar/sessionStore 并置 `AuthState.LoggedOut`；但远端返回业务错误时返回值是 `AppResult.Error`。
`SettingViewModel.logout()` 只在 `Success` 时置 `isLoggedIn=false` 并发 `LogoutSuccess`，
Error 只发 toast。设置页 `llLogout` 仍可见、页面不 finish，用户看到错误 toast 却实际已退出。

### B17. Fallback 阅读策略把无手势 JS/meta 跳转当作初始重定向，可改绑文章身份 `✅ 已修复`

**修复记录**　仅在首次加载结束前允许无手势、带 `isRedirect` 标记的主文档重定向更新文章地址。其他跨文档跳转交给 WebActivity，只有匹配已绑定文档的完成回调才能结束初始加载。

**原审查记录**

**位置**：[FallbackReaderNavigationPolicy.kt:49-52](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/FallbackReaderNavigationPolicy.kt#L49-L52)

首次加载完成前，`if (!initialLoadCompleted && !request.hasGesture)` 就 `boundUrl = request.url.trim()`；
没有检查 `request.isRedirect`。Chromium 中 `location.href=...`、meta refresh 等无手势跳转 `isRedirect=false`，
也会被放行并改写身份。之后新 URL 被视为原文章，后续链接不再交给 WebActivity，
标题/收藏身份也随之漂移。类注释明确写的是"服务端重定向"。

### B18. WebActivity 重建后重放 intent 的初始 URL，当前页与历史丢失 `✅ 已修复`

**修复记录**　重建时保留当前 URL、标题和初始文章重定向别名。优先恢复 WebView 前进、后退历史并同步按钮状态。历史缺失、与当前页不符或超过 256 KiB 时，回退到当前 URL 重新加载。

**原审查记录**

**位置**：[WebActivity.kt:122-128](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L122-L128)、
[WebActivity.kt:144-162](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebActivity.kt#L144-L162)

`ViewModel` 会跨 `recreate()` 保留（换肤 / 切语言 / 未声明的 `uiMode` 变化都会重建），
但新 Activity 的 `loadData()` 无条件 `pageHost.loadUrl(initialUrl)`，而不是用 `uiState.currentUrl`；
新 WebView 没有当前页 B 的历史，会从最早 intent 的 A 重新加载。
地址栏/收藏身份与 ViewModel 状态也不一致。ReaderActivity 会从 Content 状态重渲染，
只有 WebActivity 忽略 `uiState.currentUrl`。

### B19. `onPageFinished` 迟到回调的保护只在旧 URL 为初始文章时生效 `✅ 已修复`

**修复记录**　校验完成回调的原始 URL、WebView 实际地址和当前导航目标，接受已确认的服务端重定向。过期回调不再改写页面身份、加载进度或阅读历史，也不会触发引导和滚动。已释放的 WebView 不再向页面推送导航状态。

**原审查记录**

**位置**：[WebViewModel.kt:196-203](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt#L196-L203)

丢弃条件包含 `isInitialArticleUrl(normalized)`。从 B 快速跳 C 时，迟到的 `onPageFinished(B)`
（B 不是初始文章）不会 return，随后把 `currentUrl=currentTitle=...` 覆盖为 B、`isLoading=false`、
`loadProgress=100`，`currentUrlFlow` 也切到 B（收藏/稍后读订阅跟着切）。
项目测试也承认这种迟到回调存在，但只测了旧 URL=初始文章 A。

### B20. WebDialog 只 pause 不 resume：回前台后 WebView 仍暂停 `✅ 已修复`

**修复记录**　`WebDialog` 在 `onPause()` 暂停预览页，在 `onResume()` 恢复仍存活的 WebView。暂停期间新绑定的页面同步暂停，已回收的页面不再参与恢复。弹窗视图销毁时解除分页适配器绑定并释放剩余 WebView。

**原审查记录**

**位置**：[WebDialog.kt:152-155](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/WebDialog.kt#L152-L155)、
[WebDialogPagerAdapter.kt:47-54](../../app/src/main/java/per/goweii/wanandroid/feature/main/adapter/WebDialogPagerAdapter.kt#L47-L54)、
[WebPageHost.kt:224-231](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L224-L231)

`onPause()` 调 `adapter?.pauseAllWeb()`（→ `host.pause()` → `webView.onPause()`），
但 adapter 没有任何 `resumeAllWeb()`，`WebPageHost.resume()` 也没被调用；
也没有 `attachTo(activity)` 之类的生命周期自动恢复。回到 dialog 后 WebView 生命周期不配对。

### B21. 未处理 `onReceivedSslError`：可恢复证书错误时无错误 UI `✅ 已修复`

**修复记录**　`WebViewClient` 新增 `onReceivedSslError`：任何证书错误都先 `handler.cancel()`，不提供 `proceed` 旁路；当前 WebView 再向 `pageLifecycle.onPageError(WebViewClient.ERROR_FAILED_SSL_HANDSHAKE, "SSL 证书校验失败：…", url)` 上报，使错误覆盖层、重试与外部浏览器入口正常显示。新增 Robolectric 回归用例（API 26/34）断言 `cancel`、未 `proceed` 及错误码/描述/URL 回调。

**原审查记录**

**位置**：[WebPageHost.kt:335-363](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L335-L363)

WebViewClient 只覆盖了 `onReceivedError` / `onReceivedHttpError`。证书过期、域名不匹配、自签名等
可恢复 SSL 错误只会回调 `onReceivedSslError`；默认实现 handler.cancel() 后 WebPageHost 不转发任何
`onPageError`，`errorState`/重试/错误覆盖层都不出现。`onPageStarted` 已设 isLoading=true，页面可能停在空白。

### B22. Reader（及 27+ Activity）接管了 `fontScale` 配置变化却不在 `onConfigurationChanged` 重算排版 `✅ 已修复`

**修复记录**　从 `AndroidManifest.xml` 全部 35 个 Activity 的 `configChanges` 中移除 `fontScale`，不再由页面自己吞掉系统字号变化；Activity 由系统按新配置重建，Reader 重建后经 B07 的 `reRenderCurrentContent()` 用新的 `ReaderTypography(readerFontSizeSp, systemFontScale)` 原地重渲染 HTML（无需重新抓取）。

**原审查记录**

**位置**：[AndroidManifest.xml:263](../../app/src/main/AndroidManifest.xml#L263)、
[ReaderActivity.kt:303-306](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L303-L306)

ReaderActivity 的 `configChanges` 含 `fontScale|density`（系统字号改变时 Activity 不重建），
但 ReaderActivity 没有重写 `onConfigurationChanged`；`readerTypography()` 的
`systemFontScale = resources.configuration.fontScale` 只在 `loadData` 时取一次。
改系统字号后已加载的正文仍是旧字号，重进页面才生效。
**补充**：清单中共有 27+ 个 Activity 声明了 `fontScale|density`，除 `ImagePreviewActivity` 外均未覆写 `onConfigurationChanged`；
且即使 `ReaderActivity` 覆写回调，若不联修 B07 仍会被 `loadArticle` 的守卫拦截。

### B24. 首页二楼 `onStop` 无条件关闭（原 P3，核实后上调至 P2） `✅ 已修复`

**修复记录**　删除 `HomeFragment.onStop()` 里无条件的 `binding.dl.open(0)` 与 `resetEntering()`；二楼只在用户主动关闭或收到 `CloseSecondFloor` 时收起。从教程详情 `BookDetailActivity` 返回时二楼保持展开，`BookFragment.onResume()` 的进度刷新也能正常执行。

**原审查记录**

**位置**：[HomeFragment.kt:192-196](../../app/src/main/java/per/goweii/wanandroid/feature/home/fragment/HomeFragment.kt#L192-L196)、
[BookFragment.kt:140-143](../../app/src/main/java/per/goweii/wanandroid/feature/book/fragment/BookFragment.kt#L140-L143)

`HomeFragment.onStop()` 中无条件调用 `binding.dl.open(0)` 关闭二楼抽屉。
从教程二楼点击任意教程进入 `BookDetailActivity` 再返回，必定触发 `HomeFragment.onStop()`，
返回时二楼已被强行合上、直接退回首页信息流，同时也使 `BookFragment.onResume()` 中的
`if (!isHidden) viewModel.refreshProgress()` 沦为不可达代码。

### B30. 开启 Material You 动态取色后，从「我的」页快捷换肤无效 `✅ 已修复`

**修复记录**　`MineFragment.showSkinDialog()` 对齐设置页逻辑：记录 `wasDynamicEnabled`，动态取色开启时列表无选中项，选择任意固定皮肤即 `setDynamicColorEnabled(false)` 并 `SkinManager.select(...)`，`onPostDismiss` 按「皮肤或动态取色有变化」触发 `SkinManager.recreateActivities()`。`refreshSkinBadge()` 动态取色开启时显示「跟随壁纸」，否则显示当前固定皮肤名。

**原审查记录**

**位置**：[MineFragment.kt:199-231](../../app/src/main/java/per/goweii/wanandroid/feature/mine/fragment/MineFragment.kt#L199-L231)、
[SettingActivity.kt:200-231](../../app/src/main/java/per/goweii/wanandroid/feature/mine/activity/SettingActivity.kt#L200-L231)

`SettingActivity.showSkinDialog()` 在用户选择固定皮肤时会先检测并关闭 `SkinManager.setDynamicColorEnabled(false)`；
而 `MineFragment.showSkinDialog()` 漏掉了该逻辑，且 `refreshSkinBadge()` 只展示固定皮肤名而不提示“动态取色”。
当动态取色开启时，在「我的」页切换皮肤虽触发全栈 `recreateActivities()`，但因动态取色优先级更高，界面颜色毫无变化。

### B31. 导航页点击网站项误走 `PREFER_READER` 而非 `forceWeb()` `✅ 已修复`

**修复记录**　`KnowledgeNavigationFragment` 的导航项点击改为 `UrlOpener.with(article).forceWeb().open(requireContext())`，网站/工具入口直接进入 WebActivity，不再先走 Reader 正文提取。

**原审查记录**

**位置**：[KnowledgeNavigationFragment.kt:89](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/KnowledgeNavigationFragment.kt#L89)、
[UrlOpener.kt:25-32](../../app/src/main/java/per/goweii/wanandroid/core/router/UrlOpener.kt#L25-L32)

`KnowledgeNavigationFragment` 的 `naviAdapter` 点击回调直接调用 `UrlOpener.with(article).open(requireContext())`，
而 `UrlOpener.with(article)` 默认声明 `preferReader()`。因此除纯根域名或黑名单域名外，
带路径的导航网站/工具页会先进入 `ReaderActivity` 尝试正文提取再失败降级，违背“导航网站直达网页”的路由策略。

### B32. 广告弹窗倒计时强依赖 `ValueAnimator`，系统 0× 动画下秒关 `✅ 已修复`

**修复记录**　移除 `ValueAnimator` 驱动的关闭计时，改用 `viewLifecycleOwner.lifecycleScope` 内的 `SystemClock.elapsedRealtime()` 循环（每 50ms 刷新进度环）独立计时；`onDestroyView` 取消协程。系统 `ANIMATOR_DURATION_SCALE=0` 不再影响倒计时。新增 Robolectric 回归测试，将动画时长 scale 设为 0 后验证 1 秒时仍显示、3 秒后自动关闭并回调 `onDismiss`。

**原审查记录**

**位置**：[AdvertDialog.kt:154-176](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt#L154-L176)

`startCloseAnimator(durationMs)` 使用 `ValueAnimator` 驱动倒计时并在 `onAnimationEnd` 中直接 `dismissAllowingStateLoss()`。
当用户开启系统“移除动画”（`ANIMATOR_DURATION_SCALE = 0`）时，属性动画瞬间结束并触发 `onAnimationEnd`，
导致全屏活动广告一闪而逝、无法阅读或点击（业务计时不应绑定 UI 属性动画器）。

---

## 4. P3：边界与体验

### B23. 退出前 `flushReadProgress` 的写入挂在 `viewModelScope`，会被销毁取消 `✅ 已修复`

**修复记录**　`flushReadProgress()` 的写盘传入 `surviveCancellation = true`，在 `viewModelScope.launch` 内以 `withContext(NonCancellable)` 执行 `updateReadProgress`，ViewModel 被 clear 后写入仍会完成；普通节流写路径不变。新增 `flushReadProgressSurvivesViewModelScopeCancellation` 用例：挂起 DAO + 取消 `viewModelScope` 后仍需落盘 34%。

**原审查记录**

**位置**：[ReaderActivity.kt:308-324](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderActivity.kt#L308-L324)、
[ReaderViewModel.kt:427-433](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L427-L433)

`onPause/onDestroy` 调 `flushReadProgress()` → `persistProgress()` → `viewModelScope.launch { articleActions.updateReadProgress(...) }`。
`super.onDestroy()` 在非配置变更时会 `getViewModelStore().clear()` 取消该 scope；Room 的 suspend DAO
是可取消的，尚未完成的写入会很可能会被取消。最后一次不到 2% 或不到 1s 节流的进度可能丢失。
`ReaderProgressGuardTest` 用同步 TestDispatcher，观察不到这一竞态。

### B25. 朗读切到无封面文章后仍显示上一条封面 `✅ 已修复`

**修复记录**　`show()` 切换 source 时先释放并清空旧封面（B11 修复中已处理）；`update(source=...)` 再补：cover 变化时同样 dispose 旧请求、清 bitmap 并按需重新加载，覆盖同一 URL 重新投递 `TtsSource`（`equals` 只比较 URL）的路径。切到无封面文章后显示默认图标，不再残留上一条封面。

**原审查记录**

**位置**：[TtsNotification.kt:27-41](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L27-L41)

`show(source)` 只替换 `source`/`update()`，没有清空旧的 `coverBitmap`；新 source 的 cover 为 null 时也不会走
`loadCover()`。`buildNotification` 只要旧 bitmap 未 recycle 就继续用。队列自动切到无封面文章时通知会
长时间显示上一文章的封面。

### B26. WebView IO 线程的 `shouldInterceptRequest` 里同步 `CookieManager.flush()` `✅ 已修复`

**修复记录**　`WanCookieBridge.syncToWebView()` 不再直接 `CookieManager.flush()`，只把 flush 请求 `trySend` 到 `Channel(CONFLATED)`；独立 `Dispatchers.IO` scope 串行执行 `flush()` 并吞掉持久化异常。`shouldInterceptRequest` 回调中只剩 `setCookie` 与一次非阻塞投递，不再阻塞 WebView IO 线程。

**原审查记录**

**位置**：[WanCookieBridge.kt:21-34](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanCookieBridge.kt#L21-L34)、
[WanCookieBridge.kt:85-90](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanCookieBridge.kt#L85-L90)、
[WebPageHost.kt:303-306](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L303-L306)

`SyncInterceptor.intercept`（shouldInterceptRequest 的 WebView IO 线程）→ `syncToWebView` →
循环 `setCookie` 后调用 `cookieManager.flush()`。Android SDK 文档说明 `flush()` 会阻塞调用方并做磁盘 I/O；
`cookieJar.getCookiesFor()` 也可能触发持久化写盘。这是每条主文档/重定向都走的路径。
`WebRequestInterceptor` 的契约本身也说明这个回调不能阻塞。

### B27. HTTP 4xx/5xx 后进度回调又把 `isLoading` 置 true，与错误态冲突 `✅ 已修复`

**修复记录**　`WebViewModel.onProgressChanged` 在 `errorState != null` 时原样返回 state，不再将 `isLoading` / `loadProgress` 改回加载中；下一次 `onPageStarted` 清空 `errorState` 后进度回调恢复正常。新增 `progressCallbacksAfterHttpErrorDoNotRestoreLoadingState` 用例覆盖 404 错误态后的 55% 进度与后续新导航。

**原审查记录**

**位置**：[WebViewModel.kt:233-240](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt#L233-L240)、
[WebViewModel.kt:289-304](../../app/src/main/java/per/goweii/wanandroid/feature/web/WebViewModel.kt#L289-L304)

`onHttpError` 把 `isLoading=false, loadProgress=0` 并设置 errorState；Chrome 继续渲染错误响应时会
发 `onProgressChanged(1..99)`，方法无条件 `isLoading = progress in 1..99`，把 loading 又置 true。
错误覆盖层显示的同时顶部加载进度条又重新出现/走动，直到 onPageFinished。

---

## 5. 验证与未发现问题的部分

### 已执行的验证

- 初始审查基线：`.\gradlew.bat :app:testDebugUnitTest --offline`（206/206 通过）、`:app:lintDebug`（0 error / 65 warning）。
- **B01–B08 修复后验证**：`:app:testDebugUnitTest`（新增 7 项测试，**213 / 213 全部通过**）、`:app:processReleaseMainManifest`（Release 清单合并通过）、`:app:assembleDebug`（构建通过）。
- **B29 修复后验证**（2026-12-31）新增 [3 项 Robolectric 回归测试](../../app/src/test/java/per/goweii/wanandroid/ui/AnimationLifecycleTest.kt)，覆盖关闭动画、控件移出窗口、过渡中断后再次切换。`:app:testDebugUnitTest` **216 / 216 全部通过**，`:app:assembleDebug` 构建通过。
- **B28、B09–B15 修复后验证**（2026-12-31）新增 8 项测试，另扩展消息和积分页用例。`:app:testDebugUnitTest` **224 / 224 全部通过**，`:app:assembleDebug` 和 `:app:processReleaseMainManifest` 均通过。`:app:lintDebug` 报告 0 个错误、65 个警告，数量与审查基线相同。
- **B16–B19 修复后验证**（2026-12-31）`:app:assembleDebug` 成功，`:app:testDebugUnitTest` **235 / 235**、`:web-core:testDebugUnitTest` **19 / 19** 全部通过。新增 11 个测试用例，覆盖退出业务错误、阅读模式导航、页面重建和迟到回调。WebView 历史恢复和旧实例回调测试分别在 Robolectric API 26 和 34 运行。仅 `web-core` 测试进程临时使用 Android Studio 自带的 JBR 25，项目 JDK 配置未改动。尚未进行真机回归。
- **B20 修复后验证**（2026-12-31）`:app:assembleDebug` 成功，`:app:testDebugUnitTest` **237 / 237** 全部通过。新增 `WebDialogLifecycleTest`，在 Robolectric API 26 和 34 验证弹窗暂停与恢复、后台绑定、页面回收和弹窗关闭。尚未进行真机回归。
- **B21–B27 修复后验证**（2026-12-31）`:app:assembleDebug` 成功，`:app:lintDebug` **0 error / 65 warning**（与基线相同，无 SSL/WebView/Cookie 新告警），`:app:testDebugUnitTest` **241 / 241**、`:web-core:testDebugUnitTest` **19 / 19** 全部通过。新增 3 个测试方法（4 个 testcase：WebHistoryTest 的 SSL 用例在 Robolectric API 26 与 34 各运行一次），覆盖 Robolectric `ShadowSslErrorHandler` 的 cancel/非 proceed 及 `onPageError` 反馈、`flushReadProgress` 在 `viewModelScope` 取消后的落盘、以及 HTTP 错误态后的迟到进度回调。B22 通过移除清单中全部 35 处 `fontScale` 配置接管修复（系统重建 + B07 重渲染）。因 Robolectric Android SDK 37 要求 Java 21，项目 Java 编译器目标同步为 Java 21，本机用 Android Studio 自带 JBR 25 运行构建与测试（项目 Gradle JDK 设置未改）。尚未进行真机回归。
- **B30–B32 修复后验证**（2026-12-31）`:app:assembleDebug` 成功，`:app:lintDebug` **0 error / 65 warning**，`:app:testDebugUnitTest` **242 / 242** 全部通过。新增 `AdvertDialogCountdownTest` 在 Robolectric API 34 下把 `ValueAnimator` 时长 scale 设为 0，验证 1 秒后倒计时仍在、3 秒后关闭并回调；其余为皮肤选择与导航路由逻辑修复。尚未进行真机回归。
- 反编译 `play-services-ads-api:25.6.0` 的 `MobileAdsInitProvider` / `zzeu`：
  确认 app ID 为空的 `IllegalStateException` 路径。
- 审查方式：四位只读审查员分别覆盖 web-core、Reader、ViewModel/Repository、工具/权限/TTS/路由；
  原报告 B01–B27 已于 2026-12-30 完成独立逐条源码二次复核（27/27 全部属实，0 误报），
  并校正行号偏移（B02 / B24）、补齐根因与联合修法（B03 / B06 / B07+B08+B22）、调整级别（B03→P0、B24→P2），
  同时增补 B28–B32 共 5 条经源码确认的运行期缺陷。

### 已复核、未发现确定缺陷

- `PageRequestController` 的分页/刷新/取消/cursor 保留逻辑（与重构前逐行对比语义一致）。
- `ExploreViewModel` 新增的 3 分钟内存缓存、180ms 延迟 loading、`itemsPlatform` 状态机：
  TTL、token/platform 校验、刷新失败保内容等与测试一致，未发现确定错误。
- `ArticleCollectRequests` / `ArticleCollectState` 的去重、失败回滚、事件合并。
- `HomeViewModel` 的刷新/加载更多双 Job 与 generation 取消；`UserPageViewModel.loadUser` 的 userId 校验。
- `ExploreFragment` 的 `lastRenderedListPlatform` 滚动位置逻辑。

### 说明

- 尚未在真机或模拟器上执行 UI 回归。建议重点验证 0× 动画下的首页二楼背景，以及换肤、日夜和语言切换过渡中断后再次切换的效果。
- 另需在设备上验证第三方应用唤起、系统朗读引擎、通知授权与账号切换。
