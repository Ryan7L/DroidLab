package com.ryan.wanandroid.common.ext

import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.kennyc.view.MultiStateView
import com.ryan.wanandroid.R


fun MultiStateView.setErrorClickListener(listener: () -> Unit) {
    getView(MultiStateView.VIEW_STATE_ERROR)?.setOnClickListener {
        listener.invoke()
    }
}

fun MultiStateView.setEmptyClickListener(listener: () -> Unit) {
    getView(MultiStateView.VIEW_STATE_EMPTY)?.setOnClickListener {
        listener.invoke()
    }
}

fun MultiStateView.setErrorAndEmptyClickListener(listener: () -> Unit) {
    setEmptyClickListener(listener)
    setErrorClickListener(listener)
}

fun MultiStateView.toLoading() {
    viewState = MultiStateView.VIEW_STATE_LOADING
}

fun MultiStateView.toError(
    force: Boolean = false,
    @DrawableRes iconRes: Int? = R.drawable.ic_error,
    @StringRes textRes: Int? = R.string.how_did_it_go_wrong_again
) {
    // 只有当前不处于内容态，或者调用方明确要求强制切换（force = true）时，才切到错误态；
    // 避免在已经展示正常内容的情况下被意外的错误回调打断
    if (force || viewState != MultiStateView.VIEW_STATE_CONTENT) {
        viewState = MultiStateView.VIEW_STATE_ERROR
    }
    
    val errorView = getView(MultiStateView.VIEW_STATE_ERROR) ?: return
    
    // iconRes 为 null 时表示这次错误提示不需要图标（比如纯文字提示场景），
    // 直接隐藏即可，不需要像之前那样先设置一次透明 drawable 再隐藏——
    // View 都不可见了，多做一次 drawable 赋值没有意义
    errorView.findViewById<ImageView>(R.id.iv_error)?.apply {
        if (iconRes == null) {
            gone()
        } else {
            setImageResource(iconRes)
            visible()
        }
    }
    
    // textRes 为 null 时同理，隐藏文案 TextView，不清空 text 也没关系，
    // 反正不可见状态下内容是什么无所谓
    errorView.findViewById<TextView>(R.id.tv_error)?.apply {
        if (textRes == null) {
            gone()
        } else {
            setText(textRes)
            visible()
        }
    }
}

fun MultiStateView.toEmpty(
    force: Boolean = false,
    @DrawableRes iconRes: Int? = R.drawable.ic_empty,
    @StringRes textRes: Int? = R.string.nothing
) {
    // 只有当前不处于内容态，或者调用方明确要求强制切换（force = true）时，才切到空态；
    // 避免在已经展示正常内容的情况下被意外的空数据回调打断
    if (force || viewState != MultiStateView.VIEW_STATE_CONTENT) {
        viewState = MultiStateView.VIEW_STATE_EMPTY
    }
    
    val emptyView = getView(MultiStateView.VIEW_STATE_EMPTY) ?: return
    
    // iconRes 为 null 时表示这次空态提示不需要图标，直接隐藏即可，
    // 不需要像之前那样先设置一次透明 drawable 再隐藏——
    // View 都不可见了，多做一次 drawable 赋值没有意义
    emptyView.findViewById<ImageView>(R.id.iv_empty)?.apply {
        if (iconRes == null) {
            gone()
        } else {
            setImageResource(iconRes)
            visible()
        }
    }
    
    // textRes 为 null 时同理，隐藏文案 TextView
    emptyView.findViewById<TextView>(R.id.tv_empty)?.apply {
        if (textRes == null) {
            gone()
        } else {
            setText(textRes)
            visible()
        }
    }
}

fun MultiStateView.toContent() {
    viewState = MultiStateView.VIEW_STATE_CONTENT
}