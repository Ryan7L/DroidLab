package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.DialogPrivacyPolicyBinding
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.core.config.GuideSPUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 首次启动隐私政策弹窗（[BaseBindingDialogFragment]，Android 12+ 自动启用原生窗口模糊）。
 */
class PrivacyPolicyDialog :
    BaseBindingDialogFragment<DialogPrivacyPolicyBinding>(DialogPrivacyPolicyBinding::inflate) {

    override val centerInWindow: Boolean = true
    override val backgroundBlurRadiusPx: Int = 24

    private var callback: CompleteCallback? = null
    private var dismissNotified: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
    }

    override fun initView(savedInstanceState: Bundle?) {
        val text = getString(R.string.privacy_policy_content)
        val link = getString(R.string.privacy_policy_content_link)
        val start = text.indexOf(link)
        if (start >= 0) {
            val end = start + link.length
            val spannable = SpannableString(text)
            spannable.setSpan(
                object : ClickableSpan() {
                    override fun onClick(widget: View) {
                        val hostActivity = activity ?: return
                        UrlOpenUtils.with(Constant.PRIVACY_POLICY_URL).open(hostActivity)
                    }

                    override fun updateDrawState(ds: TextPaint) {
                        val hostContext = context ?: return
                        ds.color = hostContext.themeColor(androidx.appcompat.R.attr.colorPrimary)
                        ds.isUnderlineText = false
                    }
                },
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            binding.dialogPrivacyPolicyTvContent.text = spannable
            binding.dialogPrivacyPolicyTvContent.movementMethod = LinkMovementMethod.getInstance()
        } else {
            binding.dialogPrivacyPolicyTvContent.text = text
        }

        binding.dialogPrivacyPolicyTvYes.setOnClickListener {
            GuideSPUtils.getInstance().setPrivacyPolicyShown()
            dismissAllowingStateLoss()
        }
        binding.dialogPrivacyPolicyTvNo.setOnClickListener {
            dismissAllowingStateLoss()
            ActivityStackManager.finishAll()
            ProcessManager.killCurrentProcess()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!dismissNotified) {
            dismissNotified = true
            callback?.onComplete()
            callback = null
        }
    }

    fun interface CompleteCallback {
        fun onComplete()
    }

    companion object {
        private const val TAG = "PrivacyPolicyDialog"

        @JvmStatic
        fun showIfFirst(context: Context, callback: CompleteCallback?) {
            if (GuideSPUtils.getInstance().isPrivacyPolicyShown) {
                callback?.onComplete()
                return
            }
            val dialog = PrivacyPolicyDialog().apply {
                this.callback = callback
            }
            if (!dialog.showSafely(context, TAG)) {
                callback?.onComplete()
            }
        }
    }
}
