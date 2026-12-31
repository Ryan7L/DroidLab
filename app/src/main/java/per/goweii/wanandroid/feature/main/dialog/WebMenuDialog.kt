package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.net.toUri
import androidx.core.view.isVisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.web.policy.HostInterceptPolicy
import per.goweii.wanandroid.databinding.DialogWebMenuBinding
import per.goweii.wanandroid.feature.mine.activity.HostInterceptActivity
import per.goweii.wanandroid.feature.mine.activity.SettingActivity
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment

/**
 * 网页/阅读页更多操作 M3 底部弹层（[BaseBindingBottomSheetDialogFragment] + Edge-to-Edge 底部安全区）。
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
        binding.dialogWebMenuTvHost.isVisible = host.isNotEmpty()
        if (host.isNotEmpty()) {
            binding.dialogWebMenuTvHost.text = getString(R.string.this_webpage_is_provided_by, host)
        }
        
        binding.dialogWebMenuSwReader.isChecked = false
        switchCollectState(
            binding.dialogWebMenuIvCollect,
            binding.dialogWebMenuTvCollect,
            collected
        )
        setIconChecked(binding.dialogWebMenuIvReadLater, readLater)
        switchInterruptState(binding.dialogWebMenuIvInterrupt, binding.dialogWebMenuTvInterrupt)
        
        bindAction(binding.dialogWebMenuLlReader) { listener?.onReaderMode() }
        bindAction(binding.dialogWebMenuItemShare) { listener?.onShare() }
        bindAction(binding.dialogWebMenuItemShareArticle) { view ->
            if (LoginGate.requireLogin(view.context)) listener?.onShareArticle()
        }
        bindAction(binding.dialogWebMenuItemCollect) { view ->
            if (LoginGate.requireLogin(view.context)) listener?.onCollect()
        }
        bindAction(binding.dialogWebMenuItemReadLater) { listener?.onReadLater() }
        bindAction(binding.dialogWebMenuItemWanpwd) { listener?.onCopyWanPwd() }
        bindAction(binding.dialogWebMenuItemRefresh) { listener?.onRefresh() }
        bindAction(binding.dialogWebMenuItemGoTop) { listener?.onGoTop() }
        bindAction(binding.dialogWebMenuItemCloseActivity) { listener?.onCloseActivity() }
        bindAction(binding.dialogWebMenuItemBrowser) { listener?.onOpenInBrowser() }
        bindAction(binding.dialogWebMenuItemListen) { listener?.onListen() }
        bindAction(binding.dialogWebMenuItemSetting) { context?.let(SettingActivity::start) }
        binding.dialogWebMenuIvDismiss.setOnClickListener { dismissAllowingStateLoss() }
        
        binding.dialogWebMenuItemInterrupt.setOnClickListener {
            SettingStore.getInstance().urlInterceptType =
                when (SettingStore.getInstance().urlInterceptType) {
                    HostInterceptPolicy.TYPE_ONLY_WHITE -> HostInterceptPolicy.TYPE_INTERCEPT_BLACK
                    HostInterceptPolicy.TYPE_INTERCEPT_BLACK -> HostInterceptPolicy.TYPE_NOTHING
                    else -> HostInterceptPolicy.TYPE_ONLY_WHITE
                }
            switchInterruptState(binding.dialogWebMenuIvInterrupt, binding.dialogWebMenuTvInterrupt)
        }
        binding.dialogWebMenuItemInterrupt.setOnLongClickListener {
            val hostContext = context
            dismissAllowingStateLoss()
            hostContext?.let(HostInterceptActivity::start)
            true
        }
    }
    
    private inline fun bindAction(view: View, crossinline action: (View) -> Unit) {
        view.setOnClickListener { target ->
            dismissAllowingStateLoss()
            action(target)
        }
    }
    
    private fun switchCollectState(ivCollect: ImageView, tvCollect: TextView, collected: Boolean) {
        ivCollect.setImageResource(
            if (collected) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border,
        )
        setIconChecked(ivCollect, collected)
        tvCollect.setText(if (collected) R.string.collected else R.string.collect)
    }
    
    private fun switchInterruptState(ivInterrupt: ImageView, tvInterrupt: TextView) {
        val type = SettingStore.getInstance().urlInterceptType
        setIconChecked(ivInterrupt, type != HostInterceptPolicy.TYPE_NOTHING)
        tvInterrupt.text = HostInterceptPolicy.getName(type)
    }
    
    private fun setIconChecked(iv: ImageView, checked: Boolean) {
        val tintAttr = if (checked) {
            com.google.android.material.R.attr.colorOnPrimary
        } else {
            com.google.android.material.R.attr.colorOnSurface
        }
        iv.imageTintList = ColorStateList.valueOf(iv.themeColor(tintAttr))
        iv.setBackgroundResource(
            if (checked) R.drawable.bg_web_menu_circle_checked else R.drawable.bg_web_menu_circle,
        )
    }
    
    interface OnMenuClickListener {
        fun onShareArticle()
        fun onCollect()
        fun onReadLater()
        fun onCopyWanPwd()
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
