package com.scwang.smart.refresh.layout.api

import android.animation.Animator
import android.animation.ValueAnimator
import com.scwang.smart.refresh.layout.constant.RefreshState

/**
 * 刷新布局核心功能接口，向功能复杂的 [RefreshHeader] 或 [RefreshFooter] 开放内部控制能力。
 */
@Suppress("unused", "UnusedReturnValue", "SameParameterValue")
interface RefreshKernel {

    /**
     * 获取当前核心关联的 [RefreshLayout]。
     */
    fun getRefreshLayout(): RefreshLayout

    /**
     * 获取当前包装的内容组件 [RefreshContent]（在内容视图尚未确定前可能为 `null`）。
     */
    fun getRefreshContent(): RefreshContent?

    /**
     * 请求切换到指定的刷新状态 [state]。
     */
    fun setState(state: RefreshState): RefreshKernel

    //<editor-fold desc="视图位移 Spinner">

    /**
     * 开始执行二级刷新（二楼）展开或关闭。
     *
     * @param open `true` 展开二楼，`false` 关闭二楼
     */
    fun startTwoLevel(open: Boolean): RefreshKernel

    /**
     * 结束并关闭二级刷新（二楼）。
     */
    fun finishTwoLevel(): RefreshKernel

    /**
     * 移动视图到指定偏移位置（命名源自 `SwipeRefreshLayout#moveSpinner`）。
     *
     * @param spinner 目标位置（px，正值为下拉，负值为上拉）
     * @param isDragging `true` 表示手指拖动或自动刷新模拟拖动，`false` 表示回弹动画
     */
    fun moveSpinner(spinner: Int, isDragging: Boolean): RefreshKernel

    /**
     * 通过属性动画将视图平滑位移到指定偏移位置 [endSpinner]（px）。
     *
     * @return 若启动了动画则返回 [ValueAnimator]，若无需位移则返回 `null`
     */
    fun animSpinner(endSpinner: Int): ValueAnimator?
    //</editor-fold>

    //<editor-fold desc="请求事件">

    /**
     * 指定在拖动过程中为 Header 或 Footer 区域绘制纯色背景。
     *
     * @param internal 调用方组件（通常传 `this`）
     * @param backgroundColor 背景色值（ARGB，传 `0` 表示不绘制）
     */
    fun requestDrawBackgroundFor(internal: RefreshComponent, backgroundColor: Int): RefreshKernel

    /**
     * 请求在刷新或加载期间将触摸事件交由组件独立处理（如游戏类 Header）。
     *
     * @param internal 调用方组件（通常传 `this`）
     * @param request `true` 表示请求独立触摸事件
     */
    fun requestNeedTouchEventFor(internal: RefreshComponent, request: Boolean): RefreshKernel

    /**
     * 请求设置该组件默认的内容跟随平移策略（仅在外部未手动设置过时生效）。
     *
     * @param internal 调用方组件（通常传 `this`）
     * @param translation `true` 表示内容跟随移动，`false` 表示内容不移动
     */
    fun requestDefaultTranslationContentFor(
        internal: RefreshComponent,
        translation: Boolean,
    ): RefreshKernel

    /**
     * 请求重新测量 Header 或 Footer 的高度（要求布局高度为 `WRAP_CONTENT`）。
     *
     * @param internal 调用方组件（通常传 `this`）
     */
    fun requestRemeasureHeightFor(internal: RefreshComponent): RefreshKernel

    /**
     * 设置二楼展开与关闭动画时长（单位 ms）。
     */
    fun requestFloorDuration(duration: Int): RefreshKernel

    /**
     * 设置二楼展开状态下，底部区域上滑关闭手势所占高度的比率（默认 `1 / 6f`）。
     */
    fun requestFloorBottomPullUpToCloseRate(rate: Float): RefreshKernel

    /**
     * 当 `autoRefresh` 动画结束时触发后续刷新状态流转。
     *
     * @param animation 结束的动画对象，可为 `null`
     * @param animationOnly `true` 表示仅播放动画、不通知业务监听器
     */
    fun onAutoRefreshAnimationEnd(animation: Animator?, animationOnly: Boolean): RefreshKernel

    /**
     * 当 `autoLoadMore` 动画结束时触发后续加载状态流转。
     *
     * @param animation 结束的动画对象，可为 `null`
     * @param animationOnly `true` 表示仅播放动画、不通知业务监听器
     */
    fun onAutoLoadMoreAnimationEnd(animation: Animator?, animationOnly: Boolean): RefreshKernel
    //</editor-fold>
}
