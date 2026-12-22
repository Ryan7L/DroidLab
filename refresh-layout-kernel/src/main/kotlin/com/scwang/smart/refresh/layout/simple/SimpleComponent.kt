package com.scwang.smart.refresh.layout.simple

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.RelativeLayout
import androidx.annotation.ColorInt
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.constant.SpinnerStyle

/**
 * [RefreshComponent] 的基础实现基类。
 *
 * 自定义 Header 或 Footer 继承此类可省去大量样板接口方法；
 * 同时支持作为包装器代理普通 [View] 或跨角色复用（如将 Header 包装为 Footer）。
 * 代理转发时统一校验 `wrapped !== this`，避免子类自引用造成无限递归。
 */
abstract class SimpleComponent : RelativeLayout, RefreshComponent {

    /** 被包装的实体视图（若直接继承本类作为 View，则为 `null`） */
    @JvmField protected var mWrappedView: View? = null

    /** 当前组件的变换样式缓存 */
    @JvmField protected var mSpinnerStyle: SpinnerStyle? = null

    /** 被包装视图实现的 [RefreshComponent] 接口引用（用于事件转发） */
    @JvmField protected var mWrappedInternal: RefreshComponent? = null

    /**
     * 包装指定视图；若该视图本身实现了 [RefreshComponent]，则自动关联为内部代理组件。
     */
    protected constructor(wrapped: View) : this(wrapped, wrapped as? RefreshComponent)

    /**
     * 包装指定视图及其对应的 [RefreshComponent] 代理。
     *
     * 当跨角色包装（Header 包装为 Footer 或 Footer 包装为 Header）且样式为 [SpinnerStyle.MatchLayout] 时，
     * 会对内部视图执行垂直镜像翻转（`scaleY = -1f`）。
     */
    protected constructor(wrappedView: View, wrappedInternal: RefreshComponent?) :
        super(wrappedView.context, null, 0) {
        mWrappedView = wrappedView
        mWrappedInternal = wrappedInternal
        val isCrossRoleMatchLayout =
            (this is RefreshFooter && wrappedInternal is RefreshHeader &&
                wrappedInternal.getSpinnerStyle() === SpinnerStyle.MatchLayout) ||
                (this is RefreshHeader && wrappedInternal is RefreshFooter &&
                    wrappedInternal.getSpinnerStyle() === SpinnerStyle.MatchLayout)
        if (isCrossRoleMatchLayout) {
            wrappedInternal.getView().scaleY = -1f
        }
    }

    /**
     * 供自定义 View 子类在 XML 布局或代码中直接继承使用的构造方法。
     */
    protected constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
        super(context, attrs, defStyleAttr)

    override fun equals(other: Any?): Boolean {
        if (!super.equals(other)) {
            // 包装器与被包装的实体组件共享同一底层 View，视为等价对象以便内核按组件引用匹配
            if (other is RefreshComponent) {
                return getView() === other.getView()
            }
            return false
        }
        return true
    }

    override fun hashCode(): Int {
        val view = getView()
        return if (view === this) super.hashCode() else view.hashCode()
    }

    override fun getView(): View = mWrappedView ?: this

    override fun onFinish(refreshLayout: RefreshLayout, success: Boolean): Int {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            return wrapped.onFinish(refreshLayout, success)
        }
        return 0
    }

    override fun setPrimaryColors(@ColorInt vararg colors: Int) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.setPrimaryColors(*colors)
        }
    }

    override fun getSpinnerStyle(): SpinnerStyle {
        mSpinnerStyle?.let { return it }
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            return wrapped.getSpinnerStyle()
        }
        val wrappedView = mWrappedView
        if (wrappedView != null) {
            val layoutParams = wrappedView.layoutParams
            if (layoutParams is SmartRefreshLayout.LayoutParams) {
                mSpinnerStyle = layoutParams.spinnerStyle
                mSpinnerStyle?.let { return it }
            }
            // 普通包装 View 高度为 0 或 MATCH_PARENT 时，兼容旧版默认采用可缩放样式（Scale）
            if (layoutParams != null && (layoutParams.height == 0 || layoutParams.height == MATCH_PARENT)) {
                for (style in SpinnerStyle.values) {
                    if (style.scale) {
                        mSpinnerStyle = style
                        return style
                    }
                }
            }
        }
        mSpinnerStyle = SpinnerStyle.Translate
        return SpinnerStyle.Translate
    }

    override fun onInitialized(kernel: RefreshKernel, height: Int, maxDragHeight: Int) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.onInitialized(kernel, height, maxDragHeight)
        } else {
            // 包装普通 View 时，将 XML 中配置的布局背景色透传给内核绘制
            val layoutParams = mWrappedView?.layoutParams
            if (layoutParams is SmartRefreshLayout.LayoutParams) {
                kernel.requestDrawBackgroundFor(this, layoutParams.backgroundColor)
            }
        }
    }

    override fun isSupportHorizontalDrag(): Boolean {
        val wrapped = mWrappedInternal
        return wrapped != null && wrapped !== this && wrapped.isSupportHorizontalDrag()
    }

    override fun onHorizontalDrag(percentX: Float, offsetX: Int, offsetMax: Int) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.onHorizontalDrag(percentX, offsetX, offsetMax)
        }
    }

    override fun onMoving(
        isDragging: Boolean,
        percent: Float,
        offset: Int,
        height: Int,
        maxDragHeight: Int,
    ) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.onMoving(isDragging, percent, offset, height, maxDragHeight)
        }
    }

    override fun onReleased(refreshLayout: RefreshLayout, height: Int, maxDragHeight: Int) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.onReleased(refreshLayout, height, maxDragHeight)
        }
    }

    override fun onStartAnimator(refreshLayout: RefreshLayout, height: Int, maxDragHeight: Int) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            wrapped.onStartAnimator(refreshLayout, height, maxDragHeight)
        }
    }

    override fun onStateChanged(
        refreshLayout: RefreshLayout,
        oldState: RefreshState,
        newState: RefreshState,
    ) {
        val wrapped = mWrappedInternal
        if (wrapped != null && wrapped !== this) {
            var wrappedOldState = oldState
            var wrappedNewState = newState
            // 跨角色包装时，在 Header 与 Footer 对称状态之间进行映射转发
            if (this is RefreshFooter && wrapped is RefreshHeader) {
                if (oldState.isFooter) {
                    wrappedOldState = oldState.toHeader()
                }
                if (newState.isFooter) {
                    wrappedNewState = newState.toHeader()
                }
            } else if (this is RefreshHeader && wrapped is RefreshFooter) {
                if (oldState.isHeader) {
                    wrappedOldState = oldState.toFooter()
                }
                if (newState.isHeader) {
                    wrappedNewState = newState.toFooter()
                }
            }
            wrapped.onStateChanged(refreshLayout, wrappedOldState, wrappedNewState)
        }
    }

    /**
     * 转发“没有更多数据”状态给被包装的 [RefreshFooter]。
     */
    @SuppressLint("RestrictedApi")
    open fun setNoMoreData(noMoreData: Boolean): Boolean {
        val wrapped = mWrappedInternal
        return wrapped is RefreshFooter && wrapped.setNoMoreData(noMoreData)
    }

    override fun autoOpen(duration: Int, dragRate: Float, animationOnly: Boolean): Boolean = false
}
