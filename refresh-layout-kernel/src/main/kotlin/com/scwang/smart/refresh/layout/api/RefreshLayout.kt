package com.scwang.smart.refresh.layout.api

import android.view.View
import android.view.ViewGroup
import android.view.animation.Interpolator
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.FloatRange
import androidx.annotation.IdRes
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnLoadMoreListener
import com.scwang.smart.refresh.layout.listener.OnMultiListener
import com.scwang.smart.refresh.layout.listener.OnRefreshListener
import com.scwang.smart.refresh.layout.listener.OnRefreshLoadMoreListener
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider

/**
 * 刷新布局对外配置与控制接口。
 */
@Suppress("UnusedReturnValue", "SameParameterValue", "unused")
interface RefreshLayout {

    /** 设置 Footer 高度（dp）。 */
    fun setFooterHeight(dp: Float): RefreshLayout

    /** 设置 Footer 高度（px）。 */
    fun setFooterHeightPx(px: Int): RefreshLayout

    /** 设置 Header 高度（dp）。 */
    fun setHeaderHeight(dp: Float): RefreshLayout

    /** 设置 Header 高度（px）。 */
    fun setHeaderHeightPx(px: Int): RefreshLayout

    /** 设置 Header 起始偏移量（dp）。 */
    fun setHeaderInsetStart(dp: Float): RefreshLayout

    /** 设置 Header 起始偏移量（px）。 */
    fun setHeaderInsetStartPx(px: Int): RefreshLayout

    /** 设置 Footer 起始偏移量（dp），用法与 [setHeaderInsetStart] 一致。 */
    fun setFooterInsetStart(dp: Float): RefreshLayout

    /** 设置 Footer 起始偏移量（px），用法与 [setHeaderInsetStartPx] 一致。 */
    fun setFooterInsetStartPx(px: Int): RefreshLayout

    /**
     * 设置显示拖动高度与手指真实拖动高度的阻尼比率（`视图拖动高度 / 手指拖动高度`，默认 `0.5f`）。
     */
    fun setDragRate(@FloatRange(from = 0.0, to = 1.0) rate: Float): RefreshLayout

    /**
     * 设置下拉最大拖动高度与 Header 高度的比率（`>= 10f` 时视为固定像素值）。
     */
    fun setHeaderMaxDragRate(@FloatRange(from = 1.0, to = 10.0) rate: Float): RefreshLayout

    /**
     * 设置上拉最大拖动高度与 Footer 高度的比率（`>= 10f` 时视为固定像素值）。
     */
    fun setFooterMaxDragRate(@FloatRange(from = 1.0, to = 10.0) rate: Float): RefreshLayout

    /**
     * 设置触发刷新距离与 Header 高度的比率（`>= 10f` 时视为固定像素值）。
     */
    fun setHeaderTriggerRate(@FloatRange(from = 0.0, to = 1.0) rate: Float): RefreshLayout

    /**
     * 设置触发加载距离与 Footer 高度的比率（`>= 10f` 时视为固定像素值）。
     */
    fun setFooterTriggerRate(@FloatRange(from = 0.0, to = 1.0) rate: Float): RefreshLayout

    /** 设置回弹动画插值器（用于放手回弹与结束收缩动画）。 */
    fun setReboundInterpolator(interpolator: Interpolator): RefreshLayout

    /** 设置回弹动画时长（ms，用于放手回弹与结束收缩动画）。 */
    fun setReboundDuration(duration: Int): RefreshLayout

    /** 设置指定的 [RefreshFooter]。 */
    fun setRefreshFooter(footer: RefreshFooter): RefreshLayout

    /**
     * 设置指定的 [RefreshFooter] 及宽高参数。
     *
     * @param width 宽度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `MATCH_PARENT`）
     * @param height 高度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `WRAP_CONTENT`）
     */
    fun setRefreshFooter(footer: RefreshFooter, width: Int, height: Int): RefreshLayout

