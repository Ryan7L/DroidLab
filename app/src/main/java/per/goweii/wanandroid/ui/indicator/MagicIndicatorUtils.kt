package per.goweii.wanandroid.ui.indicator

import android.content.Context
import android.util.TypedValue
import androidx.core.text.HtmlCompat
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2
import net.lucode.hackware.magicindicator.MagicIndicator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.CommonNavigatorAdapter
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerIndicator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerTitleView
import net.lucode.hackware.magicindicator.buildins.commonnavigator.titles.SimplePagerTitleView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.core.util.listener.SimpleCallback
import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.ui.adapter.MultiFragmentPagerAdapter

/**
 * MagicIndicator 与 [ViewPager2] 通用导航桥接工具。
 */
object MagicIndicatorUtils {

    @JvmStatic
    fun <E, F : Fragment> commonNavigator(
        mi: MagicIndicator,
        vp: ViewPager2,
        adapter: MultiFragmentPagerAdapter<E, F>,
        onClickCallback: SimpleCallback<Int>?,
    ): CommonNavigator = buildNavigator(
        mi = mi,
        vp = vp,
        textSizePx = ResUtils.getDimens(R.dimen.action_bar_text_size),
        countProvider = { adapter.itemCount },
        titleProvider = { index -> adapter.getPageTitle(index).toString() },
        onClickCallback = onClickCallback,
    )

    @JvmStatic
    fun commonNavigator(
        mi: MagicIndicator,
        vp: ViewPager2,
        adapter: FixedFragmentPagerAdapter,
        onClickCallback: SimpleCallback<Int>?,
    ): CommonNavigator = buildNavigator(
        mi = mi,
        vp = vp,
        textSizePx = ResUtils.getDimens(R.dimen.action_bar_title_size),
        countProvider = { adapter.itemCount },
        titleProvider = { index -> adapter.getPageTitle(index).toString() },
        onClickCallback = onClickCallback,
    )

    /** 桥接 [MagicIndicator] 与 [ViewPager2] 的滚动、选中与滚动状态事件。 */
    @JvmStatic
    fun bind(mi: MagicIndicator, vp: ViewPager2): ViewPager2.OnPageChangeCallback {
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                mi.onPageScrolled(position, positionOffset, positionOffsetPixels)
            }

            override fun onPageSelected(position: Int) {
                mi.onPageSelected(position)
            }

            override fun onPageScrollStateChanged(state: Int) {
                mi.onPageScrollStateChanged(state)
            }
        }
        vp.registerOnPageChangeCallback(callback)
        return callback
    }

    private fun buildNavigator(
        mi: MagicIndicator,
        vp: ViewPager2,
        textSizePx: Float,
        countProvider: () -> Int,
        titleProvider: (Int) -> String,
        onClickCallback: SimpleCallback<Int>?,
    ): CommonNavigator {
        val navigator = CommonNavigator(vp.context)
        val padding16 = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
        navigator.leftPadding = padding16
        navigator.rightPadding = padding16
        navigator.adapter = object : CommonNavigatorAdapter() {
            override fun getCount(): Int = countProvider()

            override fun getTitleView(context: Context, index: Int): IPagerTitleView {
                val simplePagerTitleView = SimplePagerTitleView(context)
                simplePagerTitleView.text =
                    HtmlCompat.fromHtml(titleProvider(index), HtmlCompat.FROM_HTML_MODE_LEGACY)
                simplePagerTitleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSizePx)
                simplePagerTitleView.selectedColor = context.themeColor(R.attr.colorHeaderContent)
                simplePagerTitleView.normalColor = context.themeColor(R.attr.colorHeaderContentMuted)
                val paddingH = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
                val paddingV = DisplayInfoUtils.getInstance().dp2px(5f).toInt()
                simplePagerTitleView.setPadding(paddingH, paddingV, paddingH, paddingV)
                simplePagerTitleView.setOnClickListener {
                    vp.setCurrentItem(index, true)
                    onClickCallback?.onResult(index)
                }
                return simplePagerTitleView
            }

            override fun getIndicator(context: Context): IPagerIndicator? = null
        }
        mi.navigator = navigator
        bind(mi, vp)
        return navigator
    }
}
