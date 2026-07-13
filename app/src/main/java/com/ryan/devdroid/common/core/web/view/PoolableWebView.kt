package com.ryan.devdroid.common.core.web.view

import android.content.Context
import android.content.MutableContextWrapper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import androidx.core.view.ScrollingView
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 支持放入对象池复用的 WebView。
 *
 * 核心能力仅一个:通过 [MutableContextWrapper] 包裹真实 Context,
 * 使得 WebView 实例可以在不同页面/Activity 间安全复用(调用 [setBaseContext]
 * 替换内部指向的真实 Context),避免因 WebView 无法脱离创建时 Context 的限制
 * 而导致的内存泄漏或复用失败问题。
 *
 * 嵌套滑动方向判断能力已抽离到 [NestedScrollWebViewHelper],
 * 通过组合的方式持有并转发调用,保持本类职责单一。
 *
 * @author CuiZhen
 * @date 2019/11/30
 * GitHub: https://github.com/goweii
 */
class PoolableWebView : WebView, ScrollingView {

    constructor(context: Context) : super(MutableContextWrapper(context))

    constructor(context: Context, attrs: AttributeSet?) : super(MutableContextWrapper(context), attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
            super(MutableContextWrapper(context), attrs, defStyleAttr)
    
    private val onScrollChangeListeners = CopyOnWriteArrayList<OnScrollChangeListener>()
    /**
     * 替换 WebView 内部持有的真实 Context。
     *
     * 用于 WebView 池复用场景:把一个已创建过的 PoolableWebView 挪到新的页面/Activity 使用时,
     * 调用此方法把内部 [MutableContextWrapper] 指向的 baseContext 换成新页面的 Context,
     * 避免持有旧 Activity 导致内存泄漏。
     *
     * @param context 新的真实 Context(通常是当前 Activity)
     */
    fun setBaseContext(context: Context) {
        (this.context as MutableContextWrapper).baseContext = context
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        return super.dispatchTouchEvent(ev)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        if (onScrollChangeListeners.isEmpty()) return
        for (listener in onScrollChangeListeners) {
            listener.onScrollChange(this, l, t, oldl, oldt)
        }
    }

    /** 注册滚动监听器 */
    fun addOnScrollChangeListener(l: OnScrollChangeListener?) {
        if (l != null && !onScrollChangeListeners.contains(l)) {
            onScrollChangeListeners.add(l)
        }
    }

    /** 移除滚动监听器 */
    fun removeOnScrollChangeListener(l: OnScrollChangeListener?) {
        if (l != null) {
            onScrollChangeListeners.remove(l)
        }
    }

    /** 清空所有滚动监听器,通常在 WebView 被回收复用前调用 */
    fun clearOnScrollChangeListeners() {
        onScrollChangeListeners.clear()
    }

    override fun canScrollHorizontally(direction: Int): Boolean {
        return super.canScrollHorizontally(direction)
    }

    override fun canScrollVertically(direction: Int): Boolean {
        return super.canScrollVertically(direction)
    }
    

    /**
     * 滚动条相关的 compute* 系列方法均为 [ScrollingView] 接口要求实现,
     * 实际逻辑完全复用父类(View)已有实现,保留空壳重写仅为满足接口契约。
     */
    override fun computeHorizontalScrollRange(): Int = super.computeHorizontalScrollRange()
    override fun computeHorizontalScrollOffset(): Int = super.computeHorizontalScrollOffset()
    override fun computeHorizontalScrollExtent(): Int = super.computeHorizontalScrollExtent()
    override fun computeVerticalScrollRange(): Int = super.computeVerticalScrollRange()
    override fun computeVerticalScrollOffset(): Int = super.computeVerticalScrollOffset()
    override fun computeVerticalScrollExtent(): Int = super.computeVerticalScrollExtent()
    fun interface OnScrollChangeListener {
        fun onScrollChange(v: WebView, scrollX: Int, scrollY: Int, oldScrollX: Int, oldScrollY: Int)
    }
}