    /** 设置指定的 [RefreshHeader]。 */
    fun setRefreshHeader(header: RefreshHeader): RefreshLayout

    /**
     * 设置指定的 [RefreshHeader] 及宽高参数。
     *
     * @param width 宽度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `MATCH_PARENT`）
     * @param height 高度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `WRAP_CONTENT`）
     */
    fun setRefreshHeader(header: RefreshHeader, width: Int, height: Int): RefreshLayout

    /** 设置指定的内容视图（适用于非 XML 动态构建页面，不适合用于替换空布局）。 */
    fun setRefreshContent(content: View): RefreshLayout

    /**
     * 设置指定的内容视图及宽高参数（适用于非 XML 动态构建页面，不适合用于替换空布局）。
     *
     * @param width 宽度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `MATCH_PARENT`）
     * @param height 高度（px，`MATCH_PARENT` 或 `WRAP_CONTENT`，传 `0` 默认 `MATCH_PARENT`）
     */
    fun setRefreshContent(content: View, width: Int, height: Int): RefreshLayout

    /** 设置是否启用下拉刷新（默认启用）。 */
    fun setEnableRefresh(enabled: Boolean): RefreshLayout

    /**
     * 设置是否启用上拉加载更多（默认在设置加载监听或 Footer 时智能开启）。
     *
     * 仅建议在初始化时调用；若因无更多数据需停止加载，
     * 请使用 [finishLoadMoreWithNoMoreData] 或 [finishRefreshWithNoMoreData]。
     */
    fun setEnableLoadMore(enabled: Boolean): RefreshLayout

    /** 设置是否在列表滚动到底部时自动触发加载事件（默认 `true`）。 */
    fun setEnableAutoLoadMore(enabled: Boolean): RefreshLayout

    /** 设置下拉 Header 时是否同步向下偏移内容视图。 */
    fun setEnableHeaderTranslationContent(enabled: Boolean): RefreshLayout

    /** 设置上拉 Footer 时是否同步向上偏移内容视图。 */
    fun setEnableFooterTranslationContent(enabled: Boolean): RefreshLayout

    /** 设置是否启用越界回弹效果。 */
    fun setEnableOverScrollBounce(enabled: Boolean): RefreshLayout

    /** 设置是否开启纯滚动模式（不触发刷新与加载，仅保留弹性阻尼）。 */
    fun setEnablePureScrollMode(enabled: Boolean): RefreshLayout

    /** 设置加载更多完成后是否自动滚动内容以展示新数据。 */
    fun setEnableScrollContentWhenLoaded(enabled: Boolean): RefreshLayout

    /** 设置刷新完成后是否自动滚动内容以展示新数据。 */
    fun setEnableScrollContentWhenRefreshed(enabled: Boolean): RefreshLayout

    /** 设置内容不满一页时是否允许上拉加载更多。 */
    fun setEnableLoadMoreWhenContentNotFull(enabled: Boolean): RefreshLayout

    /** 设置是否启用越界拖动（仿 iOS 弹性拖动效果）。 */
    fun setEnableOverScrollDrag(enabled: Boolean): RefreshLayout

    /** 设置没有更多数据后 Footer 是否紧跟内容底部展示。 */
    fun setEnableFooterFollowWhenNoMoreData(enabled: Boolean): RefreshLayout

    /** 设置当 Header 处于 `FixedBehind` 样式时是否裁剪被内容遮挡的部分。 */
    fun setEnableClipHeaderWhenFixedBehind(enabled: Boolean): RefreshLayout

    /** 设置当 Footer 处于 `FixedBehind` 样式时是否裁剪被内容遮挡的部分。 */
    fun setEnableClipFooterWhenFixedBehind(enabled: Boolean): RefreshLayout

    /** 设置是否启用嵌套滚动支持。 */
    fun setEnableNestedScroll(enabled: Boolean): RefreshLayout

    /** 设置固定在 Header 下方的视图 ID，可在 Footer 滚动时保持不跟随滚动。 */
    fun setFixedHeaderViewId(@IdRes id: Int): RefreshLayout

