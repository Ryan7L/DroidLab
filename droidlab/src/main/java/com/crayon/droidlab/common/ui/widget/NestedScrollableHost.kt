package com.crayon.droidlab.common.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs

/**
 * 用于解决同方向 ViewPager2 嵌套导致的滑动冲突。
 *
 * 适用场景：
 *
 * ViewPager2（横向）
 *     └── ViewPager2（横向）
 *
 * ViewPager2（横向）
 *     └── ViewPager2（横向）
 *           └── ViewPager2（横向）
 *
 * 同时支持多层嵌套。
 *
 * 不负责处理：
 *
 * ViewPager2（横向）
 *     └── RecyclerView（纵向）
 *
 * ViewPager2（横向）
 *     └── ScrollView（纵向）
 *
 * 因为横向和纵向手势本身没有同方向竞争。
 *
 * 使用方式：
 *
 * <com.crayon.droidlab.common.ui.widget.NestedScrollableHost>
 *
 *     <androidx.viewpager2.widget.ViewPager2
 *         android:layout_width="match_parent"
 *         android:layout_height="match_parent" />
 *
 * </com.crayon.droidlab.common.ui.widget.NestedScrollableHost>
 *
 * 核心规则：
 *
 * 1. 手势还没有确定方向：
 *      暂时禁止父 ViewPager2 抢事件。
 *
 * 2. 确定为纵向：
 *      不参与 ViewPager2 冲突处理。
 *
 * 3. 确定为横向：
 *      判断内部 ViewPager2 是否还能继续滑动。
 *
 * 4. 子 ViewPager2 可以继续滑动：
 *      禁止父级拦截。
 *
 * 5. 子 ViewPager2 到达边界：
 *      允许父级 ViewPager2 拦截。
 *
 * 因此可以实现：
 *
 * 内层第 1 页 + 右滑
 *      ↓
 *      父 ViewPager2 接管
 *
 * 内层最后一页 + 左滑
 *      ↓
 *      父 ViewPager2 接管
 */
class NestedScrollableHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    /**
     * 系统认为用户开始拖动所需要达到的最小距离。
     */
    private val touchSlop: Int =
        ViewConfiguration.get(context).scaledTouchSlop

    /**
     * 手指 ACTION_DOWN 时的 X 坐标。
     */
    private var initialX = 0f

    /**
     * 手指 ACTION_DOWN 时的 Y 坐标。
     */
    private var initialY = 0f

    /**
     * 当前手势是否已经确定为拖动。
     */
    private var isDragging = false

    /**
     * 内部的 ViewPager2。
     *
     * 只查找直接子 View 或其下一层，不做深度递归。
     * 避免在同层级有多个 ViewPager2 时找到错误的那个。
     */
    private val childViewPager: ViewPager2?
        get() {
            if (childCount == 0) return null

            val directChild = getChildAt(0)

            // 直接子 View 就是 ViewPager2
            if (directChild is ViewPager2) return directChild

            // 直接子 View 是 ViewGroup，向下找一层
            if (directChild is ViewGroup) {
                for (i in 0 until directChild.childCount) {
                    val candidate = directChild.getChildAt(i)
                    if (candidate is ViewPager2) return candidate
                }
            }

            return null
        }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        handleTouchEvent(event)

        /*
         * Host 自己不拦截事件。
         *
         * 真正消费事件的是内部 ViewPager2。
         */
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        handleTouchEvent(event)

        /*
         * Host 本身不消费事件。
         */
        return false
    }

    /**
     * 处理触摸事件。
     */
    private fun handleTouchEvent(event: MotionEvent) {
        val viewPager = childViewPager ?: return

        when (event.actionMasked) {

            MotionEvent.ACTION_DOWN -> {
                initialX = event.x
                initialY = event.y

                isDragging = false

                /*
                 * 手势刚开始的时候，还不知道用户准备横向
                 * 还是纵向滑动。
                 *
                 * 先禁止父级抢事件。
                 *
                 * 等 ACTION_MOVE 确定方向以后再决定。
                 */
                parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - initialX
                val dy = event.y - initialY

                /*
                 * 还没有超过系统 touchSlop。
                 *
                 * 此时不判断方向。
                 */
                if (!isDragging) {
                    if (
                        abs(dx) <= touchSlop &&
                        abs(dy) <= touchSlop
                    ) {
                        return
                    }

                    isDragging = true
                }

                /*
                 * 判断当前手势方向。
                 *
                 * 横向：
                 *
                 *      |dx| > |dy|
                 *
                 * 纵向：
                 *
                 *      |dy| >= |dx|
                 */
                val isHorizontal = abs(dx) > abs(dy)

                if (!isHorizontal) {
                    /*
                     * 这是纵向手势。
                     *
                     * RecyclerView / ScrollView 等纵向控件
                     * 应该正常处理。
                     *
                     * 不参与横向 ViewPager2 仲裁。
                     */
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return
                }

                /*
                 * 当前是横向手势。
                 *
                 * 根据手指移动方向判断 ViewPager2
                 * 是否还能继续滚动。
                 *
                 * dx < 0：
                 *      手指向左
                 *      页面向右移动
                 *      direction = +1
                 *
                 * dx > 0：
                 *      手指向右
                 *      页面向左移动
                 *      direction = -1
                 */
                val direction = if (dx < 0) {
                    1
                } else {
                    -1
                }

                /*
                 * 判断内部 ViewPager2 是否还能继续滚动。
                 */
                val canChildScroll =
                    viewPager.canScrollHorizontally(direction)

                /*
                 * canChildScroll == true：
                 *
                 *      内层 ViewPager2 还能继续滑动
                 *      ↓
                 *      不允许父级拦截
                 *
                 * canChildScroll == false：
                 *
                 *      内层已经到边界
                 *      ↓
                 *      允许父级 ViewPager2 拦截
                 *
                 * requestDisallowInterceptTouchEvent() 会沿着
                 * ViewParent 链向上通知。
                 *
                 * 因此多层 ViewPager2 也可以工作。
                 */
                parent?.requestDisallowInterceptTouchEvent(
                    canChildScroll
                )
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                /*
                 * 手势结束。
                 *
                 * 恢复父级正常拦截能力。
                 */
                parent?.requestDisallowInterceptTouchEvent(false)

                isDragging = false
            }
        }
    }
}
