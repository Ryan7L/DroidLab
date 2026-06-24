package com.ryan.devdroid.common.ui.dialog

import android.view.View
import com.ryan.wanandroid.R
import per.goweii.anylayer.popup.PopupLayer
import per.goweii.anylayer.widget.SwipeLayout

class WebQuickDialog(targetView: View) : PopupLayer(targetView) {

    private var onCopyLink: (() -> Unit)? = null
    private var onBrowser: (() -> Unit)? = null
    private var onWanPwd: (() -> Unit)? = null

    init {
        setContentView(R.layout.dialog_web_quick)
        setOutsideInterceptTouchEvent(false)
        setInterceptKeyEvent(false)
        setBackgroundDimDefault()
        setSwipeDismiss(SwipeLayout.Direction.TOP)

        addOnClickToDismissListener(
            { _, _ -> onCopyLink?.invoke() },
            R.id.dialog_web_quick_tv_copy_link
        )
        addOnClickToDismissListener(
            { _, _ -> onBrowser?.invoke() },
            R.id.dialog_web_quick_tv_browser
        )
        addOnClickToDismissListener(
            { _, _ -> onWanPwd?.invoke() },
            R.id.dialog_web_quick_tv_wanpwd
        )
    }

    fun onCopyLink(action: () -> Unit): WebQuickDialog {
        onCopyLink = action
        return this
    }

    fun onBrowser(action: () -> Unit): WebQuickDialog {
        onBrowser = action
        return this
    }

    fun onWanPwd(action: () -> Unit): WebQuickDialog {
        onWanPwd = action
        return this
    }
}