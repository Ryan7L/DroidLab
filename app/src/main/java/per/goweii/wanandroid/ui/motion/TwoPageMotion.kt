package per.goweii.wanandroid.ui.motion

import androidx.viewpager2.widget.ViewPager2

/** onPageSelected 在点击时会提前到达，只让实际滚动进度和静止校准驱动两页标签。 */
internal class TwoPageMotion(
    private val pager: ViewPager2,
    private val render: (Float) -> Unit,
    private val onMoving: () -> Unit,
    private val onSelected: (Int) -> Unit,
) : ViewPager2.OnPageChangeCallback() {
    override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
        render((position + positionOffset).coerceIn(0f, 1f))
    }

    override fun onPageScrollStateChanged(state: Int) {
        if (state == ViewPager2.SCROLL_STATE_IDLE) render(pager.currentItem.toFloat()) else onMoving()
    }

    override fun onPageSelected(position: Int) {
        if (pager.scrollState == ViewPager2.SCROLL_STATE_IDLE) render(position.toFloat())
        onSelected(position)
    }
}
