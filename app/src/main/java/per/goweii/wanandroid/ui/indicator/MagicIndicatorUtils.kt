package per.goweii.wanandroid.ui.indicator

import android.content.Context
import android.util.TypedValue
import androidx.core.text.HtmlCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentPagerAdapter
import androidx.viewpager.widget.ViewPager
import net.lucode.hackware.magicindicator.MagicIndicator
import net.lucode.hackware.magicindicator.ViewPagerHelper
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.CommonNavigatorAdapter
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerIndicator
import net.lucode.hackware.magicindicator.buildins.commonnavigator.abs.IPagerTitleView
import net.lucode.hackware.magicindicator.buildins.commonnavigator.titles.SimplePagerTitleView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.adapter.MultiFragmentPagerAdapter
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.core.util.listener.SimpleCallback

/**
 * MagicIndicator 通用导航构建（原 `MagicIndicatorUtils.java` 的 Kotlin 化）。
 */
object MagicIndicatorUtils {
    @JvmStatic
    fun <E, F : Fragment> commonNavigator(
        mi: MagicIndicator, vp: ViewPager,
        adapter: MultiFragmentPagerAdapter<E, F>,
        onClickCallback: SimpleCallback<Int>?,
    ): CommonNavigator {
        val navigator = CommonNavigator(vp.context)
        val padding16 = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
        navigator.leftPadding = padding16
        navigator.rightPadding = padding16
        navigator.adapter = object : CommonNavigatorAdapter() {
            override fun getCount(): Int = adapter.count

            override fun getTitleView(context: Context, index: Int): IPagerTitleView {
                val simplePagerTitleView = SimplePagerTitleView(context)
                simplePagerTitleView.text =
                    HtmlCompat.fromHtml(adapter.getPageTitle(index).toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
                simplePagerTitleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, ResUtils.getDimens(R.dimen.action_bar_text_size))
                simplePagerTitleView.selectedColor = context.themeColor(R.attr.colorHeaderContent)
                simplePagerTitleView.normalColor = context.themeColor(R.attr.colorHeaderContentMuted)
                val paddingH = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
                val paddingV = DisplayInfoUtils.getInstance().dp2px(5f).toInt()
                simplePagerTitleView.setPadding(paddingH, paddingV, paddingH, paddingV)
                simplePagerTitleView.setOnClickListener {
                    vp.currentItem = index
                    onClickCallback?.onResult(index)
                }
                return simplePagerTitleView
            }

            override fun getIndicator(context: Context): IPagerIndicator? = null
        }
        mi.setNavigator(navigator)
        ViewPagerHelper.bind(mi, vp)
        return navigator
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun commonNavigator(
        mi: MagicIndicator, vp: ViewPager,
        adapter: FragmentPagerAdapter,
        onClickCallback: SimpleCallback<Int>?,
    ): CommonNavigator {
        val navigator = CommonNavigator(vp.context)
        val padding16 = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
        navigator.leftPadding = padding16
        navigator.rightPadding = padding16
        navigator.adapter = object : CommonNavigatorAdapter() {
            override fun getCount(): Int = adapter.count

            override fun getTitleView(context: Context, index: Int): IPagerTitleView {
                val simplePagerTitleView = SimplePagerTitleView(context)
                simplePagerTitleView.text =
                    HtmlCompat.fromHtml(adapter.getPageTitle(index).toString(), HtmlCompat.FROM_HTML_MODE_LEGACY)
                simplePagerTitleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, ResUtils.getDimens(R.dimen.action_bar_title_size))
                simplePagerTitleView.selectedColor = context.themeColor(R.attr.colorHeaderContent)
                simplePagerTitleView.normalColor = context.themeColor(R.attr.colorHeaderContentMuted)
                val paddingH = DisplayInfoUtils.getInstance().dp2px(8f).toInt()
                val paddingV = DisplayInfoUtils.getInstance().dp2px(5f).toInt()
                simplePagerTitleView.setPadding(paddingH, paddingV, paddingH, paddingV)
                simplePagerTitleView.setOnClickListener {
                    vp.currentItem = index
                    onClickCallback?.onResult(index)
                }
                return simplePagerTitleView
            }

            override fun getIndicator(context: Context): IPagerIndicator? = null
        }
        mi.setNavigator(navigator)
        ViewPagerHelper.bind(mi, vp)
        return navigator
    }
}
