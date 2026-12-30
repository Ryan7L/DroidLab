package per.goweii.wanandroid.ui.motion

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.abs
import kotlin.math.roundToInt

/** 不等宽分类条。只更新当前两项，颜色、描边和滚动位置共用实际翻页进度。 */
internal class PagerChipMotion(
    private val pager: ViewPager2,
    private val strip: HorizontalScrollView,
    private val row: LinearLayout,
) : ViewPager2.OnPageChangeCallback() {
    private val motion = UiMotion(pager.context)
    private val chips = mutableListOf<FilterChipMotion>()
    private var left = -1
    private var follow = true
    private var startPage = 0
    private var startX = 0
    private val resize = View.OnLayoutChangeListener { _, l, _, r, _, oldL, _, oldR, _ ->
        if (r - l != oldR - oldL) align()
    }

    init {
        pager.registerOnPageChangeCallback(this)
        // 被动监听横向拖动取消跟随，始终返回 false，不拦截点击事件
        @SuppressLint("ClickableViewAccessibility")
        strip.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_MOVE) follow = false
            false
        }
        strip.addOnLayoutChangeListener(resize)
    }

    fun rebuild() {
        chips.clear()
        left = -1
        for (child in row.children) {
            val chip = child as TextView
            chips += FilterChipMotion(chip, emphasize = true).apply { render(0f) }
        }
        align()
        // 首次布局、恢复和异步返回的分类统一读取最终页码。
        row.doOnPreDraw { align() }
    }

    fun select(index: Int) {
        if (index !in chips.indices || pager.isFakeDragging) return
        cancelFade()
        // 快速反向时 currentItem 已是上次目标，保留原始起点以免分类条跳跃。
        if (pager.scrollState == ViewPager2.SCROLL_STATE_IDLE || !follow) captureStart()
        val far = abs(index - pager.currentItem) > 1
        if (!motion.enabled || far) {
            pager.setCurrentItem(index, false)
            align()
            if (far && motion.enabled && pager.isLaidOut) {
                pager.alpha = 0f
                pager.animate().alpha(1f).setDuration(motion.short).setInterpolator(motion.enter).start()
            }
        } else {
            pager.setCurrentItem(index, true)
        }
    }

    override fun onPageScrollStateChanged(state: Int) {
        when (state) {
            ViewPager2.SCROLL_STATE_DRAGGING, ViewPager2.SCROLL_STATE_SETTLING -> {
                cancelFade()
                if (state == ViewPager2.SCROLL_STATE_DRAGGING && !follow) captureStart()
            }
            ViewPager2.SCROLL_STATE_IDLE -> render(pager.currentItem, 0f)
        }
    }

    override fun onPageSelected(position: Int) {
        if (pager.scrollState == ViewPager2.SCROLL_STATE_IDLE) render(position, 0f)
    }

    override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
        render(position, positionOffset)
    }

    private fun captureStart() {
        follow = true
        startPage = pager.currentItem
        startX = strip.scrollX
    }

    private fun align() {
        if (pager.scrollState != ViewPager2.SCROLL_STATE_IDLE) return
        follow = true
        render(pager.currentItem, 0f)
    }

    private fun center(index: Int): Int {
        val chip = row.getChildAt(index)
        return (chip.left + chip.width / 2 - strip.width / 2)
            .coerceIn(0, (row.width - strip.width).coerceAtLeast(0))
    }

    private fun style(index: Int, weight: Float) {
        val chip = chips.getOrNull(index) ?: return
        chip.render(weight)
        row.getChildAt(index).isSelected = weight > 0.5f || (weight == 0.5f && index == left + 1)
    }

    private fun render(position: Int, offset: Float) {
        if (position !in chips.indices) return
        if (left != position) {
            if (left >= 0) {
                if (left !in position..position + 1) style(left, 0f)
                if (left + 1 !in position..position + 1) style(left + 1, 0f)
            }
            left = position
        }
        style(position, 1f - offset)
        style(position + 1, offset)
        if (!follow || strip.width == 0) return
        val next = (position + 1).coerceAtMost(chips.lastIndex)
        val from = if (position == startPage && offset > 0f) startX else center(position)
        val to = if (next == startPage) startX else center(next)
        strip.scrollTo((from + (to - from) * offset).roundToInt(), 0)
        if (offset == 0f && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
            startPage = position
            startX = strip.scrollX
        }
    }

    private fun cancelFade() {
        pager.animate().cancel()
        pager.alpha = 1f
    }

    fun settle() {
        cancelFade()
        render(pager.currentItem, 0f)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun release() {
        pager.unregisterOnPageChangeCallback(this)
        strip.setOnTouchListener(null)
        strip.removeOnLayoutChangeListener(resize)
        cancelFade()
        chips.clear()
    }
}