    /** 设置固定在 Footer 上方的视图 ID，可在 Header 滚动时保持不跟随滚动。 */
    fun setFixedFooterViewId(@IdRes id: Int): RefreshLayout

    /** 设置下拉 Header 时跟随滚动的目标视图 ID（默认为整个内容视图）。 */
    fun setHeaderTranslationViewId(@IdRes id: Int): RefreshLayout

    /** 设置上拉 Footer 时跟随滚动的目标视图 ID（默认为整个内容视图）。 */
    fun setFooterTranslationViewId(@IdRes id: Int): RefreshLayout

    /** 设置刷新过程中是否禁止操作内容视图。 */
    fun setDisableContentWhenRefresh(disable: Boolean): RefreshLayout

    /** 设置加载过程中是否禁止操作内容视图。 */
    fun setDisableContentWhenLoading(disable: Boolean): RefreshLayout

    /** 单独设置下拉刷新监听器（传 `null` 清除）。 */
    fun setOnRefreshListener(listener: OnRefreshListener?): RefreshLayout

    /** 单独设置上拉加载监听器（传 `null` 清除）。 */
    fun setOnLoadMoreListener(listener: OnLoadMoreListener?): RefreshLayout

    /** 同时设置刷新和加载组合监听器（传 `null` 清除）。 */
    fun setOnRefreshLoadMoreListener(listener: OnRefreshLoadMoreListener?): RefreshLayout

    /**
     * 设置多功能监听器（传 `null` 清除），推荐使用 [com.scwang.smart.refresh.layout.simple.SimpleMultiListener]。
     */
    fun setOnMultiListener(listener: OnMultiListener?): RefreshLayout

    /**
     * 设置滚动边界判断器（传 `null` 恢复默认），推荐使用 [com.scwang.smart.refresh.layout.simple.SimpleBoundaryDecider]。
     */
    fun setScrollBoundaryDecider(boundary: ScrollBoundaryDecider?): RefreshLayout

    /** 设置主题颜色值（`@ColorInt`，通常依次为 `primaryColor` 与 `accentColor`）。 */
    fun setPrimaryColors(@ColorInt vararg primaryColors: Int): RefreshLayout

    /** 通过颜色资源 ID 设置主题颜色（`@ColorRes`，通常依次为 `primaryColor` 与 `accentColor`）。 */
    fun setPrimaryColorsId(@ColorRes vararg primaryColorId: Int): RefreshLayout

    /** 完成刷新（默认成功）。 */
    fun finishRefresh(): RefreshLayout

    /** 延时完成刷新（[delayed] 单位 ms）。 */
    fun finishRefresh(delayed: Int): RefreshLayout

    /**
     * 完成刷新并指定是否成功（[success] 会影响上次更新时间的记录）。
     */
    fun finishRefresh(success: Boolean): RefreshLayout

    /**
     * 完成刷新（完整参数版本）。
     *
     * @param delayed 开始延时（ms，非负整数；小于 0 时按 0 处理）
     * @param success 数据是否成功刷新
     * @param noMoreData 是否标记为没有更多数据（`true` 标记、`false` 重置、`null` 保持不变）
     */
    fun finishRefresh(delayed: Int, success: Boolean, noMoreData: Boolean?): RefreshLayout

    /** 完成刷新并标记没有更多数据。 */
    fun finishRefreshWithNoMoreData(): RefreshLayout

    /** 完成加载更多（默认成功）。 */
    fun finishLoadMore(): RefreshLayout

    /** 延时完成加载更多（[delayed] 单位 ms）。 */
    fun finishLoadMore(delayed: Int): RefreshLayout

    /** 完成加载更多并指定是否成功。 */
    fun finishLoadMore(success: Boolean): RefreshLayout

