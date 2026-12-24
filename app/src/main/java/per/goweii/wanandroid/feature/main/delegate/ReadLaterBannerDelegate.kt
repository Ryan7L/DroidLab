package per.goweii.wanandroid.feature.main.delegate

import android.app.Activity
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.router.UrlOpenUtils
import per.goweii.wanandroid.data.local.model.ReadLaterModel

/**
 * 首页“稍后读”顶部横幅：显示、点击打开、4 秒自动消失与移除。
 *
 * 由 MainActivity 持有；只保存当前横幅 View，不进入 ViewModel 或全局单例。
 */
class ReadLaterBannerDelegate(private val activity: Activity) {
    private var bannerView: View? = null

    fun show(readLaterModel: ReadLaterModel, onDismiss: () -> Unit) {
        val decorView = activity.window?.decorView as? FrameLayout
        if (decorView == null || activity.isFinishing || activity.isDestroyed) {
            onDismiss()
            return
        }
        dismiss()

        val banner = LayoutInflater.from(activity)
            .inflate(R.layout.dialog_read_later_notification, decorView, false)
        banner.applySystemBarsPadding(top = true, left = true, right = true)
        banner.findViewById<TextView>(R.id.dialog_read_later_notification_tv_title).text =
            activity.getString(R.string.read_on_or_not)
        banner.findViewById<TextView>(R.id.dialog_read_later_notification_tv_desc).text =
            readLaterModel.title

        var finished = false
        val autoDismissRunnable = Runnable {
            if (!finished) {
                finished = true
                banner.animate()
                    .translationY(-banner.height.toFloat().coerceAtLeast(200f))
                    .alpha(0f)
                    .setDuration(220L)
                    .withEndAction {
                        (banner.parent as? ViewGroup)?.removeView(banner)
                        if (bannerView === banner) {
                            bannerView = null
                        }
                        onDismiss()
                    }
                    .start()
            }
        }

        banner.findViewById<View>(R.id.dialog_read_later_notification_ll_content).setOnClickListener {
            banner.removeCallbacks(autoDismissRunnable)
            if (!finished) {
                finished = true
                (banner.parent as? ViewGroup)?.removeView(banner)
                if (bannerView === banner) {
                    bannerView = null
                }
                UrlOpenUtils.with(readLaterModel.link).open(activity)
                onDismiss()
            }
        }

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL,
        )
        banner.alpha = 0f
        banner.translationY = -120f
        decorView.addView(banner, lp)
        bannerView = banner
        banner.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(260L)
            .start()
        banner.postDelayed(autoDismissRunnable, 4000L)
    }

    fun dismiss() {
        bannerView?.let { banner ->
            banner.animate().cancel()
            (banner.parent as? ViewGroup)?.removeView(banner)
        }
        bannerView = null
    }
}
