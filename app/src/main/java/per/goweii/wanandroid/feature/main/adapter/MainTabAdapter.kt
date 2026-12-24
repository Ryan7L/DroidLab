package per.goweii.wanandroid.feature.main.adapter

import android.annotation.SuppressLint
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.ui.adapter.TabFragmentPagerAdapter
import per.goweii.wanandroid.feature.main.model.MainTabItem
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 主界面底部导航 Tab 视图绑定与双击回顶适配器。
 */
class MainTabAdapter : TabFragmentPagerAdapter.Page.TabAdapter<MainTabItem> {

    @SuppressLint("SetTextI18n")
    override fun onBindData(view: View, data: MainTabItem, selected: Boolean) {
        val ivTabIcon = view.findViewById<ImageView>(R.id.iv_tab_icon)
        val tvTabName = view.findViewById<TextView>(R.id.tv_tab_name)
        val tvTabMsg = view.findViewById<TextView>(R.id.tv_tab_msg)
        ivTabIcon.setImageResource(data.iconRes)
        tvTabName.text = data.name
        ivTabIcon.isSelected = selected
        tvTabName.isSelected = selected
        if (data.msgCount > 0) {
            tvTabMsg.visibility = View.VISIBLE
            tvTabMsg.text = if (data.msgCount > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                "${Config.NOTIFICATION_MAX_SHOW_COUNT}+"
            } else {
                data.msgCount.toString()
            }
        } else {
            tvTabMsg.visibility = View.GONE
        }
    }

    override fun onDoubleTap(fragment: Fragment) {
        if (fragment is RvScrollTopUtils.ScrollTop) {
            fragment.scrollTop()
        }
    }
}
