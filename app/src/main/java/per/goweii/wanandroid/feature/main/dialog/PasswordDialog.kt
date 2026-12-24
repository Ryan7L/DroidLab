package per.goweii.wanandroid.feature.main.dialog

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import per.goweii.refactory.base.BaseBindingDialogFragment
import per.goweii.refactory.ext.showSafely
import per.goweii.wanandroid.core.wanpwd.WanPwdParser
import per.goweii.wanandroid.databinding.DialogPasswordBinding
import per.goweii.wanandroid.utils.CopiedTextProcessor

/**
 * 玩口令识别居中弹窗（[BaseBindingDialogFragment]，保留 Logo 眨眼动画与弹窗弹性入场）。
 */
class PasswordDialog :
    BaseBindingDialogFragment<DialogPasswordBinding>(DialogPasswordBinding::inflate) {

    override val centerInWindow: Boolean = true
    override val dimAmount: Float = 0.5f

    var password: WanPwdParser? = null
        private set

    private var onDismissCallback: (() -> Unit)? = null
    private var handler: Handler? = null
    private var eyeAnim: ObjectAnimator? = null
    private var dismissNotified: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
        if (password == null) {
            dismissAllowingStateLoss()
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        val parser = password ?: run {
            dismissAllowingStateLoss()
            return
        }
        handler = Handler(Looper.getMainLooper())
        binding.dialogPasswordTvContent.text = parser.wanPwd.showText
        binding.dialogPasswordTvOpen.text = parser.wanPwd.btnText

        binding.dialogPasswordIvClose.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            dismissAllowingStateLoss()
        }
        binding.dialogPasswordTvOpen.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            dismissAllowingStateLoss()
            parser.wanPwd.runnable?.run()
        }

        binding.root.scaleX = 0.85f
        binding.root.scaleY = 0.85f
        binding.root.alpha = 0f
        binding.root.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator())
            .withEndAction {
                if (view != null) {
                    binding.dialogPasswordFlEye.post { doEyeAnim() }
                }
            }
            .start()
    }

    override fun onDestroyView() {
        handler?.removeCallbacksAndMessages(null)
        handler = null
        eyeAnim?.cancel()
        eyeAnim = null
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

    private fun doEyeAnim() {
        if (view == null) return
        val flEye = binding.dialogPasswordFlEye
        val anim = eyeAnim ?: run {
            val h = flEye.height
            if (h <= 0) return
            ObjectAnimator.ofFloat(flEye, "translationY", 0f, h.toFloat(), 0f).apply {
                interpolator = AccelerateDecelerateInterpolator()
                duration = 350L
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        handler?.postDelayed({ doEyeAnim() }, (Math.random() * 5000 + 5000).toLong())
                    }
                })
                eyeAnim = this
            }
        }
        anim.repeatCount = (Math.random() + 0.5).toInt()
        anim.start()
    }

    companion object {
        private const val TAG = "PasswordDialog"

        fun show(
            context: Context,
            parser: WanPwdParser,
            onDismiss: () -> Unit = {},
        ): PasswordDialog? {
            val dialog = PasswordDialog().apply {
                this.password = parser
                this.onDismissCallback = onDismiss
            }
            return if (dialog.showSafely(context, TAG)) dialog else null
        }
    }
}
