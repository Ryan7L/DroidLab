package per.goweii.wanandroid.feature.main.adapter

import androidx.core.view.isGone
import androidx.core.view.isVisible
import android.annotation.SuppressLint
import per.goweii.wanandroid.ui.adapter.TabFragmentPagerAdapter
import android.graphics.Typeface
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.feature.main.model.MainTabItem
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.util.ScrollTopHelper

/**
 * 主界面底部 M3 胶囊导航 Tab 视图绑定与双击回顶适配器。
 */
class MainTabAdapter : TabFragmentPagerAdapter.Page.TabAdapter<MainTabItem> {

    @SuppressLint("SetTextI18n")
    override fun onBindData(view: View, data: MainTabItem, selected: Boolean) {
        val vTabPill = view.findViewById<View?>(R.id.v_tab_pill)
        val ivTabIcon = view.findViewById<ImageView>(R.id.iv_tab_icon)
        val tvTabName = view.findViewById<TextView>(R.id.tv_tab_name)
        val tvTabMsg = view.findViewById<TextView>(R.id.tv_tab_msg)

        val wasSelected = ivTabIcon.isSelected
        ivTabIcon.setImageResource(data.iconRes)
        tvTabName.text = data.name
        view.isSelected = selected
        ivTabIcon.isSelected = selected
        tvTabName.isSelected = selected
        tvTabName.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)

        if (vTabPill != null) {
            vTabPill.isSelected = selected
            vTabPill.animate().cancel()
            if (selected) {
                val motion = UiMotion(vTabPill.context)
                if (!wasSelected && vTabPill.isLaidOut && motion.enabled) {
                    vTabPill.scaleX = 0.45f
                    vTabPill.alpha = 0.2f
                    vTabPill.animate()
                        .scaleX(1f)
                        .alpha(1f)
                        .setDuration(motion.short)
                        .setInterpolator(motion.enter)
                        .start()
                } else {
                    vTabPill.scaleX = 1f
                    vTabPill.alpha = 1f
                }
            } else {
                vTabPill.scaleX = 1f
                vTabPill.alpha = 1f
            }
        }

        if (data.msgCount > 0) {
            tvTabMsg.isVisible = true
            tvTabMsg.text = if (data.msgCount > Config.NOTIFICATION_MAX_SHOW_COUNT) {
                "${Config.NOTIFICATION_MAX_SHOW_COUNT}+"
            } else {
                data.msgCount.toString()
            }
        } else {
            tvTabMsg.isGone = true
        }
    }

    override fun onDoubleTap(fragment: Fragment) {
        if (fragment is ScrollTopHelper.ScrollTop) {
            fragment.scrollTop()
        }
    }
}
