package com.ryan.devdroid.common.core.web

import android.webkit.WebResourceResponse
import android.webkit.WebView
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException


// =============================================================================================
// 1) Request/Response：WebView 回调参数的统一封装
// =============================================================================================

/**
 * WebView 资源请求上下文。
 *
 * 为什么要封装：
 * - shouldInterceptRequest 的入参在旧接口里拆散成 url/headers/method，后续增加字段（例如 isMainFrame）
 *   会不断改接口；
 * - 统一为一个 Context 后，各层模块（Matcher/Handler/Fetcher/Transformer）都只依赖这一份结构。
 */
data class WebRequestContext(
    /** 当前 WebView 的页面 URL（可能为空，例如刚创建 WebView 未 loadUrl 之前）。 */
    val pageUrl: String?,
    /** 本次资源请求的 URL（绝大多数逻辑以它为准）。 */
    val url: String,
    /** HTTP 方法（例如 GET/POST；WebView 资源请求通常是 GET）。 */
    val method: String?,
    /** 请求头（可能为空）。 */
    val requestHeaders: Map<String, String>?,
    /** User-Agent（由 WebHolder/WebSettings 获取，可能为空）。 */
    val userAgent: String?,
    /**
     * 是否主 Frame（主文档）。
     *
     * - true：主页面 document 请求；
     * - false：iframe、图片、css、js、xhr 等子资源（具体依 WebView 内核而定）。
     */
    val isMainFrame: Boolean,
) {
    /** 本次请求所在的 frame 类型，给规则层声明“frame 范围”用。 */
    val frameType: FrameType = if (isMainFrame) FrameType.MAIN else FrameType.SUB
}

/** Frame 类型：主 Frame 或子 Frame。 */
enum class FrameType { MAIN, SUB }

/**
 * 规则声明的“frame 范围”。
 *
 * 典型用法：
 * - 主文档改写（例如注入脚本到 HTML）：用 [MAIN_FRAME_ONLY]
 * - 广告 iframe 拦截：用 [SUB_FRAMES_ONLY]
 * - 全量注入或资源缓存：用 [ALL_FRAMES]
 */
enum class FrameScope {
    MAIN_FRAME_ONLY, SUB_FRAMES_ONLY, ALL_FRAMES;
}

/**
 * 统一的 Web 响应描述（独立于 Android WebResourceResponse）。
 *
 * 设计目的：
 * - 让 Handler/Transformer/Fetcher 只关心“内容是什么”，而不是关心 Android 类；
 * - 最终在 WebView 层（适配器）再把它转换为 [WebResourceResponse]。
 */
data class WebResponse(
    val mimeType: String,
    val encoding: String? = "utf-8",
    val body: WebBody,
    val responseHeaders: Map<String, String>? = null,
) {
    /** 将响应体转成 InputStream，便于适配 WebResourceResponse。 */
    fun toInputStream(): InputStream = body.toInputStream(encoding)
}

/**
 * 响应体抽象：支持文本/二进制/流。
 *
 * - 文本：便于 Transformer 做字符串改写；
 * - 二进制：图片等资源；
 * - 流：你也可以直接把网络流/文件流传进来（注意调用方需保证 stream 生命周期正确）。
 */
sealed interface WebBody {
    fun toInputStream(encoding: String?): InputStream
    
    data class Text(val value: String) : WebBody {
        override fun toInputStream(encoding: String?): InputStream {
            val charset = runCatching { charset(encoding ?: "utf-8") }.getOrDefault(Charsets.UTF_8)
            return ByteArrayInputStream(value.toByteArray(charset))
        }
    }
    
    data class Bytes(val value: ByteArray) : WebBody {
        override fun toInputStream(encoding: String?): InputStream = ByteArrayInputStream(value)
    }
    
    data class Stream(val value: InputStream) : WebBody {
        override fun toInputStream(encoding: String?): InputStream = value
    }
}

