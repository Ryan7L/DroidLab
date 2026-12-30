package per.goweii.wanandroid.feature.main.delegate

import android.app.Activity
import android.widget.TextView
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.databinding.DialogReadLaterNotificationBinding

/**
 * 首页“稍后读”顶部横幅（M3 20dp 浮卡，对齐 `m3_readlater/screen.png`）：
 * 显示、点击打开、4 秒自动平滑收起与移除。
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

        val binding = DialogReadLaterNotificationBinding.inflate(
            LayoutInflater.from(activity),
            decorView,
            false,
        )
        val banner = binding.root
        banner.applySystemBarsPadding(top = true, left = true, right = true)
        binding.dialogReadLaterNotificationTvTitle.text = activity.getString(R.string.read_on_or_not)
        binding.dialogReadLaterNotificationTvDesc.text = readLaterModel.title

        var finished = false
        val autoDismissRunnable = Runnable {
            if (!finished) {
                finished = true
                banner.animate()
                    .translationY(-banner.height.toFloat().coerceAtLeast(220f))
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

        binding.dialogReadLaterNotificationLlContent.setOnClickListener {
            banner.removeCallbacks(autoDismissRunnable)
            if (!finished) {
                finished = true
                (banner.parent as? ViewGroup)?.removeView(banner)
                if (bannerView === banner) {
                    bannerView = null
                }
                UrlOpener.with(readLaterModel.link)
                    .title(readLaterModel.title)
                    .preferReader()
                    .open(activity)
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
