# Web 模块架构文档

> 位置：`com.ryan.devdroid.common.core.web`
> 最后更新：2026-09-07

## 1. 概述

Web 模块是 WanAndroid 客户端的 WebView 基础设施层，提供：

- **WebView 实例池化**：跨页面复用 WebView，减少创建开销
- **插件化资源拦截**：CSS 注入、JS 注入、阅读模式、资源缓存等以插件形式组合
- **页面生命周期管理**：进度条、标题同步、滚动监听、全屏视频
- **通用缓存框架**：内存 → 磁盘两级缓存，用于 HTML/CSS/图片资源

模块共 **34 个文件**，按职责分为 10 个子包。

---

## 2. 目录结构

```
web/
├── WebViewWrapper.kt              ← 业务页面的入口门面（Facade）
├── WebViewPool.kt                 ← WebView 实例池 + Wrapper 工厂
├── WebViewCallbackManager.kt      ← 所有回调接口的集中定义
├── HitResult.kt                   ← 长按命中测试结果的类型安全封装
├── HostInterceptUtils.kt          ← URL 域名白名单/黑名单拦截策略
│
├── plugin/                        ← ★ 插件系统（核心扩展点）
│   ├── WebViewPlugin.kt           ← 插件接口定义
│   ├── WebViewPluginDispatcher.kt ← 插件注册与按优先级分发
│   ├── ReadingModePlugin.kt       ← 阅读模式插件（HTML 改写 + CSS 注入）
│   ├── JsInjectionPlugin.kt       ← JS 脚本注入插件（页面生命周期钩子）
│   └── ResCachePlugin.kt          ← 静态资源缓存插件（CSS + 图片）
│
├── client/                        ← WebView 回调实现
│   ├── WanWebChromeClient.kt      ← WebChromeClient（标题/进度条/全屏视频）
│   └── WanWebViewClient.kt       ← WebViewClient（URL 拦截/资源拦截）
│
├── model/                         ← 数据模型
│   ├── WebRequestContext.kt       ← 统一的请求上下文
│   └── WebResponse.kt            ← 统一的响应抽象（Text/Bytes/Stream）
│
├── dispatch/                      ← 请求作用域管理
│   └── RequestScope.kt           ← 可取消任务的注册与统一取消
│
├── cache/                         ← 缓存层
│   ├── Cache.kt                   ← 通用缓存接口 + TwoLevelCache
│   ├── BaseDiskCache.kt           ← DiskLruCache 通用封装
│   ├── HtmlCacheManager.kt       ← 文章 HTML 磁盘缓存
│   ├── ResCacheManager.kt        ← CSS 资源两级缓存（内存 + 磁盘）
│   ├── ImageCacheManager.kt      ← 图片缓存（基于 Glide 磁盘缓存）
│   ├── ReadingModeManager.kt     ← 阅读模式 URL 规则管理（服务端配置）
│   └── UriExt.kt                  ← URI 扩展函数
│
├── fetch/                         ← 数据获取抽象
│   └── TextFetcher.kt            ← 文本抓取器 + 带缓存的文本来源
│
├── transform/                     ← 内容变换
│   └── TextTransformer.kt        ← 文本变换器 + HTML 注入工具
│
├── inject/                        ← JS 注入系统
│   ├── JsInjectionRule.kt        ← 注入规则模型（服务端下发）
│   ├── JsRuleRepository.kt       ← 规则仓库接口
│   ├── JsRuleMatcher.kt          ← 规则匹配器（正则 + frame 范围）
│   ├── JsScriptResolver.kt       ← 脚本解析器（内联/远端）
│   ├── JsInjectionPlanner.kt     ← 注入计划器（过滤 + 排序）
│   └── JsInjectionManager.kt     ← 注入执行器（evaluateJavascript）
│
├── css/                           ← CSS 管理
│   └── CssStyleManager.kt        ← CSS 样式管理（三级缓存 + HTML 注入）
│
├── interceptor/                   ← 网络层
│   └── WebHttpClient.kt          ← 资源抓取专用 OkHttp 客户端
│
└── view/                          ← 自定义 View
    ├── WebContainer.kt            ← WebView 容器（双击点赞 + IConsecutiveScroller）
    └── PoolableWebView.kt        ← 可池化的 WebView（支持 Context 替换）
```

---

## 3. 核心流程

### 3.1 WebView 创建与使用

