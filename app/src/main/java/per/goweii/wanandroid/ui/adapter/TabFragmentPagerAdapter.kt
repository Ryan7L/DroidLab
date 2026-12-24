package per.goweii.wanandroid.ui.adapter

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter
import androidx.viewpager.widget.ViewPager

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
@Suppress("DEPRECATION")
class TabFragmentPagerAdapter<T>(
    fm: FragmentManager,
    private val mViewPager: ViewPager,
    private val mTabContainer: LinearLayout,
    @LayoutRes private val mTabItemRes: Int,
) : FragmentPagerAdapter(fm), ViewPager.OnPageChangeListener {

    private var mPages: List<Page<T>>? = null

    init {
        mViewPager.adapter = this
        mViewPager.addOnPageChangeListener(this)
    }

    fun setPages(pages: List<Page<T>>) {
        mViewPager.offscreenPageLimit = pages.size
        mTabContainer.removeAllViews()
        mPages = pages
        for (page in pages) {
            initPageTab(page)
        }
        notifyDataSetChanged()
    }

    override fun notifyDataSetChanged() {
        super.notifyDataSetChanged()
        notifyPageDataChanged()
    }

    fun notifyPageDataChanged() {
        val currPos = mViewPager.currentItem
        val pages = mPages ?: return
        for (i in pages.indices) {
            pages[i].notifyAdapterBindData(currPos == i)
        }
    }

    private fun initPageTab(page: Page<T>) {
        val view = LayoutInflater.from(mTabContainer.context).inflate(mTabItemRes, mTabContainer, false)
        page.view = view
        val params = view.layoutParams as LinearLayout.LayoutParams
        params.height = LinearLayout.LayoutParams.MATCH_PARENT
        params.width = 0
        params.weight = 1f
        mTabContainer.addView(view, params)
        val mGestureDetector = GestureDetector(view.context, object : GestureDetector.OnGestureListener {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onShowPress(e: MotionEvent) {
            }

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                switchCurrentItem(page)
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean = false

            override fun onLongPress(e: MotionEvent) {
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean = false
        })
        mGestureDetector.setOnDoubleTapListener(object : GestureDetector.OnDoubleTapListener {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean = false

            override fun onDoubleTap(e: MotionEvent): Boolean {
                page.notifyAdapterDoubleTap()
                return true
            }

            override fun onDoubleTapEvent(e: MotionEvent): Boolean = false
        })
        view.setOnTouchListener { _, event -> mGestureDetector.onTouchEvent(event) }
    }

    private fun switchCurrentItem(page: Page<T>) {
        for (i in 0 until count) {
            val fragment = getItem(i)
            if (page.fragment == fragment) {
                mViewPager.currentItem = i
                break
            }
        }
    }

    override fun getItemPosition(obj: Any): Int {
        val pages = mPages ?: return POSITION_NONE
        for (i in pages.indices) {
            if (pages[i].fragment == obj) {
                return i
            }
        }
        return POSITION_NONE
    }

    override fun getItemId(position: Int): Long = mPages!![position].id.toLong()

    override fun getItem(i: Int): Fragment = mPages!![i].fragment

    override fun getCount(): Int = mPages?.size ?: 0

    override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
    }

    override fun onPageSelected(position: Int) {
        val pages = mPages ?: return
        for (i in pages.indices) {
            val page = pages[i]
            page.notifyAdapterBindData(position == i)
        }
    }

    override fun onPageScrollStateChanged(state: Int) {
    }

    class Page<T>(
        val id: Int,
        val fragment: Fragment,
        val data: T,
        val adapter: TabAdapter<T>,
    ) {
        internal var view: View? = null

        fun notifyAdapterBindData(selected: Boolean) {
            adapter.onBindData(view!!, data, selected)
        }

        fun notifyAdapterDoubleTap() {
            adapter.onDoubleTap(fragment)
        }

        interface TabAdapter<T> {
            fun onBindData(view: View, data: T, selected: Boolean)

            fun onDoubleTap(fragment: Fragment)
        }
    }
}
