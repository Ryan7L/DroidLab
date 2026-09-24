package com.ryan.wanandroid.common.ext

import android.os.SystemClock
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService


fun View?.visible() {
    this?.visibility = View.VISIBLE
}

fun View?.gone() {
    this?.visibility = View.GONE
}

fun View?.invisible() {
    this?.visibility = View.INVISIBLE
}

/**
 * 为 [View] 设置带防抖的点击监听器。
 * 在 [intervalMs] 时间内重复点击只响应第一次，避免重复触发。
 *
 * @param intervalMs 防抖间隔时间，单位毫秒，默认 500ms
 * @param onClick 点击回调
 */
fun View.setOnClickListenerWithDebounce(
    intervalMs: Long = 500L, onClick: (View) -> Unit
) {
    var lastClickTime = 0L
    setOnClickListener { view ->
        val currentTime = SystemClock.elapsedRealtime()
        if (currentTime - lastClickTime >= intervalMs) {
            lastClickTime = currentTime
            onClick(view)
        }
    }
}

fun View.showKeyboard() {
     this.context.getSystemService<InputMethodManager>()?.showSoftInput(this,0)
}

fun View.hideKeyboard() {
    this.context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(this.windowToken,0)
}
