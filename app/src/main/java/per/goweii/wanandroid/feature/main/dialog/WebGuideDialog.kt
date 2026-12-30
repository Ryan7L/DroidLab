package per.goweii.wanandroid.feature.main.dialog

import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import android.content.Context
import android.animation.ValueAnimator
import android.content.DialogInterface
import android.os.Bundle
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogWebGuideBinding
import per.goweii.wanandroid.ui.motion.applyOverlayMotion

/**
 * 网页首次手势引导轻量 M3 提示卡片（[BaseBindingDialogFragment] + 居中 Edge-to-Edge 遮罩）。
 */
class WebGuideDialog :
    BaseBindingDialogFragment<DialogWebGuideBinding>(DialogWebGuideBinding::inflate) {

    override val centerInWindow: Boolean = true

    private var onDismissCallback: (() -> Unit)? = null
    private var dismissNotified: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        applyOverlayMotion(savedInstanceState)
        binding.dialogWebGuideTvKnow.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!dismissNotified) {
            dismissNotified = true
            onDismissCallback?.invoke()
            onDismissCallback = null
        }
    }

    companion object {
        private const val TAG = "WebGuideDialog"

        fun show(
            context: Context,
            onDismiss: () -> Unit = {},
        ): WebGuideDialog? {
            val dialog = WebGuideDialog().apply {
                this.onDismissCallback = onDismiss
            }
            return if (dialog.showSafely(context, TAG)) dialog else null
        }
    }
}
