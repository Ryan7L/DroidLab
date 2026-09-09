package com.ryan.wanandroid.common.core.web.core

import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.annotation.FloatRange
import com.ryan.wanandroid.common.core.web.core.model.HitResult
import com.ryan.wanandroid.common.core.web.core.plugin.WebViewPluginDispatcher

/**
 * WebView 回调接口的集中定义与管理器。
 *
 * 将所有回调接口从 [WebViewWrapper] 中提取到此处，实现两方面解耦：
 * 1. **接口定义独立** — 新的子组件（如 [com.ryan.wanandroid.common.core.web.client.WanWebChromeClient]）
 *    可以直接依赖本类，而不必反向引用 [WebViewWrapper]；
 * 2. **回调生命周期统一管理** — [WebViewWrapper] 内部持有一个本类实例，
 *    所有 setter 方法委托到此实例，子组件通过读取此实例触发回调。
 *
 * ## 使用方式
 *
 * 调用方通过 [WebViewWrapper] 的 Builder 风格方法设置回调（无需直接接触本类）：
 * ```kotlin
 * WebViewPool.instance.obtainHolder(activity, container)
 *     .setOnPageTitleCallback { title -> updateTitle(title) }
 *     .setOnPageLoadCallback(object : WebViewCallbackManager.OnPageLoadCallback {
 *         override fun onPageStarted() { showLoading() }
 *         override fun onPageFinished() { hideLoading() }
 *     })
 * ```
 */
class WebViewCallbackManager {

    // ─────────────────────────────────────────────────────
    // 运行时回调实例（由 WebViewWrapper 的 setter 方法赋值）
    // ─────────────────────────────────────────────────────

    /** 页面滚动进度变化监听。在用户滚动 WebView 时持续触发。 */
    var onPageScrollChangeListener: OnPageScrollChangeListener? = null

    /** 页面滚动到底部的监听。仅在首次触底时触发一次（滚动离开后重置）。 */
    var onPageScrollEndListener: OnPageScrollEndListener? = null

    /** 页面标题变化回调。当 WebView 收到新标题时触发。 */
    var onPageTitleCallback: OnPageTitleCallback? = null

    /** 页面加载生命周期回调。在页面开始加载和加载完成时分别触发。 */
    var onPageLoadCallback: OnPageLoadCallback? = null

    /** 加载进度回调。包含进度条显示/隐藏和进度值变化三个事件。 */
    var onPageProgressCallback: OnPageProgressCallback? = null

    /** 浏览历史更新回调。在页面前进/后退/刷新时触发。 */
    var onHistoryUpdateCallback: OnHistoryUpdateCallback? = null

    /**
     * URL 跳转拦截器。
     *
     * 在 WebView 尝试加载新 URL 时触发（shouldOverrideUrlLoading）。
     * 返回 true 表示"已处理，WebView 不再加载"；返回 false 表示"不拦截，WebView 正常加载"。
     * 典型用途：防抖处理（短时间内不重复打开同一链接）、自定义路由。
     */
    var overrideUrlInterceptor: OverrideUrlInterceptor? = null

    /**
     * 资源请求拦截器。
     *
     * 在 WebView 发起每个资源请求时触发（shouldInterceptRequest）。
     * 返回非 null 的 [WebResourceResponse] 表示"用自定义内容替代"；
     * 返回 null 表示"不处理，WebView 自己走网络加载"。
     * 典型用途：阅读模式 HTML 改写、CSS/图片资源缓存。
     *
     * **注意**：此回调在 WebView 的 IO 线程上同步调用，执行时间过长会阻塞页面渲染。
     * 现在建议使用插件系统（[WebViewPluginDispatcher]）替代此手动拦截方式。
     */
    var interceptUrlInterceptor: InterceptUrlInterceptor? = null

    /**
     * 插件分发器（可选）。
     *
     * 设置后，WanWebViewClient 会自动将 onPageStarted / onPageFinished 事件
     * 转发给分发器，由分发器广播给所有已注册的插件。
     * 无需调用方手动接线。
     */
    var pluginDispatcher: WebViewPluginDispatcher? = null

    // ─────────────────────────────────────────────────────
    // 回调接口定义
    // ─────────────────────────────────────────────────────

    /**
     * 分享信息获取回调。
     *
     * 当调用 [WebViewWrapper.getShareInfo] 时，通过 JS 从页面中提取
     * 标题、描述和候选封面图列表后，通过此回调返回给调用方。
     *
     * @property url 当前页面 URL
     * @property covers 页面中尺寸大于 200×100 的图片 URL 列表
     * @property title 页面标题（document.title）
     * @property desc 页面描述（meta description 标签内容）
     */
    fun interface OnShareInfoCallback {
        fun onShareInfo(url: String, covers: List<String>, title: String, desc: String)
    }

