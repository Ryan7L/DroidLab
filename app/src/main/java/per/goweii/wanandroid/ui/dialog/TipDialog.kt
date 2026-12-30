package per.goweii.wanandroid.ui.dialog

import androidx.core.view.isGone
import androidx.core.view.isVisible
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import androidx.annotation.StringRes
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.databinding.DialogTipBinding
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment

/**
 * 通用居中提示确认弹窗（M3 28dp 圆角对话框 + TextButton / Filled Pill 按钮）。
 */
class TipDialog private constructor(
    private val context: Context,
) {
    private var title: CharSequence? = null
    private var msg: CharSequence? = null
    private var yesText: CharSequence? = null
    private var noText: CharSequence? = null
    private var msgCenter: Boolean = true
    private var singleBtnYes: Boolean = false
    private var cancelable: Boolean = true
    private var callbackYes: (() -> Unit)? = null
    private var callbackNo: (() -> Unit)? = null
    private var onDismissListener: (() -> Unit)? = null
    private var fragment: TipDialogFragment? = null

    fun yesText(yesText: CharSequence?): TipDialog = apply { this.yesText = yesText }

    fun yesText(@StringRes yesText: Int): TipDialog = apply { this.yesText = context.getString(yesText) }

    fun noText(noText: CharSequence?): TipDialog = apply { this.noText = noText }

    fun noText(@StringRes noText: Int): TipDialog = apply { this.noText = context.getString(noText) }

    fun title(title: CharSequence?): TipDialog = apply { this.title = title }

    fun title(@StringRes title: Int): TipDialog = apply { this.title = context.getString(title) }

    fun message(msg: CharSequence?): TipDialog = apply { this.msg = msg }

    fun message(@StringRes msg: Int): TipDialog = apply { this.msg = context.getString(msg) }

    fun singleYesBtn(): TipDialog = apply { singleBtnYes = true }

    fun cancelable(cancelable: Boolean): TipDialog = apply { this.cancelable = cancelable }

    fun msgCenter(msgCenter: Boolean): TipDialog = apply { this.msgCenter = msgCenter }

    fun onYes(callback: (() -> Unit)?): TipDialog = apply { callbackYes = callback }

    fun onNo(callback: (() -> Unit)?): TipDialog = apply { callbackNo = callback }

    fun onDismissListener(onDismissListener: (() -> Unit)?): TipDialog = apply {
        this.onDismissListener = onDismissListener
    }

    fun dismiss() {
        fragment?.dismissAllowingStateLoss()
        fragment = null
    }

    fun show() {
        val dialog = TipDialogFragment().apply {
            arguments = Bundle().apply {
                putCharSequence(ARG_TITLE, title)
                putCharSequence(ARG_MSG, msg)
                putCharSequence(ARG_YES_TEXT, yesText)
                putCharSequence(ARG_NO_TEXT, noText)
                putBoolean(ARG_MSG_CENTER, msgCenter)
                putBoolean(ARG_SINGLE_YES, singleBtnYes)
                putBoolean(ARG_CANCELABLE, cancelable)
            }
            this.callbackYes = this@TipDialog.callbackYes
            this.callbackNo = this@TipDialog.callbackNo
            this.onDismissListener = this@TipDialog.onDismissListener
        }
        fragment = dialog
        dialog.showSafely(context, TAG)
    }

    class TipDialogFragment :
        BaseBindingDialogFragment<DialogTipBinding>(DialogTipBinding::inflate) {

            override val centerInWindow: Boolean = true

        internal var callbackYes: (() -> Unit)? = null
        internal var callbackNo: (() -> Unit)? = null
        internal var onDismissListener: (() -> Unit)? = null
        private var dismissNotified: Boolean = false

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val args = arguments
            if (args == null) {
                dismissAllowingStateLoss()
                return
            }
            isCancelable = args.getBoolean(ARG_CANCELABLE, true)
        }

        override fun initView(savedInstanceState: Bundle?) {
            val args = arguments ?: return
            val title = args.getCharSequence(ARG_TITLE)
            val msg = args.getCharSequence(ARG_MSG)
            val yesText = args.getCharSequence(ARG_YES_TEXT)
            val noText = args.getCharSequence(ARG_NO_TEXT)
            val msgCenter = args.getBoolean(ARG_MSG_CENTER, true)
            val singleBtnYes = args.getBoolean(ARG_SINGLE_YES, false)

            if (singleBtnYes) {
                binding.tvDialogTipNo.isGone = true
            } else {
                binding.tvDialogTipNo.isVisible = true
                binding.tvDialogTipNo.text = noText ?: getString(R.string.dialog_btn_no)
            }
            binding.tvDialogTipYes.text = yesText ?: getString(R.string.dialog_btn_yes)

            if (title == null) {
                binding.tvDialogTipTitle.isGone = true
            } else {
                binding.tvDialogTipTitle.isVisible = true
                binding.tvDialogTipTitle.text = title
            }

            binding.tvDialogTipContent.gravity =
                if (msgCenter && title == null) Gravity.CENTER else Gravity.START
            binding.tvDialogTipContent.text = msg

            binding.tvDialogTipYes.setOnClickListener {
                dismissAllowingStateLoss()
                callbackYes?.invoke()
            }
            binding.tvDialogTipNo.setOnClickListener {
                dismissAllowingStateLoss()
                callbackNo?.invoke()
            }
        }

        override fun onDismiss(dialog: DialogInterface) {
            super.onDismiss(dialog)
            if (!dismissNotified) {
                dismissNotified = true
                onDismissListener?.invoke()
            }
        }
    }

    companion object {
        private const val TAG = "TipDialogFragment"
        private const val ARG_TITLE = "arg_title"
        private const val ARG_MSG = "arg_msg"
        private const val ARG_YES_TEXT = "arg_yes_text"
        private const val ARG_NO_TEXT = "arg_no_text"
        private const val ARG_MSG_CENTER = "arg_msg_center"
        private const val ARG_SINGLE_YES = "arg_single_yes"
        private const val ARG_CANCELABLE = "arg_cancelable"

        @JvmStatic
        fun with(context: Context): TipDialog = TipDialog(context)
    }
}
