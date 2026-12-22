package com.scwang.smart.refresh.layout.api

import androidx.annotation.RestrictTo
import androidx.annotation.RestrictTo.Scope.LIBRARY
import androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP
import androidx.annotation.RestrictTo.Scope.SUBCLASSES

/**
 * 上拉加载底部组件接口。
 */
interface RefreshFooter : RefreshComponent {

    /**
     * 【仅限框架内调用】设置数据是否已全部加载完成。
     *
     * 设置为 `true` 后将进入“没有更多数据”状态，不再触发新的加载事件。
     *
     * @param noMoreData `true` 表示没有更多数据，`false` 表示恢复可加载状态
     * @return `true` 表示该 Footer 支持“没有更多数据”状态展示，`false` 表示不支持
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun setNoMoreData(noMoreData: Boolean): Boolean
}
