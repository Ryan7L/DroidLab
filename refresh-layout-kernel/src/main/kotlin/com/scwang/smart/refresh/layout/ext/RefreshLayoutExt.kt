@file:Suppress("unused")

package com.scwang.smart.refresh.layout.ext

import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnRefreshLoadMoreListener
import com.scwang.smart.refresh.layout.simple.SimpleBoundaryDecider
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener

/**
 * 标记 `RefreshLayout` Kotlin DSL 作用域，防止嵌套 lambda 误访问外层接收者。
 */
@DslMarker
annotation class RefreshLayoutDsl

//<editor-fold desc="状态查询属性">

/** 当前主状态是否处于空闲态（[RefreshState.None]）；如需同时排除待启动预约与动画请使用 [isFullyIdle]。 */
val RefreshLayout.isIdle: Boolean
    get() = getState() == RefreshState.None

/** 当前是否正在执行下拉刷新或上拉加载更多。 */
val RefreshLayout.isBusy: Boolean
    get() = isRefreshing() || isLoading()

/** 当前是否处于拖动过程中（如 `PullDownToRefresh`、`ReleaseToRefresh`、`PullUpToLoad`、`ReleaseToLoad`）。 */
val RefreshLayout.isDragging: Boolean
    get() = getState().isDragging

/** 当前是否处于展开运行态（`Refreshing`、`Loading` 或 `TwoLevel`）。 */
val RefreshLayout.isOpening: Boolean
    get() = getState().isOpening

/** 当前是否处于结束回弹阶段（[RefreshState.RefreshFinish] 或 [RefreshState.LoadFinish]）。 */
val RefreshLayout.isFinishing: Boolean
    get() = getState().isFinishing

/** 当前是否已标记为“没有更多数据”。 */
val SmartRefreshLayout.hasNoMoreData: Boolean
    get() = hasNoMoreDataInternal

/** 当前是否存在已预约但尚未进入打开流程的自动刷新或自动加载任务（例如 `autoRefresh(500)` 等待期间）。 */
val SmartRefreshLayout.isScheduled: Boolean
    get() = isScheduledInternal

/** 当前是否完全空闲（主副状态均为 `None`、无待启动自动预约且无运行中的回弹/惯性动画）。 */
val SmartRefreshLayout.isFullyIdle: Boolean
    get() = isFullyIdleInternal

/** 当前是否可发起新一轮下拉刷新（控件可用、完全空闲且已启用非纯滚动刷新）。 */
val SmartRefreshLayout.canStartRefresh: Boolean
    get() = canStartRefreshInternal()

/** 当前是否可发起新一轮上拉加载（控件可用、完全空闲、已启用非纯滚动加载且仍有更多数据）。 */
val SmartRefreshLayout.canStartLoadMore: Boolean
    get() = canStartLoadMoreInternal()
//</editor-fold>

//<editor-fold desc="监听绑定 DSL 与 Lambda">

/**
 * 设置下拉刷新回调（SAM/Lambda 便捷写法）。
 */
inline fun RefreshLayout.doOnRefresh(
    crossinline action: (RefreshLayout) -> Unit,
): RefreshLayout = setOnRefreshListener { action(it) }

/**
 * 设置上拉加载更多回调（SAM/Lambda 便捷写法）。
 */
inline fun RefreshLayout.doOnLoadMore(
    crossinline action: (RefreshLayout) -> Unit,
): RefreshLayout = setOnLoadMoreListener { action(it) }

/**
 * 同时设置下拉刷新与上拉加载更多回调。
 */
inline fun RefreshLayout.doOnRefreshOrLoadMore(
    crossinline onRefresh: (RefreshLayout) -> Unit,
    crossinline onLoadMore: (RefreshLayout) -> Unit,
): RefreshLayout = setOnRefreshLoadMoreListener(
    object : OnRefreshLoadMoreListener {
        override fun onRefresh(refreshLayout: RefreshLayout) {
            onRefresh(refreshLayout)
        }

        override fun onLoadMore(refreshLayout: RefreshLayout) {
            onLoadMore(refreshLayout)
        }
    },
)

/**
 * 仅监听刷新状态机变化（内部通过 [SimpleMultiListener] 绑定）。
 *
 * 注意：会覆盖此前通过 `setOnMultiListener` 设置的多功能监听器；
 * 若需同时监听多个回调，请使用 [doOnMulti]。
 */
