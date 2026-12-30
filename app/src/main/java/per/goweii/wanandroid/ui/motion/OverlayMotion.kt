package per.goweii.wanandroid.ui.motion

import android.os.Bundle
import androidx.fragment.app.DialogFragment
import per.goweii.wanandroid.R

/** 透明弹窗由窗口统一过渡，不再给内部的卡片、内容和按钮叠加入场。 */
internal fun DialogFragment.applyOverlayMotion(savedInstanceState: Bundle?) {
    val animate = savedInstanceState == null && UiMotion(requireContext()).enabled
    dialog?.window?.setWindowAnimations(if (animate) R.style.Animation_DroidLab_WebOverlay else 0)
}
