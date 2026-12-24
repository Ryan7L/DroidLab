package per.goweii.wanandroid.feature.main.dialog

import android.animation.ValueAnimator
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogWebGuideBinding

/**
 * 网页首次手势引导全屏弹窗（[BaseBindingDialogFragment] + Edge-to-Edge 系统栏避让）。
 */
class WebGuideDialog :
    BaseBindingDialogFragment<DialogWebGuideBinding>(DialogWebGuideBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private var onDismissCallback: (() -> Unit)? = null
    private var animator1: ValueAnimator? = null
    private var animator2: ValueAnimator? = null
    private var dismissNotified: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
    }

    override fun applyInsets() {
        binding.root.applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.dialogWebGuideTvKnow.setOnClickListener {
            dismissAllowingStateLoss()
        }

        animator1 = ValueAnimator.ofFloat(1f, 1.5f).apply {
            duration = 3000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animation ->
                if (view != null) {
                    val value = animation.animatedValue as Float
                    binding.dialogWebGuideIv1.scaleX = value
                    binding.dialogWebGuideIv1.scaleY = value
                }
            }
            start()
        }
        animator2 = ValueAnimator.ofFloat(1f, 1.5f).apply {
            startDelay = 500L
            duration = 3000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animation ->
                if (view != null) {
                    val value = animation.animatedValue as Float
                    binding.dialogWebGuideIv2.scaleX = value
                    binding.dialogWebGuideIv2.scaleY = value
                }
            }
            start()
        }
    }

    override fun onDestroyView() {
        animator1?.cancel()
        animator1 = null
        animator2?.cancel()
        animator2 = null
        super.onDestroyView()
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
