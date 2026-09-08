package com.ryan.devdroid.common.core.web.core

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import androidx.core.graphics.drawable.toDrawable
import com.ryan.devdroid.common.core.web.core.view.PoolableWebView
import com.ryan.devdroid.common.core.web.core.view.WebContainer
import com.ryan.devdroid.common.core.web.wan.WebViewWrapper
import com.ryan.devdroid.common.utils.AppContextHolder

/**
 * WebView 实例池，同时也是 [WebViewWrapper] 的创建/释放入口。
 *
 * 核心思路:WebView 的创建成本很高(初始化内核、渲染进程等),
 * 频繁创建/销毁会带来明显的卡顿和内存抖动。该类维护一个全局共享的
 * [PoolableWebView] 缓存池,通过内部的 obtain / recycle 实现跨页面复用,
 * 复用时借助 [PoolableWebView.setBaseContext] 替换内部持有的真实 Context,
 * 避免旧 Activity/Fragment 被 WebView 间接持有导致的内存泄漏。
 *
 * 对外只暴露 [obtainHolder] / [releaseHolder] 两个方法，WebView 本身的
 * obtain/recycle/destroy/create 细节全部收拢为 private——原来这套池化逻辑对
 * [WebViewWrapper] 直接可见，[WebViewWrapper] 需要自己持有 WebViewPool 引用、自己决定
 * 什么时候 obtain、什么时候 create，依赖方向是反的：该不该复用、什么时候复用，
 * 是"池子"这个角色的职责，[WebViewWrapper] 只应该负责拿到一个现成的 WebView 去用。
 * 收拢之后 [WebViewWrapper] 不再需要认识 [WebViewPool] 的存在。
 */
class WebViewPool private constructor(private val application: Application) {
    
    /** WebView 缓存池,先进先出(FIFO):内部 obtain 时从头部取,recycle 时加到尾部 */
    private val cache = mutableListOf<PoolableWebView>()
    
    // 记录每个 WebView 是否是"池化托管"的：
    // - useInstanceCache = true 时创建/复用的 WebView，标记为 true，可以被 recycle 回池子
    // - useInstanceCache = false 时创建的一次性 WebView，标记为 false，release 时无论
    //   destroyOrRecycle 传什么，都必须强制 destroy，绝不能进入共享池
    // 用 WeakHashMap 避免因为业务方忘记 releaseHolder 而导致这里泄漏 WebView 引用
    private val poolManagedMarks = java.util.WeakHashMap<PoolableWebView, Boolean>()
    
    /** 回收时用于替换掉业务方设置的 WebChromeClient,避免持有旧页面的回调引用 */
    private val emptyWebChromeClient = WebChromeClient()
    
    /** 回收时用于替换掉业务方设置的 WebViewClient,避免持有旧页面的回调引用 */
    private val emptyWebViewClient = WebViewClient()
    
    init {
        // 实例创建时预热一个 WebView 放入缓存池,保证首次 obtainHolder(useInstanceCache = true)
        // 不需要等待创建过程
        cache.add(create(application))
    }
    
    /**
     * 获取一个可用的 [WebViewWrapper]。
     *
     * 内部负责决定内部持有的 [PoolableWebView] 是从池子里复用还是现场新建：
     * [useInstanceCache] 为 true 时走池化复用，否则每次都新建一个独立实例。
     *
     * 这里顺带修掉了原实现的一个隐藏 bug：原来 useInstanceCache 是通过
     * `WebHolder.setUseInstanceCache(true)` 在构造完成后才设置的 builder 参数，
     * 但 WebHolder 内部创建 webView 的逻辑在构造阶段（init{}）就已经执行完毕，
     * 读到的永远是默认值 false —— 也就是说不管调用方后面有没有开启实例缓存，
     * 拿到的初始 WebView 从来没有真正走过复用路径。现在把 useInstanceCache 收进
     * 这里的普通参数，创建 WebHolder 那一刻就是确定值，不存在时机错位的问题。
     *
     * @param useInstanceCache 是否走池化复用；页面较轻量、生命周期短的场景开启可以
     *   减少 WebView 创建开销，但也意味着该 WebView 使用完后应当调用 [releaseHolder]
     *   传入 `destroyOrRecycle = false` 才能真正把它还回池子，否则复用无从谈起。
     */
    fun obtainHolder(
        activity: Activity,
        container: WebContainer,
        progressBar: ProgressBar? = null,
        useInstanceCache: Boolean = false,
    ): WebViewWrapper {
        val webView =
            if (useInstanceCache) obtain(activity) else create(activity)
        poolManagedMarks[webView] = useInstanceCache
        return WebViewWrapper.create(activity, container, webView, progressBar)
    }
    
