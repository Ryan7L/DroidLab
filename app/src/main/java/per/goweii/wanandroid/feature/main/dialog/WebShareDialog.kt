package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.os.Bundle
import per.goweii.wanandroid.ui.base.BaseBindingBottomSheetDialogFragment
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogWebShareBinding

/**
 * 网页分享方式底部弹层（[BaseBindingBottomSheetDialogFragment] + Edge-to-Edge 底部安全区）。
 */
class WebShareDialog :
    BaseBindingBottomSheetDialogFragment<DialogWebShareBinding>(DialogWebShareBinding::inflate) {

    private var listener: OnShareClickListener? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.dialogWebShareIvCapture.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onCapture()
        }
        binding.dialogWebShareIvQrcode.setOnClickListener {
            dismissAllowingStateLoss()
            listener?.onQrcode()
        }
        binding.dialogWebShareIvDismiss.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    interface OnShareClickListener {
        fun onCapture()
        fun onQrcode()
    }

    companion object {
        private const val TAG = "WebShareDialog"

        @JvmStatic
        fun show(context: Context, listener: OnShareClickListener) {
            WebShareDialog().apply {
                this.listener = listener
            }.showSafely(context, TAG)
        }
    }
}