```
Activity
  │
  ▼
WebViewPool.instance.obtainHolder(activity, container)
  │  内部：从池中取出 PoolableWebView 或新建
  ▼
WebViewWrapper（Builder 配置）
  ├── .setOnPageTitleCallback { ... }
  ├── .setOnPageLoadCallback { ... }
  ├── .setUrlHostPolicy { host -> ... }
  ├── .setOnImageLongClick { url -> ... }
  └── .loadUrl(url)
  │
  ▼
WebView 加载页面
  ├── WanWebViewClient.shouldInterceptRequest → 插件分发器
  ├── WanWebChromeClient.onProgressChanged → 进度条 UI
  └── 用户交互 → 回调分发
  │
  ▼
Activity.onDestroy
  └── WebViewPool.instance.releaseHolder(wrapper, destroyOrRecycle)
```

### 3.2 插件拦截流程

```
WebView 发起资源请求
  │
  ▼
WanWebViewClient.shouldInterceptRequest
  │
  ▼
WebViewPluginDispatcher.intercept(requestContext)
  │
  ├── ReadingModePlugin (priority=100)
  │   ├── match: URL 是否命中阅读模式规则？
  │   └── intercept: 获取 HTML → 注入 CSS → 返回 WebResponse
  │
  ├── JsInjectionPlugin (priority=90)
  │   └── 不拦截资源请求（只在 onPageStarted/Finished 注入脚本）
  │
  └── ResCachePlugin (priority=50)
      ├── match: 是否为 CSS 或图片资源？
      └── intercept: 从缓存获取 → 返回 WebResponse
  │
  ▼
WebResponse → AndroidWebResourceResponseWriter.write → WebResourceResponse
  │
  ▼
返回给 WebView（替代原始网络请求）
```

---

## 4. 插件系统

### 4.1 接口定义

```kotlin
interface WebViewPlugin {
    val name: String                    // 插件名称
    val priority: Int                   // 越大越先执行
    var enabled: Boolean                // 动态开关

    fun match(ctx: WebRequestContext): Boolean    // 是否处理该请求
    fun intercept(ctx: WebRequestContext, scope: RequestScope): WebResponse?
    fun onPageStarted(webView: WebView, url: String) {}   // 可选钩子
    fun onPageFinished(webView: WebView, url: String) {}   // 可选钩子
    fun cancel() {}                                        // 清理资源
}
```

### 4.2 内置插件

| 插件 | priority | 职责 | 触发时机 |
|------|----------|------|----------|
| `ReadingModePlugin` | 100 | 拦截 HTML 页面，注入阅读模式 CSS | shouldInterceptRequest |
| `JsInjectionPlugin` | 90 | 在页面生命周期中注入 JS 脚本 | onPageStarted / onPageFinished |
| `ResCachePlugin` | 50 | 缓存 CSS 和图片资源 | shouldInterceptRequest |

### 4.3 自定义插件

```kotlin
class MyCustomPlugin : WebViewPlugin {
    override val name = "MyCustom"
    override val priority = 80
    override var enabled = true

    override fun match(ctx: WebRequestContext): Boolean {
        return ctx.url.contains("example.com")
    }

    override fun intercept(ctx: WebRequestContext, scope: RequestScope): WebResponse? {
        // 返回自定义响应，或 null 表示不处理
        return null
    }
}

// 注册
val dispatcher = WebViewPluginDispatcher().apply {
    register(ReadingModePlugin())
    register(MyCustomPlugin())
    register(ResCachePlugin())
}
```

### 4.4 优先级建议

| 区间 | 用途 | 说明 |
|------|------|------|
| 100+ | HTML 改写 | 阅读模式等，会截断后续插件 |
| 70-99 | 内容注入 | CSS/JS 注入等 |
| 40-69 | 资源缓存 | CSS/图片等静态资源 |
| 0-39 | 兜底逻辑 | 日志、统计等 |

---

## 5. WebViewWrapper API 速查

### 5.1 导航操作

| 方法 | 说明 |
|------|------|
| `loadUrl(url)` | 加载指定 URL |
| `goBack()` / `goForward()` | 前进/后退 |
| `reload()` | 刷新当前页面 |
| `stopLoading()` | 停止加载 |
| `goTop()` | JS 平滑滚动到页面顶部 |
| `scrollToKeywords(keywords)` | JS 滚动到包含关键字的段落 |

### 5.2 页面信息