inline fun RefreshLayout.doOnStateChanged(
    crossinline action: (refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState) -> Unit,
): RefreshLayout = setOnMultiListener(
    object : SimpleMultiListener() {
        override fun onStateChanged(
            refreshLayout: RefreshLayout,
            oldState: RefreshState,
            newState: RefreshState,
        ) {
            action(refreshLayout, oldState, newState)
        }
    },
)

/**
 * 使用 Kotlin DSL 按需注册 [com.scwang.smart.refresh.layout.listener.OnMultiListener] 回调，
 * 避免手动编写 `object : SimpleMultiListener()` 样板代码。
 *
 * 示例：
 * ```kotlin
 * refreshLayout.doOnMulti {
 *     onRefresh { viewModel.refresh() }
 *     onLoadMore { viewModel.loadNextPage() }
 *     onStateChanged { _, _, newState -> ... }
 * }
 * ```
 */
fun RefreshLayout.doOnMulti(block: MultiListenerBuilder.() -> Unit): RefreshLayout {
    val builder = MultiListenerBuilder().apply(block)
    return setOnMultiListener(builder.build())
}

/**
 * [doOnMulti] 使用的多功能监听器 DSL 构建器。
 */
@RefreshLayoutDsl
class MultiListenerBuilder {
    private var headerMoving: ((RefreshHeader, Boolean, Float, Int, Int, Int) -> Unit)? = null
    private var headerReleased: ((RefreshHeader, Int, Int) -> Unit)? = null
    private var headerStartAnimator: ((RefreshHeader, Int, Int) -> Unit)? = null
    private var headerFinish: ((RefreshHeader, Boolean) -> Unit)? = null

    private var footerMoving: ((RefreshFooter, Boolean, Float, Int, Int, Int) -> Unit)? = null
    private var footerReleased: ((RefreshFooter, Int, Int) -> Unit)? = null
    private var footerStartAnimator: ((RefreshFooter, Int, Int) -> Unit)? = null
    private var footerFinish: ((RefreshFooter, Boolean) -> Unit)? = null

    private var refresh: ((RefreshLayout) -> Unit)? = null
    private var loadMore: ((RefreshLayout) -> Unit)? = null
    private var stateChanged: ((RefreshLayout, RefreshState, RefreshState) -> Unit)? = null

    /** Header 拖动或回弹时的位移进度回调。 */
    fun onHeaderMoving(
        action: (
            header: RefreshHeader,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            headerHeight: Int,
            maxDragHeight: Int,
        ) -> Unit,
    ) {
        headerMoving = action
    }

    /** Header 释放准备刷新回调。 */
    fun onHeaderReleased(
        action: (header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) -> Unit,
    ) {
        headerReleased = action
    }

    /** Header 开始播放刷新动画回调。 */
    fun onHeaderStartAnimator(
        action: (header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) -> Unit,
    ) {
        headerStartAnimator = action
    }

    /** Header 刷新结束回调。 */
    fun onHeaderFinish(action: (header: RefreshHeader, success: Boolean) -> Unit) {
        headerFinish = action
    }

    /** Footer 拖动或回弹时的位移进度回调。 */
    fun onFooterMoving(
        action: (
            footer: RefreshFooter,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            footerHeight: Int,
            maxDragHeight: Int,
        ) -> Unit,
    ) {
        footerMoving = action
    }

    /** Footer 释放准备加载回调。 */
    fun onFooterReleased(
        action: (footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) -> Unit,
    ) {
        footerReleased = action
    }

    /** Footer 开始播放加载动画回调。 */
    fun onFooterStartAnimator(
        action: (footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) -> Unit,
    ) {
        footerStartAnimator = action
    }

    /** Footer 加载结束回调。 */
    fun onFooterFinish(action: (footer: RefreshFooter, success: Boolean) -> Unit) {
        footerFinish = action
    }

    /** 触发下拉刷新回调。 */
    fun onRefresh(action: (RefreshLayout) -> Unit) {
        refresh = action
    }

    /** 触发上拉加载更多回调。 */
    fun onLoadMore(action: (RefreshLayout) -> Unit) {
        loadMore = action
    }

    /** 刷新状态机状态变更回调。 */
    fun onStateChanged(
        action: (refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState) -> Unit,
    ) {
        stateChanged = action
    }

