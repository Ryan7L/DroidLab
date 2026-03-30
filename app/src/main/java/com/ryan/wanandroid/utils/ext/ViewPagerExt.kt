package com.ryan.wanandroid.utils.ext

import androidx.viewpager.widget.ViewPager


inline fun ViewPager.addPageChangeListener(
    crossinline onScrolled: (pos: Int, offset: Float, offsetPixels: Int) -> Unit = { _, _, _ -> },
    crossinline onSelected: (pos: Int) -> Unit = {},
    crossinline onScrollStateChanged: (state: Int) -> Unit = {}
) {
    this.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
        override fun onPageScrolled(p0: Int, p1: Float, p2: Int) {
            onScrolled(p0, p1, p2)
        }

        override fun onPageSelected(p0: Int) {
            onSelected(p0)
        }

        override fun onPageScrollStateChanged(p0: Int) {
            onScrollStateChanged(p0)
        }

    })
}