/**
 * Android 适配器：将 [WebResponse] 转换为 [WebResourceResponse]。
 *
 * 说明：
 * - 如果你希望“基类完全不依赖 Android”，可以把这个对象移动到 android 专用包里；
 * - 目前为了你直接落地，放在同一文件中，且只有这一处依赖 android.webkit.*。
 */
object AndroidWebResourceResponseWriter {
    fun write(resp: WebResponse): WebResourceResponse {
        return WebResourceResponse(resp.mimeType, resp.encoding, resp.toInputStream()).apply {
            resp.responseHeaders?.let { responseHeaders = it }
        }
    }
}

// =============================================================================================
// 2) 可取消的 RequestScope：统一追踪网络 Call / 协程 Job 等
// =============================================================================================

/**
 * 表示一个可取消的任务。
 *
 * 统一成接口的原因：
 * - OkHttp Call、协程 Job、Future 等都有自己的 cancel 形态；
 * - 基类只需要统一调用 cancel，不依赖具体实现。
 */
fun interface Cancelable {
    fun cancel()
}

/**
 * 单次页面生命周期的“拦截请求作用域”。
 *
 * 你可以把它理解成：“这个 WebView 页面在 shouldInterceptRequest 里发起的所有后台工作”
 * 的登记处。页面离开时调用 [cancelAll]，即可尽量阻止剩余网络/IO 继续占用资源。
 *
 * 线程安全：
 * - shouldInterceptRequest 可能并发触发，因此内部使用并发安全的容器。
 */
class RequestScope {
    private val cancelables = CopyOnWriteArrayList<Cancelable>()
    
    /**
     * 登记一个可取消任务。
     *
     * 约定：
     * - 由创建该任务的一方登记（例如 Fetcher 创建了 OkHttp Call，就登记 call.cancel()）；
     * - 任务正常结束后无需主动 remove；cancelAll 也会是幂等调用（多 cancel 一次也没关系）。
     */
    fun register(cancelable: Cancelable) {
        cancelables.add(cancelable)
    }
    
    /** 取消并清空所有登记任务。 */
    fun cancelAll() {
        cancelables.forEach { runCatching { it.cancel() } }
        cancelables.clear()
    }
}

// =============================================================================================
// 3) Handler + Dispatcher：拦截编排骨架
// =============================================================================================
/**
 * 拦截处理器：负责一个独立的“用例”。
 * 示例（不在本文件实现）：
 * - CSS 资源缓存 (handler：match *.css) → 从 cache/net 取内容 → 返回 text/css WebResponse
 * - 图片缓存 handler：match 图片后缀 → 从 glide/disk 拿流 → 返回 (image/ * WebResponse)
 * - HTML 改写 handler：match 主文档 → fetch html → transformer 链改写 → 返回 text/html
 */

interface WebRequestHandler {
    /**
     * 优先级：越大越先执行。
     *
     * 建议区间（仅建议）：
     * - 100+：主文档改写（会截断下游处理）
     * - 50：静态资源缓存
     * - 0：兜底或低优先级逻辑
     */
    val priority: Int get() = 0
    
    /** 是否命中本 handler 的处理范围（不要在 match 内做网络/IO）。 */
    fun match(ctx: WebRequestContext): Boolean
    
    /**
     * 执行处理并返回响应；返回 null 表示“我不处理，交给下一个 handler / WebView 自己加载”。
     *
     * 注意：
     * - shouldInterceptRequest 是同步返回契约，因此 handle 必须同步完成；
     * - 请避免在这里做长耗时操作；如果网络不可避免，必须设置超时并可取消。
     */
    fun handle(ctx: WebRequestContext, scope: RequestScope): WebResponse?
    
    /**
     * 页面离开时的清理（可选）。
     *
     * 如果你的 handler 还维护了额外的资源（例如线程池/订阅等），可以在这里释放。
     * 大多数情况下只需要依赖 [RequestScope.cancelAll] 即可。
     */
    fun cancel() {}
}

/**
 * 拦截分发器：WebView shouldInterceptRequest 的唯一入口。
 *
 * 职责：
 * - 按优先级串行尝试 handler；
 * - 统一 try-catch：任何异常都不应影响页面加载，异常即视为未命中（返回 null）；
 * - 持有一个页面级别的 [RequestScope]，统一 cancel。
 */
