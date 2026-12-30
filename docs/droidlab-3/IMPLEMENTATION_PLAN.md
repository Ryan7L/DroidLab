# 实施计划与回归清单

[交接状态](HANDOFF.md) · [问题证据与原编号](../reviews/CROSS_CHECK.md) · [迁移表](FEATURE_MAP.md) · [组件](COMPONENT_SPEC.md) · [场景](SCENE_DESIGN.md)

本文件描述后续开发顺序。以下修复、样例和设备验收均未执行。先建立可重复的旧版用例，记录现有失败，再按独立改动实现和验证。界面设计可与风险分析并行。整个应用仍用现有 Kotlin / XML / ViewBinding 和单渠道构建。

## 实施次序

| 批次 | 交付范围 | 开始位置与通过标准 | 失败时保留什么 |
| --- | --- | --- | --- |
| 0 入口和发版前检查 | G01–G07、H11、R08 | 先补下表的路由、协议和通知测试。验证图标冷启动、Release 配置与实际安装包 | 保留兼容组件及原协议路径，拒绝无法识别的目标。无有效配置不发版 |
| 1 主题与组件 | M11、N02、H01、H14、G11 | [SettingStore](../../app/src/main/java/per/goweii/wanandroid/core/config/SettingStore.kt)、[SkinManager](../../app/src/main/java/per/goweii/wanandroid/core/theme/SkinManager.kt)、[UiMotion](../../app/src/main/java/per/goweii/wanandroid/ui/motion/UiMotion.kt) 及[组件清单](COMPONENT_SPEC.md)。先验日夜、皮肤、动态色与动效互不覆盖，再替换调用点 | 保留旧键解析与现有控件。新风格值未知时使用灵动，系统禁用优先 |
| 2 核心纵向流程 | P01 → P03 → P04 → P13，P17 → P25 → P26，K02、K05 | 二楼返回与筛选、阅读锚点、推荐广告组合、预览取消及口令结果可走通 | 复杂转场可降为淡换，旧数据与真实业务动作仍可用 |
| 3 内容与浏览 | P02、P05–P12、P14–P16、X04–X10、X16 | 逐项核 H03、H06–H14、R01–R13。站点与正文分流，列表与详情状态一致，网页恢复和分享可取消 | 失败保留原列表、网址和手填内容。正文提取失败走网页回退 |
| 4 账号和工具 | P18–P24、P27–P32、X11–X13、X15 | 验证登录取消、分区直达、设备历史与账号收藏、消息和投稿、设置与关于。补测 P17 全部快捷入口 | 原账号数据、旧入口和已保存偏好不因换 UI 失效 |
| 5 启动和全局流程 | P33、X01–X03、X14、K01–K07 | 在前置修复基础上替换完整启动界面和全部口令容器。分别验证无配置、权限拒绝、取消、外部应用不可用和异常重启 | 每项阻塞任务有确定结束路径，显示失败不阻断后续合法任务 |
| 6 全量回归 | 所有正式视图和任务 | 按[七批稿件](STITCH_PLAN.md#全量出稿归属)逐项核对，补齐所有状态证据、升级与进程恢复 | 确认新入口可用后再移除重复页面。保留可独立回退的变更记录 |

## 路由验收

| 输入与测试 | 当前证据 | 目标行为 |
| --- | --- | --- |
| K02 有效 ID、缺失 ID、重复参数与含需编码字符的参数 | [AppStartupInitializer](../../app/src/main/java/per/goweii/wanandroid/app/startup/AppStartupInitializer.kt#L50)、[RouterMap](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java#L69)、[UserPageActivity](../../app/src/main/java/per/goweii/wanandroid/feature/home/activity/UserPageActivity.kt#L154) | URI 构建按参数编码。单 ID 首次和复用实例均到正确用户。缺失或冲突时明确拒绝，不能落到上一位用户 |
| 外部 wana 且主机为 wanandroid.com | [RouterActivity](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt#L56) 只接 HTTP(S)。[RouterMap](../../app/src/main/java/per/goweii/wanandroid/core/router/RouterMap.java) 列出四条路径 | /main/user_page 校验 id，/mine/setting 进 P24，/mine/about_me 可带 second_floor=true。/main/web 先从兼容样本确认目标 URL 字段，仅打开合法网页。缺样本时记录待确认，避免猜参数或直接加载自定义协议 |
| HTTPS、系统分享、通知 | [RouterActivity](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/RouterActivity.kt)、[TtsNotification](../../app/src/main/java/per/goweii/wanandroid/core/tts/TtsNotification.kt#L121) | 普通 HTTPS 进网页，文本分享预填 P09，通知携带网页或阅读器来源。冷启动、已在前台、连续两条 Intent 分开验，避免重复落地或等待无期限 |
| X01、P24、P30 本地协议 | [WebPageHost](../../web-core/src/main/java/com/crayon/web/browser/WebPageHost.kt#L108) 首次加载即走 [WanNavigationPolicy](../../app/src/main/java/per/goweii/wanandroid/core/web/policy/WanNavigationPolicy.kt) | 给内置固定资源独立加载入口。断网、深色、返回不丢原任务。普通网页或外部传入的 file 地址继续拦截 |
| 同一可提取 URL 从 P11 网站、知识文章、历史、原文分别打开 | [KnowledgeNavigationFragment](../../app/src/main/java/per/goweii/wanandroid/feature/main/fragment/KnowledgeNavigationFragment.kt#L88) 当前使用文章重载 | 网站和原文明确进 P14，文章和历史遵循 [ReaderRoutePolicy](../../app/src/main/java/per/goweii/wanandroid/core/router/ReaderRoutePolicy.kt)。网页专用内容保持浏览能力 |
| 非默认皮肤正常退出后从桌面、分享、外链和通知唤起 | [LauncherIconManager](../../app/src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt#L56) 与 [MainActivity](../../app/src/main/java/per/goweii/wanandroid/feature/main/activity/MainActivity.kt#L467) 存在入口冲突风险 | 五套皮肤各测冷、热启动。核实后让稳定入口始终可达，保留旧组件升级兼容。安装取消及升级成功后复测 |

## 重点验证用例

| 对象 | 操作和预期 | 当前证据等级 |
| --- | --- | --- |
| 发布配置 | 检查实际构建环境的广告应用 ID 是否有效，不输出值。验证混淆版冷启动、反射路径和条件广告。缺失时给出明确构建诊断 | 先前本机 Release 合并清单为空值，未证明发布环境崩溃。默认 R8 规则已配置 |
| 提醒与权限 | Android 13 以上分别授权、拒绝和撤回通知权限。前台播放仍可用。QQ 分别测试已安装、未安装和查询受限 | 当前仅见通知权限检查。包预查询存在误判可能 |
| 生命周期 | 0× 下深拉、关闭、快速换肤、切后台、连续双击。检查 [CropImageView](../../app/src/main/java/per/goweii/wanandroid/ui/widget/CropImageView.java)、[RecreateAnimActivity](../../app/src/main/java/per/goweii/wanandroid/core/theme/recreate/RecreateAnimActivity.kt)、[WebContainer](../../app/src/main/java/per/goweii/wanandroid/ui/widget/WebContainer.java) 的取消、移除监听、截图释放与列表清理 | 代码有风险，未证实栈溢出或永久泄漏 |
| 计时 | [AdvertDialog](../../app/src/main/java/per/goweii/wanandroid/feature/main/dialog/AdvertDialog.kt) 按真实截止时间关闭，[ReadLaterBannerDelegate](../../app/src/main/java/per/goweii/wanandroid/feature/main/delegate/ReadLaterBannerDelegate.kt) 的停留与离场分离。手动关闭与自动到期同帧只完成一次 | 倒计时或任务完成依赖动画结束，需解耦 |
| 主界面 | 从“我的”启用问答后仍选“我的”。隐藏当前问答才回首页。打开 P04 再返回保留 P03。离屏停止自动轮播 | 已有稳定 ID。检查重选逻辑，[HomeFragment](../../app/src/main/java/per/goweii/wanandroid/feature/home/fragment/HomeFragment.kt#L221) 当前会重置抽屉 |
| 阅读 | [ReaderViewModel](../../app/src/main/java/per/goweii/wanandroid/feature/reader/ReaderViewModel.kt#L136) 换肤重新渲染已有内容并恢复会话位置。测试讨论锚点失效、掘金回退恢复、全屏回退、连续渲染异常超过三次后人工重试 | 缓存 HTML 存在复用旧样式风险。恢复机制已有部分实现 |
| 预览 | [ImagePreviewActivity](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/ImagePreviewActivity.kt) 普通重建记住页码，进程丢失按可用单图降级。[CodePreviewActivity](../../app/src/main/java/per/goweii/wanandroid/feature/reader/preview/CodePreviewActivity.kt) 在 32000 字符边界上下测试回退 | 内存载荷有边界。无载荷时能退出并重开 |
| 账号与数据 | 登录后恢复待查看内容，写动作再次确认。切换账号不复用旧收藏。设备级历史和稍后读独立清空。密钥替换不明文回填，旧配置迁移失败不丢原值 | 登录上下文、凭据保护待开发。迁移方案先评估，再处理旧值 |
| 口令与弹层 | 模拟新文本替换、连续点击、登录取消、切后台后返回。K05 只接真实成功结果，K06 分开处理权限、生成与复制 | 当前先关弹窗再执行，目标需要结果面板存活 |
| 适配 | 320dp、390dp、宽屏、字体 100% 和 200%、RTL、横竖屏与分屏变化。检查读屏、触控、系统栏、焦点与返回 | 逐页评估 configChanges，不全量移除系统配置处理 |

## 可复跑的检查

在仓库根目录运行。现有配置按单渠道调用。离线依赖缺失时记录环境问题，不把任务未执行写成测试失败或通过。

```powershell
.\gradlew.bat --offline :app:processReleaseManifest
.\gradlew.bat --offline :app:testDebugUnitTest --tests "*ReaderRoutePolicyTest" --tests "*ApkDownloaderAndRouterTest" --tests "*PasscodeParserAndExecutorTest" --tests "*JuejinPageRecoveryTest" --tests "*HomeViewModelTest" --tests "*CoinStatsCalculatorTest"
.\gradlew.bat --offline :app:testDebugUnitTest :web-core:testDebugUnitTest :refresh-layout-kernel:testDebugUnitTest :refresh-layout-ktx:testDebugUnitTest
```

前次六个测试类共 32 项通过。[证据说明](../reviews/CROSS_CHECK.md)列明覆盖边界。现有测试未验证实际 K02 跳转、内置协议首载和外部深链。后续先补这些用例，再按[设备回归顺序](RESOURCE_AUDIT.md#回归顺序)验证真实页面。设备安装、混淆包启动和云端出图分别记录结果。

## 交付记录

每批一行，定位到可复查的文件、测试或截图。提交前更新[交接入口](HANDOFF.md)的停点。清理旧实现前复核旧路由、可访问入口、升级与失败路径。

| 批次与任务 | 变更或版本 | 环境与命令 | 通过与失败 | 未测与下一步 |
| --- | --- | --- | --- | --- |
| 0 入口与构建 | 未实施 | 待运行 | 待核验 | 先取得旧链接样本并补入口回归 |