    /**
     * 页面滚动进度监听。
     *
     * 在用户滚动 WebView 时持续触发，参数为当前滚动百分比（0.0 ~ 1.0）。
     * 0.0 表示页面顶部，1.0 表示页面底部。
     * 注意：在加载进度条显示期间（[OnPageProgressCallback.onShowProgress] 到
     * [OnPageProgressCallback.onHideProgress]），此回调不会触发。
     */
    fun interface OnPageScrollChangeListener {
        fun onPageScrolled(@FloatRange(from = 0.0, to = 1.0) percent: Float)
    }

    /**
     * 页面滚动到底部监听。
     *
     * 当滚动百分比首次达到 95% 以上时触发一次。
     * 触发后内部标记为"已触底"，直到下一次页面开始加载时重置。
     * 典型用途：自动移除"稍后阅读"标记、加载更多内容。
     */
    fun interface OnPageScrollEndListener {
        fun onPageScrollEnd()
    }

    /**
     * 长按命中测试结果回调。
     *
     * 当用户长按 WebView 内容时，系统返回命中测试结果（图片、链接等）。
     * 此回调将原始结果包装为 [HitResult]，方便调用方判断类型并处理。
     * 返回 true 表示事件已消费，false 表示未处理。
     */
    fun interface OnLongClickHitTestResult {
        fun onHitTestResult(result: HitResult): Boolean
    }

    /**
     * 页面标题变化回调。
     *
     * 当 WebView 通过 onReceivedTitle 收到新标题时触发。
     * 仅在标题真正发生变化时才触发（内部做了去重判断）。
     * 典型用途：更新 ActionBar 标题栏、同步阅读记录中的标题。
     */
    fun interface OnPageTitleCallback {
        fun onReceivedTitle(title: String)
    }

    /**
     * 页面加载生命周期回调。
     *
     * 在页面开始加载（onPageStarted）和加载完成（onPageFinished）时分别触发。
     * 典型用途：显示/隐藏加载指示器、记录阅读时间。
     */
    interface OnPageLoadCallback {
        fun onPageStarted()
        fun onPageFinished()
    }

    /**
     * 加载进度条回调。
     *
     * 管理进度条的三个生命周期事件：
     * - [onShowProgress]：进度条开始显示（页面刚开始加载，进度 < 30%）
     * - [onProgressChanged]：进度值变化（0 ~ 100）
     * - [onHideProgress]：进度条隐藏（加载完成，进度 > 80%）
     */
    interface OnPageProgressCallback {
        fun onShowProgress()
        fun onProgressChanged(progress: Int)
        fun onHideProgress()
    }

    /**
     * 浏览历史更新回调。
     *
     * 在 doUpdateVisitedHistory 中触发，表示页面的浏览历史发生变化。
     * @property isReload true 表示页面刷新，false 表示新的导航
     * 典型用途：更新前进/后退按钮的可用状态。
     */
    fun interface OnHistoryUpdateCallback {
        fun onHistoryUpdate(isReload: Boolean)
    }

    /**
     * URL 跳转拦截器（shouldOverrideUrlLoading 层面）。
     *
     * 在 WebView 尝试加载新 URL 之前触发。
     * 返回 true 表示"已自行处理（如打开外部浏览器），WebView 不再加载该 URL"。
     */
    fun interface OverrideUrlInterceptor {
        fun onOverrideUrl(url: String): Boolean
    }

    /**
     * 资源请求拦截器（shouldInterceptRequest 层面）。
     *
     * 在 WebView 发起每个资源请求时触发（图片、CSS、JS、HTML 等）。
     * 返回非 null 表示用自定义响应替代；返回 null 表示放行。
     *
     * **注意**：现在建议使用插件系统（[WebViewPluginDispatcher]）替代此接口。
     * 此接口仅作为向后兼容保留。
     *
     * @property reqUri 请求的资源 URI
     * @property reqHeaders 请求头（可能为 null）
     * @property reqMethod HTTP 方法（GET/POST 等，通常为 GET）
     * @property isMainFrame 是否为主 Frame 的请求（true=主文档，false=子资源如图片/CSS/JS/iframe）
     */
    fun interface InterceptUrlInterceptor {
        fun onInterceptUrl(
            reqUri: Uri, reqHeaders: Map<String, String>?, reqMethod: String?,
            isMainFrame: Boolean
        ): WebResourceResponse?
    }
}
