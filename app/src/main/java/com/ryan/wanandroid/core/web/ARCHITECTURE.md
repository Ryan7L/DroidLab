# Web 模块架构文档

> 位置：`com.ryan.wanandroid.common.core.web`
> 最后更新：2026-09-08

## 1. 概述

Web 模块是 WanAndroid 客户端的 WebView 基础设施层，提供：

- **WebView 实例池化**：跨页面复用 WebView，减少创建开销
- **插件化资源拦截**：CSS 注入、JS 注入、阅读模式、资源缓存等以插件形式组合
- **页面生命周期管理**：进度条、标题同步、滚动监听、全屏视频
- **通用缓存框架**：内存 → 磁盘两级缓存，用于 HTML/CSS/图片资源

模块采用 **core/wan 分层架构**：
- **core 层**：通用框架，可跨项目复用
- **wan 层**：WanAndroid 业务实现

---

## 2. 目录结构

```
web/
├── ARCHITECTURE.md
│
├── core/                              ← ★ 通用框架层（可跨项目复用）
│   ├── RequestScope.kt                ← 可取消任务的注册与统一取消
│   ├── WebViewPool.kt                 ← WebView 实例池 + Wrapper 工厂
│   ├── WebViewCallbackManager.kt      ← 所有回调接口的集中定义 + 插件分发器自动接线
│   │
│   ├── model/                         ← 数据模型
│   │   ├── WebRequestContext.kt       ← 统一的请求上下文
│   │   ├── WebResponse.kt            ← 统一的响应抽象（Text/Bytes/Stream）
│   │   └── HitResult.kt              ← 长按命中测试结果的类型安全封装
│   │
│   ├── cache/                         ← 缓存基础设施
│   │   ├── Cache.kt                   ← 通用缓存接口 + TwoLevelCache
│   │   ├── BaseDiskCache.kt           ← DiskLruCache 通用封装
│   │   └── UriExt.kt                  ← URI 扩展函数
│   │
│   ├── plugin/                        ← 插件系统
│   │   ├── WebViewPlugin.kt           ← 插件接口定义
│   │   ├── WebViewPluginDispatcher.kt ← 插件注册与按优先级分发
│   │   └── JsInjectionPlugin.kt       ← JS 注入插件（使用 inject/ 基础设施）
│   │
│   ├── inject/                        ← JS 注入基础设施
│   │   ├── JsInjectionRule.kt         ← 注入规则模型（id/urlRegex/stage/payload）
│   │   ├── JsRuleRepository.kt        ← 规则仓库接口
│   │   ├── JsRuleMatcher.kt           ← 规则匹配器（正则 + frame 范围）
│   │   ├── JsScriptResolver.kt        ← 脚本解析器（内联/远端）
│   │   ├── JsInjectionPlanner.kt      ← 注入计划器（组合 Repository + Matcher + Resolver）
│   │   ├── JsInjectionManager.kt      ← 注入执行器（JsExecutor 接口 + EvaluateJavascriptExecutor）
│   │   ├── TextFetcher.kt             ← 文本抓取器接口
│   │   └── TextTransformer.kt         ← 文本变换器 + HTML 注入工具
│   │
│   ├── network/                       ← 网络基础设施
│   │   └── WebHttpClient.kt           ← 资源抓取专用 OkHttp 客户端
│   │
│   └── view/                          ← 自定义 View
│       ├── WebContainer.kt            ← WebView 容器（双击点赞 + IConsecutiveScroller）
│       └── PoolableWebView.kt        ← 可池化的 WebView（支持 Context 替换）
│
└── wan/                               ← ★ WanAndroid 业务实现层
    ├── WebViewWrapper.kt              ← 业务页面的入口门面（Facade）
    │
    ├── plugin/                        ← 业务插件
    │   ├── ReadingModePlugin.kt       ← 阅读模式插件（intercept 路径）
    │   ├── ResCachePlugin.kt          ← 资源缓存插件（intercept 路径）
    │   └── CodeHighlightPlugin.kt     ← 代码高亮插件（injection 路径，使用 core inject 基础设施）
    │
    ├── cache/                         ← 业务缓存
    │   ├── HtmlCacheManager.kt        ← 文章 HTML 磁盘缓存
    │   ├── ResCacheManager.kt         ← CSS 资源两级缓存
    │   ├── ImageCacheManager.kt       ← 图片缓存（基于 Glide）
    │   └── ReadingModeManager.kt      ← 阅读模式 URL 规则管理
    │
    ├── inject/                        ← 业务注入
    │   └── CssStyleManager.kt         ← 阅读模式 CSS 样式管理
    │
    ├── client/                        ← WebView 回调实现
    │   ├── WanWebViewClient.kt        ← WebViewClient（自动转发生命周期给插件分发器）
    │   └── WanWebChromeClient.kt      ← WebChromeClient（标题/进度条/全屏视频）
    │
    └── network/                       ← 业务网络
        └── HostInterceptUtils.kt      ← URL 域名白名单/黑名单拦截策略
```

