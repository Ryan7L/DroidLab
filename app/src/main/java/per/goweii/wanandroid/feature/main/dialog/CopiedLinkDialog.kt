package per.goweii.wanandroid.feature.main.dialog

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.core.graphics.drawable.toDrawable
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.databinding.DialogCopiedLinkBinding
import per.goweii.wanandroid.domain.passcode.CopiedTextProcessor

/**
 * 剪贴板链接检测左下角浮层（原生非聚焦 [PopupWindow]，不阻断主页面手势交互）。
 */
class CopiedLinkDialog(
    private val targetView: View,
    val link: String,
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
        val binding = DialogCopiedLinkBinding.inflate(LayoutInflater.from(context))
        binding.dialogCopiedLinkTvLink.text = link
        binding.dialogCopiedLinkIvClose.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            dismiss()
        }
        binding.dialogCopiedLinkRl.setOnClickListener {
            CopiedTextProcessor.getInstance().processed()
            dismiss()
            Router.routeTo(link)
        }

        val popup = PopupWindow(
            binding.root,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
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
        val bottomOffset = context.resources.getDimensionPixelSize(R.dimen.bottom_bar_height) +
            targetView.paddingBottom
        val leftOffset = targetView.paddingLeft
        popup.showAtLocation(targetView, Gravity.BOTTOM or Gravity.START, leftOffset, bottomOffset)
    }

    fun dismiss() {
        popupWindow?.let { popup ->
            if (popup.isShowing) {
                popup.dismiss()
            }
        }
        popupWindow = null
    }
}
