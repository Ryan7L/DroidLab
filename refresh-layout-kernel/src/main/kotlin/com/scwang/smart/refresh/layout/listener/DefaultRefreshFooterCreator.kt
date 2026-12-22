package com.scwang.smart.refresh.layout.listener

import android.content.Context
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshLayout

/**
 * 全局默认 Footer 创建器。
 */
fun interface DefaultRefreshFooterCreator {
    /**
     * 创建默认的 [RefreshFooter] 实例，可返回 `null`。
     */
    fun createRefreshFooter(context: Context, layout: RefreshLayout): RefreshFooter?
}