---

## 3. 分层原则

### 3.1 Core 层（通用框架）

**不依赖任何 WanAndroid 业务代码**，可直接复制到其他项目使用。

包含：
- 插件系统接口、分发器、JS 注入插件
- JS/CSS 注入基础设施（规则模型、匹配器、计划器、执行器）
- 缓存接口与通用实现
- 数据模型（请求上下文、响应抽象）
- 网络客户端
- WebView 容器、池化、回调管理

### 3.2 Wan 层（业务实现）

**依赖 Core 层**，实现 WanAndroid 特定的业务逻辑。

包含：
- 业务插件（阅读模式、资源缓存、代码高亮）
- 业务缓存（HTML、CSS、图片、阅读模式规则）
- WanAndroid 特定的 WebViewClient/WebChromeClient
- 域名拦截策略（依赖 SettingUtils）
- Cookie 同步逻辑

---

## 4. 插件系统

### 4.1 接口定义

```kotlin
// core/plugin/WebViewPlugin.kt
interface WebViewPlugin {
    val name: String                    // 插件名称
    val priority: Int                   // 越大越先执行
    var enabled: Boolean                // 动态开关

    // ─── intercept 路径：拦截资源请求，返回替换内容 ───
    fun match(ctx: WebRequestContext): Boolean
    fun intercept(ctx: WebRequestContext, scope: RequestScope): WebResponse?

    // ─── injection 路径：页面加载完成后注入 JS/CSS ───
    fun onPageStarted(webView: WebView, url: String) {}
    fun onPageFinished(webView: WebView, url: String) {}

    // ─── 清理 ───
    fun cancel() {}
}
```

**只实现一个接口，不用选路径。重写哪些方法就走哪条路径。**

### 4.2 两条路径

| 路径 | 时机 | 效果 | 适合场景 |
|------|------|------|----------|
| **intercept** | `shouldInterceptRequest`，资源请求阶段 | 原始内容**从未到达** WebView，你完全替换 | 替换页面内容、缓存加速、拦截广告 |
| **injection** | `onPageFinished`，页面加载完成后 | 原始页面**已渲染**，你在它基础上叠加 | 注入高亮、注入统计、注入自定义样式 |

**选择依据：想让原始内容消失 → intercept；想在原始内容上加东西 → injection。**

### 4.3 两条路径可以同时使用

```kotlin
class MyHybridPlugin : WebViewPlugin {
    // intercept 路径：拦截 HTML
    override fun match(...) = url.contains("article")
    override fun intercept(...) = WebResponse(...)    // 替换 HTML

    // injection 路径：追加 JS
    override fun onPageFinished(webView, url) {
        webView.evaluateJavascript("...")             // 再追加 JS
    }
}
```

### 4.4 内置插件

| 插件 | priority | 层级 | 路径 | 职责 |
|------|----------|------|------|------|
| `ReadingModePlugin` | 100 | wan | intercept | 拦截 HTML 页面，注入阅读模式 CSS 后返回 |
| `JsInjectionPlugin` | 90 | core | injection | 在页面生命周期中注入 JS 脚本（框架模板，需实现 JsRuleRepository） |
| `CodeHighlightPlugin` | 70 | wan | injection | 注入 highlight.js 为代码块添加语法高亮 |
| `ResCachePlugin` | 50 | wan | intercept | 缓存 CSS 和图片资源，加速加载 |

### 4.5 JS 注入基础设施（core/inject/）

做 JS 注入的插件应使用 core 层的注入基础设施，不要直接调 `evaluateJavascript`：