class InterceptDispatcher(
    handlers: List<WebRequestHandler>,
) {
    private val scope = RequestScope()
    private val sortedHandlers = handlers.sortedByDescending { it.priority }
    
    fun intercept(ctx: WebRequestContext): WebResponse? {
        for (handler in sortedHandlers) {
            if (!handler.match(ctx)) continue
            val resp = runCatching { handler.handle(ctx, scope) }.getOrNull()
            if (resp != null) return resp
        }
        return null
    }
    
    fun cancel() {
        scope.cancelAll()
        sortedHandlers.forEach { runCatching { it.cancel() } }
    }
}

// =============================================================================================
// 4) Cache：通用缓存抽象（可组合），用于 HTML/CSS/JS 脚本等文本资源
// =============================================================================================

/**
 * 通用缓存接口。
 *
 * 约定：
 * - get/put 必须是线程安全的（shouldInterceptRequest 并发触发）；
 * - key 建议使用 URL 或规则 ID + 版本号等稳定标识；
 * - 失败返回 null，不抛异常给上层（上层会兜底放行或走网络）。
 */
interface Cache<K, V> {
    fun get(key: K): V?
    fun put(key: K, value: V)
    fun invalidate(key: K) {}
    fun clear() {}
}

/**
 * 两级缓存：Memory → Disk。
 *
 * 用途：
 * - CSS 文本缓存（ResCacheManager 现有模式）；
 * - JS 远端脚本内容缓存（按 url 或 ruleId/version 缓存）。
 */
class TwoLevelCache<K, V>(
    private val memory: Cache<K, V>,
    private val disk: Cache<K, V>,
) : Cache<K, V> {
    override fun get(key: K): V? = memory.get(key) ?: disk.get(key)?.also { memory.put(key, it) }
    override fun put(key: K, value: V) {
        memory.put(key, value)
        disk.put(key, value)
    }
    
    override fun invalidate(key: K) {
        memory.invalidate(key)
        disk.invalidate(key)
    }
    
    override fun clear() {
        memory.clear()
        disk.clear()
    }
}

// =============================================================================================
// 5) Fetcher / Source：数据获取抽象（网络/本地），Source 负责“缓存 + 回源”的编排
// =============================================================================================

/**
 * 文本抓取器：只负责“拿原始文本”，不负责缓存。
 *
 * - 若你用 OkHttp：在 fetch 里创建 Call，并登记到 [RequestScope]；
 * - 超时策略由实现负责；
 * - 失败返回 null。
 */
fun interface TextFetcher {
    fun fetch(ctx: WebRequestContext, scope: RequestScope): String?
}

/**
 * 文本来源：负责对外提供“可用的文本”，通常会组合 Cache + Fetcher。
 */
fun interface TextSource {
    fun get(ctx: WebRequestContext, scope: RequestScope): String?
}

/**
 * 带缓存的文本来源：Cache miss 才回源 fetch，并将结果写回 cache。
 *
 * 注意：
 * - 这是“通用形态”，HTML/CSS/远端 JS 都可以用；
 * - key 默认用 ctx.url，若你需要按 ruleId+version 缓存，可自行包装 ctx.url 或传自定义 keyer。
 */
class CachedTextSource(
    private val cache: Cache<String, String>,
    private val fetcher: TextFetcher,
    private val keyer: (WebRequestContext) -> String = { it.url },
) : TextSource {
    override fun get(ctx: WebRequestContext, scope: RequestScope): String? {
        val key = keyer(ctx)
        cache.get(key)?.let { return it }
        val text = fetcher.fetch(ctx, scope) ?: return null
        cache.put(key, text)
        return text
    }
}

// =============================================================================================
// 6) Transformer：内容变换管线（CSS/JS 注入都属于这一层）
// =============================================================================================

