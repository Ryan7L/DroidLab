package com.scwang.smart.refresh.layout.listener

import androidx.annotation.RestrictTo
import androidx.annotation.RestrictTo.Scope.LIBRARY
import androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP
import androidx.annotation.RestrictTo.Scope.SUBCLASSES
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState

/**
 * 刷新状态改变监听器。
 */
fun interface OnStateChangedListener {
    /**
     * 【仅限框架内调用】刷新状态从 [oldState] 变更为 [newState] 时回调。
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onStateChanged(
        refreshLayout: RefreshLayout,
        oldState: RefreshState,
        newState: RefreshState,
    )
}