```
JsRuleRepository          提供规则（服务端/本地硬编码）
JsRuleMatcher             匹配规则（URL 正则 + frame 范围 + 注入时机）
JsScriptResolver          解析脚本（内联脚本 / 远端 URL → 脚本内容）
JsInjectionPlanner        组合以上三者，输出待执行的脚本列表
JsExecutor                执行脚本（默认 EvaluateJavascriptExecutor）
```

**示例：CodeHighlightPlugin 的组装方式**

```kotlin
class CodeHighlightPlugin : WebViewPlugin {
    private val repository = CodeHighlightRuleRepository()  // 本地硬编码规则
    private val planner = JsInjectionPlanner(
        repository = repository,
        matcher = JsRuleMatcher(),
        resolver = JsScriptResolver(NoOpCache(), TextFetcher { _, _ -> null }),
    )

    override fun onPageFinished(webView: WebView, url: String) {
        val ctx = buildPageContext(url)
        val scripts = planner.plan(ctx, RequestScope(), InjectionStage.PAGE_FINISHED)
        scripts.forEach { EvaluateJavascriptExecutor.execute(webView, it) }
    }
}
```

### 4.6 JsInjectionPlugin 使用方式

`JsInjectionPlugin` 是 core 层提供的 JS 注入插件模板，**需要实现 `JsRuleRepository` 才能使用**。

**用法一：本地硬编码规则**

```kotlin
// 1. 实现 JsRuleRepository
class MyRuleRepository : JsRuleRepository {
    private val rules = listOf(
        JsInjectionRule(
            id = "hide_ads_banner",
            enabled = true,
            priority = 0,
            urlRegex = "https?://.*",               // 匹配所有页面
            frameScope = FrameScope.MAIN_FRAME_ONLY,
            stage = InjectionStage.PAGE_FINISHED,
            payload = JsPayload.Inline("""
                document.querySelectorAll('.ad-banner').forEach(el => el.remove());
            """.trimIndent()),
        ),
        JsInjectionRule(
            id = "dark_scrollbar",
            enabled = true,
            priority = 1,
            urlRegex = ".*blog\\.csdn\\.net.*",     // 只匹配 CSDN
            stage = InjectionStage.DOCUMENT_START,
            payload = JsPayload.Inline("""
                document.documentElement.style.setProperty('color-scheme', 'dark');
            """.trimIndent()),
        ),
    )
    override fun getRules() = rules
    override fun refresh() { /* 硬编码规则，无需刷新 */ }
}

// 2. 组装 JsInjectionPlugin 并注册
val planner = JsInjectionPlanner(
    repository = MyRuleRepository(),
    matcher = JsRuleMatcher(),
    resolver = JsScriptResolver(NoOpCache(), TextFetcher { _, _ -> null }),
)

mPluginDispatcher = WebViewPluginDispatcher().apply {
    register(ReadingModePlugin())
    register(JsInjectionPlugin(planner))   // ← 注册
    register(CodeHighlightPlugin())
    register(ResCachePlugin())
}
```

**用法二：从服务端拉取规则**

```kotlin
// 1. 实现 JsRuleRepository，内部从 API 拉取规则并缓存
class RemoteRuleRepository(private val apiService: WanApi) : JsRuleRepository {
    @Volatile
    private var cachedRules: List<JsInjectionRule> = emptyList()

    override fun getRules() = cachedRules

    override fun refresh() {
        RxRequest.create(apiService.jsInjectionRules)
            .request(object : RxRequest.ResultCallback<List<JsRuleDto>> {
                override fun onSuccess(code: Int, data: List<JsRuleDto>) {
                    cachedRules = data.map { it.toRule() }
                }
                override fun onFailed(code: Int, msg: String) {}
            })
    }
}

// 2. 需要真正的缓存和 fetcher（用于 Remote payload）
val resolver = JsScriptResolver(
    remoteScriptCache = TwoLevelCache(memoryLruCache, diskCache),
    remoteFetcher = TextFetcher { ctx, scope ->
        WebHttpClient.request(ctx.url).stringRespBody()
    },
)

// 3. 组装并注册
val planner = JsInjectionPlanner(
    repository = RemoteRuleRepository(apiService),
    matcher = JsRuleMatcher(),
    resolver = resolver,
)
mPluginDispatcher.register(JsInjectionPlugin(planner))
```

