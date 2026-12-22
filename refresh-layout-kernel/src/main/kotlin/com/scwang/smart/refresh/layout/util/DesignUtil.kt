package com.scwang.smart.refresh.layout.util

import android.util.Log
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.material.appbar.AppBarLayout
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.listener.CoordinatorLayoutListener
import java.util.WeakHashMap

/**
 * Material Design（`CoordinatorLayout` / `AppBarLayout`）兼容性辅助工具。
 *
 * 由于 `material` 与 `coordinatorlayout` 可能并非强制依赖，
 * 方法内部捕获 [Throwable] 以在运行时缺少相关类（`NoClassDefFoundError`）时安全降级。
 */
open class DesignUtil {

    companion object {

        private const val TAG = "DesignUtil"

        /**
         * 双层弱引用映射：`AppBarLayout -> (CoordinatorLayoutListener -> OnOffsetChangedListener)`，
         * 用于避免视图反复 attach 时重复注册偏移监听，同时不持有视图或监听器的强引用。
         */
        private val registeredListeners =
            WeakHashMap<View, WeakHashMap<CoordinatorLayoutListener, AppBarLayout.OnOffsetChangedListener>>()

        /**
         * 检测内容视图是否为 [CoordinatorLayout]：若是，则关闭刷新布局的嵌套滚动，
         * 并为其中的 [AppBarLayout] 注册偏移监听，以同步控制何时允许刷新与加载。
         */
        @JvmStatic
        @Suppress("NON_FINAL_MEMBER_IN_OBJECT")
        open fun checkCoordinatorLayout(
            content: View,
            kernel: RefreshKernel,
            listener: CoordinatorLayoutListener,
        ) {
            try {
                if (content is CoordinatorLayout) {
                    // 关闭外层嵌套滚动，避免与 CoordinatorLayout/AppBarLayout 的折叠联动互相抢占事件
                    kernel.getRefreshLayout().setEnableNestedScroll(false)
                    for (childIndex in content.childCount - 1 downTo 0) {
                        val childView = content.getChildAt(childIndex)
                        if (childView is AppBarLayout) {
                            val registeredByListener = registeredListeners.getOrPut(childView) { WeakHashMap() }
                            if (!registeredByListener.containsKey(listener)) {
                                val offsetListener = AppBarLayout.OnOffsetChangedListener { appBarLayout, verticalOffset ->
                                    // verticalOffset >= 0 表示 AppBar 完全展开（可下拉刷新）；
                                    // totalScrollRange + verticalOffset <= 0 表示完全折叠（可上拉加载）
                                    listener.onCoordinatorUpdate(
                                        verticalOffset >= 0,
                                        appBarLayout.totalScrollRange + verticalOffset <= 0,
                                    )
                                }
                                registeredByListener[listener] = offsetListener
                                childView.addOnOffsetChangedListener(offsetListener)
                            }
                        }
                    }
                }
            } catch (throwable: Throwable) {
                // 捕获 Throwable（含 LinkageError / NoClassDefFoundError）以兼容未引入 Material 依赖的宿主
                Log.w(TAG, "checkCoordinatorLayout failed", throwable)
            }
        }
    }
}
