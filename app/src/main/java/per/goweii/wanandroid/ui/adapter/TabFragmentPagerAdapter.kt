package per.goweii.wanandroid.ui.adapter

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 底部自定义 Tab 栏 + [ViewPager2] 联动适配器（基于 [FragmentStateAdapter]）。
 *
 * 正确实现 [getItemId] 与 [containsItem]，支持运行时动态增删 Tab（如开关「问答」页签）而不复用错 Fragment。
 */
class TabFragmentPagerAdapter<T>(
    fragment: Fragment,
    private val viewPager: ViewPager2,
    private val tabContainer: LinearLayout,
    @LayoutRes private val tabItemRes: Int,
) : FragmentStateAdapter(fragment) {

    private val fragmentManager: FragmentManager = fragment.childFragmentManager
    private var pages: List<Page<T>> = emptyList()

    private val motion = UiMotion(viewPager.context)
    private var fade: ValueAnimator? = null
    private var pendingTab: Int? = null

    private val pageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageScrollStateChanged(state: Int) {
            if (state == ViewPager2.SCROLL_STATE_DRAGGING) cancelFade()
        }

        override fun onPageSelected(position: Int) {
            updateTabSelection(position)
        }
    }

    init {
        viewPager.adapter = this
        viewPager.registerOnPageChangeCallback(pageChangeCallback)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setPages(newPages: List<Page<T>>) {
        cancelFade()
        detachPageViews()
        if (newPages.isNotEmpty()) {
            viewPager.offscreenPageLimit = newPages.size
        }
        tabContainer.removeAllViews()
        pages = newPages
        for (page in newPages) {
            initPageTab(page)
        }
        notifyDataSetChanged()
        notifyPageDataChanged()
    }

    fun notifyPageDataChanged() {
        updateTabSelection(pendingTab ?: viewPager.currentItem)
    }

    fun finishTabMotion() {
        fade?.end()
        viewPager.alpha = 1f
    }

    fun release() {
        cancelFade()
        viewPager.unregisterOnPageChangeCallback(pageChangeCallback)
        detachPageViews()
        tabContainer.removeAllViews()
        pages = emptyList()
    }

    private fun detachPageViews() {
        for (page in pages) {
            page.detachView()
        }
    }

    private fun updateTabSelection(selectedPos: Int) {
        for (i in pages.indices) {
            pages[i].notifyAdapterBindData(selectedPos == i)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initPageTab(page: Page<T>) {
        val view = LayoutInflater.from(tabContainer.context).inflate(tabItemRes, tabContainer, false)
        page.view = view
        val params = view.layoutParams as LinearLayout.LayoutParams
        params.height = LinearLayout.LayoutParams.MATCH_PARENT
        params.width = 0
        params.weight = 1f
        tabContainer.addView(view, params)
        view.isClickable = true
        view.isFocusable = true
        view.setOnClickListener {
            switchCurrentItem(page)
        }
        val gestureDetector = GestureDetector(view.context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                view.performClick()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val liveFragment = findFragmentByPageId(page.id)
                if (liveFragment != null) {
                    page.notifyAdapterDoubleTap(liveFragment)
                }
                return true
            }
        })
        view.setOnTouchListener { _, event -> gestureDetector.onTouchEvent(event) }
    }

    private fun switchCurrentItem(page: Page<T>) {
        val index = pages.indexOfFirst { it.id == page.id }
        if (index < 0 || index == pendingTab) return
        val current = viewPager.currentItem
        val useFade = page.fadeThrough || pages.getOrNull(current)?.fadeThrough == true
        val start = viewPager.alpha
        cancelFade()
        if (current == index) return
        if (!useFade || !motion.enabled || viewPager.scrollState != ViewPager2.SCROLL_STATE_IDLE) {
            viewPager.setCurrentItem(index, !useFade && motion.enabled)
            return
        }

        // 点按跨页时避免扫过中间的列表，拖动则完全交回 ViewPager2。
        pendingTab = index
        updateTabSelection(index)
        fade = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = motion.medium
            interpolator = LinearInterpolator()
            addUpdateListener {
                val p = it.animatedFraction
                if (p < 0.3f) {
                    viewPager.alpha = start * (1f - motion.standard.getInterpolation(p / 0.3f))
                } else {
                    if (pendingTab != null) {
                        pendingTab = null
                        viewPager.setCurrentItem(index, false)
                    }
                    viewPager.alpha = motion.enter.getInterpolation((p - 0.3f) / 0.7f)
                }
                if (p == 1f) fade = null
            }
            start()
        }
    }

    private fun cancelFade() {
        fade?.cancel()
        fade = null
        viewPager.alpha = 1f
        if (pendingTab != null) {
            pendingTab = null
            updateTabSelection(viewPager.currentItem)
        }
    }

    private fun findFragmentByPageId(pageId: Int): Fragment? =
        fragmentManager.findFragmentByTag("f$pageId")

    override fun getItemCount(): Int = pages.size

    override fun createFragment(position: Int): Fragment = pages[position].fragmentFactory()

    override fun getItemId(position: Int): Long = pages[position].id.toLong()

    override fun containsItem(itemId: Long): Boolean = pages.any { it.id.toLong() == itemId }

    class Page<T>(
        val id: Int,
        val fragmentFactory: () -> Fragment,
        val data: T,
        val adapter: TabAdapter<T>,
        val fadeThrough: Boolean = false,
    ) {
        internal var view: View? = null

        internal fun detachView() {
            view?.setOnClickListener(null)
            view?.setOnTouchListener(null)
            view = null
        }

        fun notifyAdapterBindData(selected: Boolean) {
            val tabView = view ?: return
            adapter.onBindData(tabView, data, selected)
        }

        fun notifyAdapterDoubleTap(fragment: Fragment) {
            adapter.onDoubleTap(fragment)
        }

        interface TabAdapter<T> {
            fun onBindData(view: View, data: T, selected: Boolean)

            fun onDoubleTap(fragment: Fragment)
        }
    }
}