**JsInjectionRule 字段说明：**

| 字段 | 类型 | 说明 | 示例 |
|------|------|------|------|
| `id` | String | 规则唯一标识 | `"hide_ads"` |
| `enabled` | Boolean | 开关 | `true` |
| `priority` | Int | 多条规则排序，越大越先执行 | `0` |
| `urlRegex` | String | 匹配页面 URL 的正则 | `".*csdn\\.net.*"` |
| `frameScope` | FrameScope | `MAIN_FRAME_ONLY` / `SUB_FRAMES_ONLY` / `ALL_FRAMES` | `MAIN_FRAME_ONLY` |
| `stage` | InjectionStage | `DOCUMENT_START` / `DOM_READY` / `PAGE_FINISHED` | `PAGE_FINISHED` |
| `payload` | JsPayload | `Inline("...")` 或 `Remote("https://...")` | `Inline("...")` |
| `version` | String? | 远端脚本的缓存版本号 | `"1.0.0"` |

**CodeHighlightPlugin 的组装方式可作为参考（见 `wan/plugin/CodeHighlightPlugin.kt`）。**

### 4.7 自定义插件示例

```kotlin
// intercept 路径：拦截广告
class AdBlockPlugin : WebViewPlugin {
    override val name = "AdBlock"
    override val priority = 60
    override var enabled = true

    private val adDomains = listOf("ads.example.com", "tracker.example.com")

    override fun match(ctx: WebRequestContext): Boolean {
        val host = ctx.url.toUri().host ?: return false
        return adDomains.any { host.contains(it) }
    }

    override fun intercept(ctx: WebRequestContext, scope: RequestScope): WebResponse {
        // 返回空响应，阻止广告加载
        return WebResponse("text/plain", "utf-8", WebBody.Text(""))
    }
}

// injection 路径：注入自定义脚本
class MyScriptPlugin : WebViewPlugin {
    override val name = "MyScript"
    override val priority = 80
    override var enabled = true

    override fun match(ctx: WebRequestContext) = false
    override fun intercept(ctx: WebRequestContext, scope: RequestScope) = null

    override fun onPageFinished(webView: WebView, url: String) {
        webView.evaluateJavascript("console.log('hello from plugin')", null)
    }
}

// 注册
val dispatcher = WebViewPluginDispatcher().apply {
    register(ReadingModePlugin())
    register(AdBlockPlugin())
    register(CodeHighlightPlugin())
    register(ResCachePlugin())
}
```

### 4.8 优先级建议

| 区间 | 用途 | 说明 |
|------|------|------|
| 100+ | HTML 改写 | 阅读模式等，会截断后续 intercept 插件 |
| 70-99 | 内容注入 | JS/CSS 注入等 |
| 40-69 | 资源缓存 / 广告拦截 | CSS/图片缓存、广告拦截等 |
| 0-39 | 兜底逻辑 | 日志、统计等 |

---

## 5. 插件生命周期自动接线

插件的 `onPageStarted` / `onPageFinished` **无需手动调用**，由 `WanWebViewClient` 自动转发生给 `WebViewPluginDispatcher`。

**接线方式：**

```kotlin
// 1. 创建 dispatcher，注册插件
val dispatcher = WebViewPluginDispatcher().apply {
    register(ReadingModePlugin())
    register(CodeHighlightPlugin())
    register(ResCachePlugin())
}

// 2. 通过 builder 注入 dispatcher，生命周期自动接线
WebViewPool.instance.obtainHolder(activity, container)
    .setPluginDispatcher(dispatcher)    // ← 一行搞定
    .loadUrl(url)
```

**内部链路：**

```
系统回调
  → WanWebViewClient.onPageFinished(view, url)
    → callbacks.onPageLoadCallback?.onPageFinished()        // 业务回调（Activity 设置的）
    → callbacks.pluginDispatcher?.onPageFinished(view, url)  // 插件回调（自动）
      → dispatcher 广播给所有已启用的插件
        → CodeHighlightPlugin.onPageFinished(webView, url)
          → JsInjectionPlanner.plan() → JsExecutor.execute()
```

`intercept` 路径同样自动接线，通过 `setInterceptUrlInterceptor` 桥接到 `dispatcher.intercept()`。

---

## 6. 核心流程

### 6.1 WebView 创建与使用