/**
 * 纯文本 Transformer：把一个文本变成另一个文本。
 *
 * 约定：
 * - 尽量保持“纯函数”特性：只改写输入字符串，不做网络/IO；
 * - 依赖外部配置/缓存时，通过构造参数注入 Provider（例如 cssProvider/jsProvider）。
 */
fun interface TextTransformer {
    fun transform(input: String, ctx: WebRequestContext): String
}

/**
 * HTML 注入/改写 Transformer 的语义别名（本质就是 [TextTransformer]）。
 *
 * 用别名是为了让调用方更清楚“这里处理的是 HTML，而不是任意文本”。
 */
typealias HtmlTransformer = TextTransformer

/**
 * HTML 注入工具：提供“把脚本/CSS 注入 head/body”的通用能力。
 *
 * 说明：
 * - 这里不使用复杂 HTML 解析器，原因是 shouldInterceptRequest 链路要尽量轻量；
 * - 注入策略是“尽可能注入、否则原样返回”，永不抛异常；
 * - 若页面是极端非标准 HTML（缺 head/body），注入会退化为不做处理。
 */
object HtmlInjectUtils {
    private val headClosePattern = Pattern.compile("</head\\s*>", Pattern.CASE_INSENSITIVE)
    private val bodyClosePattern = Pattern.compile("</body\\s*>", Pattern.CASE_INSENSITIVE)
    
    /**
     * 将脚本注入到 </head> 之前；如果没有 head，则尝试 </body>；都没有则原样返回。
     *
     * @param html 原始 HTML
     * @param rawScriptJs 原始 JS（不包裹 <script> 标签）
     */
    fun injectScriptIntoHeadOrBody(html: String, rawScriptJs: String): String {
        val snippet = buildString {
            append("\n<script>\n")
            append(rawScriptJs)
            append("\n</script>\n")
        }
        return injectBeforeClosingTag(html, headClosePattern, snippet) ?: injectBeforeClosingTag(
            html, bodyClosePattern, snippet
        ) ?: html
    }
    
    /**
     * 将 CSS 注入到 </head> 之前；如果没有 head，则原样返回。
     *
     * @param html 原始 HTML
     * @param rawCss 原始 CSS（不包裹 <style> 标签）
     */
    fun injectStyleIntoHead(html: String, rawCss: String): String {
        val snippet = buildString {
            append("\n<style>\n")
            append(rawCss)
            append("\n</style>\n")
        }
        return injectBeforeClosingTag(html, headClosePattern, snippet) ?: html
    }
    
    /**
     * 把 snippet 注入到指定“结束标签”之前。
     *
     * 为什么用 Pattern：
     * - 兼容大小写、空格形态（</head> / </HEAD > 等）；
     * - 避免手写 indexOf + 多种边界条件处理。
     *
     * 返回 null 表示未找到目标结束标签。
     */
    private fun injectBeforeClosingTag(
        html: String, closeTagPattern: Pattern, snippet: String
    ): String? {
        return try {
            val m = closeTagPattern.matcher(html)
            if (!m.find()) return null
            val start = m.start()
            buildString(html.length + snippet.length) {
                append(html, 0, start)
                append(snippet)
                append(html, start, html.length)
            }
        } catch (_: Exception) {
            null
        }
    }
}

// =============================================================================================
// 7) JS 注入体系：规则支持“frame 范围”，配置来自服务端
// =============================================================================================

/**
 * JS 注入的时机（运行时注入用）。
 *
 * 说明：
 * - WebView 没有真正意义上的 document_start 钩子，这里的 DOCUMENT_START 代表“尽早尝试”，
 *   通常在 onPageStarted 或者资源首批加载阶段触发；
 * - 需要更强的 document_start 语义时，未来可以扩展到 WebViewCompat/WebMessage 等方案。
 */
enum class InjectionStage {
    DOCUMENT_START, DOM_READY, PAGE_FINISHED,
}

