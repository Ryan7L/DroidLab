package per.goweii.wanandroid.feature.main.dialog

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.core.graphics.drawable.toDrawable
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.DialogWebQuickBinding

/**
 * 网页地址栏聚焦时的快捷操作下拉栏（原生 [PopupWindow]，不抢占输入框焦点，锚定在顶栏正下方）。
 */
class WebQuickDialog(
    private val targetView: View,
    private val onQuickClickListener: OnQuickClickListener?,
) {
    private var popupWindow: PopupWindow? = null
    private var onDismissListener: (() -> Unit)? = null

    fun setOnDismissListener(listener: (() -> Unit)?) {
        onDismissListener = listener
    }

    fun show() {
        val current = popupWindow
        if (current != null && current.isShowing) return
        if (!targetView.isAttachedToWindow) return

        val context = targetView.context
        val rootContainer = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(context.themeColor(R.attr.colorDialogScrim))
            setOnClickListener { dismiss() }
        }

        val binding = DialogWebQuickBinding.inflate(LayoutInflater.from(context), rootContainer, false)
        binding.root.isClickable = true
        rootContainer.addView(binding.root)

        binding.dialogWebQuickTvCopyLink.setOnClickListener {
            dismiss()
            onQuickClickListener?.onCopyLink()
        }
        binding.dialogWebQuickTvBrowser.setOnClickListener {
            dismiss()
            onQuickClickListener?.onBrowser()
        }
        binding.dialogWebQuickTvWanpwd.setOnClickListener {
            dismiss()
            onQuickClickListener?.onWanPwd()
        }

        val popup = PopupWindow(
            rootContainer,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            false,
        ).apply {
            isOutsideTouchable = false
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setOnDismissListener {
                popupWindow = null
                onDismissListener?.invoke()
            }
        }
        popupWindow = popup
        popup.showAsDropDown(targetView)
    }

    fun dismiss() {
        popupWindow?.let { popup ->
            if (popup.isShowing) {
                popup.dismiss()
            }
        }
        popupWindow = null
    }

    interface OnQuickClickListener {
        fun onCopyLink()
        fun onBrowser()
        fun onWanPwd()
    }
}
