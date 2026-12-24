package per.goweii.wanandroid.ui.adapter

import android.annotation.SuppressLint
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter

/**
 * 固定页签 [androidx.viewpager2.widget.ViewPager2] 适配器（基于 [FragmentStateAdapter]）。
 *
 * 使用工厂 lambda 创建子页面以兼容进程重建与视图回收，并提供 [findFragmentAt] 安全查询当前活跃实例。
 */
class FixedFragmentPagerAdapter private constructor(
    private val fragmentManager: FragmentManager,
    lifecycle: Lifecycle,
) : FragmentStateAdapter(fragmentManager, lifecycle) {

    constructor(activity: FragmentActivity) : this(activity.supportFragmentManager, activity.lifecycle)

    constructor(fragment: Fragment) : this(fragment.childFragmentManager, fragment.lifecycle)

    private var factories: List<() -> Fragment> = emptyList()
    private var titles: List<String> = emptyList()

    @SuppressLint("NotifyDataSetChanged")
    fun setFragmentFactories(vararg items: () -> Fragment) {
        factories = items.toList()
        notifyDataSetChanged()
    }

    fun setTitles(vararg items: String) {
        titles = items.toList()
    }

    override fun getItemCount(): Int = factories.size

    override fun createFragment(position: Int): Fragment = factories[position].invoke()

    /** 通过 [FragmentStateAdapter] 标准 tag 规则查找指定位置当前已挂载的 Fragment 实例。 */
    fun findFragmentAt(position: Int): Fragment? {
        if (position !in factories.indices) return null
        return fragmentManager.findFragmentByTag("f${getItemId(position)}")
    }

    fun getPageTitle(position: Int): CharSequence {
        if (position in titles.indices) {
            return titles[position]
        }
        val live = findFragmentAt(position)
        if (live is PageTitle) {
            return live.getPageTitle()
        }
        return ""
    }

    interface PageTitle {
        fun getPageTitle(): CharSequence
    }
}