```
Activity
  │
  ▼
WebViewPool.instance.obtainHolder(activity, container)
  │  内部：从池中取出 PoolableWebView 或新建
  ▼
WebViewWrapper（Builder 配置）
  ├── .setPluginDispatcher(dispatcher)     ← 插件自动接线
  ├── .setOnPageTitleCallback { ... }
  ├── .setOnPageLoadCallback { ... }
  ├── .setUrlHostPolicy { host -> ... }
  ├── .setOnImageLongClick { url -> ... }
  └── .loadUrl(url)
  │
  ▼
WebView 加载页面
  ├── shouldInterceptRequest → dispatcher.intercept() → 插件 intercept 路径
  ├── onPageStarted → dispatcher.onPageStarted() → 插件 injection 路径
  ├── onPageFinished → dispatcher.onPageFinished() → 插件 injection 路径
  └── 用户交互 → 回调分发
  │
  ▼
Activity.onDestroy
  ├── dispatcher.cancel()              ← 清理所有插件
  └── WebViewPool.instance.releaseHolder(wrapper, destroyOrRecycle)
```

### 6.2 插件分发流程

```
                        WebViewPluginDispatcher
                              │
            ┌─────────────────┼─────────────────┐
            │                 │                 │
     intercept 路径    onPageStarted 路径  onPageFinished 路径
            │                 │                 │
    按 priority 顺序    广播给所有插件      广播给所有插件
    返回第一个非 null
```

---

## 7. 依赖关系

### 7.1 分层依赖

```
wan 层 ──依赖──▶ core 层
  │                │
  │                │
  ▼                ▼
业务 API        Android SDK
Glide           OkHttp
RxHttp          DiskLruCache
```

### 7.2 内部依赖

```
WebViewPool (core)
  └── WebViewWrapper (wan)
        ├── WebViewCallbackManager (core)
        │     └── pluginDispatcher → WanWebViewClient 自动调用
        ├── WanWebChromeClient (wan)
        ├── WanWebViewClient (wan)
        ├── PoolableWebView (core)
        └── WebContainer (core)

WebViewPluginDispatcher (core)
  ├── ReadingModePlugin (wan, intercept)
  │     ├── ReadingModeManager (wan)
  │     ├── HtmlCacheManager (wan)
  │     ├── CssStyleManager (wan)
  │     └── WebHttpClient (core)
  ├── JsInjectionPlugin (core, injection)
  │     └── JsInjectionPlanner (core)
  │           ├── JsRuleRepository
  │           ├── JsRuleMatcher
  │           └── JsScriptResolver
  ├── CodeHighlightPlugin (wan, injection)
  │     └── JsInjectionPlanner (core) + 本地硬编码规则
  └── ResCachePlugin (wan, intercept)
        ├── ResCacheManager (wan)
        └── ImageCacheManager (wan)
```

### 7.3 外部依赖

| 依赖 | 层级 | 用途 |
|------|------|------|
| OkHttp 3 | core | 资源抓取（WebHttpClient） |
| DiskLruCache | core | 通用磁盘 LRU 缓存（BaseDiskCache） |
| ConsecutiveScroller | core | 多 View 衔接滚动（WebContainer） |
| Glide 5 | wan | 图片磁盘缓存（ImageCacheManager） |
| RxHttp | wan | 阅读模式规则拉取（ReadingModeManager） |
| AnyLayer | wan | 全屏视频浮层（WanWebChromeClient） |
| highlight.js CDN | wan | 代码高亮（CodeHighlightPlugin，运行时从 CDN 加载） |

---

## 8. 已知限制与后续优化

| 项目 | 说明 |
|------|------|
| `HostInterceptUtils` 硬编码域名 | 140+ 白名单域名硬编码在代码中，建议迁移到远程配置 |
| `ReadingModeManager` 使用 RxHttp | 唯一使用 legacy 网络层的地方，建议迁移到 Coroutines + Retrofit |
| `CssStyleManager` 重复缓存逻辑 | 可复用 `Cache` + `TextFetcher` 抽象 |
| `WebActivity` / `ShareArticleActivity` 未接入插件系统 | 目前只有 ArticleActivity 使用了插件分发器 |
| `CodeHighlightPlugin` 依赖 CDN | 运行时从 cdnjs.cloudflare.com 加载 highlight.js，离线不可用 |
