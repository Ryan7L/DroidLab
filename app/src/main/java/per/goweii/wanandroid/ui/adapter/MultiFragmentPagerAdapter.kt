package per.goweii.wanandroid.ui.adapter

import android.annotation.SuppressLint
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter

/**
 * 动态数据驱动多 Tab [androidx.viewpager2.widget.ViewPager2] 适配器（基于 [FragmentStateAdapter]）。
 *
 * 通过 [FragmentCreator.getItemId] 提供稳定页面 ID，保证动态刷新或异步加载 Tab 后不复用错旧 Fragment。
 */
class MultiFragmentPagerAdapter<E, F : Fragment> private constructor(
    fragmentManager: FragmentManager,
    lifecycle: Lifecycle,
    private val creator: FragmentCreator<E, F>,
) : FragmentStateAdapter(fragmentManager, lifecycle) {

    constructor(
        activity: FragmentActivity,
        creator: FragmentCreator<E, F>,
    ) : this(activity.supportFragmentManager, activity.lifecycle, creator)

    constructor(
        fragment: Fragment,
        creator: FragmentCreator<E, F>,
    ) : this(fragment.childFragmentManager, fragment.lifecycle, creator)

    private var dataList: List<E> = emptyList()

    fun getDataList(): List<E> = dataList

    @SuppressLint("NotifyDataSetChanged")
    fun setDataList(list: List<E>?) {
        dataList = list.orEmpty()
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = dataList.size

    override fun createFragment(position: Int): Fragment = creator.create(dataList[position], position)

    override fun getItemId(position: Int): Long = creator.getItemId(dataList[position], position)

    override fun containsItem(itemId: Long): Boolean =
        dataList.indices.any { index -> creator.getItemId(dataList[index], index) == itemId }

    fun getPageTitle(position: Int): CharSequence =
        dataList.getOrNull(position)?.let(creator::getTitle).orEmpty()

    interface FragmentCreator<E, F : Fragment> {
        fun create(data: E, pos: Int): F

        fun getTitle(data: E): String

        fun getItemId(data: E, pos: Int): Long = pos.toLong()
    }
}
