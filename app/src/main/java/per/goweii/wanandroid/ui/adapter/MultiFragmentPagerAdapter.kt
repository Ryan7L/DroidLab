package per.goweii.wanandroid.ui.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentStatePagerAdapter

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
@Suppress("DEPRECATION")
class MultiFragmentPagerAdapter<E, F : Fragment>(
    fm: FragmentManager,
    private val mCreator: FragmentCreator<E, F>,
) : FragmentStatePagerAdapter(fm) {

    private var mDataList: List<E>? = null

    fun getDataList(): List<E>? = mDataList

    fun setDataList(dataList: List<E>?) {
        mDataList = dataList
        notifyDataSetChanged()
    }

    override fun getItem(i: Int): Fragment = mCreator.create(mDataList!![i], i)

    override fun getCount(): Int = mDataList?.size ?: 0

    override fun getPageTitle(position: Int): CharSequence? =
        mCreator.getTitle(mDataList!![position])

    interface FragmentCreator<E, F : Fragment> {
        fun create(data: E, pos: Int): F

        fun getTitle(data: E): String
    }
}
