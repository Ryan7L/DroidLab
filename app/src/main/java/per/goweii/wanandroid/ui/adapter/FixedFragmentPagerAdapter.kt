package per.goweii.wanandroid.ui.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentPagerAdapter

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
@Suppress("DEPRECATION")
class FixedFragmentPagerAdapter(fm: FragmentManager) : FragmentPagerAdapter(fm) {

    private var mFragments: Array<out Fragment>? = null
    private var mTitles: Array<out String>? = null

    fun setFragmentList(vararg fragments: Fragment) {
        mFragments = fragments
        notifyDataSetChanged()
    }

    fun setTitles(vararg titles: String) {
        mTitles = titles
    }

    override fun getItem(i: Int): Fragment = mFragments!![i]

    override fun getCount(): Int = mFragments?.size ?: 0

    override fun getPageTitle(position: Int): CharSequence? {
        val titles = mTitles
        if (titles != null && titles.size == count) {
            return titles[position]
        }
        val fragment = mFragments!![position]
        if (fragment is PageTitle) {
            return fragment.getPageTitle()
        }
        return ""
    }

    interface PageTitle {
        fun getPageTitle(): CharSequence
    }
}