    internal fun build(): SimpleMultiListener = object : SimpleMultiListener() {
        override fun onHeaderMoving(
            header: RefreshHeader,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            headerHeight: Int,
            maxDragHeight: Int,
        ) {
            headerMoving?.invoke(header, isDragging, percent, offset, headerHeight, maxDragHeight)
        }

        override fun onHeaderReleased(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {
            headerReleased?.invoke(header, headerHeight, maxDragHeight)
        }

        override fun onHeaderStartAnimator(
            header: RefreshHeader,
            headerHeight: Int,
            maxDragHeight: Int,
        ) {
            headerStartAnimator?.invoke(header, headerHeight, maxDragHeight)
        }

        override fun onHeaderFinish(header: RefreshHeader, success: Boolean) {
            headerFinish?.invoke(header, success)
        }

        override fun onFooterMoving(
            footer: RefreshFooter,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            footerHeight: Int,
            maxDragHeight: Int,
        ) {
            footerMoving?.invoke(footer, isDragging, percent, offset, footerHeight, maxDragHeight)
        }

        override fun onFooterReleased(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) {
            footerReleased?.invoke(footer, footerHeight, maxDragHeight)
        }

        override fun onFooterStartAnimator(
            footer: RefreshFooter,
            footerHeight: Int,
            maxDragHeight: Int,
        ) {
            footerStartAnimator?.invoke(footer, footerHeight, maxDragHeight)
        }

        override fun onFooterFinish(footer: RefreshFooter, success: Boolean) {
            footerFinish?.invoke(footer, success)
        }

        override fun onRefresh(refreshLayout: RefreshLayout) {
            refresh?.invoke(refreshLayout)
        }

        override fun onLoadMore(refreshLayout: RefreshLayout) {
            loadMore?.invoke(refreshLayout)
        }

        override fun onStateChanged(
            refreshLayout: RefreshLayout,
            oldState: RefreshState,
            newState: RefreshState,
        ) {
            stateChanged?.invoke(refreshLayout, oldState, newState)
        }
    }
}
//</editor-fold>

//<editor-fold desc="结束刷新与分页结果快捷方法">

/**
 * 自动识别当前状态（正在刷新或正在加载）并结束动画，同时同步“是否还有更多数据”状态。
 *
 * - 正在刷新时：根据 [success]、[hasMore] 与 [delayed] 调用对应 `finishRefresh*`；
 * - 正在加载时：根据 [success]、[hasMore] 与 [delayed] 调用对应 `finishLoadMore*`；
 * - 空闲状态时：若 [success] 为 `true` 且 [hasMore] 为 `false`，仍会同步调用 `setNoMoreData(true)`。
 *
 * @param success 请求是否成功
 * @param hasMore 是否还有下一页数据（仅在 [success] 为 `true` 时生效）
 * @param delayed 可选延时关闭时间（ms）；传 `null` 时保留默认的 300ms 最小动画停留体验
 */
fun RefreshLayout.finish(
    success: Boolean = true,
    hasMore: Boolean = true,
    delayed: Int? = null,
): RefreshLayout = when {
    isRefreshing() -> finishRefreshByResult(success = success, hasMore = hasMore, delayed = delayed)
    isLoading() -> finishLoadMoreByResult(success = success, hasMore = hasMore, delayed = delayed)
    else -> {
        if (success && !hasMore) {
            setNoMoreData(noMoreData = true)
        }
        this
    }
}

/**
 * 按分页请求的来源方向（刷新或加载更多）统一收尾，适合 MVVM/MVI 页面直接绑定分页结果。
 *
 * @param isRefresh `true` 表示本次为下拉刷新结果，`false` 表示上拉加载更多结果
 * @param success 请求是否成功
 * @param hasMore 是否还有下一页数据（仅在 [success] 为 `true` 时生效）
 * @param delayed 可选延时关闭时间（ms）；传 `null` 时保留默认动画停留体验
 */
fun RefreshLayout.finishByPage(
    isRefresh: Boolean,
    success: Boolean = true,
    hasMore: Boolean = true,
    delayed: Int? = null,
): RefreshLayout = if (isRefresh) {
    finishRefreshByResult(success = success, hasMore = hasMore, delayed = delayed)
} else {
    finishLoadMoreByResult(success = success, hasMore = hasMore, delayed = delayed)
}

/**
 * 安全结束当前正在进行的刷新或加载；若当前处于空闲态（既未刷新也未加载），直接返回且不产生任何副作用。
 *
 * 如需在空闲态也同步“没有更多数据”状态，请使用 [finish]。
 *
 * @param success 是否成功
 * @param noMoreData 是否标记为没有更多数据（仅在处于刷新/加载中且 [success] 为 `true` 时生效）
 */
fun RefreshLayout.finishAll(
    success: Boolean = true,
    noMoreData: Boolean = false,
): RefreshLayout = if (isBusy) {
    finish(success = success, hasMore = !noMoreData)
} else {
    this
}

private fun RefreshLayout.finishRefreshByResult(
    success: Boolean,
    hasMore: Boolean,
    delayed: Int?,
): RefreshLayout = when {
    // 刷新失败传 null 保持原有 noMoreData 不变，仅刷新成功时按 hasMore 同步更新
    delayed != null -> finishRefresh(delayed, success, if (success) !hasMore else null)
    success && !hasMore -> finishRefreshWithNoMoreData()
    else -> finishRefresh(success)
}

private fun RefreshLayout.finishLoadMoreByResult(
    success: Boolean,
    hasMore: Boolean,
    delayed: Int?,
): RefreshLayout = when {
    // 仅在加载成功且无更多数据时才标记 noMoreData
    delayed != null -> finishLoadMore(delayed, success, success && !hasMore)
    success && !hasMore -> finishLoadMoreWithNoMoreData()
    else -> finishLoadMore(success)
}
//</editor-fold>

//<editor-fold desc="配置 DSL 与常用预设">

/**
 * 在链式作用域中集中配置 [RefreshLayout] 参数，避免重复书写变量名。
 */
inline fun RefreshLayout.config(block: RefreshLayout.() -> Unit): RefreshLayout = apply(block)

/**
 * 一键切换“纯越界回弹滚动模式”（不触发刷新与加载，仅保留仿 iOS 弹性阻尼效果）。
 */
fun RefreshLayout.enablePureScroll(enable: Boolean = true): RefreshLayout = apply {
    setEnablePureScrollMode(enable)
    setEnableOverScrollDrag(enable)
    setEnableOverScrollBounce(enable)
}

/**
 * 同时配置是否启用下拉刷新与上拉加载更多。
 */
fun RefreshLayout.enableRefreshAndLoadMore(
    refresh: Boolean = true,
    loadMore: Boolean = true,
): RefreshLayout = apply {
    setEnableRefresh(refresh)
    setEnableLoadMore(loadMore)
}

/**
 * 使用 Lambda 配置自定义滚动边界判断器；未传入的一侧自动回退到 [SimpleBoundaryDecider] 默认判断，
 * 并完整保留嵌套容器中的触摸点命中查找能力。
 *
 * @param canRefresh 自定义是否可触发下拉刷新，传 `null` 使用默认逻辑
 * @param canLoadMore 自定义是否可触发上拉加载，传 `null` 使用默认逻辑
 * @param enableLoadMoreWhenContentNotFull 可选覆盖“内容不满一页时是否允许加载”；传非空值时会同步更新
 *   布局自身配置（挂载前后、再次挂载及更换内容视图均持久生效）；传 `null` 则沿用布局当前配置
 */
fun RefreshLayout.setScrollBoundary(
    canRefresh: ((content: View) -> Boolean)? = null,
    canLoadMore: ((content: View) -> Boolean)? = null,
    enableLoadMoreWhenContentNotFull: Boolean? = null,
): RefreshLayout {
    val decider = object : SimpleBoundaryDecider() {
        override fun canRefresh(content: View): Boolean =
            canRefresh?.invoke(content) ?: super.canRefresh(content)

        override fun canLoadMore(content: View): Boolean =
            canLoadMore?.invoke(content) ?: super.canLoadMore(content)
    }
    if (enableLoadMoreWhenContentNotFull != null) {
        // 同时写入 decider 与布局自身配置，确保重挂载或替换内容视图后配置依然持久化
        decider.mEnableLoadMoreWhenContentNotFull = enableLoadMoreWhenContentNotFull
        setScrollBoundaryDecider(decider)
        setEnableLoadMoreWhenContentNotFull(enableLoadMoreWhenContentNotFull)
    } else {
        // 未显式指定时继承布局当前配置，避免被 SimpleBoundaryDecider 默认值覆盖
        if (this is SmartRefreshLayout) {
            decider.mEnableLoadMoreWhenContentNotFull = enableLoadMoreWhenContentNotFullConfig
        }
        setScrollBoundaryDecider(decider)
    }
    return this
}
//</editor-fold>

//<editor-fold desc="Edge-to-Edge 系统栏适配">

/**
 * 为 [SmartRefreshLayout] 自动适配系统栏（状态栏/刘海屏与底部导航栏）的 Header/Footer 起始偏移，
 * 避免 Edge-to-Edge 沉浸式页面中刷新头被状态栏或刘海遮挡。
 *
 * 仅当计算后的偏移量相对上次实际发生变化时才触发 `requestLayout()`，避免重复 Insets 分发引起冗余布局。
 *
 * @param applyHeaderInset 是否将顶部系统栏高度应用到 [SmartRefreshLayout.setHeaderInsetStartPx]
 * @param applyFooterInset 是否将底部系统栏高度应用到 [SmartRefreshLayout.setFooterInsetStartPx]
 * @param includeDisplayCutout 顶部偏移是否同时计入异形屏（刘海/挖孔）安全区
 * @param extraHeaderInsetPx 叠加在顶部系统栏高度之上的额外偏移（px）
 * @param extraFooterInsetPx 叠加在底部系统栏高度之上的额外偏移（px）
 */
fun SmartRefreshLayout.applySystemBarsInsets(
    applyHeaderInset: Boolean = true,
    applyFooterInset: Boolean = false,
    includeDisplayCutout: Boolean = true,
    extraHeaderInsetPx: Int = 0,
    extraFooterInsetPx: Int = 0,
): SmartRefreshLayout = apply {
    val typeMask = if (includeDisplayCutout) {
        WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
    } else {
        WindowInsetsCompat.Type.systemBars()
    }
    var lastHeaderInset: Int? = null
    var lastFooterInset: Int? = null
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val systemInsets = insets.getInsets(typeMask)
        var changed = false
        if (applyHeaderInset) {
            val targetHeaderInset = extraHeaderInsetPx + systemInsets.top
            if (lastHeaderInset != targetHeaderInset) {
                setHeaderInsetStartPx(targetHeaderInset)
                lastHeaderInset = targetHeaderInset
                changed = true
            }
        }
        if (applyFooterInset) {
            val targetFooterInset = extraFooterInsetPx + systemInsets.bottom
            if (lastFooterInset != targetFooterInset) {
                setFooterInsetStartPx(targetFooterInset)
                lastFooterInset = targetFooterInset
                changed = true
            }
        }
        if (changed) {
            view.requestLayout()
        }
        insets
    }
    if (isAttachedToWindow) {
        ViewCompat.requestApplyInsets(this)
    }
}
//</editor-fold>

