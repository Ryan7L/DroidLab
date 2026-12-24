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
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.domain.passcode.Passcode
import per.goweii.wanandroid.domain.passcode.PasscodeExecutionResult
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.copyText
import per.goweii.wanandroid.databinding.DialogPasswordBinding
import per.goweii.wanandroid.domain.passcode.CopiedTextProcessor

/**
 * 玩口令识别居中弹窗（[BaseBindingDialogFragment] + [Passcode] + [per.goweii.wanandroid.domain.passcode.PasscodeExecutor]，
 * 完整保留原有 Logo 眨眼动画与弹窗样式）。
 */
class PasswordDialog :
    BaseBindingDialogFragment<DialogPasswordBinding>(DialogPasswordBinding::inflate) {

    override val centerInWindow: Boolean = true
    override val dimAmount: Float = 0.5f

    var passcode: Passcode? = null
        private set

    private var onDismissCallback: (() -> Unit)? = null
    private var handler: Handler? = null
    private var eyeAnim: ObjectAnimator? = null
    private var dismissNotified: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
        if (passcode == null) {
            dismissAllowingStateLoss()
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        val currentPasscode = passcode ?: run {
            dismissAllowingStateLoss()
            return
        }
        handler = Handler(Looper.getMainLooper())
        val hostContext = requireContext()
        binding.dialogPasswordTvContent.text = currentPasscode.presentation.resolveMessage(hostContext)
        binding.dialogPasswordTvOpen.text = currentPasscode.presentation.resolveActionLabel(hostContext)

        binding.dialogPasswordIvClose.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            dismissAllowingStateLoss()
        }
        binding.dialogPasswordTvOpen.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            val ctx = context?.applicationContext
            dismissAllowingStateLoss()
            if (ctx != null) {
                handleExecutionResult(ctx, ctx.appContainer.passcodeExecutor.execute(currentPasscode))
            }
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

    private fun handleExecutionResult(context: Context, result: PasscodeExecutionResult) {
        when (result) {
            is PasscodeExecutionResult.Navigated -> Unit
            PasscodeExecutionResult.Activated -> {
                ToastMaker.showShort(context.getString(R.string.the_activation_was_successful))
            }

            is PasscodeExecutionResult.ActivationCodeGenerated -> {
                val shareText = buildString {
                    append(context.getString(R.string.this_is_an_activation_code_passcode))
                    append(result.passcodeText)
                    append(context.getString(R.string.open_the_most_beautiful_android_client_to_activate))
                }
                copyText(shareText)
                ToastMaker.showShort(context.getString(R.string.copied))
            }

            is PasscodeExecutionResult.Failed -> {
                val message = when (result.reason) {
                    PasscodeExecutionResult.FailureReason.NOT_LOGGED_IN -> {
                        if (passcode is Passcode.GenerateActivationCode) {
                            context.getString(R.string.please_sign_in_to_use_this_feature)
                        } else {
                            context.getString(R.string.please_sign_in_first)
                        }
                    }

                    PasscodeExecutionResult.FailureReason.PERMISSION_DENIED -> {
                        context.getString(R.string.this_feature_is_only_available_to_developer_accounts)
                    }

                    PasscodeExecutionResult.FailureReason.INVALID_ACTIVATION_CODE -> {
                        context.getString(R.string.the_activation_code_is_invalid)
                    }

                    PasscodeExecutionResult.FailureReason.INVALID_CONTENT,
                    PasscodeExecutionResult.FailureReason.NAVIGATOR_NOT_CONFIGURED,
                    -> result.message
                }
                ToastMaker.showShort(message)
            }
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
            passcode: Passcode,
            onDismiss: () -> Unit = {},
        ): PasswordDialog? {
            val dialog = PasswordDialog().apply {
                this.passcode = passcode
                this.onDismissCallback = onDismiss
            }
            return if (dialog.showSafely(context, TAG)) dialog else null
        }
    }
}
