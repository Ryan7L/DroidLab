package com.ryan.wanandroid.common.core.web.core.model

/**
 * WebView 资源请求上下文。
 *
 * 统一封装 shouldInterceptRequest 的入参，各层模块（Plugin/Handler/Fetcher）
 * 都只依赖这一份结构，而不是散落的 url/headers/method 参数。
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
     * - true：主页面 document 请求；
     * - false：iframe、图片、css、js、xhr 等子资源。
     */
    val isMainFrame: Boolean,
) {
    /** 本次请求所在的 frame 类型，给规则层声明"frame 范围"用。 */
    val frameType: FrameType = if (isMainFrame) FrameType.MAIN else FrameType.SUB
}

/** Frame 类型：主 Frame 或子 Frame。 */
enum class FrameType { MAIN, SUB }

/**
 * 规则声明的"frame 范围"。
 *
 * - 主文档改写（例如注入脚本到 HTML）：用 [MAIN_FRAME_ONLY]
 * - 广告 iframe 拦截：用 [SUB_FRAMES_ONLY]
 * - 全量注入或资源缓存：用 [ALL_FRAMES]
 */
enum class FrameScope {
    MAIN_FRAME_ONLY, SUB_FRAMES_ONLY, ALL_FRAMES
}
