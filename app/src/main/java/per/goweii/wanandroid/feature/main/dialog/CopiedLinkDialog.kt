package per.goweii.wanandroid.feature.main.dialog

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.core.graphics.drawable.toDrawable
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.databinding.DialogCopiedLinkBinding

/**
 * 剪贴板链接检测左下角浮层（M3 主色悬浮胶囊卡 + 非聚焦 [PopupWindow]，不阻断主页面手势交互）。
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

        val hostContext = targetView.context
        val binding = DialogCopiedLinkBinding.inflate(LayoutInflater.from(hostContext))
        binding.dialogCopiedLinkTvLink.text = link
        binding.dialogCopiedLinkIvClose.setOnClickListener {
            hostContext.appContainer.copiedTextProcessor.processed()
            dismiss()
        }
        binding.dialogCopiedLinkRl.setOnClickListener {
            hostContext.appContainer.copiedTextProcessor.processed()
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
        val bottomOffset = hostContext.resources.getDimensionPixelSize(R.dimen.bottom_bar_height) +
            targetView.paddingBottom
        val leftOffset = targetView.paddingLeft
        popup.showAtLocation(targetView, Gravity.BOTTOM or Gravity.START, leftOffset, bottomOffset)

        binding.root.alpha = 0f
        binding.root.translationY = 24f
        binding.root.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(200L)
            .start()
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