    /**
     * 完成加载更多（完整参数版本）。
     *
     * @param delayed 开始延时（ms，非负整数；小于 0 时按 0 处理）
     * @param success 数据是否加载成功
     * @param noMoreData 是否标记为没有更多数据
     */
    fun finishLoadMore(delayed: Int, success: Boolean, noMoreData: Boolean): RefreshLayout

    /** 完成加载更多并标记没有更多数据。 */
    fun finishLoadMoreWithNoMoreData(): RefreshLayout

    /**
     * 关闭当前打开的 Header 或 Footer（不能替代 [finishRefresh] 和 [finishLoadMore]）。
     *
     * 注意：
     * 1. [closeHeaderOrFooter] 任意状态下都可关闭 Header/Footer，并可撤销尚未完成回调的自定义 `autoOpen` 打开动画；
     * 2. [finishRefresh] 和 [finishLoadMore] 用于完成已进入刷新/加载态的业务流程（或取消尚未启动的自动预约及内置回弹动画），
     *    不会打断未设置内置 `reboundAnimator` 的自定义 `autoOpen` 拖动动画。
     */
    fun closeHeaderOrFooter(): RefreshLayout

    /**
     * 设置“没有更多数据”状态。
     *
     * 建议优先使用 [resetNoMoreData]、[finishRefreshWithNoMoreData] 或 [finishLoadMoreWithNoMoreData]，
     * 以使状态切换与结束动画保持同步。
     */
    fun setNoMoreData(noMoreData: Boolean): RefreshLayout

    /** 恢复“没有更多数据”之前的原始可加载状态。 */
    fun resetNoMoreData(): RefreshLayout

    /** 获取当前 [RefreshHeader]，未设置或不是 [RefreshHeader] 类型时返回 `null`。 */
    fun getRefreshHeader(): RefreshHeader?

    /** 获取当前 [RefreshFooter]，未设置或不是 [RefreshFooter] 类型时返回 `null`。 */
    fun getRefreshFooter(): RefreshFooter?

    /** 获取当前主状态 [RefreshState]。 */
    fun getState(): RefreshState

    /** 获取刷新布局对应的实体 [ViewGroup]。 */
    fun getLayout(): ViewGroup

    /**
     * 显示刷新动画并触发刷新事件。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoRefresh(): Boolean

    /**
     * 延时显示刷新动画并触发刷新事件（[delayed] 单位 ms）。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoRefresh(delayed: Int): Boolean

    /**
     * 仅显示刷新动画，不触发刷新事件（需外部在合适时机调用 [finishRefresh] 关闭）。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoRefreshAnimationOnly(): Boolean

    /**
     * 显示刷新动画（多功能配置版本）。
     *
     * @param delayed 延时启动时间（ms）
     * @param duration 拖拽动画持续时长（ms）
     * @param dragRate 拉拽高度比率（`>= 10f` 时视为像素值）
     * @param animationOnly `true` 表示仅播放动画、不触发刷新事件
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoRefresh(delayed: Int, duration: Int, dragRate: Float, animationOnly: Boolean): Boolean

    /**
     * 显示加载动画并触发加载事件。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoLoadMore(): Boolean

    /**
     * 延时显示加载动画并触发加载事件（[delayed] 单位 ms）。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoLoadMore(delayed: Int): Boolean

    /**
     * 仅显示加载动画，不触发加载事件。
     *
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoLoadMoreAnimationOnly(): Boolean

    /**
     * 显示加载动画（多功能配置版本）。
     *
     * @param delayed 延时启动时间（ms）
     * @param duration 拖拽动画持续时长（ms）
     * @param dragRate 拉拽高度比率（`>= 10f` 时视为像素值）
     * @param animationOnly `true` 表示仅播放动画、不触发加载事件
     * @return 状态符合并成功启动返回 `true`，否则返回 `false`
     */
    fun autoLoadMore(delayed: Int, duration: Int, dragRate: Float, animationOnly: Boolean): Boolean

    /** 判断当前是否正在刷新。 */
    fun isRefreshing(): Boolean

    /** 判断当前是否正在加载更多。 */
    fun isLoading(): Boolean
}
