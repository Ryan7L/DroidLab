package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.net.toUri
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.web.policy.HostInterceptUtils
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.DialogWebMenuBinding
import per.goweii.wanandroid.feature.mine.activity.HostInterruptActivity
import per.goweii.wanandroid.feature.mine.activity.SettingActivity
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.core.auth.UserUtils

/**
 * 网页/阅读页更多操作底部弹层（[BaseBindingBottomSheetDialogFragment] + Edge-to-Edge 底部安全区）。
 */
class WebMenuDialog :
    BaseBindingBottomSheetDialogFragment<DialogWebMenuBinding>(DialogWebMenuBinding::inflate) {

    private var listener: OnMenuClickListener? = null

    override fun initView(savedInstanceState: Bundle?) {
        val args = arguments
        val url = args?.getString(ARG_URL).orEmpty()
        val collected = args?.getBoolean(ARG_COLLECTED, false) ?: false
        val readLater = args?.getBoolean(ARG_READ_LATER, false) ?: false

        val host = url.takeIf { it.isNotBlank() }?.toUri()?.host.orEmpty()
        if (host.isEmpty()) {
            binding.dialogWebMenuTvHost.visibility = View.GONE
        } else {
            binding.dialogWebMenuTvHost.visibility = View.VISIBLE
            binding.dialogWebMenuTvHost.text = getString(R.string.this_webpage_is_provided_by, host)
        }

        switchCollectState(binding.dialogWebMenuIvCollect, binding.dialogWebMenuTvCollect, collected)
        switchReadLaterState(binding.dialogWebMenuIvReadLater, readLater)
        switchInterruptState(binding.dialogWebMenuIvInterrupt, binding.dialogWebMenuTvInterrupt)

        binding.dialogWebMenuLlReader.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onReaderMode()
        }
        binding.dialogWebMenuIvShareArticle.setOnClickListener { view ->
            dismissAllowingStateLoss()
            if (UserUtils.getInstance().doIfLogin(view.context)) {
                listener?.onShareArticle()
            }
        }
        binding.dialogWebMenuIvCollect.setOnClickListener { view ->
            dismissAllowingStateLoss()
            if (UserUtils.getInstance().doIfLogin(view.context)) {
                listener?.onCollect()
            }
        }
        binding.dialogWebMenuIvReadLater.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onReadLater()
        }
        binding.dialogWebMenuIvHome.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onHome()
        }
        binding.dialogWebMenuIvRefresh.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onRefresh()
        }
        binding.dialogWebMenuIvGoTop.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onGoTop()
        }
        binding.dialogWebMenuIvCloseActivity.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onCloseActivity()
        }
        binding.dialogWebMenuIvDismiss.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.dialogWebMenuIvSetting.setOnClickListener {
            val hostContext = context
            dismissAllowingStateLoss()
            if (hostContext != null) {
                SettingActivity.start(hostContext)
            }
        }
        binding.dialogWebMenuIvShare.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onShare()
        }
        binding.dialogWebMenuIvBrowser.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onOpenInBrowser()
        }
        binding.dialogWebMenuIvListen.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onListen()
        }
        binding.dialogWebMenuIvInterrupt.setOnClickListener {
            val nextType = when (SettingUtils.getInstance().urlInterceptType) {
                HostInterceptUtils.TYPE_ONLY_WHITE -> HostInterceptUtils.TYPE_INTERCEPT_BLACK
                HostInterceptUtils.TYPE_INTERCEPT_BLACK -> HostInterceptUtils.TYPE_NOTHING
                else -> HostInterceptUtils.TYPE_ONLY_WHITE
            }
            SettingUtils.getInstance().urlInterceptType = nextType
            switchInterruptState(binding.dialogWebMenuIvInterrupt, binding.dialogWebMenuTvInterrupt)
        }
        binding.dialogWebMenuIvInterrupt.setOnLongClickListener {
            val hostContext = context
            dismissAllowingStateLoss()
            if (hostContext != null) {
                HostInterruptActivity.start(hostContext)
            }
            true
        }
    }

    private fun switchCollectState(ivCollect: ImageView, tvCollect: TextView, collected: Boolean) {
        setIconChecked(ivCollect, collected)
        tvCollect.setText(if (collected) R.string.collected else R.string.collect)
    }

    private fun switchReadLaterState(ivReadLater: ImageView, readLater: Boolean) {
        setIconChecked(ivReadLater, readLater)
    }

    private fun switchInterruptState(ivInterrupt: ImageView, tvInterrupt: TextView) {
        when (SettingUtils.getInstance().urlInterceptType) {
            HostInterceptUtils.TYPE_ONLY_WHITE -> {
                setIconChecked(ivInterrupt, true)
                tvInterrupt.text = HostInterceptUtils.getName(HostInterceptUtils.TYPE_ONLY_WHITE)
            }

            HostInterceptUtils.TYPE_INTERCEPT_BLACK -> {
                setIconChecked(ivInterrupt, true)
                tvInterrupt.text = HostInterceptUtils.getName(HostInterceptUtils.TYPE_INTERCEPT_BLACK)
            }

            else -> {
                setIconChecked(ivInterrupt, false)
                tvInterrupt.text = HostInterceptUtils.getName(HostInterceptUtils.TYPE_NOTHING)
            }
        }
    }

    private fun setIconChecked(iv: ImageView, checked: Boolean) {
        if (checked) {
            iv.setColorFilter(iv.themeColor(com.google.android.material.R.attr.colorOnPrimary))
            iv.setBackgroundResource(R.drawable.bg_press_color_main_radius_max)
        } else {
            iv.setColorFilter(iv.themeColor(R.attr.colorIconPrimary))
            iv.setBackgroundResource(R.drawable.bg_press_color_surface_top_radius_max)
        }
    }

    interface OnMenuClickListener {
        fun onShareArticle()
        fun onCollect()
        fun onReadLater()
        fun onHome()
        fun onRefresh()
        fun onGoTop()
        fun onCloseActivity()
        fun onShare()
        fun onOpenInBrowser()
        fun onListen()
        fun onReaderMode()
    }

    companion object {
        private const val TAG = "WebMenuDialog"
        private const val ARG_URL = "arg_url"
        private const val ARG_COLLECTED = "arg_collected"
        private const val ARG_READ_LATER = "arg_read_later"

        @JvmStatic
        fun show(
            context: Context,
            url: String?,
            collected: Boolean,
            readLater: Boolean,
            listener: OnMenuClickListener,
        ) {
            WebMenuDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_URL, url)
                    putBoolean(ARG_COLLECTED, collected)
                    putBoolean(ARG_READ_LATER, readLater)
                }
                this.listener = listener
            }.showSafely(context, TAG)
        }
    }
}
