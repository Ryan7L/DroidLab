package com.scwang.smart.refresh.layout

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.makeMeasureSpec
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.AnimationUtils
import android.view.animation.Interpolator
import android.widget.Scroller
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.NestedScrollingParent3
import androidx.core.view.NestedScrollingParentHelper
import androidx.core.view.ViewCompat
import androidx.core.view.isGone
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.DimensionStatus
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.internal.NestedScrollCoordinator
import com.scwang.smart.refresh.layout.internal.RefreshAnimator
import com.scwang.smart.refresh.layout.internal.RefreshCompletionHandler
import com.scwang.smart.refresh.layout.internal.RefreshLayoutGeometry
import com.scwang.smart.refresh.layout.internal.RefreshMeasure
import com.scwang.smart.refresh.layout.internal.RefreshObserverRegistry
import com.scwang.smart.refresh.layout.internal.RefreshStateMachine
import com.scwang.smart.refresh.layout.internal.RefreshTaskManager
import com.scwang.smart.refresh.layout.internal.RefreshTouchHandler
import com.scwang.smart.refresh.layout.kernel.R
import com.scwang.smart.refresh.layout.listener.DefaultRefreshFooterCreator
import com.scwang.smart.refresh.layout.listener.DefaultRefreshHeaderCreator
import com.scwang.smart.refresh.layout.listener.DefaultRefreshInitializer
import com.scwang.smart.refresh.layout.listener.OnLoadMoreListener
import com.scwang.smart.refresh.layout.listener.OnMultiListener
import com.scwang.smart.refresh.layout.listener.OnRefreshListener
import com.scwang.smart.refresh.layout.listener.OnRefreshLoadMoreListener
import com.scwang.smart.refresh.layout.listener.OnStateChangedListener
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import com.scwang.smart.refresh.layout.observer.RefreshDirection
import com.scwang.smart.refresh.layout.observer.RefreshObserverHandle
import com.scwang.smart.refresh.layout.observer.RefreshRequest
import com.scwang.smart.refresh.layout.observer.RefreshSnapshot
import com.scwang.smart.refresh.layout.util.SmartUtil
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.dp2px
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.fling
import com.scwang.smart.refresh.layout.wrapper.RefreshContentWrapper
import com.scwang.smart.refresh.layout.wrapper.RefreshFooterWrapper
import com.scwang.smart.refresh.layout.wrapper.RefreshHeaderWrapper
import java.lang.System.currentTimeMillis
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 智能下拉刷新与上拉加载布局（SmartRefreshLayout 核心容器）。
 *
 * 作为外观与宿主，协调 [RefreshHeader]、[RefreshFooter] 与 [RefreshContent] 的测量、布局、绘制、
 * 多点触摸分发、嵌套滚动（[NestedScrollingParent3]）、状态机流转（[RefreshState]）及只读观察者订阅，
 * 并通过 [RefreshKernelImpl] 向自定义刷新组件暴露内部位移与状态控制能力。
 */
@Suppress("unused")
@SuppressLint("RestrictedApi")
open class SmartRefreshLayout : ViewGroup, RefreshLayout, NestedScrollingParent3 {

    //<editor-fold desc="属性变量 property and variable">

    //<editor-fold desc="滑动属性">
    /** 系统判定为滑动的最小位移阈值（px） */
    @JvmField protected var mTouchSlop: Int = 0
    /** 当前偏移量：大于 0 表示下拉位移，小于 0 表示上拉位移 */
    @JvmField protected var mSpinner: Int = 0
    /** 上一次伪造事件流转时的偏移量 */
    @JvmField protected var mLastSpinner: Int = 0
    /** 手指按下（ACTION_DOWN）瞬间的偏移量 */
    @JvmField protected var mTouchSpinner: Int = 0
    /** 二楼展开动画时长（ms） */
    @JvmField protected var mFloorDuration: Int = 300
    /** 回弹动画默认时长（ms） */
    @JvmField protected var mReboundDuration: Int = 300
    /** 屏幕高度（px），用于阻尼拉伸计算 */
    @JvmField protected var mScreenHeightPixels: Int = 0
    /** 拖动起始点 X 坐标 */
    @JvmField protected var mTouchX: Float = 0f
    /** 拖动起始点 Y 坐标 */
    @JvmField protected var mTouchY: Float = 0f
    /** 最近一次触摸焦点 X 坐标（用于 Header/Footer 水平拖动效果） */
    @JvmField protected var mLastTouchX: Float = 0f
    /** 最近一次触摸焦点 Y 坐标（用于多点触摸平滑过渡） */
    @JvmField protected var mLastTouchY: Float = 0f
    /** 阻尼拖动比率（显示高度与手指位移的比例） */
    @JvmField protected var mDragRate: Float = 0.5f
    /** 当前拖动方向：`'n'` 未确定、`'h'` 水平、`'v'` 竖直 */
    @JvmField protected var mDragDirection: Char = 'n'
    /** 是否正处于本容器接管的拖动状态 */
    @JvmField protected var mIsBeingDragged: Boolean = false
    /** ACTION_DOWN 是否被子视图消费 */
    @JvmField protected var mSuperDispatchTouchEvent: Boolean = false
    /** 子视图是否通过嵌套滚动机制请求禁止父容器拦截触摸事件 */
    @JvmField protected var mEnableDisallowIntercept: Boolean = false
    /** 固定在顶部的视图 ID */
    @JvmField protected var mFixedHeaderViewId: Int = NO_ID
    /** 固定在底部的视图 ID */
    @JvmField protected var mFixedFooterViewId: Int = NO_ID
    /** 下拉时跟随偏移的目标视图 ID */
    @JvmField protected var mHeaderTranslationViewId: Int = NO_ID
    /** 上拉时跟随偏移的目标视图 ID */
    @JvmField protected var mFooterTranslationViewId: Int = NO_ID

    /** 系统最小惯性滑动速度（px/s） */
    @JvmField protected var mMinimumVelocity: Int = 0
    /** 系统最大惯性滑动速度（px/s） */
    @JvmField protected var mMaximumVelocity: Int = 0
    /** 最近一次抬手计算得到的竖直速度（px/s） */
    @JvmField protected var mCurrentVelocity: Int = 0
    /** 模拟列表惯性滚动以监测触边回弹的 Scroller */
    @JvmField protected var mScroller: Scroller? = null
    /** 触摸速度追踪器 */
    @JvmField protected var mVelocityTracker: VelocityTracker? = null
    /** 回弹动画插值器 */
    @JvmField protected var mReboundInterpolator: Interpolator? = null
    //</editor-fold>

    //<editor-fold desc="功能属性">
    /** 主题颜色数组（通常首元素为主背景色，次元素为强调/文字色） */
    @JvmField protected var mPrimaryColors: IntArray? = null
    /** 是否启用下拉刷新 */
    @JvmField protected var mEnableRefresh: Boolean = true
    /** 是否启用上拉加载更多 */
    @JvmField protected var mEnableLoadMore: Boolean = false
    /** Header 为 [SpinnerStyle.FixedBehind] 样式时是否裁剪遮挡区域 */
    @JvmField protected var mEnableClipHeaderWhenFixedBehind: Boolean = true
    /** Footer 为 [SpinnerStyle.FixedBehind] 样式时是否裁剪遮挡区域 */
    @JvmField protected var mEnableClipFooterWhenFixedBehind: Boolean = true
    /** 下拉时是否同步平移内容视图 */
    @JvmField protected var mEnableHeaderTranslationContent: Boolean = true
    /** 上拉时是否同步平移内容视图 */
    @JvmField protected var mEnableFooterTranslationContent: Boolean = true
    /** 全部数据加载完毕后 Footer 是否跟随内容显示 */
    @JvmField protected var mEnableFooterFollowWhenNoMoreData: Boolean = false
    /** 是否在布局编辑模式（预览）中显示 Header/Footer */
    @JvmField protected var mEnablePreviewInEditMode: Boolean = true
    /** 是否启用惯性越界回弹 */
    @JvmField protected var mEnableOverScrollBounce: Boolean = true
    /** 是否启用手动越界拖动（仿 iOS 弹性效果） */
    @JvmField protected var mEnableOverScrollDrag: Boolean = false
    /** 列表滚动到底部时是否自动触发加载更多 */
    @JvmField protected var mEnableAutoLoadMore: Boolean = true
    /** 是否启用纯滚动模式（隐藏 Header/Footer，仅保留越界回弹） */
    @JvmField protected var mEnablePureScrollMode: Boolean = false
    /** 加载更多完成后是否自动滚动内容以展示新数据 */
    @JvmField protected var mEnableScrollContentWhenLoaded: Boolean = true
    /** 刷新完成后是否自动滚动内容 */
    @JvmField protected var mEnableScrollContentWhenRefreshed: Boolean = true
    /** 内容不足一屏时是否仍允许上拉加载更多 */
    @JvmField protected var mEnableLoadMoreWhenContentNotFull: Boolean = true
    /** 是否启用嵌套滚动 */
    @JvmField protected var mEnableNestedScrolling: Boolean = true
    /** 正在刷新时是否禁止操作内容视图 */
    @JvmField protected var mDisableContentWhenRefresh: Boolean = false
    /** 正在加载时是否禁止操作内容视图 */
    @JvmField protected var mDisableContentWhenLoading: Boolean = false
    /** 是否已标记为全部加载完成（无更多数据） */
    @JvmField protected var mFooterNoMoreData: Boolean = false
    /** 当前 Footer 是否实际支持并生效了无更多数据状态 */
    @JvmField protected var mFooterNoMoreDataEffective: Boolean = false

    /** 是否已显式配置过加载更多开关（用于控制智能开启行为） */
    @JvmField protected var mManualLoadMore: Boolean = false
    /** 是否已显式配置过下拉内容平移开关 */
    @JvmField protected var mManualHeaderTranslationContent: Boolean = false
    /** 是否已显式配置过上拉内容平移开关 */
    @JvmField protected var mManualFooterTranslationContent: Boolean = false
    //</editor-fold>

    //<editor-fold desc="监听属性">
    /** 下拉刷新监听器 */
    @JvmField protected var mRefreshListener: OnRefreshListener? = null
    /** 上拉加载更多监听器 */
    @JvmField protected var mLoadMoreListener: OnLoadMoreListener? = null
    /** 多功能综合事件监听器 */
    @JvmField protected var mOnMultiListener: OnMultiListener? = null
    /** 自定义滚动边界判定器 */
    @JvmField protected var mScrollBoundaryDecider: ScrollBoundaryDecider? = null
    //</editor-fold>

    //<editor-fold desc="嵌套滚动">
    /** 当前嵌套滚动会话中累计未消费的竖直位移 */
    @JvmField protected var mTotalUnconsumed: Int = 0
    /** 当前是否处于嵌套滚动过程中 */
    @JvmField protected var mNestedInProgress: Boolean = false
    /** 嵌套滚动窗口偏移量复用数组 */
    @JvmField protected var mParentOffsetInWindow: IntArray = IntArray(2)
    /** 嵌套滚动子视图辅助器（按滚动类型精确跟踪实际承接的外层父容器） */
    @JvmField protected var mNestedChild: NestedScrollingChildHelper = TrackingNestedScrollingChildHelper(this)
    /** 嵌套滚动父视图辅助器 */
    @JvmField protected var mNestedParent: NestedScrollingParentHelper = NestedScrollingParentHelper(this)

