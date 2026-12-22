package com.scwang.smart.refresh.layout.util

import android.content.res.Resources
import android.graphics.PointF
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.Interpolator
import android.webkit.WebView
import android.widget.AbsListView
import android.widget.ScrollView
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingParent
import androidx.core.view.ScrollingView
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager.widget.ViewPager
import androidx.viewpager2.widget.ViewPager2
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.kernel.R
import kotlin.math.exp

/**
 * 刷新布局核心工具类，同时实现 [Interpolator] 提供粘性流体与减速插值算法。
 */
open class SmartUtil(private val type: Int) : Interpolator {

    override fun getInterpolation(input: Float): Float {
        if (type == INTERPOLATOR_DECELERATE) {
            return 1.0f - (1.0f - input) * (1.0f - input)
        }
        val interpolated = VISCOUS_FLUID_NORMALIZE * viscousFluid(input)
        return if (interpolated > 0) interpolated + VISCOUS_FLUID_OFFSET else interpolated
    }

    companion object {

        /** 粘性流体插值器类型（仿 `Scroller` 默认曲线） */
        const val INTERPOLATOR_VISCOUS_FLUID: Int = 0

        /** 减速插值器类型（`1 - (1 - t)^2`） */
        const val INTERPOLATOR_DECELERATE: Int = 1

        //<editor-fold desc="内容工具">

        /**
         * 测量指定视图的高度（px）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun measureViewHeight(view: View): Int {
            val layoutParams = view.layoutParams ?: ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            val childWidthSpec = ViewGroup.getChildMeasureSpec(0, 0, layoutParams.width)
            val childHeightSpec = if (layoutParams.height > 0) {
                View.MeasureSpec.makeMeasureSpec(layoutParams.height, View.MeasureSpec.EXACTLY)
            } else {
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            }
            view.measure(childWidthSpec, childHeightSpec)
            return view.measuredHeight
        }

        /**
         * 执行 [AbsListView] 垂直像素滚动（模块最低支持 API 24，直接委托系统实现）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun scrollListBy(listView: AbsListView, y: Int) {
            listView.scrollListBy(y)
        }

        /**
         * 判断视图是否为本身可滚动的组件（排除 [RefreshComponent]）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun isScrollableView(view: View): Boolean {
            if (view is RefreshComponent) {
                return false
            }
            return view is AbsListView
                || view is ScrollView
                || view is ScrollingView
                || view is WebView
                || view is NestedScrollingChild
        }

        // 运行时探测可选 AndroidX 依赖是否存在，避免宿主未引入时触发 NoClassDefFoundError
        private val hasViewPager: Boolean =
            runCatching { Class.forName("androidx.viewpager.widget.ViewPager") }.isSuccess

        private val hasViewPager2: Boolean =
            runCatching { Class.forName("androidx.viewpager2.widget.ViewPager2") }.isSuccess

        private val hasRecyclerView: Boolean =
            runCatching { Class.forName("androidx.recyclerview.widget.RecyclerView") }.isSuccess

        /**
         * 判断视图是否为常见刷新内容容器（可滚动视图、`ViewPager`/`ViewPager2` 或 `NestedScrollingParent`）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun isContentView(view: View): Boolean {
            if (view is RefreshComponent) {
                return false
            }
            return isScrollableView(view)
                || (hasViewPager && view is ViewPager)
                || (hasViewPager2 && view is ViewPager2)
                || view is NestedScrollingParent
        }

        /**
         * 向支持惯性滑动的视图分发垂直方向 Fling 速度（[velocity] 单位 px/s）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun fling(scrollableView: View, velocity: Int) {
            when {
                scrollableView is ScrollView -> scrollableView.fling(velocity)
                scrollableView is AbsListView -> scrollableView.fling(velocity)
                scrollableView is WebView -> scrollableView.flingScroll(0, velocity)
                scrollableView is NestedScrollView -> scrollableView.fling(velocity)
                hasRecyclerView && scrollableView is RecyclerView -> scrollableView.fling(0, velocity)
            }
        }
        //</editor-fold>

        //<editor-fold desc="滚动判断">

        /**
         * 判断内容视图当前是否处于顶部边界，可以开始下拉刷新。
         *
         * 当 [touch] 非空且 [targetView] 为 [ViewGroup] 时，会沿触摸命中路径递归检查子视图。
         *
         * @param touch 触摸点坐标（相对于 [targetView]），传 `null` 时不递归搜索子视图
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun canRefresh(targetView: View, touch: PointF?): Boolean {
            if (targetView.canScrollVertically(-1) && targetView.isVisible) {
                return false
            }
            // touch == null 时不进行动态递归搜索
            if (targetView is ViewGroup && touch != null) {
                val childOffset = PointF()
                // 按绘制 Z 序倒序遍历，优先命中顶层可见子视图
                for (childIndex in targetView.childCount - 1 downTo 0) {
                    val child = targetView.getChildAt(childIndex)
                    if (isTransformedTouchPointInView(targetView, child!!, touch.x, touch.y, childOffset)) {
                        val viewTag: Any? = child.getTag(R.id.srl_tag)
                        // 命中固定元素或底部固定栏时禁止从该区域下拉触发刷新
                        if ("fixed" == viewTag || "fixed-bottom" == viewTag) {
                            return false
                        }
                        // 原地偏移坐标进入子视图坐标系，递归返回后还原以避免重复分配 PointF
                        touch.offset(childOffset.x, childOffset.y)
                        val canRefreshChild = canRefresh(child, touch)
                        touch.offset(-childOffset.x, -childOffset.y)
                        return canRefreshChild
                    }
                }
            }
            return true
        }

        /**
         * 判断内容视图当前是否处于底部边界，可以开始上拉加载更多。
         *
         * @param touch 触摸点坐标（相对于 [targetView]），传 `null` 时不递归搜索子视图
         * @param contentFull 内容不满一页时是否仍允许加载更多（为 `false` 时需能向上滚动才允许加载）
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun canLoadMore(targetView: View, touch: PointF?, contentFull: Boolean): Boolean {
            if (targetView.canScrollVertically(1) && targetView.isVisible) {
                return false
            }
            // touch == null 或 targetView 本身即为可滚动容器时停止向下递归（自身底部即边界）
            if (targetView is ViewGroup && touch != null && !isScrollableView(targetView)) {
                val childOffset = PointF()
                for (childIndex in targetView.childCount - 1 downTo 0) {
                    val child = targetView.getChildAt(childIndex)
                    if (isTransformedTouchPointInView(targetView, child!!, touch.x, touch.y, childOffset)) {
                        val viewTag: Any? = child.getTag(R.id.srl_tag)
                        // 命中固定元素或顶部固定栏时禁止从该区域上拉触发加载
                        if ("fixed" == viewTag || "fixed-top" == viewTag) {
                            return false
                        }
                        touch.offset(childOffset.x, childOffset.y)
                        val canLoadMoreChild = canLoadMore(child, touch, contentFull)
                        touch.offset(-childOffset.x, -childOffset.y)
                        return canLoadMoreChild
                    }
                }
            }
            // contentFull 为 false 时，要求至少能向上回滚（证明内容超出一屏）才允许加载
            return contentFull || targetView.canScrollVertically(-1)
        }
        //</editor-fold>

        //<editor-fold desc="坐标转换">

        /**
         * 判断父容器坐标系下的点 `([x], [y])` 是否落在可见子视图 [child] 区域内，
         * 并将 `local - parent` 坐标差值写入 [outLocalPoint]，便于调用方直接用 `PointF.offset` 往返转换。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun isTransformedTouchPointInView(
            group: View,
            child: View,
            x: Float,
            y: Float,
            outLocalPoint: PointF?,
        ): Boolean {
            if (!child.isVisible) {
                return false
            }
            val localX = x + group.scrollX - child.left - child.translationX
            val localY = y + group.scrollY - child.top - child.translationY
            val isInView = localX >= 0 && localY >= 0 &&
                localX < child.width &&
                localY < child.height
            if (isInView && outLocalPoint != null) {
                outLocalPoint.set(localX - x, localY - y)
            }
            return isInView
        }
        //</editor-fold>

        //<editor-fold desc="像素密度">

        private val density: Float
            get() = Resources.getSystem().displayMetrics.density

        /**
         * 将虚拟像素（dp）转换为物理像素（px），动态读取系统屏幕密度并对正负值做对称四舍五入。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun dp2px(dpValue: Float): Int {
            val scaled = dpValue * density
            return if (scaled >= 0f) (scaled + 0.5f).toInt() else (scaled - 0.5f).toInt()
        }

        /**
         * 将物理像素（px）转换为虚拟像素（dp）。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun px2dp(pxValue: Int): Float = pxValue / density
        //</editor-fold>

        //<editor-fold desc="粘性流体插值算法 ViscousFluidInterpolator">

        /** 粘性流体阻尼强度系数（移植自 Android `Scroller.ViscousFluidInterpolator`） */
        private const val VISCOUS_FLUID_SCALE: Float = 8.0f

        /** 归一化系数，将 `viscousFluid(1.0f)` 缩放至 `1.0f` */
        private val VISCOUS_FLUID_NORMALIZE: Float

        /** 终点偏移补偿，消除 `VISCOUS_FLUID_NORMALIZE * viscousFluid(1.0f)` 的微小浮点误差 */
        private val VISCOUS_FLUID_OFFSET: Float

        init {
            VISCOUS_FLUID_NORMALIZE = 1.0f / viscousFluid(1.0f)
            VISCOUS_FLUID_OFFSET = 1.0f - VISCOUS_FLUID_NORMALIZE * viscousFluid(1.0f)
        }

        /**
         * 分段粘性流体衰减函数：
         * - 缩放输入 `< 1` 时按 `x - (1 - e^-x)` 平滑起步；
         * - 缩放输入 `>= 1` 时从 `1/e` 起按指数曲线渐近收敛至 `1`。
         */
        @JvmStatic
        private fun viscousFluid(input: Float): Float {
            var scaled = input * VISCOUS_FLUID_SCALE
            if (scaled < 1.0f) {
                scaled -= 1.0f - exp((-scaled).toDouble()).toFloat()
            } else {
                val expNegOne = 0.36787944117f // 1 / e == exp(-1)
                scaled = 1.0f - exp((1.0f - scaled).toDouble()).toFloat()
                scaled = expNegOne + scaled * (1.0f - expNegOne)
            }
            return scaled
        }
        //</editor-fold>
    }
}