    /**
     * 释放一个 [WebViewWrapper]。
     *
     * 先调用 [WebViewWrapper.detach] 让它完成自己份内的清理（进度条动画等）并交出内部
     * 持有的 [PoolableWebView]，再依据 [destroyOrRecycle] 决定这个 WebView 接下来是
     * 彻底销毁还是放回池子供下次复用。
     *
     * 原来这个决策（连同对 WebViewPool 单例的引用）是写在 `WebHolder.onDestroy()`
     * 里的，现在收拢到这里，调用方（Activity/Fragment）需要用这个方法替代原来的
     * `holder.onDestroy(destroyOrRecycle)`。
     */
    fun releaseHolder(holder: WebViewWrapper, destroyOrRecycle: Boolean) {
        val webView = holder.detach()
        // 非池化管理的 WebView，不管调用方传什么，一律强制销毁，
        // 这一步是在复现原 WebHolder.onDestroy() 里 else 分支的行为
        val isPoolManaged = poolManagedMarks[webView] == true
        if (!isPoolManaged || destroyOrRecycle) {
            destroy(webView)
        } else {
            recycle(webView)
        }
        poolManagedMarks.remove(webView)
    }
    
    /**
     * 从缓存池取出一个可用的 [PoolableWebView]。
     *
     * 池为空时现场创建一个新的(退化为无复用效果,但不阻塞业务)。
     * 取出后会重置 JS 开关、清空历史记录、恢复定时器(因为 recycle 时这些都被关闭/暂停了)。
     *
     * @param context 新页面的 Context,传入后会替换 WebView 内部持有的真实 Context;
     *                传 null 时保留 WebView 当前的 Context(通常是上次 recycle 时设置的 Application)
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun obtain(context: Context?): PoolableWebView {
        if (cache.isEmpty()) {
            return create(context)
        }
        val webView = cache.removeAt(0)
        context?.let { webView.setBaseContext(it) }
        webView.settings.javaScriptEnabled = true
        webView.clearHistory()
        webView.resumeTimers()
        return webView
    }
    
    /**
     * 回收一个 [PoolableWebView] 放回缓存池,供下次 obtain 复用。
     *
     * 回收流程:
     * 1. 把内部 Context 换回 Application 级别,避免继续持有页面 Context;
     * 2. 从父 View 中移除自身(如果还挂在某个 ViewGroup 下);
     * 3. 停止加载、清空前进后退历史栈、加载一个空白页(彻底清空当前网页内容和 JS 上下文);
     * 4. 关闭 JS、暂停定时器、替换回空实现的 WebChromeClient/WebViewClient;
     * 5. 清空所有业务方可能设置过的监听器,防止持有旧页面/旧 Activity 的引用造成泄漏。
     *
     * 整个过程包裹在 try-catch 中并静默忽略异常:因为 WebView 内核状态复杂,
     * 某些异常状态下调用这些方法可能抛出不可预期的异常,但即便某一步失败,
     * 也不应该阻止该 WebView 被放回缓存池(finally 块保证这一点)。
     */
    private fun recycle(webView: PoolableWebView) {
        webView.setBaseContext(application)
        (webView.parent as? ViewGroup)?.removeView(webView)
        try {
            webView.stopLoading()
            
            // 找到最早可回退到的历史记录位置(step 从 0 开始递减,
            // 直到 canGoBackOrForward(step - 1) 返回 false 为止),
            // 然后一次性跳转过去,相当于清空前进方向的历史栈。
            var step = 0
            while (webView.canGoBackOrForward(step - 1)) step--
            webView.goBackOrForward(step)
            
            webView.loadDataWithBaseURL(null, "", "text/html", "utf-8", null)
            webView.clearHistory()
            webView.settings.javaScriptEnabled = false
            webView.pauseTimers()
            webView.webChromeClient = emptyWebChromeClient
            webView.webViewClient = emptyWebViewClient
            clearListeners(webView)
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            if (webView !in cache) {
                cache.add(webView)
            }
        }
    }
    
