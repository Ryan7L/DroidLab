package per.goweii.wanandroid.core.ext

import android.view.View
import android.view.ViewParent
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2

/**
 * 统一配置 [ViewPager2] 以规避两项官方已知体验问题：
 * 1. 内部 `RecyclerView` 不会自动继承 XML 的 `android:overScrollMode="never"`，需显式关闭；
 * 2. 内部 `RecyclerView` 默认 `mTouchSlop` 较敏感，纵向滑列表带轻微斜角时易误触水平翻页，
 *    通过适度放大拖拽阈值提升防误触体验（反射失败时安全静默降级）。
 */
fun ViewPager2.configureStandard(sensitivityFactor: Int = 2) {
    disableOverScroll()
    reduceDragSensitivity(sensitivityFactor)
}

/** 关闭 [ViewPager2] 内部 [RecyclerView] 的边缘拉伸水波纹。 */
fun ViewPager2.disableOverScroll() {
    (getChildAt(0) as? RecyclerView)?.overScrollMode = View.OVER_SCROLL_NEVER
}

/** 适度降低 [ViewPager2] 滑动灵敏度，减少垂直滚动列表时的水平误触翻页。 */
fun ViewPager2.reduceDragSensitivity(factor: Int = 2) {
    if (factor <= 1) return
    try {
        val recyclerViewField = ViewPager2::class.java.getDeclaredField("mRecyclerView")
        recyclerViewField.isAccessible = true
        val recyclerView = recyclerViewField.get(this) as? RecyclerView ?: return
        val touchSlopField = RecyclerView::class.java.getDeclaredField("mTouchSlop")
        touchSlopField.isAccessible = true
        val touchSlop = touchSlopField.get(recyclerView) as? Int ?: return
        touchSlopField.set(recyclerView, touchSlop * factor)
    } catch (_: Throwable) {
        // 反射受限时静默回退默认灵敏度
    }
}

/** 沿父视图链向上查找最近的宿主 [ViewPager2]。 */
fun View.findParentViewPager2(): ViewPager2? {
    var current: ViewParent? = parent
    while (current != null) {
        if (current is ViewPager2) return current
        current = current.parent
    }
    return null
}