    /** 嵌套滚动内部协调器（负责 Parent3/Parent2/Parent1 消费隔离与脱离窗口状态清理） */
    private val mNestedScrollCoordinator: NestedScrollCoordinator = NestedScrollCoordinator(
        object : NestedScrollCoordinator.Host {
            override val hostView: View get() = this@SmartRefreshLayout
            override val nestedChild: NestedScrollingChildHelper get() = mNestedChild
            override val nestedParent: NestedScrollingParentHelper get() = mNestedParent
            override val parentOffsetInWindow: IntArray get() = mParentOffsetInWindow
            override val isEnabled: Boolean get() = this@SmartRefreshLayout.isEnabled
            override val isNestedScrollingEnabled: Boolean get() = this@SmartRefreshLayout.isNestedScrollingEnabled
            override val enableOverScrollDrag: Boolean get() = mEnableOverScrollDrag
            override val enableRefresh: Boolean get() = mEnableRefresh
            override val enableLoadMore: Boolean get() = mEnableLoadMore
            override var footerLocked: Boolean
                get() = mFooterLocked
                set(value) {
                    mFooterLocked = value
                }
            override var totalUnconsumed: Int
                get() = mTotalUnconsumed
                set(value) {
                    mTotalUnconsumed = value
                }
            override var nestedInProgress: Boolean
                get() = mNestedInProgress
                set(value) {
                    mNestedInProgress = value
                }
            override val spinner: Int get() = mSpinner
            override val viceState: RefreshState get() = mViceState
            override val contentView: View? get() = mRefreshContent?.getView()
            override val scrollBoundaryDecider: ScrollBoundaryDecider? get() = mScrollBoundaryDecider

            override fun interceptAnimatorOnDown() {
                interceptAnimatorByAction(MotionEvent.ACTION_DOWN)
            }

            override fun moveSpinnerInfinitely(spinner: Float) {
                this@SmartRefreshLayout.moveSpinnerInfinitely(spinner)
            }

            override fun setKernelState(state: RefreshState) {
                mKernel.setState(state)
            }

            override fun onOverSpinner() {
                overSpinner()
            }

            override fun dispatchLegacyOnNestedScroll(
                target: View,
                dxConsumed: Int,
                dyConsumed: Int,
                dxUnconsumed: Int,
                dyUnconsumed: Int,
            ) {
                this@SmartRefreshLayout.onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed)
            }
        },
    )

    /** 内部延时任务与动画生命周期管理器（统一管理自动加载轮次、回弹动画取消与 detach 清理） */
    private val mTaskManager: RefreshTaskManager = RefreshTaskManager { mHandler }

    /** 独立状态/快照观察者与单所有权业务请求处理器注册表（无订阅者时零分配、不影响传统监听器） */
    private val mObserverRegistry: RefreshObserverRegistry = RefreshObserverRegistry()

    /** 状态机按需短路查询刷新/加载开关的零分配提供器 */
    private val mStateMachineConditions: RefreshStateMachine.ConditionProvider =
        object : RefreshStateMachine.ConditionProvider {
            override fun isRefreshEnabled(): Boolean = isEnableRefreshOrLoadMore(mEnableRefresh)
            override fun isLoadMoreEnabled(): Boolean = isEnableRefreshOrLoadMore(mEnableLoadMore)
        }

    /** 内部动画与惯性协调器（负责回弹属性动画、越界回弹、虚拟惯性与打断判定） */
    private val mAnimator: RefreshAnimator = RefreshAnimator(
        host = object : RefreshAnimator.Host {
            override val spinner: Int get() = mSpinner
            override val state: RefreshState get() = mState
            override val viceState: RefreshState get() = mViceState
            override val headerHeight: Int get() = mHeaderHeight
            override val footerHeight: Int get() = mFooterHeight
            override val minimumVelocity: Int get() = mMinimumVelocity
            override val currentVelocity: Int get() = mCurrentVelocity
            override val enableRefresh: Boolean get() = mEnableRefresh
            override val enableLoadMore: Boolean get() = mEnableLoadMore
            override val enableOverScrollDrag: Boolean get() = mEnableOverScrollDrag
            override val enableOverScrollBounce: Boolean get() = mEnableOverScrollBounce
            override val enableAutoLoadMore: Boolean get() = mEnableAutoLoadMore
            override val enableFooterFollowWhenNoMoreData: Boolean get() = mEnableFooterFollowWhenNoMoreData
            override val footerNoMoreData: Boolean get() = mFooterNoMoreData
            override val footerNoMoreDataEffective: Boolean get() = mFooterNoMoreDataEffective
            override val scroller: Scroller? get() = mScroller
            override val refreshContent: RefreshContent? get() = mRefreshContent
            override var verticalPermit: Boolean
                get() = mVerticalPermit
                set(value) {
                    mVerticalPermit = value
                }
            override var animationRunnable: Runnable?
                get() = this@SmartRefreshLayout.animationRunnable
                set(value) {
                    this@SmartRefreshLayout.animationRunnable = value
                    notifySnapshotObserversIfNeeded()
                }
            override var reboundAnimator: ValueAnimator?
                get() = this@SmartRefreshLayout.reboundAnimator
                set(value) {
                    this@SmartRefreshLayout.reboundAnimator = value
                    notifySnapshotObserversIfNeeded()
                }

            override fun isLoadMoreEffective(): Boolean = isEnableRefreshOrLoadMore(mEnableLoadMore)

            override fun moveSpinner(spinner: Int, isDragging: Boolean) {
                mKernel.moveSpinner(spinner, isDragging)
            }

            override fun notifyStateChanged(state: RefreshState) {
                this@SmartRefreshLayout.notifyStateChanged(state)
            }

            override fun setViceState(state: RefreshState) {
                this@SmartRefreshLayout.setViceState(state)
            }

            override fun setKernelState(state: RefreshState) {
                mKernel.setState(state)
            }

            override fun createAndStartFlingRunnable(velocity: Float): Runnable? =
                FlingRunnable(velocity).start()

            override fun createBounceRunnable(velocity: Float, smoothDistance: Int): Runnable =
                BounceRunnable(velocity, smoothDistance)

            override fun triggerAnimSpinnerBounce(velocity: Float) {
                animSpinnerBounce(velocity)
            }

            override fun invalidateView() {
                invalidate()
            }
        },
        taskManager = mTaskManager,
    )

    /** 内部触摸与手势分发处理器（负责多指焦点追踪、45° 方向判定与越零伪造事件交接） */
    private val mTouchHandler: RefreshTouchHandler = RefreshTouchHandler(
        object : RefreshTouchHandler.Host {
            override val isEnabled: Boolean get() = this@SmartRefreshLayout.isEnabled
            override val width: Int get() = this@SmartRefreshLayout.width
            override val measuredHeight: Int get() = this@SmartRefreshLayout.measuredHeight
            override val parent: android.view.ViewParent? get() = this@SmartRefreshLayout.parent
            override val touchSlop: Int get() = mTouchSlop
            override val maximumVelocity: Int get() = mMaximumVelocity
            override val spinner: Int get() = mSpinner
            override var lastSpinner: Int
                get() = mLastSpinner
                set(value) {
                    mLastSpinner = value
                }
            override var touchSpinner: Int
                get() = mTouchSpinner
                set(value) {
                    mTouchSpinner = value
                }
            override var currentVelocity: Int
                get() = mCurrentVelocity
                set(value) {
                    mCurrentVelocity = value
                }
            override var touchX: Float
                get() = mTouchX
                set(value) {
                    mTouchX = value
                }
            override var touchY: Float
                get() = mTouchY
                set(value) {
                    mTouchY = value
                }
            override var lastTouchX: Float
                get() = mLastTouchX
                set(value) {
                    mLastTouchX = value
                }
            override var lastTouchY: Float
                get() = mLastTouchY
                set(value) {
                    mLastTouchY = value
                }
            override var lastTouchXOnActionDown: Float
                get() = mLastTouchXOnActionDown
                set(value) {
                    mLastTouchXOnActionDown = value
                }
            override var lastTouchYOnActionDown: Float
                get() = mLastTouchYOnActionDown
                set(value) {
                    mLastTouchYOnActionDown = value
                }
            override var lastTimeOnActionDown: Long
                get() = mLastTimeOnActionDown
                set(value) {
                    mLastTimeOnActionDown = value
                }
            override var dragDirection: Char
                get() = mDragDirection
                set(value) {
                    mDragDirection = value
                }
            override var isBeingDragged: Boolean
                get() = mIsBeingDragged
                set(value) {
                    mIsBeingDragged = value
                }
            override var superDispatchTouchEventFlag: Boolean
                get() = mSuperDispatchTouchEvent
                set(value) {
                    mSuperDispatchTouchEvent = value
                }
            override var enableDisallowIntercept: Boolean
                get() = mEnableDisallowIntercept
                set(value) {
                    mEnableDisallowIntercept = value
                }
            override val enableRefresh: Boolean get() = mEnableRefresh
            override val enableLoadMore: Boolean get() = mEnableLoadMore
            override val enableOverScrollDrag: Boolean get() = mEnableOverScrollDrag
            override val disableContentWhenRefresh: Boolean get() = mDisableContentWhenRefresh
            override val disableContentWhenLoading: Boolean get() = mDisableContentWhenLoading
            override val headerNeedTouchEventWhenRefreshing: Boolean get() = mHeaderNeedTouchEventWhenRefreshing
            override val footerNeedTouchEventWhenLoading: Boolean get() = mFooterNeedTouchEventWhenLoading
            override val twoLevelBottomPullUpToCloseRate: Float get() = mTwoLevelBottomPullUpToCloseRate
            override val nestedInProgress: Boolean get() = mNestedInProgress
            override val totalUnconsumed: Int get() = mTotalUnconsumed
            override var footerLocked: Boolean
                get() = mFooterLocked
                set(value) {
                    mFooterLocked = value
                }
            override val state: RefreshState get() = mState
            override val viceState: RefreshState get() = mViceState
            override val refreshHeader: RefreshComponent? get() = mRefreshHeader
            override val refreshFooter: RefreshComponent? get() = mRefreshFooter
            override val refreshContent: RefreshContent? get() = mRefreshContent
            override val scroller: Scroller? get() = mScroller
            override var falsifyEvent: MotionEvent?
                get() = mFalsifyEvent
                set(value) {
                    mFalsifyEvent = value
                }

            override fun ensureVelocityTracker(): VelocityTracker =
                this@SmartRefreshLayout.ensureVelocityTracker()

            override fun recycleVelocityTracker() {
                mVelocityTracker?.recycle()
                mVelocityTracker = null
            }

            override fun isRefreshEffective(): Boolean = isEnableRefreshOrLoadMore(mEnableRefresh)

            override fun isLoadMoreEffective(): Boolean = isEnableRefreshOrLoadMore(mEnableLoadMore)

            override fun superDispatchTouchEvent(e: MotionEvent): Boolean =
                super@SmartRefreshLayout.dispatchTouchEvent(e)

            override fun superRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
                super@SmartRefreshLayout.requestDisallowInterceptTouchEvent(disallowIntercept)
            }

            override fun interceptAnimatorByAction(action: Int): Boolean =
                this@SmartRefreshLayout.interceptAnimatorByAction(action)

            override fun startFlingIfNeed(flingVelocity: Float): Boolean =
                this@SmartRefreshLayout.startFlingIfNeed(flingVelocity)

            override fun moveSpinnerInfinitely(spinner: Float) {
                this@SmartRefreshLayout.moveSpinnerInfinitely(spinner)
            }

            override fun setKernelState(state: RefreshState) {
                mKernel.setState(state)
            }

            override fun overSpinner() {
                this@SmartRefreshLayout.overSpinner()
            }
        },
        taskManager = mTaskManager,
    )

    /** 内部测量协调器（负责 Header、Footer、Content 的测量与 DimensionStatus 演进） */
    private val mMeasure: RefreshMeasure = RefreshMeasure(
        object : RefreshMeasure.Host {
            override val childCount: Int get() = super@SmartRefreshLayout.getChildCount()
            override val isInEditMode: Boolean get() = this@SmartRefreshLayout.isInEditMode
            override val enablePreviewInEditMode: Boolean get() = mEnablePreviewInEditMode
            override val paddingLeft: Int get() = this@SmartRefreshLayout.paddingLeft
            override val paddingRight: Int get() = this@SmartRefreshLayout.paddingRight
            override val paddingTop: Int get() = this@SmartRefreshLayout.paddingTop
            override val paddingBottom: Int get() = this@SmartRefreshLayout.paddingBottom
            override val suggestedMinimumWidth: Int get() = super@SmartRefreshLayout.getSuggestedMinimumWidth()
            override val suggestedMinimumHeight: Int get() = super@SmartRefreshLayout.getSuggestedMinimumHeight()
            override val spinner: Int get() = mSpinner
            override val enableRefresh: Boolean get() = mEnableRefresh
            override val enableLoadMore: Boolean get() = mEnableLoadMore
            override val enableHeaderTranslationContent: Boolean get() = mEnableHeaderTranslationContent
            override val enableFooterTranslationContent: Boolean get() = mEnableFooterTranslationContent
            override var headerHeight: Int
                get() = mHeaderHeight
                set(value) {
                    mHeaderHeight = value
                }
            override var headerHeightStatus: DimensionStatus
                get() = mHeaderHeightStatus
                set(value) {
                    mHeaderHeightStatus = value
                }
            override val headerMaxDragRate: Float get() = mHeaderMaxDragRate
            override var footerHeight: Int
                get() = mFooterHeight
                set(value) {
                    mFooterHeight = value
                }
            override var footerHeightStatus: DimensionStatus
                get() = mFooterHeightStatus
                set(value) {
                    mFooterHeightStatus = value
                }
            override val footerMaxDragRate: Float get() = mFooterMaxDragRate
            override val refreshHeader: RefreshComponent? get() = mRefreshHeader
            override val refreshFooter: RefreshComponent? get() = mRefreshFooter
            override val refreshContent: RefreshContent? get() = mRefreshContent
            override val kernel: RefreshKernel get() = mKernel
            override val defaultMarginLp: MarginLayoutParams get() = sDefaultMarginLP

            override fun getChildAt(index: Int): View = super@SmartRefreshLayout.getChildAt(index)

            override fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean =
                this@SmartRefreshLayout.isEnableRefreshOrLoadMore(enable)

            override fun isEnableTranslationContent(enable: Boolean, internal: RefreshComponent?): Boolean =
                this@SmartRefreshLayout.isEnableTranslationContent(enable, internal)

            override fun applyMeasuredDimension(measuredWidth: Int, measuredHeight: Int) {
                super@SmartRefreshLayout.setMeasuredDimension(measuredWidth, measuredHeight)
            }

            override fun onMeasureComplete() {
                mLastTouchX = measuredWidth / 2f
            }
        },
    )

    /** 内部收尾与自动触发协调器（负责 finishRefresh/finishLoadMore/closeHeaderOrFooter/autoRefresh/autoLoadMore） */
    private val mCompletionHandler: RefreshCompletionHandler = RefreshCompletionHandler(
        host = object : RefreshCompletionHandler.Host {
            override val refreshLayout: RefreshLayout get() = this@SmartRefreshLayout
            override val measuredWidth: Int get() = this@SmartRefreshLayout.measuredWidth
            override val state: RefreshState get() = mState
            override var viceState: RefreshState
                get() = mViceState
                set(value) {
                    if (mViceState !== value) {
                        mViceState = value
                        notifySnapshotObserversIfNeeded()
                    }
                }
            override val spinner: Int get() = mSpinner
            override val headerHeight: Int get() = mHeaderHeight
            override val footerHeight: Int get() = mFooterHeight
            override val headerTriggerRate: Float get() = mHeaderTriggerRate
            override val footerTriggerRate: Float get() = mFooterTriggerRate
            override val reboundDuration: Int get() = mReboundDuration
            override val reboundInterpolator: Interpolator? get() = mReboundInterpolator
            override val touchSlop: Int get() = mTouchSlop
            override var touchY: Float
                get() = mTouchY
                set(value) {
                    mTouchY = value
                }
            override var touchSpinner: Int
                get() = mTouchSpinner
                set(value) {
                    mTouchSpinner = value
                }
            override var lastTouchX: Float
                get() = mLastTouchX
                set(value) {
                    mLastTouchX = value
                }
            override val lastTouchY: Float get() = mLastTouchY
            override var isBeingDragged: Boolean
                get() = mIsBeingDragged
                set(value) {
                    mIsBeingDragged = value
                }
            override var nestedInProgress: Boolean
                get() = mNestedInProgress
                set(value) {
                    mNestedInProgress = value
                }
            override var totalUnconsumed: Int
                get() = mTotalUnconsumed
                set(value) {
                    mTotalUnconsumed = value
                }
            override var footerLocked: Boolean
                get() = mFooterLocked
                set(value) {
                    mFooterLocked = value
                }
            override val enableRefresh: Boolean get() = mEnableRefresh
            override val enableLoadMore: Boolean get() = mEnableLoadMore
            override val enableScrollContentWhenRefreshed: Boolean get() = mEnableScrollContentWhenRefreshed
            override val enableScrollContentWhenLoaded: Boolean get() = mEnableScrollContentWhenLoaded
            override val enableFooterTranslationContent: Boolean get() = mEnableFooterTranslationContent
            override val enableFooterFollowWhenNoMoreData: Boolean get() = mEnableFooterFollowWhenNoMoreData
            override val footerNoMoreData: Boolean get() = mFooterNoMoreData
            override val refreshHeader: RefreshComponent? get() = mRefreshHeader
            override val refreshFooter: RefreshComponent? get() = mRefreshFooter
            override val refreshContent: RefreshContent? get() = mRefreshContent
            override val multiListener: OnMultiListener? get() = mOnMultiListener
            override val kernel: RefreshKernel get() = mKernel
            override var reboundAnimator: ValueAnimator?
                get() = this@SmartRefreshLayout.reboundAnimator
                set(value) {
                    this@SmartRefreshLayout.reboundAnimator = value
                    notifySnapshotObserversIfNeeded()
                }

            override fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean =
                this@SmartRefreshLayout.isEnableRefreshOrLoadMore(enable)

            override fun notifyStateChanged(state: RefreshState) {
                this@SmartRefreshLayout.notifyStateChanged(state)
            }

            override fun updateViceState(state: RefreshState) {
                this@SmartRefreshLayout.setViceState(state)
            }

            override fun setNoMoreData(noMoreData: Boolean) {
                this@SmartRefreshLayout.setNoMoreData(noMoreData)
            }

            override fun animSpinner(
                endSpinner: Int,
                startDelay: Int,
                interpolator: Interpolator,
                duration: Int,
            ): ValueAnimator? = this@SmartRefreshLayout.animSpinner(endSpinner, startDelay, interpolator, duration)

            override fun superDispatchTouchEvent(e: MotionEvent): Boolean =
                super@SmartRefreshLayout.dispatchTouchEvent(e)

            override fun finishRefresh() {
                this@SmartRefreshLayout.finishRefresh()
            }

            override fun finishLoadMore() {
                this@SmartRefreshLayout.finishLoadMore()
            }
        },
        taskManager = mTaskManager,
        animator = mAnimator,
    )
    //</editor-fold>

    //<editor-fold desc="内部视图">
    /** Header 标准高度（px） */
    @JvmField protected var mHeaderHeight: Int = 0
    /** Header 高度来源与通知状态 */
    @JvmField protected var mHeaderHeightStatus: DimensionStatus = DimensionStatus.DefaultUnNotify
    /** Footer 标准高度（px） */
    @JvmField protected var mFooterHeight: Int = 0
    /** Footer 高度来源与通知状态 */
    @JvmField protected var mFooterHeightStatus: DimensionStatus = DimensionStatus.DefaultUnNotify

    /** Header 顶部起始位置偏移（px） */
    @JvmField protected var mHeaderInsetStart: Int = 0
    /** Footer 底部起始位置偏移（px） */
    @JvmField protected var mFooterInsetStart: Int = 0

    /** Header 最大拖动比率（小于 10 为相对高度倍数，否则为绝对像素） */
    @JvmField protected var mHeaderMaxDragRate: Float = 2.5f
    /** Footer 最大拖动比率（小于 10 为相对高度倍数，否则为绝对像素） */
    @JvmField protected var mFooterMaxDragRate: Float = 2.5f
    /** 触发刷新的拖动距离与 Header 高度比率 */
    @JvmField protected var mHeaderTriggerRate: Float = 1.0f
    /** 触发加载的拖动距离与 Footer 高度比率 */
    @JvmField protected var mFooterTriggerRate: Float = 1.0f

    /** 二级刷新展开状态下，底部可触发上拉关闭区域占容器高度的比率 */
    @JvmField protected var mTwoLevelBottomPullUpToCloseRate: Float = 1 / 6f

    /** 当前绑定的下拉刷新头组件 */
    @JvmField protected var mRefreshHeader: RefreshComponent? = null
    /** 当前绑定的上拉加载尾组件 */
    @JvmField protected var mRefreshFooter: RefreshComponent? = null

    /**
     * 当前绑定的内容视图包装器。
     *
     * 按设计约束，在 [onAttachedToWindow] 执行后必不为空：若未提供内容子视图，会自动插入提示用 [TextView]。
     */
    @JvmField protected var mRefreshContent: RefreshContent? = null
    //</editor-fold>

    /** 绘制 Header/Footer 纯色背景时延迟创建的画笔 */
    @JvmField protected var mPaint: Paint? = null
    /** 主线程调度用 Handler */
    @JvmField protected var mHandler: Handler? = null
    /** 暴露给 Header/Footer/Content 回调的刷新核心内核 */
    @JvmField protected var mKernel: RefreshKernel = RefreshKernelImpl()

    /**
     * 主状态：面向外部监听器与组件展示的正式刷新状态。
     */
    @JvmField protected var mState: RefreshState = RefreshState.None

    /**
     * 副状态：仅内部使用，用于记录刷新/加载或越界拖动期间的实时手势状态。
     *
     * 1. `mState` 为 `Refreshing`/`Loading` 或开启越界拖动时，`mViceState` 可与 `mState` 不同；
     * 2. 其余场景下与主状态保持一致，外部回调不感知 `mViceState`。
     */
    @JvmField protected var mViceState: RefreshState = RefreshState.None

    /** 上一次进入刷新或加载状态的时间戳（ms） */
    @JvmField protected var mLastOpenTime: Long = 0L

    /** Header 区域纯色背景色值 */
    @JvmField protected var mHeaderBackgroundColor: Int = 0
    /** Footer 区域纯色背景色值 */
    @JvmField protected var mFooterBackgroundColor: Int = 0

    /** 刷新期间 Header 是否需要直接接收触摸事件（如游戏类 Header） */
    @JvmField protected var mHeaderNeedTouchEventWhenRefreshing: Boolean = false
    /** 加载期间 Footer 是否需要直接接收触摸事件 */
    @JvmField protected var mFooterNeedTouchEventWhenLoading: Boolean = false

    /** 当前视图是否已附加到窗口 */
    @JvmField protected var mAttachedToWindow: Boolean = false

    /** Footer 正在加载时是否锁定列表禁止继续上滑 */
    @JvmField protected var mFooterLocked: Boolean = false

    // 完成动画执行期间用于点击补偿的 ACTION_DOWN 快照（issues/1540）
    @JvmField protected var mLastTimeOnActionDown: Long = 0L
    @JvmField protected var mLastTouchXOnActionDown: Float = 0f
    @JvmField protected var mLastTouchYOnActionDown: Float = 0f
    //</editor-fold>

    //<editor-fold desc="构造方法 construction methods">
    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        val configuration = ViewConfiguration.get(context)

        mHandler = Handler(Looper.getMainLooper())
        mScroller = Scroller(context)
        mVelocityTracker = VelocityTracker.obtain()
        mScreenHeightPixels = context.resources.displayMetrics.heightPixels
        mReboundInterpolator = SmartUtil(SmartUtil.INTERPOLATOR_VISCOUS_FLUID)
        mTouchSlop = configuration.scaledTouchSlop
        mMinimumVelocity = configuration.scaledMinimumFlingVelocity
        mMaximumVelocity = configuration.scaledMaximumFlingVelocity

        mFooterHeight = dp2px(60f)
        mHeaderHeight = dp2px(100f)

        context.withStyledAttributes(attrs, R.styleable.SmartRefreshLayout) {
            // ViewGroup 默认等效于 clipToPadding/clipChildren = true，若 XML 未显式指定则主动关闭裁剪
            if (!hasValue(R.styleable.SmartRefreshLayout_android_clipToPadding)) {
                super.setClipToPadding(false)
            }
            if (!hasValue(R.styleable.SmartRefreshLayout_android_clipChildren)) {
                super.setClipChildren(false)
            }

            // 执行全局初始化器，允许 XML 属性在后续覆盖其默认值
            sRefreshInitializer?.initialize(context, this@SmartRefreshLayout)

            mDragRate = getFloat(R.styleable.SmartRefreshLayout_srlDragRate, mDragRate)
            mHeaderMaxDragRate = getFloat(R.styleable.SmartRefreshLayout_srlHeaderMaxDragRate, mHeaderMaxDragRate)
            mFooterMaxDragRate = getFloat(R.styleable.SmartRefreshLayout_srlFooterMaxDragRate, mFooterMaxDragRate)
            mHeaderTriggerRate = getFloat(R.styleable.SmartRefreshLayout_srlHeaderTriggerRate, mHeaderTriggerRate)
            mFooterTriggerRate = getFloat(R.styleable.SmartRefreshLayout_srlFooterTriggerRate, mFooterTriggerRate)
            mEnableRefresh = getBoolean(R.styleable.SmartRefreshLayout_srlEnableRefresh, mEnableRefresh)
            mReboundDuration = getInt(R.styleable.SmartRefreshLayout_srlReboundDuration, mReboundDuration)
            mEnableLoadMore = getBoolean(R.styleable.SmartRefreshLayout_srlEnableLoadMore, mEnableLoadMore)
            mHeaderHeight = getDimensionPixelOffset(R.styleable.SmartRefreshLayout_srlHeaderHeight, mHeaderHeight)
            mFooterHeight = getDimensionPixelOffset(R.styleable.SmartRefreshLayout_srlFooterHeight, mFooterHeight)
            mHeaderInsetStart = getDimensionPixelOffset(R.styleable.SmartRefreshLayout_srlHeaderInsetStart, mHeaderInsetStart)
            mFooterInsetStart = getDimensionPixelOffset(R.styleable.SmartRefreshLayout_srlFooterInsetStart, mFooterInsetStart)
            mDisableContentWhenRefresh = getBoolean(R.styleable.SmartRefreshLayout_srlDisableContentWhenRefresh, mDisableContentWhenRefresh)
            mDisableContentWhenLoading = getBoolean(R.styleable.SmartRefreshLayout_srlDisableContentWhenLoading, mDisableContentWhenLoading)
            mEnableHeaderTranslationContent = getBoolean(R.styleable.SmartRefreshLayout_srlEnableHeaderTranslationContent, mEnableHeaderTranslationContent)
            mEnableFooterTranslationContent = getBoolean(R.styleable.SmartRefreshLayout_srlEnableFooterTranslationContent, mEnableFooterTranslationContent)
            mEnablePreviewInEditMode = getBoolean(R.styleable.SmartRefreshLayout_srlEnablePreviewInEditMode, mEnablePreviewInEditMode)
            mEnableAutoLoadMore = getBoolean(R.styleable.SmartRefreshLayout_srlEnableAutoLoadMore, mEnableAutoLoadMore)
            mEnableOverScrollBounce = getBoolean(R.styleable.SmartRefreshLayout_srlEnableOverScrollBounce, mEnableOverScrollBounce)
            mEnablePureScrollMode = getBoolean(R.styleable.SmartRefreshLayout_srlEnablePureScrollMode, mEnablePureScrollMode)
            mEnableScrollContentWhenLoaded = getBoolean(R.styleable.SmartRefreshLayout_srlEnableScrollContentWhenLoaded, mEnableScrollContentWhenLoaded)
            mEnableScrollContentWhenRefreshed = getBoolean(R.styleable.SmartRefreshLayout_srlEnableScrollContentWhenRefreshed, mEnableScrollContentWhenRefreshed)
            mEnableLoadMoreWhenContentNotFull = getBoolean(R.styleable.SmartRefreshLayout_srlEnableLoadMoreWhenContentNotFull, mEnableLoadMoreWhenContentNotFull)
            mEnableFooterFollowWhenNoMoreData = getBoolean(R.styleable.SmartRefreshLayout_srlEnableFooterFollowWhenLoadFinished, mEnableFooterFollowWhenNoMoreData)
            mEnableFooterFollowWhenNoMoreData = getBoolean(R.styleable.SmartRefreshLayout_srlEnableFooterFollowWhenNoMoreData, mEnableFooterFollowWhenNoMoreData)
            mEnableClipHeaderWhenFixedBehind = getBoolean(R.styleable.SmartRefreshLayout_srlEnableClipHeaderWhenFixedBehind, mEnableClipHeaderWhenFixedBehind)
            mEnableClipFooterWhenFixedBehind = getBoolean(R.styleable.SmartRefreshLayout_srlEnableClipFooterWhenFixedBehind, mEnableClipFooterWhenFixedBehind)
            mEnableOverScrollDrag = getBoolean(R.styleable.SmartRefreshLayout_srlEnableOverScrollDrag, mEnableOverScrollDrag)
            mFixedHeaderViewId = getResourceId(R.styleable.SmartRefreshLayout_srlFixedHeaderViewId, mFixedHeaderViewId)
            mFixedFooterViewId = getResourceId(R.styleable.SmartRefreshLayout_srlFixedFooterViewId, mFixedFooterViewId)
            mHeaderTranslationViewId = getResourceId(R.styleable.SmartRefreshLayout_srlHeaderTranslationViewId, mHeaderTranslationViewId)
            mFooterTranslationViewId = getResourceId(R.styleable.SmartRefreshLayout_srlFooterTranslationViewId, mFooterTranslationViewId)
            mEnableNestedScrolling = getBoolean(R.styleable.SmartRefreshLayout_srlEnableNestedScrolling, mEnableNestedScrolling)
            mNestedChild.isNestedScrollingEnabled = mEnableNestedScrolling

            mManualLoadMore = mManualLoadMore || hasValue(R.styleable.SmartRefreshLayout_srlEnableLoadMore)
            mManualHeaderTranslationContent = mManualHeaderTranslationContent || hasValue(R.styleable.SmartRefreshLayout_srlEnableHeaderTranslationContent)
            mManualFooterTranslationContent = mManualFooterTranslationContent || hasValue(R.styleable.SmartRefreshLayout_srlEnableFooterTranslationContent)
            if (hasValue(R.styleable.SmartRefreshLayout_srlHeaderHeight)) {
                mHeaderHeightStatus = DimensionStatus.XmlLayoutUnNotify
            }
            if (hasValue(R.styleable.SmartRefreshLayout_srlFooterHeight)) {
                mFooterHeightStatus = DimensionStatus.XmlLayoutUnNotify
            }

            val accentColor = getColor(R.styleable.SmartRefreshLayout_srlAccentColor, 0)
            val primaryColor = getColor(R.styleable.SmartRefreshLayout_srlPrimaryColor, 0)
            if (primaryColor != 0) {
                mPrimaryColors = if (accentColor != 0) intArrayOf(primaryColor, accentColor) else intArrayOf(primaryColor)
            } else if (accentColor != 0) {
                mPrimaryColors = intArrayOf(0, accentColor)
            }

            if (mEnablePureScrollMode && !mManualLoadMore && !mEnableLoadMore) {
                mEnableLoadMore = true
            }
        }
    }
    //</editor-fold>

    //<editor-fold desc="生命周期 life cycle">

    /**
     * XML 解析完成后自动识别并绑定 Content、Header 与 Footer 子视图（最多支持 3 个直接子视图）。
     */
    override fun onFinishInflate() {
        super.onFinishInflate()
        val count = super.getChildCount()
        if (count > 3) {
            throw RuntimeException("最多只支持3个子View，Most only support three sub view")
        }

        var contentLevel = 0 // 内容视图匹配优先级：0 未找到、1 普通视图、2 可滚动视图
        var contentIndex = -1
        for (i in 0 until count) {
            val child = super.getChildAt(i)
            if (SmartUtil.isContentView(child) && (contentLevel < 2 || i == 1)) {
                contentIndex = i
                contentLevel = 2 // 可滚动内容优先锁定；居中位置（i == 1）可覆盖更早出现的可滚动视图
            } else if (child !is RefreshComponent && contentLevel < 1) {
                contentIndex = i
                contentLevel = if (i > 0) 1 else 0 // 首项可能是普通视图充当自定义 Header，暂保持 level = 0
            }
        }

        var headerIndex = -1
        var footerIndex = -1
        if (contentIndex >= 0) {
            mRefreshContent = RefreshContentWrapper(super.getChildAt(contentIndex))
            if (contentIndex == 1) {
                headerIndex = 0
                if (count == 3) {
                    footerIndex = 2
                }
            } else if (count == 2) {
                footerIndex = 1
            }
        }

        for (i in 0 until count) {
            val child = super.getChildAt(i)
            if (i == headerIndex || (i != footerIndex && headerIndex == -1 && mRefreshHeader == null && child is RefreshHeader)) {
                mRefreshHeader = child as? RefreshHeader ?: RefreshHeaderWrapper(child)
            } else if (i == footerIndex || (footerIndex == -1 && child is RefreshFooter)) {
                mEnableLoadMore = mEnableLoadMore || !mManualLoadMore
                mRefreshFooter = child as? RefreshFooter ?: RefreshFooterWrapper(child)
            }
        }
    }

    /**
     * 视图附加到窗口时（位于 [onFinishInflate] 之后）执行补充初始化：
     *
     * 1. 通过全局默认创建器补齐缺失的 Header / Footer；
     * 2. 查找或兜底创建空内容提示 [TextView] 并配置 [mRefreshContent]；
     * 3. 下发主题颜色并根据 [SpinnerStyle.front] 调整子视图绘制层级顺序。
     */
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        mAttachedToWindow = true
        ensureVelocityTracker()

        // 非编辑模式下补充 onFinishInflate 未创建的默认组件与内容包装器
        if (!isInEditMode) {
            if (mRefreshHeader == null) {
                sHeaderCreator?.let { creator ->
                    val header: RefreshHeader? = creator.createRefreshHeader(context, this)
                    setRefreshHeader(
                        header ?: throw RuntimeException("DefaultRefreshHeaderCreator can not return null")
                    )
                }
            }
            if (mRefreshFooter == null) {
                sFooterCreator?.let { creator ->
                    val footer: RefreshFooter? = creator.createRefreshFooter(context, this)
                    setRefreshFooter(
                        footer ?: throw RuntimeException("DefaultRefreshFooterCreator can not return null")
                    )
                }
            } else {
                mEnableLoadMore = mEnableLoadMore || !mManualLoadMore
            }

            if (mRefreshContent == null) {
                for (i in 0 until childCount) {
                    val child = getChildAt(i)
                    if ((mRefreshHeader == null || child !== mRefreshHeader!!.getView()) &&
                        (mRefreshFooter == null || child !== mRefreshFooter!!.getView())
                    ) {
                        mRefreshContent = RefreshContentWrapper(child)
                    }
                }
            }
            if (mRefreshContent == null) {
                val padding = dp2px(20f)
                val emptyHintView = TextView(context).apply {
                    setTextColor(0xffff6600.toInt())
                    gravity = Gravity.CENTER
                    textSize = 20f
                    setText(R.string.srl_content_empty)
                }
                super.addView(emptyHintView, 0, LayoutParams(MATCH_PARENT, MATCH_PARENT))
                mRefreshContent = RefreshContentWrapper(emptyHintView)
                mRefreshContent!!.getView().setPadding(padding, padding, padding, padding)
            }

            val fixedHeaderView = findViewById<View>(mFixedHeaderViewId)
            val fixedFooterView = findViewById<View>(mFixedFooterViewId)

            mRefreshContent!!.setScrollBoundaryDecider(mScrollBoundaryDecider)
            mRefreshContent!!.setEnableLoadMoreWhenContentNotFull(mEnableLoadMoreWhenContentNotFull)
            mRefreshContent!!.setUpComponent(mKernel, fixedHeaderView, fixedFooterView)

            if (mSpinner != 0) {
                notifyStateChanged(RefreshState.None)
                mSpinner = 0
                mRefreshContent!!.moveSpinner(0, mHeaderTranslationViewId, mFooterTranslationViewId)
            }
        }

        mPrimaryColors?.let { colors ->
            mRefreshHeader?.setPrimaryColors(*colors)
            mRefreshFooter?.setPrimaryColors(*colors)
        }

        // 按层级重新排序：内容视图置前，front=true 的 Header/Footer 置于最顶层
        mRefreshContent?.let { super.bringChildToFront(it.getView()) }
        if (mRefreshHeader != null && mRefreshHeader!!.getSpinnerStyle().front) {
            super.bringChildToFront(mRefreshHeader!!.getView())
        }
        if (mRefreshFooter != null && mRefreshFooter!!.getSpinnerStyle().front) {
            super.bringChildToFront(mRefreshFooter!!.getView())
        }
    }

    /**
     * 测量 Header、Footer 与 Content。
     *
     * 委托 [mMeasure] 按不同 [SpinnerStyle] 计算高度与测量规格，支持编辑模式预览，
     * 并在测量完成后将 [mLastTouchX] 重置为容器水平中心。
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        mMeasure.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /**
     * 摆放 Content、Header 与 Footer 的位置。
     *
     * 测量阶段已完成各类 [SpinnerStyle] 高度计算，布局阶段按测量结果与起始偏移直接定位：
     * - [SpinnerStyle.Translate]：Header 初始位于容器上方（`-mHeaderHeight`），Footer 位于下方；
     * - [SpinnerStyle.FixedBehind] / [SpinnerStyle.FixedFront]：固定贴合容器顶/底边；
     * - [SpinnerStyle.Scale]：随当前 [mSpinner] 动态伸缩并贴边对齐。
     */
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val paddingLeft = paddingLeft
        val paddingTop = paddingTop

        val childTotal = super.getChildCount()
        for (i in 0 until childTotal) {
            val child = super.getChildAt(i)
            // srl_tag == "GONE" 用于外部组件（如二楼占位或隐藏态）主动跳过布局，不改变其真实 visibility
            if (child.isGone || "GONE" == child.getTag(R.id.srl_tag)) {
                continue
            }

            val refreshContent = mRefreshContent
            if (refreshContent != null && refreshContent.getView() === child) {
                val isPreviewMode = isInEditMode && mEnablePreviewInEditMode &&
                    isEnableRefreshOrLoadMore(mEnableRefresh) && mRefreshHeader != null
                val contentView = refreshContent.getView()
                val contentMargins = contentView.layoutParams as? MarginLayoutParams ?: sDefaultMarginLP
                val left = paddingLeft + contentMargins.leftMargin
                var top = paddingTop + contentMargins.topMargin
                val right = left + contentView.measuredWidth
                var bottom = top + contentView.measuredHeight
                if (isPreviewMode && isEnableTranslationContent(mEnableHeaderTranslationContent, mRefreshHeader)) {
                    top += mHeaderHeight
                    bottom += mHeaderHeight
                }
                contentView.layout(left, top, right, bottom)
            }

            val refreshHeader = mRefreshHeader
            if (refreshHeader != null && refreshHeader.getView() === child) {
                val isPreviewMode = isInEditMode && mEnablePreviewInEditMode && isEnableRefreshOrLoadMore(mEnableRefresh)
                val headerView = refreshHeader.getView()
                val headerMargins = headerView.layoutParams as? MarginLayoutParams ?: sDefaultMarginLP
                val left = headerMargins.leftMargin
                val top = RefreshLayoutGeometry.computeHeaderLayoutTop(
                    topMargin = headerMargins.topMargin,
                    headerInsetStart = mHeaderInsetStart,
                    headerHeight = mHeaderHeight,
                    style = refreshHeader.getSpinnerStyle(),
                    isPreviewMode = isPreviewMode,
                )
                headerView.layout(left, top, left + headerView.measuredWidth, top + headerView.measuredHeight)
            }

            val refreshFooter = mRefreshFooter
            if (refreshFooter != null && refreshFooter.getView() === child) {
                val enableLoadMoreEffective = isEnableRefreshOrLoadMore(mEnableLoadMore)
                val isPreviewMode = isInEditMode && mEnablePreviewInEditMode && enableLoadMoreEffective
                val footerView = refreshFooter.getView()
                val footerMargins = footerView.layoutParams as? MarginLayoutParams ?: sDefaultMarginLP
                val contentView = refreshContent?.getView()
                val followContentWhenNoMoreData = mFooterNoMoreData &&
                    mFooterNoMoreDataEffective &&
                    mEnableFooterFollowWhenNoMoreData &&
                    contentView != null &&
                    enableLoadMoreEffective
                val left = footerMargins.leftMargin
                val top = RefreshLayoutGeometry.computeFooterLayoutTop(
                    topMargin = footerMargins.topMargin,
                    parentMeasuredHeight = measuredHeight,
                    footerInsetStart = mFooterInsetStart,
                    footerHeight = mFooterHeight,
                    spinner = mSpinner,
                    style = refreshFooter.getSpinnerStyle(),
                    isPreviewMode = isPreviewMode,
                    enableLoadMoreEffective = enableLoadMoreEffective,
                    followContentWhenNoMoreData = followContentWhenNoMoreData,
                    parentPaddingTop = paddingTop,
                    contentTopMargin = (contentView?.layoutParams as? MarginLayoutParams)?.topMargin ?: 0,
                    contentMeasuredHeight = contentView?.measuredHeight ?: 0,
                )
                footerView.layout(left, top, left + footerView.measuredWidth, top + footerView.measuredHeight)
            }
        }
    }

    /**
     * 视图脱离窗口时恢复初始状态并清理动画与延迟回调，防止内存泄漏及状态残留（issues/1166、issues/716）。
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mAttachedToWindow = false
        mManualLoadMore = true
        // 脱离窗口一开始即递增脱离代数与加载轮次，确保后续同步回调可立即感知失效状态
        mTaskManager.markDetached()
        animationRunnable = null
        mAnimator.cancelReboundAnimator(removeListeners = true)
        // 脱离窗口时统一清理常规触摸手势与父子两端嵌套滚动状态，避免旧状态或旧父容器引用残留，
        // 同时不触发 onStopNestedScroll -> overSpinner 刷新/回弹流程
        mTouchHandler.resetOnDetach()
        mNestedScrollCoordinator.resetOnDetach()
        if (mRefreshHeader != null && mState === RefreshState.Refreshing) {
            mRefreshHeader!!.onFinish(this, false)
        }
        if (mRefreshFooter != null && mState === RefreshState.Loading) {
            mRefreshFooter!!.onFinish(this, false)
        }
        if (mSpinner != 0) {
            mKernel.moveSpinner(0, true)
        }
        if (mState !== RefreshState.None) {
            notifyStateChanged(RefreshState.None)
        }
        // 主状态已是 None 时（例如预约延时 autoRefresh/autoLoadMore 尚未启动）同步清理副状态，不触发多余外部通知
        mViceState = RefreshState.None
        mTaskManager.clearPendingCallbacks()
        mFooterLocked = false
        mObserverRegistry.dispatchDetachedFromWindow()
        notifySnapshotObserversIfNeeded()
    }

    /**
     * 自定义子视图绘制。
     *
     * 1. 未启用刷新/加载或预览关闭时直接跳过 Header/Footer 绘制；
     * 2. 为配置了背景色的 Header/Footer 按内容边界与 [mSpinner] 填充纯色背景；
     * 3. 在 [SpinnerStyle.FixedBehind]（开启裁剪）或 [SpinnerStyle.Scale] 模式下裁剪画布，
     *    防止组件在内容视图背后透出或绘制越界。
     */
    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        val contentView = mRefreshContent?.getView()
        val refreshHeader = mRefreshHeader
        if (refreshHeader != null && refreshHeader.getView() === child) {
            if (!isEnableRefreshOrLoadMore(mEnableRefresh) || (!mEnablePreviewInEditMode && isInEditMode)) {
                return true
            }
            if (contentView != null) {
                val style = refreshHeader.getSpinnerStyle()
                val paint = mPaint
                val drawBackground = mHeaderBackgroundColor != 0 && paint != null
                // 裁剪/背景底边对齐内容区露出边界（Scale/Translate 带背景时改用组件自身底边）
                val drawBottom = RefreshLayoutGeometry.computeHeaderDrawBottom(
                    contentTop = contentView.top,
                    contentPaddingTop = contentView.paddingTop,
                    childTop = child.top,
                    childBottom = child.bottom,
                    spinner = mSpinner,
                    style = style,
                    drawBackground = drawBackground,
                )
                if (drawBackground) {
                    paint.color = mHeaderBackgroundColor
                    canvas.drawRect(0f, child.top.toFloat(), width.toFloat(), drawBottom.toFloat(), paint)
                }
                if (RefreshLayoutGeometry.shouldClipComponent(mEnableClipHeaderWhenFixedBehind, style)) {
                    canvas.save()
                    canvas.clipRect(child.left, child.top, child.right, drawBottom)
                    val drawn = super.drawChild(canvas, child, drawingTime)
                    canvas.restore()
                    return drawn
                }
            }
        }
        val refreshFooter = mRefreshFooter
        if (refreshFooter != null && refreshFooter.getView() === child) {
            if (!isEnableRefreshOrLoadMore(mEnableLoadMore) || (!mEnablePreviewInEditMode && isInEditMode)) {
                return true
            }
            if (contentView != null) {
                val style = refreshFooter.getSpinnerStyle()
                val paint = mPaint
                val drawBackground = mFooterBackgroundColor != 0 && paint != null
                // 裁剪/背景顶边对齐内容区底缘露出位置（Scale/Translate 带背景时改用组件自身顶边）
                val drawTop = RefreshLayoutGeometry.computeFooterDrawTop(
                    contentBottom = contentView.bottom,
                    contentPaddingBottom = contentView.paddingBottom,
                    childTop = child.top,
                    childBottom = child.bottom,
                    spinner = mSpinner,
                    style = style,
                    drawBackground = drawBackground,
                )
                if (drawBackground) {
                    paint.color = mFooterBackgroundColor
                    canvas.drawRect(0f, drawTop.toFloat(), width.toFloat(), child.bottom.toFloat(), paint)
                }
                if (RefreshLayoutGeometry.shouldClipComponent(mEnableClipFooterWhenFixedBehind, style)) {
                    canvas.save()
                    canvas.clipRect(child.left, drawTop, child.right, child.bottom)
                    val drawn = super.drawChild(canvas, child, drawingTime)
                    canvas.restore()
                    return drawn
                }
            }
        }
        return super.drawChild(canvas, child, drawingTime)
    }

    //<editor-fold desc="惯性计算">

    /** 竖直越界碰撞通行证：首帧不触发回弹，确保列表确实滚动至边界后再由剩余惯性驱动越界回弹 */
    @JvmField protected var mVerticalPermit: Boolean = false

    /**
     * 配合 [mScroller] 虚拟惯性滑动检测列表是否触达顶部或底部边界；
     * 若触达边界且仍具备剩余速度，则调用 [animSpinnerBounce] 触发越界回弹或自动加载。
     */
    override fun computeScroll() {
        mAnimator.computeScroll()
    }
    //</editor-fold>
    //</editor-fold>

    //<editor-fold desc="滑动判断 judgement of slide">

    /** 拖动越过 0 点转向内容滚动时，伪造下发给子视图的 ACTION_DOWN 事件 */
    @JvmField protected var mFalsifyEvent: MotionEvent? = null

    /**
     * 事件分发（委托 [mTouchHandler] 处理核心手势）：
     * 多指焦点追踪、45° 方向判定、嵌套滚动期间水平拖动分发，以及拖动越零时通过伪造 `ACTION_DOWN` 与内容滚动无缝交接。
     */
    override fun dispatchTouchEvent(e: MotionEvent): Boolean =
        mTouchHandler.dispatchTouchEvent(e)

    /**
     * 沿用官方 SwipeRefreshLayout 策略：仅当内容滚动视图支持嵌套滚动时才响应父拦截禁用请求，
     * 避免老版本 ListView 等不支持嵌套滚动的控件抢占竖直下拉手势。
     */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        mTouchHandler.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    /**
     * 根据释放时的初速度决定是否启动惯性收起（[FlingRunnable]）或虚拟 Fling（用于触发越界回弹与自动加载）。
     *
     * @param flingVelocity 指定初速度；传 `0f` 时使用 [mCurrentVelocity]
     * @return `true` 表示已接管并拦截嵌套滚动的 Fling
     */
    protected open fun startFlingIfNeed(flingVelocity: Float): Boolean =
        mAnimator.startFlingIfNeed(flingVelocity)

    /**
     * 在动画执行期间响应触摸按下事件：若当前允许打断，则取消回弹动画并切回拖动状态。
     *
     * @param action [MotionEvent.getActionMasked]
     * @return `true` 表示动画不可打断，调用方应屏蔽本次事件
     */
    protected open fun interceptAnimatorByAction(action: Int): Boolean =
        mAnimator.interceptAnimatorByAction(action)
    //</editor-fold>

    //<editor-fold desc="状态更改 state changes">

    /**
     * 切换主状态 [mState] 与副状态 [mViceState]，并依次通知 Header、Footer、多事件监听器与独立观察者。
     * 每次外部回调后均检查脱离代数，防止回调内同步触发 detach 导致后续状态级联错乱。
     */
    protected open fun notifyStateChanged(state: RefreshState) {
        val oldState = mState
        if (oldState !== state) {
            val detachGeneration = mTaskManager.detachGeneration
            mTaskManager.onStateChanged(oldState, state)
            mState = state
            mViceState = state
            val refreshHeader: OnStateChangedListener? = mRefreshHeader
            val refreshFooter: OnStateChangedListener? = mRefreshFooter
            val multiStateListener: OnStateChangedListener? = mOnMultiListener
            refreshHeader?.onStateChanged(this, oldState, state)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            refreshFooter?.onStateChanged(this, oldState, state)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            multiStateListener?.onStateChanged(this, oldState, state)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            if (state === RefreshState.LoadFinish) {
                mFooterLocked = false
            }
            mObserverRegistry.dispatchStateChanged(oldState, state)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            notifySnapshotObserversIfNeeded()
        } else if (mViceState !== mState) {
            // 通知状态变化时确保副状态与主状态对齐
            mViceState = mState
            notifySnapshotObserversIfNeeded()
        }
    }

    /**
     * 直接进入 [RefreshState.Loading] 状态，通知加载监听器并启动 Footer 动画；
     * 若没有任何业务监听器或请求处理器消费本轮加载，则预约 2 秒兜底自动结束。
     *
     * @param triggerLoadMoreEvent 是否同步派发业务加载回调（自动加载模式传 `false`，延后至回弹结束后派发）
     */
    protected open fun setStateDirectLoading(triggerLoadMoreEvent: Boolean) {
        if (mState !== RefreshState.Loading) {
            val detachGeneration = mTaskManager.detachGeneration
            mLastOpenTime = currentTimeMillis()
            mFooterLocked = true // Loading 期间锁定列表禁止继续上滑
            notifyStateChanged(RefreshState.Loading)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            val hasLoadMoreRequestHandler = mObserverRegistry.hasLoadMoreRequestHandler
            var loadMoreDelivered = false
            if (mLoadMoreListener != null) {
                if (triggerLoadMoreEvent) {
                    loadMoreDelivered = true
                    mLoadMoreListener!!.onLoadMore(this)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return
                    }
                }
            } else if (mOnMultiListener == null && !hasLoadMoreRequestHandler) {
                scheduleDefaultAutoFinishLoadMoreForCurrentRound() // 无加载监听器时 2 秒后自动结束
            }
            mRefreshFooter?.let { footer ->
                val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
                footer.onStartAnimator(this, mFooterHeight, maxDragHeight)
                if (mTaskManager.isDetachedSince(detachGeneration)) {
                    return
                }
            }
            val multiListener = mOnMultiListener
            if (multiListener != null) {
                if (triggerLoadMoreEvent) {
                    loadMoreDelivered = true
                    multiListener.onLoadMore(this)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return
                    }
                }
                val footer = mRefreshFooter
                if (footer is RefreshFooter) {
                    val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
                    multiListener.onFooterStartAnimator(footer, mFooterHeight, maxDragHeight)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return
                    }
                }
            }
            if (triggerLoadMoreEvent && mState === RefreshState.Loading) {
                val currentRoundId = mTaskManager.loadMoreRoundId
                if (mObserverRegistry.hasLoadMoreRequestHandler) {
                    mTaskManager.cancelDefaultAutoFinishLoadMore()
                }
                val dispatched = mObserverRegistry.dispatchRequest(
                    RefreshRequest(
                        layout = this,
                        direction = RefreshDirection.LOAD_MORE,
                        detachGeneration = detachGeneration,
                        roundId = currentRoundId,
                    ),
                )
                if (!loadMoreDelivered &&
                    !dispatched &&
                    mLoadMoreListener == null &&
                    mOnMultiListener == null &&
                    !mTaskManager.hasDefaultAutoFinishLoadMoreFor(currentRoundId)
                ) {
                    // 本轮请求未被任何监听器或处理器实际接收，且尚未预约默认收尾时，恢复默认收尾避免永久停留在 Loading
                    scheduleDefaultAutoFinishLoadMoreForCurrentRound()
                }
            }
        }
    }

    /** 为当前加载轮次预约独立的框架默认 2 秒自动结束任务（可按轮次撤销，不干扰业务主动调用的 finishLoadMore） */
    private fun scheduleDefaultAutoFinishLoadMoreForCurrentRound() {
        val roundId = mTaskManager.loadMoreRoundId
        mTaskManager.scheduleDefaultAutoFinishLoadMore(2000L, roundId) {
            finishLoadMore(0)
        }
    }

    /**
     * 触发加载释放流程：先进入 [RefreshState.LoadReleased] 并回弹至 `-mFooterHeight`，
     * 回弹结束后转入 [RefreshState.Loading]。
     *
     * @param notify 是否回调加载更多监听器
     */
    protected open fun setStateLoading(notify: Boolean) {
        val detachGeneration = mTaskManager.detachGeneration
        val releaseEndListener = object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                complete(animation)
            }

            fun complete(animation: Animator?) {
                if ((animation != null && animation.duration == 0L) ||
                    mTaskManager.isDetachedSince(detachGeneration)
                ) {
                    return // duration == 0 表示动画已被取消，或期间发生脱离窗口
                }
                setStateDirectLoading(notify)
            }
        }
        notifyStateChanged(RefreshState.LoadReleased)
        if (mTaskManager.isDetachedSince(detachGeneration)) {
            return
        }
        val animator = mKernel.animSpinner(-mFooterHeight)
        animator?.addListener(releaseEndListener)
        mRefreshFooter?.let { footer ->
            // onReleased 在 animSpinner 之后、onAnimationEnd 之前调用，允许组件覆写前序动画行为
            val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
            footer.onReleased(this, mFooterHeight, maxDragHeight)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
        }
        val multiListener = mOnMultiListener
        val footer = mRefreshFooter
        if (multiListener != null && footer is RefreshFooter) {
            val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
            multiListener.onFooterReleased(footer, mFooterHeight, maxDragHeight)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
        }
        if (animator == null) {
            // 无需动画时在 onReleased 之后直接转入 Loading 状态
            releaseEndListener.complete(null)
        }
    }

    /**
     * 触发刷新释放流程：先进入 [RefreshState.RefreshReleased] 并回弹至 `mHeaderHeight`，
     * 回弹结束后转入 [RefreshState.Refreshing] 并启动 Header 动画。
     *
     * @param notify 是否回调下拉刷新监听器
     */
    protected open fun setStateRefreshing(notify: Boolean) {
        val detachGeneration = mTaskManager.detachGeneration
        val releaseEndListener = object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                complete(animation)
            }

            fun complete(animation: Animator?) {
                if ((animation != null && animation.duration == 0L) ||
                    mTaskManager.isDetachedSince(detachGeneration)
                ) {
                    return // duration == 0 表示动画已被取消，或期间发生脱离窗口
                }
                mLastOpenTime = currentTimeMillis()
                notifyStateChanged(RefreshState.Refreshing)
                if (mTaskManager.isDetachedSince(detachGeneration)) {
                    return
                }
                val hasRefreshRequestHandler = mObserverRegistry.hasRefreshRequestHandler
                var refreshDelivered = false
                if (mRefreshListener != null) {
                    if (notify) {
                        refreshDelivered = true
                        mRefreshListener!!.onRefresh(this@SmartRefreshLayout)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return
                        }
                    }
                } else if (mOnMultiListener == null && !hasRefreshRequestHandler) {
                    finishRefresh(3000) // 无刷新监听器时 3 秒后自动结束
                }
                mRefreshHeader?.let { header ->
                    val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
                    header.onStartAnimator(this@SmartRefreshLayout, mHeaderHeight, maxDragHeight)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return
                    }
                }
                val multiListener = mOnMultiListener
                if (multiListener != null) {
                    if (notify) {
                        refreshDelivered = true
                        multiListener.onRefresh(this@SmartRefreshLayout)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return
                        }
                    }
                    val header = mRefreshHeader
                    if (header is RefreshHeader) {
                        val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
                        multiListener.onHeaderStartAnimator(header, mHeaderHeight, maxDragHeight)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return
                        }
                    }
                }
                if (notify && mState === RefreshState.Refreshing) {
                    val dispatched = mObserverRegistry.dispatchRequest(
                        RefreshRequest(
                            layout = this@SmartRefreshLayout,
                            direction = RefreshDirection.REFRESH,
                            detachGeneration = detachGeneration,
                            roundId = mTaskManager.refreshRoundId,
                        ),
                    )
                    if (!refreshDelivered &&
                        !dispatched &&
                        hasRefreshRequestHandler &&
                        mRefreshListener == null &&
                        mOnMultiListener == null
                    ) {
                        // 本轮刷新未被任何监听器或处理器实际接收时，恢复默认收尾避免永久停留在 Refreshing
                        finishRefresh(3000)
                    }
                }
            }
        }
        notifyStateChanged(RefreshState.RefreshReleased)
        if (mTaskManager.isDetachedSince(detachGeneration)) {
            return
        }
        val animator = mKernel.animSpinner(mHeaderHeight)
        animator?.addListener(releaseEndListener)
        mRefreshHeader?.let { header ->
            // onReleased 在 animSpinner 之后、onAnimationEnd 之前调用，允许组件覆写前序动画行为
            val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
            header.onReleased(this, mHeaderHeight, maxDragHeight)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
        }
        val multiListener = mOnMultiListener
        val header = mRefreshHeader
        if (multiListener != null && header is RefreshHeader) {
            val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
            multiListener.onHeaderReleased(header, mHeaderHeight, maxDragHeight)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
        }
        if (animator == null) {
            // 无需动画时在 onReleased 之后直接转入 Refreshing 状态
            releaseEndListener.complete(null)
        }
    }

    /**
     * 更新副状态 [mViceState]（用于在刷新/加载期间拖动另一侧或无缝切换方向）。
     */
    protected open fun setViceState(state: RefreshState) {
        if (mState.isDragging && mState.isHeader != state.isHeader) {
            notifyStateChanged(RefreshState.None)
        }
        if (mViceState !== state) {
            mViceState = state
            notifySnapshotObserversIfNeeded()
        }
    }

    /**
     * 判断当前下拉或上拉时是否同步平移内容视图（纯滚动模式、缺失组件或 [SpinnerStyle.FixedBehind] 始终返回 `true`）。
     */
    protected open fun isEnableTranslationContent(enable: Boolean, internal: RefreshComponent?): Boolean {
        // 兼容 2.0 之后无默认 Header/Footer 时纯滚动模式仍能驱动内容平移
        return enable || mEnablePureScrollMode || internal == null || internal.getSpinnerStyle() === SpinnerStyle.FixedBehind
    }

    /**
     * 是否真正启用了刷新或加载功能（区分于纯滚动模式，直接影响 Header/Footer 是否渲染与响应）。
     */
    protected open fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean {
        return enable && !mEnablePureScrollMode
    }

    /** 根据基准高度与倍率（小于 10 视为倍数，大于等于 10 视为像素值）计算最大拖动高度 */
    private fun calculateMaxDragHeight(baseHeight: Int, rate: Float): Float =
        SmartRefreshPhysics.resolveHeightByRate(baseHeight, rate)

    /** 根据基准高度与触发比率（小于 10 视为倍数，大于等于 10 视为像素值）计算触发阈值高度 */
    private fun calculateTriggerHeight(baseHeight: Int, rate: Float): Float =
        SmartRefreshPhysics.resolveHeightByRate(baseHeight, rate)

    /** 获取或懒重新创建 [mVelocityTracker]，确保视图在 detach 后再次 attach 仍可安全追踪手势速度 */
    private fun ensureVelocityTracker(): VelocityTracker =
        mVelocityTracker ?: VelocityTracker.obtain().also { mVelocityTracker = it }
    //</editor-fold>

    //<editor-fold desc="视图位移 displacement">

    //<editor-fold desc="动画监听 Animator Listener">

    /** 当前运行中的惯性滚动或越界回弹任务 */
    @JvmField protected var animationRunnable: Runnable? = null

    /** 当前运行中的回弹或自动刷新属性动画 */
    @JvmField protected var reboundAnimator: ValueAnimator? = null

    /**
     * 惯性关闭动画任务：当处于刷新/加载/无更多数据状态且用户向反方向 Fling 时，
     * 逐帧衰减关闭 `mSpinner`，归零后将剩余速度无缝传递给内容视图继续惯性滑动。
     */
    protected open inner class FlingRunnable(velocity: Float) : Runnable {
        @JvmField var mOffset: Int = mSpinner
        @JvmField var mFrame: Int = 0
        @JvmField var mFrameDelay: Int = 10
        @JvmField var mVelocity: Float = velocity
        @JvmField var mDamping: Float = 0.98f // 每帧速度衰减系数
        @JvmField var mStartTime: Long = 0L
        @JvmField var mLastTime: Long = AnimationUtils.currentAnimationTimeMillis()

        /**
         * 预判当前速度是否足以驱动有效位移；若满足条件则启动逐帧调度并返回自身，否则返回 `null`。
         */
        open fun start(): Runnable? {
            if (mState.isFinishing) {
                return null
            }
            val footerFollowNoMore = mFooterNoMoreData &&
                mEnableFooterFollowWhenNoMoreData &&
                mFooterNoMoreDataEffective &&
                isEnableRefreshOrLoadMore(mEnableLoadMore)
            if (mSpinner != 0 &&
                (!(mState.isOpening || footerFollowNoMore) ||
                    ((mState === RefreshState.Loading || footerFollowNoMore) && mSpinner < -mFooterHeight) ||
                    (mState === RefreshState.Refreshing && mSpinner > mHeaderHeight))
            ) {
                val reachable = SmartRefreshPhysics.canFlingReachTarget(
                    spinner = mSpinner,
                    initialVelocity = mVelocity,
                    damping = mDamping,
                    frameDelay = mFrameDelay,
                    isOpening = mState.isOpening,
                    isRefreshing = mState === RefreshState.Refreshing,
                    headerHeight = mHeaderHeight,
                    footerHeight = mFooterHeight,
                )
                if (!reachable) {
                    return null
                }
            }
            mStartTime = AnimationUtils.currentAnimationTimeMillis()
            mTaskManager.postDelayed(this, mFrameDelay.toLong())
            return this
        }

        override fun run() {
            if (animationRunnable === this && !mState.isFinishing) {
                val detachGeneration = mTaskManager.detachGeneration
                val now = AnimationUtils.currentAnimationTimeMillis()
                val elapsedMs = now - mLastTime
                mVelocity = (mVelocity * mDamping.toDouble().pow(((now - mStartTime) / (1000f / mFrameDelay)).toDouble())).toFloat()
                val deltaOffset = mVelocity * (1f * elapsedMs / 1000)
                if (abs(deltaOffset) > 1) {
                    mLastTime = now
                    mOffset = (mOffset + deltaOffset).toInt()
                    if (mSpinner * mOffset > 0) {
                        // 仍未越过 0 点，继续驱动 spinner 收起
                        mKernel.moveSpinner(mOffset, true)
                        if (mTaskManager.detachGeneration == detachGeneration && animationRunnable === this) {
                            mTaskManager.postDelayed(this, mFrameDelay.toLong())
                        }
                    } else {
                        // 越过 0 点：先归零再将剩余惯性速度反向交还给内容滚动视图
                        animationRunnable = null
                        mKernel.moveSpinner(0, true)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return
                        }
                        fling(mRefreshContent!!.getScrollableView(), (-mVelocity).toInt())
                        if (mFooterLocked && deltaOffset > 0) {
                            mFooterLocked = false
                        }
                        notifySnapshotObserversIfNeeded()
                    }
                } else {
                    animationRunnable = null
                    notifySnapshotObserversIfNeeded()
                }
            }
        }
    }

    /**
     * 越界碰撞回弹任务：列表高速滚动撞击顶/底边界时，先利用剩余惯性阻尼拉出，
     * 单帧位移衰减至不足 1px 后转交 [animSpinner] 平滑回弹至 [mSmoothDistance]。
     */
    protected open inner class BounceRunnable(
        velocity: Float,
        smoothDistance: Int,
    ) : Runnable {
        @JvmField var mFrame: Int = 0
        @JvmField var mFrameDelay: Int = 10
        @JvmField var mSmoothDistance: Int = smoothDistance
        @JvmField var mLastTime: Long = AnimationUtils.currentAnimationTimeMillis()
        @JvmField var mOffset: Float = 0f
        @JvmField var mVelocity: Float = velocity

        init {
            mTaskManager.postDelayed(this, mFrameDelay.toLong())
            mKernel.setState(
                if (velocity > 0) RefreshState.PullDownToRefresh else RefreshState.PullUpToLoad,
            )
        }

        override fun run() {
            if (animationRunnable === this && !mState.isFinishing) {
                val detachGeneration = mTaskManager.detachGeneration
                val dampingBase = if (abs(mSpinner) >= abs(mSmoothDistance)) {
                    // 刷新/加载中回弹衰减更快（0.45f），普通越界回弹为 0.85f
                    if (mSmoothDistance != 0) 0.45f else 0.85f
                } else {
                    0.95f // 尚未到达目标平滑距离前的温和衰减
                }
                mVelocity = (mVelocity * dampingBase.toDouble().pow((++mFrame * 2).toDouble())).toFloat()
                val now = AnimationUtils.currentAnimationTimeMillis()
                val elapsedSeconds = 1f * (now - mLastTime) / 1000
                val deltaOffset = mVelocity * elapsedSeconds
                if (abs(deltaOffset) >= 1) {
                    mLastTime = now
                    mOffset += deltaOffset
                    moveSpinnerInfinitely(mOffset)
                    if (mTaskManager.detachGeneration == detachGeneration && animationRunnable === this) {
                        mTaskManager.postDelayed(this, mFrameDelay.toLong())
                    }
                } else {
                    if (mViceState.isDragging && mViceState.isHeader) {
                        mKernel.setState(RefreshState.PullDownCanceled)
                    } else if (mViceState.isDragging && mViceState.isFooter) {
                        mKernel.setState(RefreshState.PullUpCanceled)
                    }
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return
                    }
                    animationRunnable = null
                    if (abs(mSpinner) >= abs(mSmoothDistance)) {
                        val duration = SmartRefreshPhysics.calculateBounceReboundDuration(mSpinner - mSmoothDistance)
                        animSpinner(mSmoothDistance, 0, mReboundInterpolator!!, duration)
                    }
                    notifySnapshotObserversIfNeeded()
                }
            }
        }
    }
    //</editor-fold>

    /**
     * 执行视图回弹属性动画。
     *
     * @param endSpinner 目标偏移值（px）
     * @param startDelay 启动延时（ms）
     * @param interpolator 动画插值器
     * @param duration 动画时长（ms）
     * @return 若需要位移则返回启动后的 [ValueAnimator]，否则返回 `null`
     */
    protected open fun animSpinner(
        endSpinner: Int,
        startDelay: Int,
        interpolator: Interpolator,
        duration: Int,
    ): ValueAnimator? = mAnimator.animSpinner(endSpinner, startDelay, interpolator, duration)

    /**
     * 启动越界回弹动画。
     *
     * @param velocity 边界碰撞时的速度（px/s）
     */
    protected open fun animSpinnerBounce(velocity: Float) {
        mAnimator.animSpinnerBounce(velocity)
    }

    /**
     * 手势拖动结束时，根据当前状态与偏移量执行对应的状态流转或回弹动画。
     */
    protected open fun overSpinner() {
        val action = RefreshStateMachine.resolveOverSpinnerAction(
            currentState = mState,
            spinner = mSpinner,
            currentVelocity = mCurrentVelocity,
            layoutHeight = height,
            headerHeight = mHeaderHeight,
            footerHeight = mFooterHeight,
            isBeingDragged = mIsBeingDragged,
            hasReboundAnimator = reboundAnimator != null,
            conditions = mStateMachineConditions,
            footerFollowNoMoreDataActive = mEnableFooterFollowWhenNoMoreData && mFooterNoMoreData && mFooterNoMoreDataEffective,
        )
        when (action) {
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_FLOOR_HEIGHT -> {
                mKernel.animSpinner(height)?.duration = mFloorDuration.toLong()
            }

            RefreshStateMachine.OverSpinnerAction.FINISH_TWO_LEVEL -> mKernel.finishTwoLevel()
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_HEADER_HEIGHT -> mKernel.animSpinner(mHeaderHeight)
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_NEGATIVE_FOOTER_HEIGHT -> mKernel.animSpinner(-mFooterHeight)
            RefreshStateMachine.OverSpinnerAction.ANIM_TO_ZERO -> mKernel.animSpinner(0)
            RefreshStateMachine.OverSpinnerAction.SET_PULL_DOWN_CANCELED -> mKernel.setState(RefreshState.PullDownCanceled)
            RefreshStateMachine.OverSpinnerAction.SET_PULL_UP_CANCELED -> mKernel.setState(RefreshState.PullUpCanceled)
            RefreshStateMachine.OverSpinnerAction.SET_REFRESHING -> mKernel.setState(RefreshState.Refreshing)
            RefreshStateMachine.OverSpinnerAction.SET_LOADING -> mKernel.setState(RefreshState.Loading)
            RefreshStateMachine.OverSpinnerAction.SET_TWO_LEVEL_RELEASED -> mKernel.setState(RefreshState.TwoLevelReleased)
            RefreshStateMachine.OverSpinnerAction.NO_OP -> Unit
        }
    }

    /**
     * 粘性阻尼位移计算：根据原始手势滑动距离 [spinnerParam]（px），
     * 按指数衰减公式 `y = M * (1 - 100^(-x / H))` 计算视觉偏移并驱动 [RefreshKernel.moveSpinner]；
     * 开启自动加载且上拉露出底部时，立即切入 [RefreshState.Loading] 并按轮次延时派发业务加载回调。
     */
    protected open fun moveSpinnerInfinitely(spinnerParam: Float) {
        val detachGeneration = mTaskManager.detachGeneration
        var effectiveSpinner = spinnerParam
        if (mNestedInProgress && !mEnableLoadMoreWhenContentNotFull && effectiveSpinner < 0) {
            if (!mRefreshContent!!.canLoadMore()) {
                // 嵌套滚动模式下，内容不满一页且禁止加载时阻断向上越界偏移
                effectiveSpinner = 0f
            }
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
        }
        when {
            mState === RefreshState.TwoLevel && effectiveSpinner > 0 -> {
                mKernel.moveSpinner(min(effectiveSpinner.toInt(), measuredHeight), true)
            }

            mState === RefreshState.Refreshing && effectiveSpinner >= 0 -> {
                val dampedSpinner = SmartRefreshPhysics.calculateRefreshingDragSpinner(
                    spinner = effectiveSpinner,
                    headerHeight = mHeaderHeight,
                    headerMaxDragRate = mHeaderMaxDragRate,
                    dragRate = mDragRate,
                    screenHeightPixels = mScreenHeightPixels,
                    layoutHeight = height,
                )
                mKernel.moveSpinner(dampedSpinner, true)
            }

            effectiveSpinner < 0 && (mState === RefreshState.Loading ||
                (mEnableFooterFollowWhenNoMoreData && mFooterNoMoreData && mFooterNoMoreDataEffective && isEnableRefreshOrLoadMore(mEnableLoadMore)) ||
                (mEnableAutoLoadMore && !mFooterNoMoreData && isEnableRefreshOrLoadMore(mEnableLoadMore))) -> {
                val dampedSpinner = SmartRefreshPhysics.calculateLoadingDragSpinner(
                    spinner = effectiveSpinner,
                    footerHeight = mFooterHeight,
                    footerMaxDragRate = mFooterMaxDragRate,
                    dragRate = mDragRate,
                    screenHeightPixels = mScreenHeightPixels,
                    layoutHeight = height,
                )
                mKernel.moveSpinner(dampedSpinner, true)
            }

            effectiveSpinner >= 0 -> {
                val dampedSpinner = SmartRefreshPhysics.calculatePullDownSpinner(
                    spinner = effectiveSpinner,
                    headerHeight = mHeaderHeight,
                    headerMaxDragRate = mHeaderMaxDragRate,
                    dragRate = mDragRate,
                    screenHeightPixels = mScreenHeightPixels,
                    layoutHeight = height,
                )
                mKernel.moveSpinner(dampedSpinner, true)
            }

            else -> {
                val dampedSpinner = SmartRefreshPhysics.calculatePullUpSpinner(
                    spinner = effectiveSpinner,
                    footerHeight = mFooterHeight,
                    footerMaxDragRate = mFooterMaxDragRate,
                    dragRate = mDragRate,
                    screenHeightPixels = mScreenHeightPixels,
                    layoutHeight = height,
                )
                mKernel.moveSpinner(dampedSpinner, true)
            }
        }
        if (mTaskManager.isDetachedSince(detachGeneration)) {
            // 位移回调（如 onStateChanged）内已触发脱离窗口，中止后续自动加载流程
            return
        }
        // 开启自动加载时，上拉露出底部即自动切入 Loading 并延时触发业务回调
        if (mEnableAutoLoadMore &&
            !mFooterNoMoreData &&
            isEnableRefreshOrLoadMore(mEnableLoadMore) &&
            effectiveSpinner < 0 &&
            mState !== RefreshState.Refreshing &&
            mState !== RefreshState.Loading &&
            mState !== RefreshState.LoadFinish
        ) {
            if (mDisableContentWhenLoading) {
                animationRunnable = null
                mKernel.animSpinner(-mFooterHeight)
            }
            setStateDirectLoading(false)
            if (mTaskManager.isDetachedSince(detachGeneration)) {
                return
            }
            val scheduledLoadMoreRoundId = mTaskManager.loadMoreRoundId
            // 延时 mReboundDuration 触发 onLoadMore，确保回弹动画流畅执行；
            // 绑定当前加载轮次并在离开 Loading / detach 时由 RefreshTaskManager 自动取消，避免上一轮残留回调误触发下一轮
            mTaskManager.scheduleAutoLoadMore(
                delayMs = mReboundDuration.toLong(),
                isStillLoading = { mState === RefreshState.Loading },
                onTrigger = {
                    val triggerGeneration = mTaskManager.detachGeneration
                    var loadMoreDelivered = false
                    if (mLoadMoreListener != null || mOnMultiListener != null) {
                        // 延时期间若动态绑定了传统监听器，撤销框架默认 2s 自动结束避免提前关闭有效请求
                        mTaskManager.cancelDefaultAutoFinishLoadMore()
                    }
                    mLoadMoreListener?.let { listener ->
                        loadMoreDelivered = true
                        listener.onLoadMore(this@SmartRefreshLayout)
                    }
                    if (mTaskManager.isDetachedSince(triggerGeneration)) {
                        return@scheduleAutoLoadMore
                    }
                    mOnMultiListener?.let { listener ->
                        loadMoreDelivered = true
                        listener.onLoadMore(this@SmartRefreshLayout)
                    }
                    if (mTaskManager.isDetachedSince(triggerGeneration)) {
                        return@scheduleAutoLoadMore
                    }
                    if (mState === RefreshState.Loading &&
                        mTaskManager.isLoadMoreRoundValid(triggerGeneration, scheduledLoadMoreRoundId)
                    ) {
                        if (mObserverRegistry.hasLoadMoreRequestHandler) {
                            // 延时期间若动态绑定了业务请求处理器，撤销框架默认 2s 自动结束再派发有效请求
                            mTaskManager.cancelDefaultAutoFinishLoadMore()
                        }
                        val dispatched = mObserverRegistry.dispatchRequest(
                            RefreshRequest(
                                layout = this@SmartRefreshLayout,
                                direction = RefreshDirection.LOAD_MORE,
                                detachGeneration = triggerGeneration,
                                roundId = scheduledLoadMoreRoundId,
                            ),
                        )
                        if (!loadMoreDelivered &&
                            !dispatched &&
                            mLoadMoreListener == null &&
                            mOnMultiListener == null &&
                            !mTaskManager.hasDefaultAutoFinishLoadMoreFor(scheduledLoadMoreRoundId)
                        ) {
                            // 延时派发时本轮未被任何监听器或处理器实际接收、亦未预约默认收尾，补建本轮默认 2s 收尾
                            scheduleDefaultAutoFinishLoadMoreForCurrentRound()
                        }
                    }
                },
            )
        }
    }
    //</editor-fold>

    //<editor-fold desc="布局参数 LayoutParams">

    override fun generateLayoutParams(attrs: AttributeSet?): ViewGroup.LayoutParams =
        LayoutParams(context, attrs)

    /**
     * `SmartRefreshLayout` 专属子视图布局参数，支持在 XML 中为子组件配置背景色与变换样式。
     */
    open class LayoutParams : MarginLayoutParams {

        /** 子组件绘制背景色（对应 `layout_srlBackgroundColor`） */
        @JvmField var backgroundColor: Int = 0

        /** 子组件变换样式（对应 `layout_srlSpinnerStyle`） */
        @JvmField var spinnerStyle: SpinnerStyle? = null

        constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
            context.withStyledAttributes(attrs, R.styleable.SmartRefreshLayout_Layout) {
                backgroundColor = getColor(
                    R.styleable.SmartRefreshLayout_Layout_layout_srlBackgroundColor,
                    backgroundColor,
                )
                if (hasValue(R.styleable.SmartRefreshLayout_Layout_layout_srlSpinnerStyle)) {
                    val styleIndex = getInt(
                        R.styleable.SmartRefreshLayout_Layout_layout_srlSpinnerStyle,
                        SpinnerStyle.Translate.ordinal,
                    )
                    spinnerStyle = SpinnerStyle.values.getOrNull(styleIndex) ?: SpinnerStyle.Translate
                }
            }
        }

        constructor(width: Int, height: Int) : super(width, height)
    }
    //</editor-fold>

    //<editor-fold desc="嵌套滚动 NestedScrolling">

    //<editor-fold desc="NestedScrollingParent3 / NestedScrollingParent2 / NestedScrollingParent">

    override fun getNestedScrollAxes(): Int = mNestedParent.nestedScrollAxes

    override fun onStartNestedScroll(child: View, target: View, nestedScrollAxes: Int): Boolean =
        mNestedScrollCoordinator.canStartTouchNestedScroll(nestedScrollAxes)

    override fun onStartNestedScroll(
        child: View,
        target: View,
        axes: Int,
        type: Int,
    ): Boolean {
        // 触摸滚动优先走旧版 3 参入口，确保仅覆写旧方法的业务子类仍然生效
        if (type == ViewCompat.TYPE_TOUCH) {
            return onStartNestedScroll(child, target, axes)
        }
        return mNestedScrollCoordinator.startNonTouchNestedScroll(axes, type)
    }

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int) {
        mNestedScrollCoordinator.onTouchNestedScrollAccepted(child, target, axes)
    }

    override fun onNestedScrollAccepted(child: View, target: View, axes: Int, type: Int) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedScrollAccepted(child, target, axes)
            return
        }
        mNestedScrollCoordinator.onNonTouchNestedScrollAccepted(child, target, axes, type)
    }

    override fun onNestedPreScroll(target: View, dx: Int, dy: Int, consumed: IntArray) {
        mNestedScrollCoordinator.onTouchNestedPreScroll(dx, dy, consumed)
    }

    override fun onNestedPreScroll(
        target: View,
        dx: Int,
        dy: Int,
        consumed: IntArray,
        type: Int,
    ) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedPreScroll(target, dx, dy, consumed)
            return
        }
        mNestedScrollCoordinator.onNonTouchNestedPreScroll(dx, dy, consumed, type)
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
    ) {
        mNestedScrollCoordinator.onTouchNestedScrollV1(dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed)
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
    ) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed)
            return
        }
        mNestedScrollCoordinator.onNonTouchNestedScroll(
            dxConsumed = dxConsumed,
            dyConsumed = dyConsumed,
            dxUnconsumed = dxUnconsumed,
            dyUnconsumed = dyUnconsumed,
            type = type,
            consumed = null,
        )
    }

    override fun onNestedScroll(
        target: View,
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        type: Int,
        consumed: IntArray,
    ) {
        mNestedScrollCoordinator.onNestedScrollV3(
            target = target,
            dxConsumed = dxConsumed,
            dyConsumed = dyConsumed,
            dxUnconsumed = dxUnconsumed,
            dyUnconsumed = dyUnconsumed,
            type = type,
            consumed = consumed,
        )
    }

    override fun onNestedPreFling(target: View, velocityX: Float, velocityY: Float): Boolean =
        (mFooterLocked && velocityY > 0) ||
            startFlingIfNeed(-velocityY) ||
            mNestedChild.dispatchNestedPreFling(velocityX, velocityY)

    override fun onNestedFling(
        target: View,
        velocityX: Float,
        velocityY: Float,
        consumed: Boolean,
    ): Boolean = mNestedChild.dispatchNestedFling(velocityX, velocityY, consumed)

    override fun onStopNestedScroll(target: View) {
        mNestedScrollCoordinator.onTouchStopNestedScroll(target)
    }

    override fun onStopNestedScroll(target: View, type: Int) {
        if (type == ViewCompat.TYPE_TOUCH) {
            onStopNestedScroll(target)
            return
        }
        mNestedScrollCoordinator.onNonTouchStopNestedScroll(target, type)
    }
    //</editor-fold>

    //<editor-fold desc="NestedScrollingChild">

    override fun setNestedScrollingEnabled(enabled: Boolean) {
        mEnableNestedScrolling = enabled
        mNestedChild.isNestedScrollingEnabled = enabled
    }

    /** 仅在开启嵌套滚动且至少启用刷新、加载或越界拖动之一时向外宣告支持嵌套滚动 */
    override fun isNestedScrollingEnabled(): Boolean =
        mEnableNestedScrolling && (mEnableOverScrollDrag || mEnableRefresh || mEnableLoadMore)
    //</editor-fold>
    //</editor-fold>

    //<editor-fold desc="开放接口 open interface">

    override fun setHeaderHeight(dp: Float): RefreshLayout = setHeaderHeightPx(dp2px(dp))

    /**
     * 以像素设置 Header 高度；受 [DimensionStatus] 优先级约束，且在已挂载并通知完成后
     * 直接触发 `measure + layout` 以兼容 `MotionLayout` 内 `requestLayout` 失效场景。
     */
    override fun setHeaderHeightPx(px: Int): RefreshLayout {
        if (px == mHeaderHeight) {
            return this
        }
        if (mHeaderHeightStatus.canReplaceWith(DimensionStatus.CodeExact)) {
            mHeaderHeight = px
            val header = mRefreshHeader
            if (header != null && mAttachedToWindow && mHeaderHeightStatus.notified) {
                val style = header.getSpinnerStyle()
                if (style !== SpinnerStyle.MatchLayout && !style.scale) {
                    // 兼容 MotionLayout：在 MotionLayout 内 requestLayout 无效，直接 measure + layout
                    val headerView = header.getView()
                    val headerMargins = (headerView.layoutParams as? MarginLayoutParams) ?: sDefaultMarginLP
                    val widthSpec = makeMeasureSpec(headerView.measuredWidth, EXACTLY)
                    headerView.measure(
                        widthSpec,
                        makeMeasureSpec(max(mHeaderHeight - headerMargins.bottomMargin - headerMargins.topMargin, 0), EXACTLY),
                    )
                    val left = headerMargins.leftMargin
                    val top = headerMargins.topMargin + mHeaderInsetStart -
                        if (style === SpinnerStyle.Translate) mHeaderHeight else 0
                    headerView.layout(
                        left,
                        top,
                        left + headerView.measuredWidth,
                        top + headerView.measuredHeight,
                    )
                }
                val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
                mHeaderHeightStatus = DimensionStatus.CodeExact
                header.onInitialized(mKernel, mHeaderHeight, maxDragHeight)
            } else {
                mHeaderHeightStatus = DimensionStatus.CodeExactUnNotify
            }
        }
        return this
    }

    override fun setFooterHeight(dp: Float): RefreshLayout = setFooterHeightPx(dp2px(dp))

    /**
     * 以像素设置 Footer 高度；受 [DimensionStatus] 优先级约束，已挂载并通知完成后
     * 直接触发 `measure + layout` 以兼容 `MotionLayout`。
     */
    override fun setFooterHeightPx(px: Int): RefreshLayout {
        if (px == mFooterHeight) {
            return this
        }
        if (mFooterHeightStatus.canReplaceWith(DimensionStatus.CodeExact)) {
            mFooterHeight = px
            val footer = mRefreshFooter
            if (footer != null && mAttachedToWindow && mFooterHeightStatus.notified) {
                val style = footer.getSpinnerStyle()
                if (style !== SpinnerStyle.MatchLayout && !style.scale) {
                    // 兼容 MotionLayout：在 MotionLayout 内 requestLayout 无效，直接 measure + layout
                    val footerView = footer.getView()
                    val footerMargins = (footerView.layoutParams as? MarginLayoutParams) ?: sDefaultMarginLP
                    val widthSpec = makeMeasureSpec(footerView.measuredWidth, EXACTLY)
                    footerView.measure(
                        widthSpec,
                        makeMeasureSpec(max(mFooterHeight - footerMargins.bottomMargin - footerMargins.topMargin, 0), EXACTLY),
                    )
                    val left = footerMargins.leftMargin
                    val top = footerMargins.topMargin + measuredHeight - mFooterInsetStart -
                        if (style !== SpinnerStyle.Translate) mFooterHeight else 0
                    footerView.layout(
                        left,
                        top,
                        left + footerView.measuredWidth,
                        top + footerView.measuredHeight,
                    )
                }
                val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
                mFooterHeightStatus = DimensionStatus.CodeExact
                footer.onInitialized(mKernel, mFooterHeight, maxDragHeight)
            } else {
                mFooterHeightStatus = DimensionStatus.CodeExactUnNotify
            }
        }
        return this
    }

    override fun setHeaderInsetStart(dp: Float): RefreshLayout {
        mHeaderInsetStart = dp2px(dp)
        return this
    }

    override fun setHeaderInsetStartPx(px: Int): RefreshLayout {
        mHeaderInsetStart = px
        return this
    }

    override fun setFooterInsetStart(dp: Float): RefreshLayout {
        mFooterInsetStart = dp2px(dp)
        return this
    }

    override fun setFooterInsetStartPx(px: Int): RefreshLayout {
        mFooterInsetStart = px
        return this
    }

    override fun setDragRate(rate: Float): RefreshLayout {
        mDragRate = rate
        return this
    }

    override fun setHeaderMaxDragRate(rate: Float): RefreshLayout {
        mHeaderMaxDragRate = rate
        val header = mRefreshHeader
        if (header != null && mAttachedToWindow) {
            val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
            header.onInitialized(mKernel, mHeaderHeight, maxDragHeight)
        } else {
            mHeaderHeightStatus = mHeaderHeightStatus.unNotify()
        }
        return this
    }

    override fun setFooterMaxDragRate(rate: Float): RefreshLayout {
        mFooterMaxDragRate = rate
        val footer = mRefreshFooter
        if (footer != null && mAttachedToWindow) {
            val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
            footer.onInitialized(mKernel, mFooterHeight, maxDragHeight)
        } else {
            mFooterHeightStatus = mFooterHeightStatus.unNotify()
        }
        return this
    }

    override fun setHeaderTriggerRate(rate: Float): RefreshLayout {
        mHeaderTriggerRate = rate
        return this
    }

    override fun setFooterTriggerRate(rate: Float): RefreshLayout {
        mFooterTriggerRate = rate
        return this
    }

    override fun setReboundInterpolator(interpolator: Interpolator): RefreshLayout {
        mReboundInterpolator = interpolator
        return this
    }

    override fun setReboundDuration(duration: Int): RefreshLayout {
        mReboundDuration = duration
        return this
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        notifySnapshotObserversIfNeeded()
    }

    override fun setEnableLoadMore(enabled: Boolean): RefreshLayout {
        mManualLoadMore = true
        mEnableLoadMore = enabled
        notifySnapshotObserversIfNeeded()
        return this
    }

    override fun setEnableRefresh(enabled: Boolean): RefreshLayout {
        mEnableRefresh = enabled
        notifySnapshotObserversIfNeeded()
        return this
    }

    override fun setEnableHeaderTranslationContent(enabled: Boolean): RefreshLayout {
        mEnableHeaderTranslationContent = enabled
        mManualHeaderTranslationContent = true
        return this
    }

    override fun setEnableFooterTranslationContent(enabled: Boolean): RefreshLayout {
        mEnableFooterTranslationContent = enabled
        mManualFooterTranslationContent = true
        return this
    }

    override fun setEnableAutoLoadMore(enabled: Boolean): RefreshLayout {
        mEnableAutoLoadMore = enabled
        return this
    }

    override fun setEnableOverScrollBounce(enabled: Boolean): RefreshLayout {
        mEnableOverScrollBounce = enabled
        return this
    }

    override fun setEnablePureScrollMode(enabled: Boolean): RefreshLayout {
        mEnablePureScrollMode = enabled
        notifySnapshotObserversIfNeeded()
        return this
    }

    override fun setEnableScrollContentWhenLoaded(enabled: Boolean): RefreshLayout {
        mEnableScrollContentWhenLoaded = enabled
        return this
    }

    override fun setEnableScrollContentWhenRefreshed(enabled: Boolean): RefreshLayout {
        mEnableScrollContentWhenRefreshed = enabled
        return this
    }

    /** 供同模块扩展读取当前“内容不满一页是否允许加载”配置，保持统一配置来源 */
    internal val enableLoadMoreWhenContentNotFullConfig: Boolean
        get() = mEnableLoadMoreWhenContentNotFull

    override fun setEnableLoadMoreWhenContentNotFull(enabled: Boolean): RefreshLayout {
        mEnableLoadMoreWhenContentNotFull = enabled
        mRefreshContent?.setEnableLoadMoreWhenContentNotFull(enabled)
        return this
    }

    override fun setEnableOverScrollDrag(enabled: Boolean): RefreshLayout {
        mEnableOverScrollDrag = enabled
        return this
    }

    override fun setEnableFooterFollowWhenNoMoreData(enabled: Boolean): RefreshLayout {
        mEnableFooterFollowWhenNoMoreData = enabled
        return this
    }

    override fun setEnableClipHeaderWhenFixedBehind(enabled: Boolean): RefreshLayout {
        mEnableClipHeaderWhenFixedBehind = enabled
        return this
    }

    override fun setEnableClipFooterWhenFixedBehind(enabled: Boolean): RefreshLayout {
        mEnableClipFooterWhenFixedBehind = enabled
        return this
    }

    override fun setEnableNestedScroll(enabled: Boolean): RefreshLayout {
        isNestedScrollingEnabled = enabled
        return this
    }

    override fun setFixedHeaderViewId(id: Int): RefreshLayout {
        mFixedHeaderViewId = id
        return this
    }

    override fun setFixedFooterViewId(id: Int): RefreshLayout {
        mFixedFooterViewId = id
        return this
    }

    override fun setHeaderTranslationViewId(id: Int): RefreshLayout {
        mHeaderTranslationViewId = id
        return this
    }

    override fun setFooterTranslationViewId(id: Int): RefreshLayout {
        mFooterTranslationViewId = id
        return this
    }

    override fun setDisableContentWhenRefresh(disable: Boolean): RefreshLayout {
        mDisableContentWhenRefresh = disable
        return this
    }

    override fun setDisableContentWhenLoading(disable: Boolean): RefreshLayout {
        mDisableContentWhenLoading = disable
        return this
    }

    override fun setRefreshHeader(header: RefreshHeader): RefreshLayout =
        setRefreshHeader(header, 0, 0)

    override fun setRefreshHeader(header: RefreshHeader, width: Int, height: Int): RefreshLayout {
        mRefreshHeader?.let { super.removeView(it.getView()) }
        mRefreshHeader = header
        mHeaderBackgroundColor = 0
        mHeaderNeedTouchEventWhenRefreshing = false
        // 动态切换 Header 时重置高度状态，确保重新测量新 Header 高度
        mHeaderHeightStatus = DimensionStatus.DefaultUnNotify
        val layoutWidth = if (width == 0) MATCH_PARENT else width
        val layoutHeight = if (height == 0) WRAP_CONTENT else height
        // 优先保留 Header 自带的 SmartRefreshLayout.LayoutParams
        val layoutParams = (header.getView().layoutParams as? LayoutParams) ?: LayoutParams(layoutWidth, layoutHeight)
        // front=true 插入顶层，front=false（如 FixedBehind）插在最底层以便被内容视图遮挡
        val insertIndex = if (header.getSpinnerStyle().front) childCount else 0
        super.addView(header.getView(), insertIndex, layoutParams)
        mPrimaryColors?.let { colors ->
            mRefreshHeader?.setPrimaryColors(*colors)
        }
        return this
    }

    override fun setRefreshFooter(footer: RefreshFooter): RefreshLayout =
        setRefreshFooter(footer, 0, 0)

    override fun setRefreshFooter(footer: RefreshFooter, width: Int, height: Int): RefreshLayout {
        mRefreshFooter?.let { super.removeView(it.getView()) }
        mRefreshFooter = footer
        mFooterLocked = false
        mFooterBackgroundColor = 0
        mFooterNoMoreDataEffective = false
        mFooterNeedTouchEventWhenLoading = false
        // 动态切换 Footer 时重置高度状态，确保重新测量新 Footer 高度
        mFooterHeightStatus = DimensionStatus.DefaultUnNotify
        mEnableLoadMore = !mManualLoadMore || mEnableLoadMore
        val layoutWidth = if (width == 0) MATCH_PARENT else width
        val layoutHeight = if (height == 0) WRAP_CONTENT else height
        // 优先保留 Footer 自带的 SmartRefreshLayout.LayoutParams
        val layoutParams = (footer.getView().layoutParams as? LayoutParams) ?: LayoutParams(layoutWidth, layoutHeight)
        val insertIndex = if (footer.getSpinnerStyle().front) childCount else 0
        super.addView(footer.getView(), insertIndex, layoutParams)
        mPrimaryColors?.let { colors ->
            mRefreshFooter?.setPrimaryColors(*colors)
        }
        return this
    }

    override fun setRefreshContent(content: View): RefreshLayout =
        setRefreshContent(content, 0, 0)

    override fun setRefreshContent(content: View, width: Int, height: Int): RefreshLayout {
        mRefreshContent?.let { super.removeView(it.getView()) }
        val layoutWidth = if (width == 0) MATCH_PARENT else width
        val layoutHeight = if (height == 0) MATCH_PARENT else height
        // 优先保留内容视图自带的 SmartRefreshLayout.LayoutParams
        val layoutParams = (content.layoutParams as? LayoutParams) ?: LayoutParams(layoutWidth, layoutHeight)
        super.addView(content, childCount, layoutParams)

        val contentWrapper = RefreshContentWrapper(content)
        mRefreshContent = contentWrapper
        if (mAttachedToWindow) {
            val fixedHeaderView = findViewById<View>(mFixedHeaderViewId)
            val fixedFooterView = findViewById<View>(mFixedFooterViewId)
            contentWrapper.setScrollBoundaryDecider(mScrollBoundaryDecider)
            contentWrapper.setEnableLoadMoreWhenContentNotFull(mEnableLoadMoreWhenContentNotFull)
            contentWrapper.setUpComponent(mKernel, fixedHeaderView, fixedFooterView)
        }

        mRefreshHeader?.takeIf { it.getSpinnerStyle().front }?.let {
            super.bringChildToFront(it.getView())
        }
        mRefreshFooter?.takeIf { it.getSpinnerStyle().front }?.let {
            super.bringChildToFront(it.getView())
        }
        return this
    }

    override fun getRefreshFooter(): RefreshFooter? = mRefreshFooter as? RefreshFooter

    override fun getRefreshHeader(): RefreshHeader? = mRefreshHeader as? RefreshHeader

    override fun getState(): RefreshState = mState

    override fun getLayout(): ViewGroup = this

    override fun setOnRefreshListener(listener: OnRefreshListener?): RefreshLayout {
        mRefreshListener = listener
        return this
    }

    override fun setOnLoadMoreListener(listener: OnLoadMoreListener?): RefreshLayout {
        mLoadMoreListener = listener
        // 未显式配置 setEnableLoadMore 时，绑定非空加载监听器自动开启上拉加载
        mEnableLoadMore = mEnableLoadMore || (!mManualLoadMore && listener != null)
        notifySnapshotObserversIfNeeded()
        return this
    }

    override fun setOnRefreshLoadMoreListener(listener: OnRefreshLoadMoreListener?): RefreshLayout {
        mRefreshListener = listener
        mLoadMoreListener = listener
        mEnableLoadMore = mEnableLoadMore || (!mManualLoadMore && listener != null)
        notifySnapshotObserversIfNeeded()
        return this
    }

    override fun setOnMultiListener(listener: OnMultiListener?): RefreshLayout {
        mOnMultiListener = listener
        return this
    }

    override fun setPrimaryColors(@ColorInt vararg primaryColors: Int): RefreshLayout {
        mRefreshHeader?.setPrimaryColors(*primaryColors)
        mRefreshFooter?.setPrimaryColors(*primaryColors)
        mPrimaryColors = primaryColors
        return this
    }

    override fun setPrimaryColorsId(@ColorRes vararg primaryColorId: Int): RefreshLayout {
        val colors = IntArray(primaryColorId.size) { index ->
            ContextCompat.getColor(context, primaryColorId[index])
        }
        setPrimaryColors(*colors)
        return this
    }

    override fun setScrollBoundaryDecider(boundary: ScrollBoundaryDecider?): RefreshLayout {
        mScrollBoundaryDecider = boundary
        mRefreshContent?.setScrollBoundaryDecider(boundary)
        return this
    }

    /**
     * 设置或清除“没有更多数据”标记。
     *
     * 若当前正处于刷新或加载中且传入 `true`，会自动转调 [finishRefreshWithNoMoreData] / [finishLoadMoreWithNoMoreData] 完成收尾。
     */
    override fun setNoMoreData(noMoreData: Boolean): RefreshLayout {
        if (mState === RefreshState.Refreshing && noMoreData) {
            finishRefreshWithNoMoreData()
        } else if (mState === RefreshState.Loading && noMoreData) {
            finishLoadMoreWithNoMoreData()
        } else if (mFooterNoMoreData != noMoreData) {
            mFooterNoMoreData = noMoreData
            val footer = mRefreshFooter
            if (footer is RefreshFooter) {
                if (footer.setNoMoreData(noMoreData)) {
                    mFooterNoMoreDataEffective = true
                    if (mFooterNoMoreData &&
                        mEnableFooterFollowWhenNoMoreData &&
                        mSpinner > 0 &&
                        footer.getSpinnerStyle() === SpinnerStyle.Translate &&
                        isEnableRefreshOrLoadMore(mEnableLoadMore) &&
                        isEnableTranslationContent(mEnableHeaderTranslationContent, mRefreshHeader)
                    ) {
                        footer.getView().translationY = mSpinner.toFloat()
                    }
                } else {
                    mFooterNoMoreDataEffective = false
                    Log.w(
                        TAG,
                        "Footer:$footer NoMoreData is not supported.(不支持NoMoreData，请使用[ClassicsFooter]或者[自定义Footer并实现setNoMoreData方法且返回true])",
                    )
                }
            }
            notifySnapshotObserversIfNeeded()
        }
        return this
    }

    override fun resetNoMoreData(): RefreshLayout = setNoMoreData(false)

    override fun finishRefresh(): RefreshLayout = finishRefresh(true)

    override fun finishLoadMore(): RefreshLayout = finishLoadMore(true)

    override fun finishRefresh(delayed: Int): RefreshLayout =
        finishRefresh(delayed, success = true, noMoreData = false)

    override fun finishRefresh(success: Boolean): RefreshLayout =
        if (success) {
            val elapsedMs = currentTimeMillis() - mLastOpenTime
            // 保证刷新动画至少展示 300ms（使用 Long 计算避免 mLastOpenTime == 0 时整型溢出）
            val minRemainingMs = (300L - elapsedMs).coerceIn(0L, 300L).toInt()
            finishRefreshInternal(delayMs = 0, minDisplayDelayMs = minRemainingMs, success = true, noMoreData = false)
        } else {
            finishRefreshInternal(delayMs = 0, minDisplayDelayMs = 0, success = false, noMoreData = null)
        }

    override fun finishRefresh(delayed: Int, success: Boolean, noMoreData: Boolean?): RefreshLayout =
        finishRefreshInternal(delayMs = max(0, delayed), minDisplayDelayMs = 0, success = success, noMoreData = noMoreData)

    private fun finishRefreshInternal(
        delayMs: Int,
        minDisplayDelayMs: Int,
        success: Boolean,
        noMoreData: Boolean?,
    ): RefreshLayout {
        mCompletionHandler.finishRefreshInternal(delayMs, minDisplayDelayMs, success, noMoreData)
        return this
    }

    override fun finishRefreshWithNoMoreData(): RefreshLayout {
        val elapsedMs = currentTimeMillis() - mLastOpenTime
        val minRemainingMs = (300L - elapsedMs).coerceIn(0L, 300L).toInt()
        return finishRefreshInternal(delayMs = 0, minDisplayDelayMs = minRemainingMs, success = true, noMoreData = true)
    }

    override fun finishLoadMore(delayed: Int): RefreshLayout =
        finishLoadMore(delayed, success = true, noMoreData = false)

    override fun finishLoadMore(success: Boolean): RefreshLayout {
        val elapsedMs = currentTimeMillis() - mLastOpenTime
        val minRemainingMs = if (success) (300L - elapsedMs).coerceIn(0L, 300L).toInt() else 0
        return finishLoadMoreInternal(delayMs = 0, minDisplayDelayMs = minRemainingMs, success = success, noMoreData = false)
    }

    override fun finishLoadMore(
        delayed: Int,
        success: Boolean,
        noMoreData: Boolean,
    ): RefreshLayout =
        finishLoadMoreInternal(delayMs = max(0, delayed), minDisplayDelayMs = 0, success = success, noMoreData = noMoreData)

    private fun finishLoadMoreInternal(
        delayMs: Int,
        minDisplayDelayMs: Int,
        success: Boolean,
        noMoreData: Boolean,
    ): RefreshLayout {
        mCompletionHandler.finishLoadMoreInternal(delayMs, minDisplayDelayMs, success, noMoreData)
        return this
    }

    override fun finishLoadMoreWithNoMoreData(): RefreshLayout {
        val elapsedMs = currentTimeMillis() - mLastOpenTime
        val minRemainingMs = (300L - elapsedMs).coerceIn(0L, 300L).toInt()
        return finishLoadMoreInternal(delayMs = 0, minDisplayDelayMs = minRemainingMs, success = true, noMoreData = true)
    }

    override fun closeHeaderOrFooter(): RefreshLayout {
        mCompletionHandler.closeHeaderOrFooter()
        return this
    }

    override fun autoRefresh(): Boolean = autoRefresh(
        // 视图尚未挂载时默认延时 400ms，等待首帧测量与布局完成后再启动下拉动画
        if (mAttachedToWindow) 0 else 400,
        mReboundDuration,
        (mHeaderMaxDragRate + mHeaderTriggerRate) / 2,
        false,
    )

    override fun autoRefresh(delayed: Int): Boolean = autoRefresh(
        delayed,
        mReboundDuration,
        (mHeaderMaxDragRate + mHeaderTriggerRate) / 2,
        false,
    )

    override fun autoRefreshAnimationOnly(): Boolean = autoRefresh(
        if (mAttachedToWindow) 0 else 400,
        mReboundDuration,
        (mHeaderMaxDragRate + mHeaderTriggerRate) / 2,
        true,
    )

    override fun autoRefresh(
        delayed: Int,
        duration: Int,
        dragRate: Float,
        animationOnly: Boolean,
    ): Boolean = mCompletionHandler.autoRefresh(delayed, duration, dragRate, animationOnly)

    override fun autoLoadMore(): Boolean = autoLoadMore(
        0,
        mReboundDuration,
        (mFooterMaxDragRate + mFooterTriggerRate) / 2,
        false,
    )

    override fun autoLoadMore(delayed: Int): Boolean = autoLoadMore(
        delayed,
        mReboundDuration,
        (mFooterMaxDragRate + mFooterTriggerRate) / 2,
        false,
    )

    override fun autoLoadMoreAnimationOnly(): Boolean = autoLoadMore(
        0,
        mReboundDuration,
        (mFooterMaxDragRate + mFooterTriggerRate) / 2,
        true,
    )

    override fun autoLoadMore(
        delayed: Int,
        duration: Int,
        dragRate: Float,
        animationOnly: Boolean,
    ): Boolean = mCompletionHandler.autoLoadMore(delayed, duration, dragRate, animationOnly)

    /**
     * 防重复触发的自动下拉刷新。
     *
     * 仅在当前完全空闲（无进行中状态、无待启动预约、无运行中动画）、控件可用且刷新功能已开启时接受请求；
     * 重复点击不会重新计时或覆盖待执行预约。保留原有 [autoRefresh] 行为不变。
     *
     * @return `true` 表示本次请求被接受，`false` 表示当前不可启动
     */
    fun tryAutoRefresh(
        delayed: Int = if (mAttachedToWindow) 0 else 400,
        duration: Int = mReboundDuration,
        dragRate: Float = (mHeaderMaxDragRate + mHeaderTriggerRate) / 2,
        animationOnly: Boolean = false,
    ): Boolean {
        if (!canStartRefreshInternal()) {
            return false
        }
        return autoRefresh(delayed, duration, dragRate, animationOnly)
    }

    /**
     * 防重复触发的自动上拉加载更多。
     *
     * 仅在当前完全空闲、控件可用、加载功能已开启且仍有更多数据时接受请求；
     * 保留原有 [autoLoadMore] 行为不变。
     *
     * @return `true` 表示本次请求被接受，`false` 表示当前不可启动
     */
    fun tryAutoLoadMore(
        delayed: Int = 0,
        duration: Int = mReboundDuration,
        dragRate: Float = (mFooterMaxDragRate + mFooterTriggerRate) / 2,
        animationOnly: Boolean = false,
    ): Boolean {
        if (!canStartLoadMoreInternal()) {
            return false
        }
        return autoLoadMore(delayed, duration, dragRate, animationOnly)
    }

    //<editor-fold desc="独立观察者与只读快照 observers & snapshots">

    /** 当前是否已标记“没有更多数据” */
    internal val hasNoMoreDataInternal: Boolean
        get() = mFooterNoMoreData

    /** 当前是否存在已预约但尚未进入打开流程的自动刷新或自动加载任务 */
    internal val isScheduledInternal: Boolean
        get() = mState === RefreshState.None &&
            (mViceState === RefreshState.Refreshing || mViceState === RefreshState.Loading)

    /** 当前是否完全空闲（主副状态均为 None、无预约任务且无回弹/惯性动画运行） */
    internal val isFullyIdleInternal: Boolean
        get() = mState === RefreshState.None &&
            mViceState === RefreshState.None &&
            reboundAnimator == null &&
            animationRunnable == null

    /** 当前是否可启动下拉刷新 */
    internal fun canStartRefreshInternal(): Boolean =
        isEnabled && isFullyIdleInternal && isEnableRefreshOrLoadMore(mEnableRefresh)

    /** 当前是否可启动上拉加载 */
    internal fun canStartLoadMoreInternal(): Boolean =
        isEnabled && isFullyIdleInternal && isEnableRefreshOrLoadMore(mEnableLoadMore) && !mFooterNoMoreData

    /**
     * 获取当前只读状态快照 [RefreshSnapshot]。
     */
    fun currentSnapshot(): RefreshSnapshot {
        val scheduled = isScheduledInternal
        val hasRunningAnimation = reboundAnimator != null || animationRunnable != null
        val fullyIdle = mState === RefreshState.None &&
            mViceState === RefreshState.None &&
            !scheduled &&
            !hasRunningAnimation
        return RefreshSnapshot(
            state = mState,
            viceState = mViceState,
            hasNoMoreData = mFooterNoMoreData,
            isScheduled = scheduled,
            hasRunningAnimation = hasRunningAnimation,
            canStartRefresh = isEnabled && fullyIdle && isEnableRefreshOrLoadMore(mEnableRefresh),
            canStartLoadMore = isEnabled && fullyIdle && isEnableRefreshOrLoadMore(mEnableLoadMore) && !mFooterNoMoreData,
        )
    }

    /**
     * 注册独立状态变化观察者，返回可重复安全调用的注销句柄 [RefreshObserverHandle]。
     *
     * 与 [setOnMultiListener] 完全独立：支持多个观察者共存、分发期间安全注销，
     * 不会改变无业务监听器时的 2 秒/3 秒自动结束行为，也不会自动开启加载更多。
     */
    fun addStateObserver(
        observer: (oldState: RefreshState, newState: RefreshState) -> Unit,
    ): RefreshObserverHandle = mObserverRegistry.addStateObserver(observer)

    /**
     * 注册独立状态快照观察者，返回可重复安全调用的注销句柄 [RefreshObserverHandle]。
     *
     * @param emitImmediately 是否在注册时立即同步回调一次当前 [RefreshSnapshot]（默认 `true`）
     * @param observer 快照变化回调（内核已自动去重，仅在实际变化时回调）
     */
    fun addSnapshotObserver(
        emitImmediately: Boolean = true,
        observer: (RefreshSnapshot) -> Unit,
    ): RefreshObserverHandle = mObserverRegistry.addSnapshotObserver(
        emitImmediately = emitImmediately,
        snapshotProvider = ::currentSnapshot,
        observer = observer,
    )

    /**
     * 注册独立脱离窗口观察者，返回可重复安全调用的注销句柄 [RefreshObserverHandle]。
     *
     * 在 [onDetachedFromWindow] 清理完状态与待执行回调后触发，用于协程等待或页面绑定及时取消挂起任务。
     */
    fun addDetachObserver(
        observer: () -> Unit,
    ): RefreshObserverHandle = mObserverRegistry.addDetachObserver(observer)

    /**
     * 按方向绑定唯一业务请求处理器（供上层分页/协程封装在真实业务分发点接收轮次安全的 [RefreshRequest]）。
     *
     * 与 [setOnRefreshListener] / [setOnLoadMoreListener] 隔离：
     * - 采用按方向单所有权约束，目标方向重复绑定会抛出 [IllegalStateException]；
     * - 仅影响声明接管的方向，未接管方向仍保留传统监听器或默认的 2 秒/3 秒自动结束行为；
     * - 不会自动开启 `mEnableLoadMore`；
     * - 仅在真实业务分发点（非 `animationOnly`，且自动加载于延时到期后）派发一次。
     *
     * @param handleRefresh 是否接管下拉刷新请求（默认 `true`）
     * @param handleLoadMore 是否接管上拉加载请求（默认 `true`）
     * @param handler 接收轮次安全请求凭证的处理器
     */
    @JvmOverloads
    fun bindRequestHandler(
        handleRefresh: Boolean = true,
        handleLoadMore: Boolean = true,
        handler: (RefreshRequest) -> Unit,
    ): RefreshObserverHandle = mObserverRegistry.bindRequestHandler(
        handleRefresh = handleRefresh,
        handleLoadMore = handleLoadMore,
        handler = handler,
    )

    /** 校验指定 [RefreshRequest] 绑定的挂载代数与轮次是否仍处于当前有效运行态 */
    internal fun isRequestRoundValid(
        direction: RefreshDirection,
        detachGeneration: Long,
        roundId: Long,
    ): Boolean = when (direction) {
        RefreshDirection.REFRESH ->
            mState === RefreshState.Refreshing &&
                mTaskManager.isRefreshRoundValid(detachGeneration, roundId)

        RefreshDirection.LOAD_MORE ->
            mState === RefreshState.Loading &&
                mTaskManager.isLoadMoreRoundValid(detachGeneration, roundId)
    }

    /** 若存在快照观察者且快照有实质变化，则通知所有活跃快照观察者（无订阅者时零开销） */
    private fun notifySnapshotObserversIfNeeded() {
        if (!mObserverRegistry.hasSnapshotObservers) {
            return
        }
        mObserverRegistry.dispatchSnapshotIfChanged(::currentSnapshot)
    }
    //</editor-fold>

    //<editor-fold desc="状态查询">

    override fun isRefreshing(): Boolean = mState === RefreshState.Refreshing

    override fun isLoading(): Boolean = mState === RefreshState.Loading
    //</editor-fold>
    //</editor-fold>

    //<editor-fold desc="核心接口 RefreshKernel">

    /**
     * 刷新布局核心内核实现，向 [RefreshHeader]、[RefreshFooter] 与内部协调器开放
     * 状态机驱动、偏移量同步（[moveSpinner]）、二楼控制与样式/重测请求能力。
     */
    open inner class RefreshKernelImpl : RefreshKernel {

        override fun getRefreshLayout(): RefreshLayout = this@SmartRefreshLayout

        override fun getRefreshContent(): RefreshContent? = mRefreshContent

        //<editor-fold desc="状态更改 state changes">

        /** 经由 [RefreshStateMachine] 决策合法转移动作并驱动主/副状态切换或回弹 */
        override fun setState(state: RefreshState): RefreshKernel {
            val detachGeneration = mTaskManager.detachGeneration
            val action = RefreshStateMachine.resolveKernelStateAction(
                targetState = state,
                currentState = mState,
                spinner = mSpinner,
                conditions = mStateMachineConditions,
                footerFollowNoMoreDataActive = mFooterNoMoreData && mEnableFooterFollowWhenNoMoreData && mFooterNoMoreDataEffective,
            )
            when (action) {
                RefreshStateMachine.KernelStateAction.NO_OP -> Unit
                RefreshStateMachine.KernelStateAction.NOTIFY_STATE -> notifyStateChanged(state)
                RefreshStateMachine.KernelStateAction.NOTIFY_AND_RESET_NONE -> {
                    notifyStateChanged(state)
                    if (mTaskManager.detachGeneration == detachGeneration) {
                        setState(RefreshState.None)
                    }
                }

                RefreshStateMachine.KernelStateAction.SET_VICE_STATE -> setViceState(state)
                RefreshStateMachine.KernelStateAction.ANIM_SPINNER_TO_ZERO -> animSpinner(0)
                RefreshStateMachine.KernelStateAction.ENTER_REFRESHING -> setStateRefreshing(true)
                RefreshStateMachine.KernelStateAction.ENTER_LOADING -> setStateLoading(true)
            }
            return this
        }

        override fun startTwoLevel(open: Boolean): RefreshKernel {
            val detachGeneration = mTaskManager.detachGeneration
            if (open) {
                val openEndListener = object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        complete(animation)
                    }

                    fun complete(animation: Animator?) {
                        if ((animation != null && animation.duration == 0L) ||
                            mTaskManager.isDetachedSince(detachGeneration)
                        ) {
                            return // duration == 0 表示动画被取消，或期间发生脱离窗口
                        }
                        mKernel.setState(RefreshState.TwoLevel)
                    }
                }
                val animator = animSpinner(measuredHeight)
                if (animator != null && animator === reboundAnimator) {
                    animator.duration = mFloorDuration.toLong()
                    animator.addListener(openEndListener)
                } else {
                    openEndListener.complete(null)
                }
            } else {
                if (animSpinner(0) == null) {
                    notifyStateChanged(RefreshState.None)
                }
            }
            return this
        }

        override fun finishTwoLevel(): RefreshKernel {
            if (mState === RefreshState.TwoLevel) {
                val detachGeneration = mTaskManager.detachGeneration
                mKernel.setState(RefreshState.TwoLevelFinish)
                if (mTaskManager.isDetachedSince(detachGeneration)) {
                    return this
                }
                val animator = animSpinner(0)
                if (animator != null) {
                    animator.duration = mFloorDuration.toLong()
                } else {
                    moveSpinner(0, false)
                    notifyStateChanged(RefreshState.None)
                }
            }
            return this
        }
        //</editor-fold>

        //<editor-fold desc="视图位移 Spinner">

        /**
         * 同步内容视图与刷新组件至目标偏移量 [spinner]（正值下拉，负值上拉）。
         *
         * 执行顺序：
         * 1. 若 [isDragging] 为 `true`（手指拖动或自动拉出），先按触发阈值推进拖拽状态；
         * 2. 平移内容视图并在 `FixedBehind` 裁剪或存在组件背景色时触发容器重绘；
         * 3. 分别更新 Header / Footer 位置（`Translate` 走 `translationY`，`Scale` 直接 `measure + layout`）
         *    并派发 `onMoving`、`onHorizontalDrag` 与 `OnMultiListener` 回调。
         */
        override fun moveSpinner(spinner: Int, isDragging: Boolean): RefreshKernel {
            if (mSpinner == spinner &&
                (mRefreshHeader == null || !mRefreshHeader!!.isSupportHorizontalDrag()) &&
                (mRefreshFooter == null || !mRefreshFooter!!.isSupportHorizontalDrag())
            ) {
                return this
            }
            val detachGeneration = mTaskManager.detachGeneration
            val oldSpinner = mSpinner
            mSpinner = spinner

            // 拖动或模拟拖动过程中，根据偏移量与触发阈值更新主/副状态
            if (isDragging && (mViceState.isDragging || mViceState.isOpening)) {
                val targetState = RefreshStateMachine.resolveDragStateForSpinner(
                    spinner = mSpinner,
                    headerTrigger = calculateTriggerHeight(mHeaderHeight, mHeaderTriggerRate),
                    footerTrigger = calculateTriggerHeight(mFooterHeight, mFooterTriggerRate),
                    currentState = mState,
                    footerNoMoreData = mFooterNoMoreData,
                )
                if (targetState != null) {
                    mKernel.setState(targetState)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return this
                    }
                }
            }

            // 移动内容视图并按需触发背景/裁剪重绘
            if (mRefreshContent != null) {
                var contentSpinner = 0
                var contentSpinnerChanged = false
                if (spinner >= 0) {
                    if (isEnableTranslationContent(mEnableHeaderTranslationContent, mRefreshHeader)) {
                        contentSpinnerChanged = true
                        contentSpinner = spinner
                    } else if (oldSpinner < 0) {
                        contentSpinnerChanged = true
                    }
                }
                if (spinner <= 0) {
                    if (isEnableTranslationContent(mEnableFooterTranslationContent, mRefreshFooter)) {
                        contentSpinnerChanged = true
                        contentSpinner = spinner
                    } else if (oldSpinner > 0) {
                        contentSpinnerChanged = true
                    }
                }
                if (contentSpinnerChanged) {
                    mRefreshContent!!.moveSpinner(
                        contentSpinner,
                        mHeaderTranslationViewId,
                        mFooterTranslationViewId,
                    )
                    if (mFooterNoMoreData &&
                        mFooterNoMoreDataEffective &&
                        mEnableFooterFollowWhenNoMoreData &&
                        mRefreshFooter is RefreshFooter &&
                        mRefreshFooter!!.getSpinnerStyle() === SpinnerStyle.Translate &&
                        isEnableRefreshOrLoadMore(mEnableLoadMore)
                    ) {
                        mRefreshFooter!!.getView().translationY = max(0, contentSpinner).toFloat()
                    }
                    val needInvalidateHeader =
                        (mEnableClipHeaderWhenFixedBehind && mRefreshHeader?.getSpinnerStyle() === SpinnerStyle.FixedBehind) ||
                            mHeaderBackgroundColor != 0
                    val needInvalidateFooter =
                        (mEnableClipFooterWhenFixedBehind && mRefreshFooter?.getSpinnerStyle() === SpinnerStyle.FixedBehind) ||
                            mFooterBackgroundColor != 0
                    if ((needInvalidateHeader && (contentSpinner >= 0 || oldSpinner > 0)) ||
                        (needInvalidateFooter && (contentSpinner <= 0 || oldSpinner < 0))
                    ) {
                        invalidate()
                    }
                }
            }

            // 更新 Header 位置并派发移动/水平拖动回调
            if ((spinner >= 0 || oldSpinner > 0) && mRefreshHeader != null) {
                val offset = max(spinner, 0)
                val headerHeight = mHeaderHeight
                val maxDragHeight = calculateMaxDragHeight(mHeaderHeight, mHeaderMaxDragRate).toInt()
                val headerTriggerHeight = calculateTriggerHeight(mHeaderHeight, mHeaderTriggerRate)
                val percent = if (headerTriggerHeight > 0f) 1f * offset / headerTriggerHeight else 0f
                // 用户可能在 finish 之后将 enable 置为 false，需额外放行 RefreshFinish 的收起动画
                if (isEnableRefreshOrLoadMore(mEnableRefresh) ||
                    (mState === RefreshState.RefreshFinish && !isDragging)
                ) {
                    if (oldSpinner != mSpinner) {
                        val headerStyle = mRefreshHeader!!.getSpinnerStyle()
                        if (headerStyle === SpinnerStyle.Translate) {
                            mRefreshHeader!!.getView().translationY = mSpinner.toFloat()
                            if (mHeaderBackgroundColor != 0 &&
                                mPaint != null &&
                                !isEnableTranslationContent(mEnableHeaderTranslationContent, mRefreshHeader)
                            ) {
                                invalidate()
                            }
                        } else if (headerStyle.scale) {
                            // 兼容 MotionLayout：直接执行 measure + layout 而非 requestLayout
                            val headerView = mRefreshHeader!!.getView()
                            val headerMargins = (headerView.layoutParams as? MarginLayoutParams) ?: sDefaultMarginLP
                            val widthSpec = makeMeasureSpec(headerView.measuredWidth, EXACTLY)
                            headerView.measure(
                                widthSpec,
                                makeMeasureSpec(max(mSpinner - headerMargins.bottomMargin - headerMargins.topMargin, 0), EXACTLY),
                            )
                            val left = headerMargins.leftMargin
                            val top = headerMargins.topMargin + mHeaderInsetStart
                            headerView.layout(
                                left,
                                top,
                                left + headerView.measuredWidth,
                                top + headerView.measuredHeight,
                            )
                        }
                        mRefreshHeader!!.onMoving(isDragging, percent, offset, headerHeight, maxDragHeight)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return this
                        }
                    }
                    if (isDragging && mRefreshHeader!!.isSupportHorizontalDrag()) {
                        val offsetX = mLastTouchX.toInt()
                        val offsetMax = width
                        val percentX = mLastTouchX / if (offsetMax == 0) 1 else offsetMax
                        mRefreshHeader!!.onHorizontalDrag(percentX, offsetX, offsetMax)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return this
                        }
                    }
                }

                val multiListener = mOnMultiListener
                val header = mRefreshHeader
                if (oldSpinner != mSpinner && multiListener != null && header is RefreshHeader) {
                    multiListener.onHeaderMoving(
                        header,
                        isDragging,
                        percent,
                        offset,
                        headerHeight,
                        maxDragHeight,
                    )
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return this
                    }
                }
            }

            // 更新 Footer 位置并派发移动/水平拖动回调
            if ((spinner <= 0 || oldSpinner < 0) && mRefreshFooter != null) {
                val offset = -min(spinner, 0)
                val footerHeight = mFooterHeight
                val maxDragHeight = calculateMaxDragHeight(mFooterHeight, mFooterMaxDragRate).toInt()
                val footerTriggerHeight = calculateTriggerHeight(mFooterHeight, mFooterTriggerRate)
                val percent = if (footerTriggerHeight > 0f) offset * 1f / footerTriggerHeight else 0f

                if (isEnableRefreshOrLoadMore(mEnableLoadMore) ||
                    (mState === RefreshState.LoadFinish && !isDragging)
                ) {
                    if (oldSpinner != mSpinner) {
                        val footerStyle = mRefreshFooter!!.getSpinnerStyle()
                        if (footerStyle === SpinnerStyle.Translate) {
                            mRefreshFooter!!.getView().translationY = mSpinner.toFloat()
                            if (mFooterBackgroundColor != 0 &&
                                mPaint != null &&
                                !isEnableTranslationContent(mEnableFooterTranslationContent, mRefreshFooter)
                            ) {
                                invalidate()
                            }
                        } else if (footerStyle.scale) {
                            // 兼容 MotionLayout：直接执行 measure + layout 而非 requestLayout
                            val footerView = mRefreshFooter!!.getView()
                            val footerMargins = (footerView.layoutParams as? MarginLayoutParams) ?: sDefaultMarginLP
                            val widthSpec = makeMeasureSpec(footerView.measuredWidth, EXACTLY)
                            footerView.measure(
                                widthSpec,
                                makeMeasureSpec(max(-mSpinner - footerMargins.bottomMargin - footerMargins.topMargin, 0), EXACTLY),
                            )
                            val left = footerMargins.leftMargin
                            val bottom = footerMargins.topMargin + measuredHeight - mFooterInsetStart
                            footerView.layout(
                                left,
                                bottom - footerView.measuredHeight,
                                left + footerView.measuredWidth,
                                bottom,
                            )
                        }
                        mRefreshFooter!!.onMoving(isDragging, percent, offset, footerHeight, maxDragHeight)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return this
                        }
                    }
                    if (isDragging && mRefreshFooter!!.isSupportHorizontalDrag()) {
                        val offsetX = mLastTouchX.toInt()
                        val offsetMax = width
                        val percentX = mLastTouchX / if (offsetMax == 0) 1 else offsetMax
                        mRefreshFooter!!.onHorizontalDrag(percentX, offsetX, offsetMax)
                        if (mTaskManager.isDetachedSince(detachGeneration)) {
                            return this
                        }
                    }
                }

                val multiListener = mOnMultiListener
                val footer = mRefreshFooter
                if (oldSpinner != mSpinner && multiListener != null && footer is RefreshFooter) {
                    multiListener.onFooterMoving(
                        footer,
                        isDragging,
                        percent,
                        offset,
                        footerHeight,
                        maxDragHeight,
                    )
                }
            }
            return this
        }

        override fun animSpinner(endSpinner: Int): ValueAnimator? =
            this@SmartRefreshLayout.animSpinner(
                endSpinner,
                0,
                mReboundInterpolator!!,
                mReboundDuration,
            )
        //</editor-fold>

        //<editor-fold desc="请求事件">

        override fun requestDrawBackgroundFor(
            internal: RefreshComponent,
            backgroundColor: Int,
        ): RefreshKernel {
            if (mPaint == null && backgroundColor != 0) {
                mPaint = Paint()
            }
            if (internal == mRefreshHeader) {
                mHeaderBackgroundColor = backgroundColor
            } else if (internal == mRefreshFooter) {
                mFooterBackgroundColor = backgroundColor
            }
            return this
        }

        override fun requestNeedTouchEventFor(
            internal: RefreshComponent,
            request: Boolean,
        ): RefreshKernel {
            if (internal == mRefreshHeader) {
                mHeaderNeedTouchEventWhenRefreshing = request
            } else if (internal == mRefreshFooter) {
                mFooterNeedTouchEventWhenLoading = request
            }
            return this
        }

        /** 仅在调用方未显式设置平移开关时生效，允许组件声明默认的内容平移策略 */
        override fun requestDefaultTranslationContentFor(
            internal: RefreshComponent,
            translation: Boolean,
        ): RefreshKernel {
            if (internal == mRefreshHeader) {
                if (!mManualHeaderTranslationContent) {
                    mManualHeaderTranslationContent = true
                    mEnableHeaderTranslationContent = translation
                }
            } else if (internal == mRefreshFooter) {
                if (!mManualFooterTranslationContent) {
                    mManualFooterTranslationContent = true
                    mEnableFooterTranslationContent = translation
                }
            }
            return this
        }

        override fun requestRemeasureHeightFor(internal: RefreshComponent): RefreshKernel {
            if (internal == mRefreshHeader) {
                if (mHeaderHeightStatus.notified) {
                    mHeaderHeightStatus = mHeaderHeightStatus.unNotify()
                }
            } else if (internal == mRefreshFooter) {
                if (mFooterHeightStatus.notified) {
                    mFooterHeightStatus = mFooterHeightStatus.unNotify()
                }
            }
            return this
        }

        override fun requestFloorDuration(duration: Int): RefreshKernel {
            mFloorDuration = duration
            return this
        }

        override fun requestFloorBottomPullUpToCloseRate(rate: Float): RefreshKernel {
            mTwoLevelBottomPullUpToCloseRate = rate
            return this
        }

        override fun onAutoRefreshAnimationEnd(
            animation: Animator?,
            animationOnly: Boolean,
        ): RefreshKernel {
            if (animation != null && animation.duration == 0L) {
                return this // duration == 0 表示动画被取消
            }
            if (!mTaskManager.consumeAutoRefreshOpen()) {
                return this // 自动刷新已脱离窗口、取消或已完成，忽略迟到的异步回调
            }
            val detachGeneration = mTaskManager.detachGeneration
            reboundAnimator = null
            notifySnapshotObserversIfNeeded()
            if (mState !== RefreshState.ReleaseToRefresh) {
                setState(RefreshState.ReleaseToRefresh)
                if (mTaskManager.isDetachedSince(detachGeneration)) {
                    return this
                }
            }
            this@SmartRefreshLayout.setStateRefreshing(!animationOnly)
            return this
        }

        override fun onAutoLoadMoreAnimationEnd(
            animation: Animator?,
            animationOnly: Boolean,
        ): RefreshKernel {
            if (animation != null && animation.duration == 0L) {
                return this // duration == 0 表示动画被取消
            }
            if (!mTaskManager.consumeAutoLoadMoreOpen()) {
                return this // 自动加载已脱离窗口、取消或已完成，忽略迟到的异步回调
            }
            val detachGeneration = mTaskManager.detachGeneration
            reboundAnimator = null
            notifySnapshotObserversIfNeeded()
            if (mRefreshFooter != null) {
                if (mState !== RefreshState.ReleaseToLoad) {
                    setState(RefreshState.ReleaseToLoad)
                    if (mTaskManager.isDetachedSince(detachGeneration)) {
                        return this
                    }
                }
                this@SmartRefreshLayout.setStateLoading(!animationOnly)
            } else {
                // 防止未配置 Footer 时状态错乱
                setState(RefreshState.None)
            }
            return this
        }
        //</editor-fold>
    }

    companion object {

        private const val TAG = "SmartRefreshLayout"

        /** 全局默认 Footer 构建器 */
        @JvmField protected var sFooterCreator: DefaultRefreshFooterCreator? = null

        /** 全局默认 Header 构建器 */
        @JvmField protected var sHeaderCreator: DefaultRefreshHeaderCreator? = null

        /** 全局默认布局初始化器 */
        @JvmField protected var sRefreshInitializer: DefaultRefreshInitializer? = null

        /** 默认空 Margin 布局参数占位 */
        @JvmField protected var sDefaultMarginLP: MarginLayoutParams = MarginLayoutParams(-1, -1)

        /** 设置全局默认 Header 构建器（传 `null` 可清空全局默认配置） */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun setDefaultRefreshHeaderCreator(creator: DefaultRefreshHeaderCreator?) {
            sHeaderCreator = creator
        }

        /** 设置全局默认 Footer 构建器（传 `null` 可清空全局默认配置） */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun setDefaultRefreshFooterCreator(creator: DefaultRefreshFooterCreator?) {
            sFooterCreator = creator
        }

        /** 设置全局默认刷新布局初始化器（传 `null` 可清空全局默认配置） */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun setDefaultRefreshInitializer(initializer: DefaultRefreshInitializer?) {
            sRefreshInitializer = initializer
        }
    }
    //</editor-fold>
}