    /**
     * 彻底销毁一个 [PoolableWebView],不再放回缓存池。
     *
     * 先走一遍 recycle 流程做清理(停止加载、清空监听器等),
     * 再调用 [WebView.destroy] 真正释放底层内核资源,
     * 最后从缓存池中移除(因为 recycle 的 finally 块会把它加回去,这里要撤销)。
     */
    private fun destroy(webView: PoolableWebView) {
        recycle(webView)
        try {
            webView.removeAllViews()
            webView.destroy()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cache.remove(webView)
        }
    }
    
    /**
     * 创建一个全新配置好的 [PoolableWebView]。
     *
     * 【原样保留,未修改行为】这里对 context 做了 `MutableContextWrapper` 包装后再传入构造函数,
     * 而 [PoolableWebView] 构造函数内部本身也会再包一层 `MutableContextWrapper`,
     * 等价于套了两层 Wrapper。功能不受影响(setBaseContext 依然能正确工作),
     * 但存在冗余对象和一次多余的方法委托。
     *
     * @param context 初始 Context,为 null 时使用 [application]
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun create(context: Context?): PoolableWebView {
        val webView = PoolableWebView(context ?: application)
        webView.background = Color.TRANSPARENT.toDrawable()
        webView.setBackgroundColor(0)
        webView.background.alpha = 0
        webView.overScrollMode = WebView.OVER_SCROLL_NEVER
        val webSetting = webView.settings
        webSetting.javaScriptEnabled = true
        webSetting.javaScriptCanOpenWindowsAutomatically = false
        webSetting.allowFileAccess = true
        webSetting.layoutAlgorithm = WebSettings.LayoutAlgorithm.NARROW_COLUMNS
        webSetting.setSupportZoom(false)
        webSetting.builtInZoomControls = false
        webSetting.useWideViewPort = true
        webSetting.loadWithOverviewMode = true
        webSetting.domStorageEnabled = true
        webSetting.setGeolocationEnabled(true)
        webSetting.cacheMode = WebSettings.LOAD_DEFAULT
        webSetting.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        return webView
    }
    
    /**
     * 清空 WebView 上所有业务方可能设置过的监听器。
     * 回收阶段必须做这一步,否则监听器闭包里持有的 Activity/Fragment 引用会随着
     * WebView 被缓存复用而"逃逸"出原本的生命周期,造成内存泄漏。
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun clearListeners(webView: PoolableWebView) {
        webView.setDownloadListener(null)
        webView.setFindListener(null)
        webView.setOnKeyListener(null)
        webView.setOnTouchListener(null)
        webView.setOnClickListener(null)
        webView.setOnLongClickListener(null)
        webView.setOnDragListener(null)
        webView.layoutAnimationListener = null
        webView.onFocusChangeListener = null
        webView.setOnApplyWindowInsetsListener(null)
        webView.clearOnScrollChangeListeners()
    }
    
    companion object {
        /**
         * 全局单例，懒加载。
         *
         * 用 `by lazy(SYNCHRONIZED)` 替代原来手写的双重检查锁定：Kotlin 的 lazy 委托
         * 内部本身就是按 double-checked locking 实现的，效果等价，但不用自己维护
         * `@Volatile` 字段和 `synchronized` 块，也不需要每次调用处传 Context——
         * Application Context 直接从 [AppContextHolder] 取，生命周期跨越整个进程，
         * 用它初始化没有内存泄漏风险。
         *
         * 调用方直接用 `WebViewPool.instance.obtainHolder(...)` 即可，
         * 首次访问时才会真正触发 WebViewPool 的创建（含预热一个 WebView）。
         */
        @JvmStatic
        val instance: WebViewPool by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            WebViewPool(AppContextHolder.applicationContext as Application)
        }
    }
}