/**
 * 服务端下发的 JS 注入规则（通用模型）。
 *
 * 你可以把它直接映射为后端 JSON 字段：
 * - id：规则唯一标识
 * - enabled：是否开启
 * - priority：优先级（用于多个规则排序）
 * - urlRegex：命中 url 的正则（服务端下发字符串）
 * - frameScope：命中 frame 范围（主 frame / 子 frame / 全部）
 * - stage：注入时机
 * - payload：脚本载荷（内联脚本 / 远端脚本 url）
 * - version：用于缓存与灰度控制（脚本更新时变更 version，客户端即可自动重新拉取）
 */
data class JsInjectionRule(
    val id: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val urlRegex: String,
    val frameScope: FrameScope = FrameScope.ALL_FRAMES,
    val stage: InjectionStage = InjectionStage.PAGE_FINISHED,
    val payload: JsPayload,
    val version: String? = null,
)

/** JS 载荷：内联脚本或远端脚本地址。 */
sealed interface JsPayload {
    data class Inline(val script: String) : JsPayload
    
    /**
     * 远端脚本。
     *
     * 说明：
     * - 建议服务端静态托管，配合 version 做缓存；客户端会通过 [JsScriptResolver] 做缓存与回源；
     * - 如果你还需要 headers（例如鉴权），可以把 headers 字段加到这里。
     */
    data class Remote(val url: String) : JsPayload
}

/**
 * JS 规则仓库：负责从服务端获取规则，并提供给注入引擎读取。
 *
 * 重要约束：
 * - shouldInterceptRequest/页面回调可能在多个线程读规则，因此仓库的读操作应是线程安全的；
 * - refresh() 可以异步执行，但 getRules() 必须随时可读（返回上次成功缓存的结果）。
 */
interface JsRuleRepository {
    /** 返回当前可用规则（通常是内存缓存）。失败时返回空列表，不抛异常。 */
    fun getRules(): List<JsInjectionRule>
    
    /**
     * 主动刷新规则（通常从服务端拉取）。
     *
     * - 可以在 App 启动、进入 Web 页、或定时触发；
     * - 是否阻塞由实现决定；建议异步并在成功后更新内存缓存。
     */
    fun refresh()
}

/**
 * JS 规则匹配器：负责“编译正则 + frameScope 判断 + stage 判断”。
 *
 * 说明：
 * - 正则来自服务端，必须做异常保护；
 * - 编译后的 Pattern 要缓存，因为 match 会高频调用。
 */
class JsRuleMatcher {
    private val compiledCache = ConcurrentHashMap<String, Pattern>()
    
    fun matches(rule: JsInjectionRule, ctx: WebRequestContext, stage: InjectionStage): Boolean {
        if (!rule.enabled) return false
        if (rule.stage != stage) return false
        if (!matchesFrameScope(rule.frameScope, ctx.frameType)) return false
        val pattern = compile(rule.urlRegex) ?: return false
        return runCatching { pattern.matcher(ctx.url).find() }.getOrDefault(false)
    }
    
    private fun matchesFrameScope(scope: FrameScope, frameType: FrameType): Boolean {
        return when (scope) {
            FrameScope.ALL_FRAMES -> true
            FrameScope.MAIN_FRAME_ONLY -> frameType == FrameType.MAIN
            FrameScope.SUB_FRAMES_ONLY -> frameType == FrameType.SUB
        }
    }
    
    private fun compile(regex: String): Pattern? {
        compiledCache[regex]?.let { return it }
        val compiled = try {
            Pattern.compile(regex)
        } catch (e: PatternSyntaxException) {
// 服务端配置非法：直接视为不命中，避免影响页面加载
            e.printStackTrace()
            null
        }
        if (compiled != null) {
            compiledCache[regex] = compiled
        }
        return compiled
    }
}

/**
 * JS 脚本解析器：把规则的 payload 解析成最终可执行的“纯 JS 字符串”。
 *
 * 为什么要单独拆出来：
 * - 规则匹配与脚本获取是两件事：匹配是纯计算，脚本获取可能涉及网络与缓存；
 * - 远端脚本需要缓存（否则每次注入都拉一次网络，会非常浪费）。
 */
