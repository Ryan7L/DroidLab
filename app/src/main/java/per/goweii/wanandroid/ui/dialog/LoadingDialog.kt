package per.goweii.wanandroid.ui.dialog

import android.content.Context
import android.os.Bundle
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogLoadingBinding
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 引用计数 Loading 弹窗（M3 24dp 浮层卡片 + CircularProgressIndicator）。
 */
class LoadingDialog private constructor(
    private val context: Context,
) {
    private var fragment: LoadingDialogFragment? = null
    private var count: Int = 0

    fun show() {
        if (count <= 0) {
            count = 0
            val dialog = LoadingDialogFragment()
            if (dialog.showSafely(context, TAG)) {
                fragment = dialog
            }
        }
        count++
    }

    fun dismiss() {
        count--
        if (count <= 0) {
            clear()
        }
    }

    fun clear() {
        fragment?.dismissAllowingStateLoss()
        fragment = null
        count = 0
    }

    class LoadingDialogFragment :
        BaseBindingDialogFragment<DialogLoadingBinding>(DialogLoadingBinding::inflate) {

            override val centerInWindow: Boolean = true
        override val dimAmount: Float = 0.2f

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            isCancelable = false
        }

        override fun initView(savedInstanceState: Bundle?) {
            val motion = UiMotion(binding.root.context)
            if (!motion.enabled) return
            binding.root.scaleX = 0.88f
            binding.root.scaleY = 0.88f
            binding.root.alpha = 0f
            binding.root.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(motion.short)
                .setInterpolator(motion.enter)
                .start()
        }

        override fun onDestroyView() {
            binding.root.animate().cancel()
            super.onDestroyView()
        }
    }

    companion object {
        private const val TAG = "LoadingDialogFragment"

        @JvmStatic
        fun with(context: Context): LoadingDialog = LoadingDialog(context)
    }
}