| 属性/方法 | 说明 |
|-----------|------|
| `url` | 当前页面 URL |
| `title` | 当前页面标题 |
| `percent` | 滚动百分比 (0.0 ~ 1.0) |
| `userAgent` | WebView 的 User-Agent |
| `canGoBack` / `canGoForward` | 是否可前进/后退 |
| `getShareInfo(callback)` | JS 提取分享信息（标题/描述/封面图） |

### 5.3 Builder 配置

| 方法 | 说明 |
|------|------|
| `setOnPageTitleCallback` | 页面标题变化回调 |
| `setOnPageLoadCallback` | 页面加载开始/完成回调 |
| `setOnPageProgressCallback` | 加载进度回调 |
| `setOnPageScrollChangeListener` | 滚动进度回调 (0.0~1.0) |
| `setOnPageScrollEndListener` | 滚动到底部回调 |
| `setOnHistoryUpdateCallback` | 浏览历史变化回调 |
| `setOverrideUrlInterceptor` | URL 跳转拦截（shouldOverrideUrlLoading） |
| `setInterceptUrlInterceptor` | 资源请求拦截（shouldInterceptRequest，建议用插件替代） |
| `setLoadCacheElseNetwork` | 缓存策略 |
| `setAllowOpenOtherApp` | 是否允许打开外部应用 |
| `setAllowOpenDownload` | 是否允许触发下载 |
| `setAllowRedirect` | 是否允许非用户触发的重定向 |
| `setUrlHostPolicy` | 域名白/黑名单策略注入 |
| `setOnImageLongClick` | 图片长按事件回调注入 |

---

## 6. WebContainer 与 IConsecutiveScroller

`WebContainer` 是承载 WebView 的自定义 FrameLayout，提供两个附加能力：

1. **双击点赞动画**：识别双击手势，在点击位置播放心形飘动动画
2. **IConsecutiveScroller 接口**：配合 ConsecutiveScroller 库，让 WebView 与底部广告视图等可滚动 View 在同一界面实现衔接滚动

`IConsecutiveScroller` 的实现确保外部连续滚动容器能正确识别 WebView 的滚动状态（是否可滚动、滚动范围/偏移/可视区域），从而实现"多个可滚动 View 在同一个页面里无缝衔接"的效果。

---

## 7. 依赖关系

### 7.1 内部依赖

```
WebViewWrapper
  ├── WebViewCallbackManager（回调管理）
  ├── WanWebChromeClient（ChromeClient 实现）
  ├── WanWebViewClient（ViewClient 实现）
  ├── PoolableWebView（WebView 实例）
  └── WebContainer（容器 View）

WebViewPluginDispatcher
  ├── ReadingModePlugin → ReadingModeManager, HtmlCacheManager, CssStyleManager, WebHttpClient
  ├── JsInjectionPlugin → JsInjectionPlanner → JsRuleRepository, JsRuleMatcher, JsScriptResolver
  └── ResCachePlugin → ResCacheManager, ImageCacheManager
```

### 7.2 外部依赖

| 依赖 | 用途 |
|------|------|
| OkHttp 3 | 资源抓取（WebHttpClient） |
| Glide 5 | 图片磁盘缓存（ImageCacheManager） |
| DiskLruCache | 通用磁盘 LRU 缓存（BaseDiskCache） |
| ConsecutiveScroller | 多 View 衔接滚动（WebContainer） |
| HeartView | 点赞心形动画（WebContainer） |
| MaterialProgressBar | 进度条控件（WebViewWrapper） |
| AnyLayer | 全屏视频浮层（WanWebChromeClient） |
| AndroidX WebKit | 深色模式兼容（WebViewWrapper） |

---

## 8. 已知限制与后续优化

| 项目 | 说明 |
|------|------|
| `HostInterceptUtils` 硬编码域名 | 140+ 白名单域名硬编码在代码中，建议迁移到远程配置 |
| `ReadingModeManager` 使用 RxHttp | 唯一使用 legacy 网络层的地方，建议迁移到 Coroutines + Retrofit |
| `WebHttpClient` 硬编码 DeveloperHostInterceptor | 建议改为构造参数注入 |
| `CssStyleManager` 重复缓存逻辑 | 可复用 `Cache` + `TextFetcher` 抽象 |
| `WebActivity` / `ShareArticleActivity` 未接入插件系统 | 目前只有 ArticleActivity 使用了插件分发器 |