class JsScriptResolver(
    private val remoteScriptCache: Cache<String, String>,
    private val remoteFetcher: TextFetcher,
) {
    /**
     * 将规则解析为可执行脚本字符串。
     *
     * @return 返回 null 表示脚本不可用（例如远端拉取失败）
     */
    fun resolve(rule: JsInjectionRule, ctx: WebRequestContext, scope: RequestScope): String? {
        return when (val p = rule.payload) {
            is JsPayload.Inline -> p.script
            is JsPayload.Remote -> {
                val key = buildRemoteCacheKey(rule, p.url)
                remoteScriptCache.get(key)?.let { return it }
                val remoteCtx = ctx.copy(url = p.url, method = "GET")
                val script = remoteFetcher.fetch(remoteCtx, scope) ?: return null
                remoteScriptCache.put(key, script)
                script
            }
        }
    }
    
    /**
     * 远端脚本缓存 key。
     *
     * 推荐把 version 纳入 key：脚本更新时服务端只要改 version，客户端就自动重新拉取并缓存新版本。
     * 如果 version 为空，则退化为按 url 缓存（更新依赖缓存失效策略或手动清理）。
     */
    private fun buildRemoteCacheKey(rule: JsInjectionRule, url: String): String {
        val v = rule.version
        return if (v.isNullOrBlank()) url else "$url#v=$v"
    }
}

/**
 * JS 注入计划：把“匹配到的规则”转为“需要执行哪些脚本”。
 *
 * 这个类保持纯粹：只做 rule 过滤、排序、脚本 resolve，真正执行交给 JsExecutor。
 */
class JsInjectionPlanner(
    private val repository: JsRuleRepository,
    private val matcher: JsRuleMatcher,
    private val resolver: JsScriptResolver,
) {
    fun plan(ctx: WebRequestContext, scope: RequestScope, stage: InjectionStage): List<String> {
        val rules = repository.getRules()
        if (rules.isEmpty()) return emptyList()
        return rules.asSequence().filter { matcher.matches(it, ctx, stage) }
            .sortedByDescending { it.priority }.mapNotNull { resolver.resolve(it, ctx, scope) }
            .toList()
    }
}

/**
 * JS 执行器：运行时注入的“落地执行”。
 *
 * 默认实现就是 WebView.evaluateJavascript：
 * - 不要在主线程做大量脚本拼接；
 * - 执行失败不会抛异常给上层（evaluateJavascript 本身是异步回调）。
 */
fun interface JsExecutor {
    fun execute(webView: WebView, script: String)
}

object EvaluateJavascriptExecutor : JsExecutor {
    override fun execute(webView: WebView, script: String) {
        webView.evaluateJavascript(script, null)
    }
}

/**
 * 运行时 JS 注入管理器：在 WebViewClient/WebChromeClient 生命周期回调里触发注入。
 *
 * 使用方式：
 * - 在 onPageStarted/onPageFinished 等回调里调用对应方法；
 * - 每次回调会根据当前 url + frameScope + stage 生成脚本列表并执行。
 *
 * 注意：
 * - WebView 的生命周期回调一般只会对主 frame 触发，但不同内核行为可能有差异；
 * - 如果你未来需要对子 frame 注入（iframe），需要额外的触发点（例如通过 shouldInterceptRequest 识别）。
 */
class JsInjectionManager(
    private val planner: JsInjectionPlanner,
    private val executor: JsExecutor = EvaluateJavascriptExecutor,
) {
    fun onPageStarted(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.DOCUMENT_START)
    }
    
    fun onPageFinished(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.PAGE_FINISHED)
    }
    
    fun onDomReady(webView: WebView, ctx: WebRequestContext, scope: RequestScope) {
        inject(webView, ctx, scope, InjectionStage.DOM_READY)
    }
    
    private fun inject(
        webView: WebView, ctx: WebRequestContext, scope: RequestScope, stage: InjectionStage
    ) {
        val scripts = planner.plan(ctx, scope, stage)
        if (scripts.isEmpty()) return
// 逐条执行而不是拼成一大段：便于定位哪条脚本导致问题，也便于后续按 ruleId 统计
        scripts.forEach { executor.execute(webView, it) }
    }
}