//<editor-fold desc="全局默认构建器 Kotlin 扩展">

/**
 * 使用 Kotlin Lambda 注册全局默认 [RefreshHeader] 构建器。
 */
fun SmartRefreshLayout.Companion.setDefaultHeader(
    creator: (context: Context, layout: RefreshLayout) -> RefreshHeader,
) {
    setDefaultRefreshHeaderCreator { context, layout -> creator(context, layout) }
}

/**
 * 使用 Kotlin Lambda 注册全局默认 [RefreshFooter] 构建器。
 */
fun SmartRefreshLayout.Companion.setDefaultFooter(
    creator: (context: Context, layout: RefreshLayout) -> RefreshFooter,
) {
    setDefaultRefreshFooterCreator { context, layout -> creator(context, layout) }
}

/**
 * 使用 Kotlin Lambda 注册全局默认 [RefreshLayout] 初始化器。
 */
fun SmartRefreshLayout.Companion.setDefaultInitializer(
    initializer: (context: Context, layout: RefreshLayout) -> Unit,
) {
    setDefaultRefreshInitializer { context, layout -> initializer(context, layout) }
}

/**
 * 清空已注册的全局默认 Header、Footer 构建器与布局初始化器。
 */
fun SmartRefreshLayout.Companion.clearDefaultRefreshCreators() {
    setDefaultRefreshHeaderCreator(null)
    setDefaultRefreshFooterCreator(null)
    setDefaultRefreshInitializer(null)
}
//</editor-fold>
